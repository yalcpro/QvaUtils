package com.example.service

/** Lógica pura del medidor (se prueba sin Android). */
object SpeedMath {
    /** Por debajo de este promedio (B/s) se considera que no hay tráfico útil y se oculta el botón. */
    const val HIDE_BELOW_BPS = 600L
    /** Muestras (1 por segundo) que se promedian. */
    const val WINDOW = 5
    /** Segundos seguidos por encima del umbral antes de volver a mostrarlo. */
    const val STABLE_SECONDS = 4

    fun average(samples: List<Long>): Long =
        if (samples.isEmpty()) 0L else samples.sum() / samples.size

    fun format(bytesPerSecond: Long): String {
        val b = bytesPerSecond.coerceAtLeast(0)
        return when {
            b < 1024L -> "$b B/s"
            b < 1024L * 1024L -> "%.1f KB/s".format(b / 1024.0)
            else -> "%.2f MB/s".format(b / (1024.0 * 1024.0))
        }
    }

    /**
     * Decide si el botón debe verse. [visible]: estado actual; [avg]: promedio de B/s;
     * [stableCount]: segundos consecutivos con promedio >= umbral.
     */
    fun nextVisible(visible: Boolean, avg: Long, stableCount: Int): Boolean = when {
        avg < HIDE_BELOW_BPS -> false
        visible -> true
        else -> stableCount >= STABLE_SECONDS
    }
}
