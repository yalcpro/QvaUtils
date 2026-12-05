package com.example.widget

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.example.util.ShortcutKind
import com.example.util.SystemShortcuts

/** Intermediario invisible: el widget lo abre, abre el ajuste del sistema y desaparece. */
class SystemShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val kind = runCatching { ShortcutKind.valueOf(intent.getStringExtra(EXTRA_KIND).orEmpty()) }.getOrNull()
        if (kind != null) SystemShortcuts.open(this, kind)
        finish()
    }

    companion object {
        private const val EXTRA_KIND = "kind"
        fun intent(context: Context, kind: ShortcutKind): Intent =
            Intent(context, SystemShortcutActivity::class.java).putExtra(EXTRA_KIND, kind.name)
    }
}
