package com.crsoftware.cidadeemmovimento

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object Util {
    // ---- Marca C.R Software: contato e site ----
    const val MARCA = "C.R Software"
    const val EMAIL_CONTATO = "unbrellagames@gmail.com"
    const val SITE_URL = "https://crsoftwarenews.pages.dev"
    const val SITE_ROTULO = "crsoftwarenews.pages.dev"

    /** Abre o site c.rsoftware News no navegador. */
    fun abrirSite(activity: Activity) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SITE_URL)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(activity, "Nenhum navegador encontrado para abrir o site.", Toast.LENGTH_SHORT).show()
        }
    }

    /** Abre o app de e-mail já endereçado para o contato da C.R Software. */
    fun abrirEmail(activity: Activity) {
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$EMAIL_CONTATO")
                putExtra(Intent.EXTRA_SUBJECT, "Contato — Cidade em Movimento")
            }
            activity.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(activity, "Nenhum app de e-mail encontrado. Escreva para $EMAIL_CONTATO", Toast.LENGTH_LONG).show()
        }
    }
}
