package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Reactiva el medidor tras reiniciar el teléfono (si el sistema lo permite). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) SpeedMeterService.sync(context)
    }
}
