package com.crsoftware.cidadeemmovimento

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Atualização dentro do app (pedido do Carlos, 2026-12-09):
 * quando o celular tem internet, o jogo verifica a Release mais recente
 * no GitHub e avisa o usuário. NUNCA atualiza sozinho e escondido:
 * mostra o aviso "Nova versão disponível" com o botão "Atualizar",
 * baixa o APK da Release e pede para o usuário tocar em Instalar.
 *
 * Se não tiver internet ou o GitHub não responder, o jogo continua
 * normal — a verificação nunca trava o jogo.
 */
object UpdateChecker {

    /**
     * Repositório do jogo no GitHub. O repositório ainda não foi criado:
     * quando o Carlos criar o repositório real, é só trocar este valor
     * (formato "dono/repositorio") e gerar uma Release nova com o APK.
     */
    const val UPDATE_REPO = "Car10s4N70N10/Cidade-em-movimento"

    data class UpdateInfo(
        val versao: String,   // ex.: "1.1" (tirado da tag, sem o "v")
        val tag: String,      // ex.: "v1.1"
        val apkUrl: String,   // link direto do APK na Release
        val notas: String
    )

    // Preguiçoso de propósito: carregar o objeto não pode depender do
    // Looper (a comparação de versão, por exemplo, é pura e testável).
    private val handlerPrincipal: Handler by lazy { Handler(Looper.getMainLooper()) }

    /** Tem internet agora? (só para decidir se vale a pena verificar) */
    fun temInternet(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val rede = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(rede) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } else {
                @Suppress("DEPRECATION")
                cm.activeNetworkInfo?.isConnected == true
            }
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Verificação silenciosa, usada na abertura do app: só chama
     * [aoEncontrar] quando há uma versão mais nova. Falha = silêncio,
     * o jogo continua normal.
     */
    fun verificarEmSegundoPlano(activity: Activity, aoEncontrar: (UpdateInfo) -> Unit) {
        if (!temInternet(activity)) return
        Thread {
            try {
                val info = buscarUltimaRelease() ?: return@Thread
                val instalada = BuildConfig.VERSION_NAME
                if (versaoMaisNova(instalada, info.versao)) {
                    handlerPrincipal.post { aoEncontrar(info) }
                }
            } catch (e: Exception) {
                // GitHub não respondeu, sem internet no meio do caminho, etc:
                // não fazer nada — o jogo continua normal.
            }
        }.start()
    }

    /**
     * Verificação manual (botão na tela Sobre): mostra o que aconteceu
     * com mensagens na tela.
     */
    fun verificarManual(activity: Activity) {
        if (!temInternet(activity)) {
            Toast.makeText(activity, "Sem internet no momento. O jogo continua normal.", Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(activity, "Verificando atualização...", Toast.LENGTH_SHORT).show()
        Thread {
            try {
                val info = buscarUltimaRelease()
                handlerPrincipal.post {
                    when {
                        info == null -> Toast.makeText(
                            activity,
                            "Não consegui verificar agora. Tente de novo mais tarde.",
                            Toast.LENGTH_LONG
                        ).show()
                        versaoMaisNova(BuildConfig.VERSION_NAME, info.versao) ->
                            mostrarAviso(activity, info)
                        else -> Toast.makeText(
                            activity,
                            "Você já está na versão mais recente (${BuildConfig.VERSION_NAME}).",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } catch (e: Exception) {
                handlerPrincipal.post {
                    Toast.makeText(
                        activity,
                        "Não consegui verificar agora. Tente de novo mais tarde.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }.start()
    }

    /** Aviso "Nova versão disponível" com os botões Atualizar / Depois. */
    fun mostrarAviso(activity: Activity, info: UpdateInfo) {
        val mensagem = StringBuilder()
            .append("A versão ${info.versao} do Cidade em Movimento já está disponível.\n\n")
            .append("Você está na versão ${BuildConfig.VERSION_NAME}.")
        if (info.notas.isNotBlank()) {
            mensagem.append("\n\nNovidades:\n").append(info.notas.take(500))
        }
        AlertDialog.Builder(activity)
            .setTitle("Nova versão disponível")
            .setMessage(mensagem.toString())
            .setPositiveButton("Atualizar") { _, _ ->
                UpdateInstaller.baixarEInstalar(activity, info)
            }
            .setNegativeButton("Depois", null)
            .setCancelable(true)
            .show()
    }

    /** "1.9" é mais nova que "1.0"? Compara número por número. */
    fun versaoMaisNova(instalada: String, remota: String): Boolean {
        fun partes(v: String): List<Int> =
            v.trim().trimStart('v', 'V').split('.', '-', '_')
                .map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val a = partes(instalada)
        val b = partes(remota)
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (y > x) return true
            if (y < x) return false
        }
        return false
    }

    /**
     * Lê a Release mais recente em api.github.com/repos/.../releases/latest
     * e devolve a versão (da tag) e o link do APK. Devolve null se não der.
     */
    private fun buscarUltimaRelease(): UpdateInfo? {
        val url = URL("https://api.github.com/repos/$UPDATE_REPO/releases/latest")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 6000
            setRequestProperty("User-Agent", "CidadeEmMovimento-Android")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val texto = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(texto)
            // Rascunho e pré-lançamento não valem como atualização.
            if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) return null
            val tag = json.optString("tag_name", "")
            val versao = tag.trimStart('v', 'V')
            if (versao.isEmpty()) return null
            val assets = json.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val nome = asset.optString("name", "")
                if (nome.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", "")
                    break
                }
            }
            if (apkUrl.isNullOrEmpty()) return null
            return UpdateInfo(versao, tag, apkUrl, json.optString("body", ""))
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * Baixa o APK da Release e pede para o usuário instalar.
 * Na primeira atualização o Android pede para liberar "Instalar apps
 * desconhecidos" para o jogo — isso é normal e só acontece uma vez.
 */
object UpdateInstaller {

    private var downloadId: Long = -1L
    private var receptor: BroadcastReceiver? = null

    fun baixarEInstalar(activity: Activity, info: UpdateChecker.UpdateInfo) {
        // 1) Liberar "instalar apps desconhecidos" (só na primeira vez).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activity.packageManager.canRequestPackageInstalls()
        ) {
            Toast.makeText(
                activity,
                "Para instalar a atualização, libere \"Instalar apps desconhecidos\" para o jogo na próxima tela. Depois volte e toque em Atualizar de novo.",
                Toast.LENGTH_LONG
            ).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}")
            )
            activity.startActivity(intent)
            return
        }

        // 2) Baixar o APK com o gerenciador de downloads do sistema.
        val dm = activity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val requisicao = DownloadManager.Request(Uri.parse(info.apkUrl))
            .setTitle("Cidade em Movimento — atualização ${info.versao}")
            .setDescription("Baixando a nova versão...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                "cidade-em-movimento-${info.tag}.apk"
            )
            .setMimeType("application/vnd.android.package-archive")
        downloadId = dm.enqueue(requisicao)
        Toast.makeText(activity, "Baixando a nova versão...", Toast.LENGTH_SHORT).show()

        // 3) Quando o download terminar, abrir a tela de instalar.
        val appContext = activity.applicationContext
        receptor?.let { try { appContext.unregisterReceiver(it) } catch (e: Exception) { } }
        receptor = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id != downloadId) return
                try { appContext.unregisterReceiver(this) } catch (e: Exception) { }
                val uri = dm.getUriForDownloadedFile(id)
                if (uri != null) {
                    val instalar = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(instalar)
                } else {
                    Toast.makeText(
                        appContext,
                        "Download concluído, mas não consegui abrir o arquivo. Procure o APK na pasta Downloads.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
        appContext.registerReceiver(receptor, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
    }
}
