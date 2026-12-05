package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import com.example.data.AppSettings
import com.example.data.SimManager
import com.example.data.UssdRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

/**
 * Contenedor único de dependencias. Evita crear SimManager / UssdRepository varias veces
 * (app, widget, servicio) y mantiene un solo estado de ajustes en toda la aplicación.
 */
class QvaApp : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashReporter()
    }

    /** Si la app falla, muestra el error en pantalla (proceso ":crash") en lugar de cerrarse sin más. */
    private fun installCrashReporter() {
        val process = if (Build.VERSION.SDK_INT >= 28) Application.getProcessName() else null
        if (process?.endsWith(":crash") == true) return
        Thread.setDefaultUncaughtExceptionHandler { _, error ->
            try {
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
                val header = "QvaUtils ${BuildConfig.VERSION_NAME} | Android ${Build.VERSION.RELEASE} " +
                    "(API ${Build.VERSION.SDK_INT}) | ${Build.MANUFACTURER} ${Build.MODEL}\n\n"
                startActivity(
                    Intent(this, CrashActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        .putExtra(CrashActivity.EXTRA_TRACE, (header + trace).take(20_000))
                )
            } catch (_: Throwable) {
            }
            Process.killProcess(Process.myPid())
            exitProcess(10)
        }
    }

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings by lazy { AppSettings(this) }
    val simManager by lazy { SimManager(this) }
    val ussdRepository by lazy { UssdRepository(this, settings) }
}

val Context.qvaApp: QvaApp get() = applicationContext as QvaApp
