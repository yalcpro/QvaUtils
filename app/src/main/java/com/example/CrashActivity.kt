package com.example

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Se muestra (en un proceso aparte) cuando la app se cierra por un error, con el detalle técnico
 * para poder copiarlo. Usa vistas básicas del sistema para no depender de nada que pueda haber fallado.
 */
class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = intent.getStringExtra(EXTRA_TRACE).orEmpty()
        val pad = (16 * resources.displayMetrics.density).toInt()

        val title = TextView(this).apply {
            text = "QvaUtils se cerró por un error"
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        }
        val body = TextView(this).apply {
            text = trace
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        val copy = Button(this).apply {
            text = "Copiar error"
            setOnClickListener {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("QvaUtils error", trace))
                Toast.makeText(this@CrashActivity, "Copiado", Toast.LENGTH_SHORT).show()
            }
        }
        val close = Button(this).apply { text = "Cerrar"; setOnClickListener { finishAndRemoveTask() } }

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            addView(copy)
            addView(close)
        }
        val scroll = ScrollView(this).apply { addView(body) }
        setContentView(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad * 3, pad, pad)
                addView(title)
                addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
                addView(buttons)
            }
        )
    }

    companion object {
        const val EXTRA_TRACE = "trace"
    }
}
