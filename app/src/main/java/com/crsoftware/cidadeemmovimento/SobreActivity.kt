package com.crsoftware.cidadeemmovimento

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView

/**
 * Sobre • C.R Software: marca, e-mail clicável, link clicável do site
 * c.rsoftware New e botão para verificar atualização.
 */
class SobreActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sobre)

        findViewById<TextView>(R.id.txtVersao).text =
            "Cidade em Movimento — versão ${BuildConfig.VERSION_NAME} • C.R Software"

        findViewById<TextView>(R.id.txtEmail).setOnClickListener {
            Util.abrirEmail(this)
        }
        findViewById<TextView>(R.id.txtSite).setOnClickListener {
            Util.abrirSite(this)
        }
        findViewById<View>(R.id.cardAnuncioSobre).setOnClickListener {
            Util.abrirSite(this)
        }
        findViewById<Button>(R.id.btnVerificarAtualizacao).setOnClickListener {
            UpdateChecker.verificarManual(this)
        }
        findViewById<Button>(R.id.btnVoltar).setOnClickListener { finish() }
    }
}
