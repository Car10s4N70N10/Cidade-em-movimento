package com.crsoftware.cidadeemmovimento

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper

/**
 * Som do jogo: efeitos (SoundPool) e música de fundo em loop (MediaPlayer).
 *
 * Tudo à prova de falha: se o som não carregar ou qualquer chamada
 * falhar, o jogo continua normal — nenhum som trava a corrida. A escolha
 * ligar/desligar fica salva no celular (SharedPreferences) para lembrar
 * na próxima vez.
 *
 * CORREÇÃO v1.4 — o som não saía no celular do Carlos:
 * - Antes, podeTocar() bloqueava TUDO se o celular não estivesse com o
 *   toque em NORMAL. O Carlos estava com o ícone de lua (Não Perturbe)
 *   na barra, e isso calava o jogo inteiro. O jogo usa volume de
 *   MÍDIA/jogo (USAGE_GAME), não volume de toque — então a trava do
 *   modo de toque foi tirada: o som agora só respeita o botão
 *   ligar/desligar dentro do app.
 * - SoundPool.load é assíncrono: antes, os primeiros sons se perdiam
 *   porque o jogo tocava antes do carregamento terminar. Agora o
 *   SoundManager espera o OnLoadCompleteListener e, se alguém pedir um
 *   som que ainda não carregou, ele toca assim que carregar.
 * - Volumes subidos: música de 0,35 para 0,7 e efeitos no máximo, e
 *   os WAVs foram normalizados para o pico perto de 0,95.
 */
class SoundManager(context: Context) {

    companion object {
        const val PREF_SOM_LIGADO = "som_ligado"
    }

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("cidade_em_movimento", Context.MODE_PRIVATE)

    private var soundPool: SoundPool? = null
    private var idPulo = 0
    private var idMoeda = 0
    private var idBatida = 0
    private var idClique = 0
    private var idRecorde = 0
    /** Sons já carregados pelo SoundPool (load é assíncrono). */
    private val carregados = mutableSetOf<Int>()
    /** Sons pedidos antes de carregar: tocam assim que o load terminar. */
    private val pendentes = mutableSetOf<Int>()
    private val handler = Handler(Looper.getMainLooper())
    private var musica: MediaPlayer? = null

    init {
        try {
            val atributos = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            soundPool = SoundPool.Builder()
                .setMaxStreams(5)
                .setAudioAttributes(atributos)
                .build().also { pool ->
                    pool.setOnLoadCompleteListener { _, sampleId, status ->
                        if (status == 0) {
                            carregados.add(sampleId)
                            if (pendentes.remove(sampleId)) {
                                tocarAgora(sampleId)
                            }
                        }
                    }
                    idPulo = pool.load(appContext, R.raw.pulo, 1)
                    idMoeda = pool.load(appContext, R.raw.moeda, 1)
                    idBatida = pool.load(appContext, R.raw.batida, 1)
                    idClique = pool.load(appContext, R.raw.clique, 1)
                    idRecorde = pool.load(appContext, R.raw.recorde, 1)
                }
        } catch (e: Exception) {
            soundPool = null
        }
    }

    fun isSomLigado(): Boolean = prefs.getBoolean(PREF_SOM_LIGADO, true)

    /** Liga/desliga e salva. Devolve o estado novo. Desligar para a música. */
    fun alternarSom(): Boolean {
        val ligado = !isSomLigado()
        prefs.edit().putBoolean(PREF_SOM_LIGADO, ligado).apply()
        if (!ligado) pararMusica()
        return ligado
    }

    /** v1.4: o som só respeita o botão dentro do app. O modo de toque /
     *  Não Perturbe do celular NÃO cala mais o jogo, porque o jogo usa
     *  volume de mídia (USAGE_GAME), não volume de toque. */
    private fun podeTocar(): Boolean {
        return try {
            isSomLigado()
        } catch (e: Exception) {
            true
        }
    }

    private fun tocarAgora(id: Int) {
        if (!podeTocar()) return
        try {
            soundPool?.play(id, 1f, 1f, 1, 0, 1f)
        } catch (e: Exception) {
            // Som falhou: o jogo continua normal.
        }
    }

    private fun tocar(id: Int) {
        if (id == 0 || !podeTocar()) return
        if (carregados.contains(id)) {
            tocarAgora(id)
        } else {
            // Ainda carregando: guarda e toca quando o load terminar.
            // Se por algum motivo o callback não chegar, tenta de novo
            // em 300 ms (o som não pode se perder em silêncio).
            pendentes.add(id)
            handler.postDelayed({ if (pendentes.remove(id)) tocarAgora(id) }, 300)
        }
    }

    fun tocarPulo() = tocar(idPulo)
    fun tocarMoeda() = tocar(idMoeda)
    fun tocarBatida() = tocar(idBatida)
    fun tocarClique() = tocar(idClique)
    fun tocarRecorde() = tocar(idRecorde)

    /** Música de fundo em loop. Não faz nada se já estiver tocando. */
    fun iniciarMusica() {
        if (!podeTocar()) return
        try {
            val atual = musica
            if (atual != null) {
                if (!atual.isPlaying) atual.start()
                return
            }
            musica = MediaPlayer.create(appContext, R.raw.musica)?.also {
                it.isLooping = true
                it.setVolume(0.7f, 0.7f)
                it.start()
            }
        } catch (e: Exception) {
            musica = null
        }
    }

    fun pausarMusica() {
        try {
            if (musica?.isPlaying == true) musica?.pause()
        } catch (e: Exception) {
        }
    }

    /** Volta a música se o som estiver ligado. */
    fun retomarMusica() = iniciarMusica()

    fun pararMusica() {
        try {
            musica?.stop()
        } catch (e: Exception) {
        }
        try {
            musica?.release()
        } catch (e: Exception) {
        }
        musica = null
    }

    fun liberar() {
        pararMusica()
        try {
            soundPool?.release()
        } catch (e: Exception) {
        }
        soundPool = null
    }
}
