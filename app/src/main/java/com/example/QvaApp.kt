package com.example

import android.app.Application
import android.content.Context
import com.example.data.AppSettings
import com.example.data.SimManager
import com.example.data.UssdRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Contenedor único de dependencias. Evita crear SimManager / UssdRepository varias veces
 * (app, widget, servicio) y mantiene un solo estado de ajustes en toda la aplicación.
 */
class QvaApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings by lazy { AppSettings(this) }
    val simManager by lazy { SimManager(this) }
    val ussdRepository by lazy { UssdRepository(this, settings) }
}

val Context.qvaApp: QvaApp get() = applicationContext as QvaApp
