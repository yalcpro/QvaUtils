package com.example.nauta

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Recibe los toques de los widgets y los pasa al servicio, que hace el trabajo de red. */
class NautaActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NautaService.ACTION_LOGIN -> {
                val id = intent.getStringExtra(NautaService.EXTRA_ACCOUNT_ID) ?: return
                NautaService.start(context, NautaService.ACTION_LOGIN, id)
            }
            NautaService.ACTION_REFRESH ->
                NautaService.start(context, NautaService.ACTION_REFRESH)
        }
    }
}
