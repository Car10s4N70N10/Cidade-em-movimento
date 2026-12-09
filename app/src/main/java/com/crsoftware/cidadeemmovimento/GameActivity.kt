package com.crsoftware.cidadeemmovimento

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView

/**
 * Tela do jogo: a corrida (GameView) + botão de pausa + telas de
 * pausa e de fim de partida por cima. O recorde fica salvo no celular.
 * Som: efeitos e música de fundo, com botão ligar/desligar na pausa.
 */
class GameActivity : Activity(), GameView.Ouvinte {

    private lateinit var gameView: GameView
    private lateinit var prefs: SharedPreferences
    private lateinit var overlayPausa: View
    private lateinit var overlayFim: View
    private lateinit var sons: SoundManager
    private lateinit var btnSomPausa: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_game)
        prefs = getSharedPreferences("cidade_em_movimento", MODE_PRIVATE)
        sons = SoundManager(this)

        gameView = findViewById(R.id.gameView)
        gameView.ouvinte = this
        gameView.aoEventoSonoro = { evento ->
            when (evento) {
                GameEngine.EventoSom.PULO -> sons.tocarPulo()
                GameEngine.EventoSom.MOEDA -> sons.tocarMoeda()
                GameEngine.EventoSom.BATIDA -> sons.tocarBatida()
            }
        }
        overlayPausa = findViewById(R.id.overlayPausa)
        overlayFim = findViewById(R.id.overlayFim)
        btnSomPausa = findViewById(R.id.btnSomPausa)

        findViewById<Button>(R.id.btnPausa).setOnClickListener {
            sons.tocarClique()
            pausar()
        }

        findViewById<Button>(R.id.btnContinuar).setOnClickListener {
            sons.tocarClique()
            overlayPausa.visibility = View.GONE
            gameView.continuarJogo()
            sons.retomarMusica()
        }
        findViewById<Button>(R.id.btnRecomecarPausa).setOnClickListener {
            sons.tocarClique()
            overlayPausa.visibility = View.GONE
            gameView.iniciarJogo()
            sons.iniciarMusica()
        }
        findViewById<Button>(R.id.btnMenuPausa).setOnClickListener {
            sons.tocarClique()
            finish()
        }
        btnSomPausa.setOnClickListener {
            val ligado = sons.alternarSom()
            atualizarTextoSom(ligado)
            if (ligado) sons.retomarMusica()
        }

        findViewById<Button>(R.id.btnJogarDeNovo).setOnClickListener {
            sons.tocarClique()
            overlayFim.visibility = View.GONE
            gameView.iniciarJogo()
            sons.iniciarMusica()
        }
        findViewById<Button>(R.id.btnMenuFim).setOnClickListener {
            sons.tocarClique()
            finish()
        }

        atualizarTextoSom(sons.isSomLigado())

        // Começa depois da View ter tamanho (post = depois do layout).
        // Chamar direto aqui no onCreate era o bug da v1.0: a engine
        // ainda não existia e o jogo ficava parado.
        gameView.post {
            gameView.iniciarJogo()
            sons.iniciarMusica()
        }
    }

    private fun atualizarTextoSom(ligado: Boolean) {
        btnSomPausa.text = if (ligado) "🔊  SOM: LIGADO" else "🔇  SOM: DESLIGADO"
    }

    private fun pausar() {
        if (gameView.jogoTerminado()) return
        gameView.pausarJogo()
        sons.pausarMusica()
        overlayPausa.visibility = View.VISIBLE
    }

    override fun aoFimDeJogo(pontos: Int, moedas: Int) {
        sons.pararMusica()
        val recordeAntigo = prefs.getInt("recorde", 0)
        val novoRecorde = pontos > recordeAntigo
        if (novoRecorde) {
            prefs.edit().putInt("recorde", pontos).apply()
            sons.tocarRecorde()
        }
        val recorde = maxOf(recordeAntigo, pontos)
        findViewById<TextView>(R.id.txtPontosFim).text = "Pontos: $pontos"
        findViewById<TextView>(R.id.txtMoedasFim).text = "Moedas: $moedas"
        findViewById<TextView>(R.id.txtRecordeFim).text = "Recorde: $recorde"
        findViewById<TextView>(R.id.txtNovoRecorde).visibility =
            if (novoRecorde && pontos > 0) View.VISIBLE else View.GONE
        overlayFim.visibility = View.VISIBLE
    }

    override fun onPause() {
        super.onPause()
        // Saiu da tela no meio da partida: pausa para não perder o jogo.
        if (!gameView.jogoTerminado() && overlayFim.visibility != View.VISIBLE) {
            gameView.pausarJogo()
            sons.pausarMusica()
            overlayPausa.visibility = View.VISIBLE
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        sons.liberar()
    }

    override fun onBackPressed() {
        if (overlayPausa.visibility == View.VISIBLE) {
            overlayPausa.visibility = View.GONE
            gameView.continuarJogo()
            sons.retomarMusica()
        } else if (overlayFim.visibility == View.VISIBLE) {
            finish()
        } else {
            pausar()
        }
    }
}
