package br.com.ffassistant.shizuku

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }

        val title = TextView(this).apply {
            text = "FF Assistant"
            textSize = 28f
            gravity = Gravity.CENTER
        }
        val status = TextView(this).apply {
            text = "Painel inicial instalado. Integração Shizuku ainda não configurada."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }
        val openGame = Button(this).apply {
            text = "Abrir Free Fire"
            setOnClickListener {
                val intent = packageManager.getLaunchIntentForPackage("com.dts.freefireth")
                    ?: packageManager.getLaunchIntentForPackage("com.dts.freefiremax")
                if (intent != null) startActivity(intent)
                else status.text = "Free Fire não foi encontrado neste aparelho."
            }
        }
        root.addView(title)
        root.addView(status)
        root.addView(openGame)
        setContentView(root)
    }
}
