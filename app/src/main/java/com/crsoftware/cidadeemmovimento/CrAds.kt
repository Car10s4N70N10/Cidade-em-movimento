package com.crsoftware.cidadeemmovimento

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * CR Ads (teste) — banner de publicidade da C.R Software.
 * Busca os anúncios ativos do painel (sincronizacao.json) e mostra em
 * rotação no rodapé. Sem internet ou sem anúncio, o banner some e o
 * aplicativo funciona normalmente.
 */
object CrAds {

    /** Chave do parceiro: trocar por aplicativo parceiro. */
    const val CHAVE_PARCEIRO = "cidade-em-movimento"

    private const val URL_ANUNCIOS = "https://crsoftwarenews.pages.dev/sincronizacao.json"
    private const val ROTACAO_MS = 6000L

    data class Anuncio(val titulo: String, val texto: String, val imagem: String, val link: String)

    fun iniciar(activity: Activity) {
        val banner = activity.findViewById<View>(R.id.bannerCrAds) ?: return
        val img = activity.findViewById<ImageView>(R.id.imgCrAds)
        val txtTitulo = activity.findViewById<TextView>(R.id.txtCrAdsTitulo)
        val txtTexto = activity.findViewById<TextView>(R.id.txtCrAdsTexto)
        val handler = Handler(Looper.getMainLooper())

        thread {
            val anuncios = try {
                baixarAnuncios()
            } catch (e: Exception) {
                emptyList()
            }
            if (anuncios.isEmpty()) return@thread
            handler.post {
                var indice = 0
                fun mostrar() {
                    if (activity.isFinishing) return
                    val a = anuncios[indice % anuncios.size]
                    indice++
                    txtTitulo.text = a.titulo
                    txtTexto.text = a.texto
                    banner.visibility = View.VISIBLE
                    banner.setOnClickListener {
                        try {
                            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(a.link)))
                        } catch (e: Exception) { /* sem navegador: ignora */ }
                    }
                    if (a.imagem.isNotBlank()) {
                        thread {
                            try {
                                val bmp = URL(a.imagem).openStream().use { BitmapFactory.decodeStream(it) }
                                if (bmp != null) handler.post { img.setImageBitmap(bmp); img.visibility = View.VISIBLE }
                            } catch (e: Exception) {
                                handler.post { img.visibility = View.GONE }
                            }
                        }
                    } else {
                        img.visibility = View.GONE
                    }
                    if (anuncios.size > 1) handler.postDelayed({ mostrar() }, ROTACAO_MS)
                }
                mostrar()
            }
        }
    }

    private fun baixarAnuncios(): List<Anuncio> {
        val url = URL("$URL_ANUNCIOS?t=${System.currentTimeMillis()}&parceiro=$CHAVE_PARCEIRO")
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        val json = conn.inputStream.bufferedReader().use { it.readText() }
        return analisar(json)
    }

    /** Separado para teste: lê só anúncios ativos com link. */
    fun analisar(json: String): List<Anuncio> {
        val ads = JSONObject(json).optJSONArray("ads") ?: return emptyList()
        val lista = mutableListOf<Anuncio>()
        for (i in 0 until ads.length()) {
            val a = ads.optJSONObject(i) ?: continue
            if (a.optString("status") != "active") continue
            val link = a.optString("link")
            if (link.isBlank()) continue
            lista.add(
                Anuncio(
                    titulo = a.optString("advertiser"),
                    texto = a.optString("adText").lineSequence().firstOrNull() ?: "",
                    imagem = a.optString("imageUrl"),
                    link = link
                )
            )
        }
        return lista
    }
}
