package com.example.service

/** Lógica pura del medidor (se prueba sin Android). */
object SpeedMath {
    fun format(bytesPerSecond: Long): String {
        val b = bytesPerSecond.coerceAtLeast(0)
        return when {
            b < 1024L -> "$b B/s"
            b < 1024L * 1024L -> "%.1f KB/s".format(b / 1024.0)
            else -> "%.2f MB/s".format(b / (1024.0 * 1024.0))
        }
    }
}
