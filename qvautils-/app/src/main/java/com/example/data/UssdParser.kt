package com.example.data

import androidx.compose.runtime.Immutable

// Convención: un campo vacío ("") significa "la respuesta no lo traía". La UI muestra "--".

@Immutable
data class SaldoParsed(
    val saldo: String = "",
    val datos: String = "",
    val voz: String = "",
    val sms: String = "",
    val lineaActivaHasta: String = "",
    val vence: String = "",
    val rawResponse: String = "",
    val isParsedSuccessfully: Boolean = false
)

@Immutable
data class DatosTarifaParsed(
    val estadoTarifa: String = "",
    val mbTodus: String = "",
    val datosInternacionales: String = "",
    val diasValidez: String = "",
    val rawResponse: String = "",
    val isParsedSuccessfully: Boolean = false
)

@Immutable
data class LimiteRecargaParsed(
    val montoPermitido: String = "",
    val fechaCondicion: String = "",
    val mensajeResumen: String = "",
    val rawResponse: String = "",
    val isParsedSuccessfully: Boolean = false
)

@Immutable
data class BonoDetalle(val titulo: String, val cantidad: String, val vigencia: String)

@Immutable
data class BonosParsed(
    val tieneBonos: Boolean = false,
    val mensajeEstado: String = "",
    val listaBonos: List<BonoDetalle> = emptyList(),
    val rawResponse: String = "",
    val isParsedSuccessfully: Boolean = false
)

object UssdParser {

    private const val DATE = """\d{1,2}[/-]\d{1,2}[/-]\d{2,4}"""

    private fun rx(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)
    private fun rxs(vararg patterns: String) = patterns.map { rx(it) }

    // Las expresiones se compilan una sola vez (antes se recompilaban en cada consulta).
    private val SALDO = rxs(
        """saldo[:\s]+([\d.,]+\s*CUP|[\d.,]+)""",
        """([\d.,]+\s*CUP)""",
        """cuenta[:\s]+([\d.,]+)"""
    )
    private val DATOS = rxs(
        """datos?[:\s]+([\d.,]+\s*(?:GB|MB|KB)(?:[^\n.;]+)?)""",
        """([\d.,]+\s*(?:GB|MB|KB)(?:\s*(?:LTE|Nac|Int))*)""",
        """datos?[:\s]+([^\n;]+?)(?=(?:\.\s+[A-ZÁÉÍÓÚa-z]|\n|;|$))""",
        """paquete[:\s]+([\d.,]+\s*(?:GB|MB|KB)(?:[^\n.;]+)?)"""
    )
    private val VOZ = rxs(
        """voz[:\s]+(\d{1,2}:\d{2}:\d{2}|\d+\s*min(?:utos)?)""",
        """min(?:utos)?[:\s]+(\d{1,2}:\d{2}:\d{2}|\d+)""",
        """(\d{1,2}:\d{2}:\d{2})"""
    )
    private val SMS = rxs("""sms[:\s]+(\d+)""", """mensajes?[:\s]+(\d+)""")
    private val ACTIVA_HASTA = rxs(
        """activa\s*(?:hasta)?[:\s]+($DATE)""",
        """linea\s*activa[:\s]+($DATE)"""
    )
    private val VENCE = rxs(
        """vence[:\s]+($DATE)""",
        """validez[:\s]+($DATE)""",
        """expira[:\s]+($DATE)"""
    )

    private val TARIFA_INACTIVA = listOf(
        "tarifa: no activa", "tarifa no activa", "tarifa por consumo: desactivada",
        "tarifa desactivada", "tarifa inactiva", "tarifa: inactiva", "tarifa deshabilitada"
    )
    private val TARIFA_ACTIVA = listOf(
        "tarifa: activa", "tarifa activa", "tarifa por consumo: activada",
        "tarifa activada", "tarifa habilitada"
    )
    private val TARIFA_ESTADO = rxs(
        """tarifa\s*(?:por\s*consumo)?[:\s]+(no\s*activa|desactivada|activa|activada|inactiva|habilitada|deshabilitada)""",
        """tarifa[:\s]+([^\n.,;]+)"""
    )
    private val TODUS = rxs(
        """(?:todus|nacional)[:\s]+([\d.,]+\s*(?:MB|GB)(?:\s*(?:no\s*activos?|activos?))?)""",
        """([\d.,]+\s*(?:MB|GB))\s*(?:todus|nacional)""",
        """paquete\s*todus[:\s]+([\d.,]+\s*(?:MB|GB))""",
        """mensajer[ií]a[:\s]+([\d.,]+\s*(?:MB|GB))"""
    )
    private val DATOS_TARIFA = rxs(
        """datos?[:\s]+([\d.,]+\s*(?:GB|MB)(?:\s*v[aá]lidos?(?:\s*por\s*\d+\s*d[ií]as)?)?)""",
        """(?:datos|internet|internacional(?:es)?)[:\s]+([\d.,]+\s*(?:GB|MB)(?:[^\n.;]+)?)""",
        """([\d.,]+\s*(?:GB|MB)\s*(?:LTE|Nac|Int)?)"""
    )
    private val VALIDEZ = rxs(
        """(?:v[aá]lidos?\s*por|vence\s*en|validez|vence)[:\s]*(\d+\s*d[ií]as|$DATE)""",
        """(\d+\s*d[ií]as)"""
    )

    private val LIMITE_MONTO = rxs(
        """(?:monto\s*(?:de\s*recarga)?\s*permitido\s*de|monto\s*de|permitido\s*de|m[aá]ximo\s*de|l[ií]mite\s*de)[:\s]*([\d.,]+\s*CUP|[\d.,]+)""",
        """(?:recargar\s*(?:un\s*monto\s*de)?)[:\s]*([\d.,]+\s*CUP)""",
        """([\d.,]+\s*CUP)"""
    )
    private val LIMITE_FECHA = rxs(
        """(posterior\s*al\s*d[ií]a\s*$DATE)""",
        """(hasta\s*el\s*d[ií]a\s*$DATE)""",
        """(a\s*partir\s*del?\s*(?:d[ií]a)?\s*$DATE)""",
        """(?:posterior|partir|fecha|despu[eé]s)(?:\s*de)?[:\s]+($DATE)""",
        """($DATE)"""
    )

    // "0 bonos" solo cuando el 0 no forma parte de otro número (antes "10 bonos" daba "sin bonos").
    private val SIN_BONOS = rxs(
        """no\s+tiene\s+bonos""", """sin\s+bonos""", """no\s+posee\s+bonos""",
        """(?<![\d.,])0\s+bonos""", """no\s+dispone\s+de\s+bonos"""
    )

    private class BonoRule(val titulo: String, val regex: Regex, val sufijo: String = "")

    private val BONO_RULES = listOf(
        BonoRule(
            "Bono Datos / Internet",
            rx("""(?:bono\s*(?:datos|internet|\.cu)|datos\.cu)[:\s]+([\d.,]+\s*(?:GB|MB))(?:\s*vence[:\s]+($DATE))?""")
        ),
        BonoRule(
            "Bono Saldo / Dinero",
            rx("""(?:bono\s*(?:dinero|saldo|recarga))[:\s]+([\d.,]+\s*CUP|[\d.,]+)(?:\s*vence[:\s]+($DATE))?""")
        ),
        BonoRule(
            "Bono Minutos de Voz",
            rx("""(?:bono\s*(?:minutos|voz))[:\s]+(\d{1,2}:\d{2}:\d{2}|\d+\s*min)(?:\s*vence[:\s]+($DATE))?""")
        ),
        BonoRule(
            "Bono Mensajes SMS",
            rx("""(?:bono\s*sms)[:\s]+(\d+)(?:\s*vence[:\s]+($DATE))?"""),
            sufijo = " SMS"
        )
    )

    fun cleanRaw(input: String): String = input.replace("\r\n", "\n").replace("\r", "\n").trim()

    private fun firstMatch(input: String, patterns: List<Regex>): String {
        for (pattern in patterns) {
            val value = pattern.find(input)?.groups?.get(1)?.value?.trim()
            if (!value.isNullOrBlank()) return value
        }
        return ""
    }

    /** Saldo principal (*222#). Ej: "Saldo: 154.20 CUP. Datos: 2.15 GB LTE. Voz: 00:24:10. SMS: 40." */
    fun parseSaldo(raw: String): SaldoParsed {
        val text = cleanRaw(raw)
        if (text.isBlank()) return SaldoParsed(rawResponse = raw)

        var saldo = firstMatch(text, SALDO)
        val datos = firstMatch(text, DATOS)
        val voz = firstMatch(text, VOZ)

        if (saldo.isEmpty()) {
            saldo = text.lineSequence()
                .firstOrNull { it.contains("CUP", ignoreCase = true) || it.contains("saldo", ignoreCase = true) }
                ?.trim()
                .orEmpty()
        }

        return SaldoParsed(
            saldo = saldo,
            datos = datos,
            voz = voz,
            sms = firstMatch(text, SMS),
            lineaActivaHasta = firstMatch(text, ACTIVA_HASTA),
            vence = firstMatch(text, VENCE),
            rawResponse = text,
            isParsedSuccessfully = saldo.isNotEmpty() || datos.isNotEmpty() || voz.isNotEmpty()
        )
    }

    /** Datos y tarifa por consumo (*222*328#). */
    fun parseDatosTarifa(raw: String): DatosTarifaParsed {
        val text = cleanRaw(raw)
        if (text.isBlank()) return DatosTarifaParsed(rawResponse = raw)

        val lower = text.lowercase()
        val estado = when {
            TARIFA_INACTIVA.any { lower.contains(it) } -> "No activa"
            TARIFA_ACTIVA.any { lower.contains(it) } -> "Activa"
            else -> firstMatch(text, TARIFA_ESTADO).replaceFirstChar { it.uppercase() }
        }

        val todus = firstMatch(text, TODUS)

        val datos = if (lower.contains("no dispone de plan")) {
            "Sin plan activo"
        } else {
            firstMatch(text, DATOS_TARIFA)
        }

        return DatosTarifaParsed(
            estadoTarifa = estado,
            mbTodus = todus,
            datosInternacionales = datos,
            diasValidez = firstMatch(text, VALIDEZ),
            rawResponse = text,
            isParsedSuccessfully = estado.isNotEmpty() || todus.isNotEmpty() || datos.isNotEmpty()
        )
    }

    /** Límite de recarga (*222*732#). */
    fun parseLimiteRecarga(raw: String): LimiteRecargaParsed {
        val text = cleanRaw(raw)
        if (text.isBlank()) return LimiteRecargaParsed(rawResponse = raw)

        val monto = firstMatch(text, LIMITE_MONTO)
        val fecha = firstMatch(text, LIMITE_FECHA).replaceFirstChar { it.uppercase() }

        val resumen = buildString {
            if (monto.isNotEmpty()) {
                append(if (text.contains("alcanzado", ignoreCase = true)) "Límite alcanzado: " else "Monto permitido: ")
                append(monto).append(". ")
            }
            if (fecha.isNotEmpty()) append("Condición: ").append(fecha).append('.')
        }.trim().ifEmpty { text }

        return LimiteRecargaParsed(
            montoPermitido = monto,
            fechaCondicion = fecha,
            mensajeResumen = resumen,
            rawResponse = text,
            isParsedSuccessfully = monto.isNotEmpty() || fecha.isNotEmpty()
        )
    }

    /** Bonos (*222*266#). */
    fun parseBonos(raw: String): BonosParsed {
        val text = cleanRaw(raw)
        if (text.isBlank()) return BonosParsed(rawResponse = raw)

        if (SIN_BONOS.any { it.containsMatchIn(text) }) {
            return BonosParsed(
                tieneBonos = false,
                mensajeEstado = "No tiene bonos activos en este momento.",
                rawResponse = text,
                isParsedSuccessfully = true
            )
        }

        val bonos = BONO_RULES.flatMap { rule ->
            rule.regex.findAll(text).map { match ->
                BonoDetalle(
                    titulo = rule.titulo,
                    cantidad = match.groupValues[1] + rule.sufijo,
                    vigencia = match.groupValues.getOrNull(2).orEmpty().ifBlank { "según vigencia" }
                )
            }.toList()
        }.toMutableList()

        if (bonos.isEmpty() && text.length > 5) {
            bonos.add(BonoDetalle("Bono Promocional", text, "consulte vigencia"))
        }

        return BonosParsed(
            tieneBonos = bonos.isNotEmpty(),
            mensajeEstado = if (bonos.isNotEmpty()) "${bonos.size} bonos activos encontrados" else "Sin bonos activos",
            listaBonos = bonos,
            rawResponse = text,
            isParsedSuccessfully = bonos.isNotEmpty()
        )
    }
}
