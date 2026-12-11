package com.crsoftware.cidadeemmovimento

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

/**
 * Menu inicial: botão Jogar bem grande, recorde, como jogar,
 * cartão-anúncio clicável do site c.rsoftware New e link do Sobre.
 *
 * Na abertura, se tiver internet, verifica se saiu versão nova na
 * Release do GitHub — sem travar o menu se não tiver internet ou se
 * o GitHub não responder.
 */
class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var sons: SoundManager
    private lateinit var btnSom: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = getSharedPreferences("cidade_em_movimento", MODE_PRIVATE)
        sons = SoundManager(this)

        btnSom = findViewById(R.id.btnSom)

        findViewById<Button>(R.id.btnJogar).setOnClickListener {
            sons.tocarClique()
            startActivity(Intent(this, GameActivity::class.java))
        }
        findViewById<Button>(R.id.btnSobre).setOnClickListener {
            sons.tocarClique()
            startActivity(Intent(this, SobreActivity::class.java))
        }
        btnSom.setOnClickListener {
            sons.tocarClique()
            val ligado = sons.alternarSom()
            atualizarTextoSom(ligado)
        }
        // v1.4: botão para testar o som antes de jogar — toca o som de
        // moeda na hora. Se ouvir o "plim", o som está funcionando.
        findViewById<Button>(R.id.btnTestarSom).setOnClickListener {
            if (!sons.isSomLigado()) {
                Toast.makeText(this, "O som está DESLIGADO — toque em SOM: DESLIGADO para ligar.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            sons.tocarMoeda()
            Toast.makeText(this, "Se você ouviu um \"plim\", o som está funcionando! Aumente o volume de mídia se estiver baixo.", Toast.LENGTH_LONG).show()
        }
        // Cartão-anúncio do site c.rsoftware New (abre o site no navegador).
        findViewById<View>(R.id.cardAnuncio).setOnClickListener {
            sons.tocarClique()
            Util.abrirSite(this)
        }

        // CR Ads oficial (v1.5): banner de publicidade só no menu, na
        // faixa própria do rodapé. Sem internet/sem anúncio, some e o
        // menu funciona normal. Na corrida não há banner.
        CrAds.iniciar(this)

        // Verificar atualização na abertura (silenciosa: só avisa se houver
        // versão nova; se falhar, o jogo continua normal).
        UpdateChecker.verificarEmSegundoPlano(this) { info ->
            if (!isFinishing && !isDestroyed) {
                UpdateChecker.mostrarAviso(this, info)
            }
        }
    }

    private fun atualizarTextoSom(ligado: Boolean) {
        btnSom.text = if (ligado) "🔊  SOM: LIGADO" else "🔇  SOM: DESLIGADO"
    }

    override fun onResume() {
        super.onResume()
        atualizarTextoSom(sons.isSomLigado())
        val recorde = prefs.getInt("recorde", 0)
        findViewById<TextView>(R.id.txtRecorde).text =
            if (recorde > 0) "🏆 Recorde: $recorde pontos" else "🏆 Recorde: ainda nenhum — jogue para criar o seu!"
    }

    override fun onDestroy() {
        super.onDestroy()
        sons.liberar()
    }
}
