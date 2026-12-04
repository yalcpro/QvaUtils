package com.example.data

/** Operación que se puede asignar a un widget 1x1. [needsConfirm] = cuesta saldo o cambia la tarifa. */
data class QuickOp(val group: String, val title: String, val code: String, val needsConfirm: Boolean)

object QuickOperations {
    const val GROUP_QUERIES = "Consultas"
    const val GROUP_TARIFF = "Tarifa de datos"
    const val GROUP_DATA = "Paquetes de datos"
    const val GROUP_SMS = "Paquetes de SMS"
    const val GROUP_VOICE = "Paquetes de voz"

    /** Todo lo que no sea consulta pide confirmación antes de ejecutarse desde el widget. */
    val all: List<QuickOp> = buildList {
        add(QuickOp(GROUP_QUERIES, "Saldo", UssdQuery.SALDO.code, false))
        add(QuickOp(GROUP_QUERIES, "Datos y tarifa", UssdQuery.DATOS_TARIFA.code, false))
        add(QuickOp(GROUP_QUERIES, "Bonos", UssdQuery.BONOS.code, false))
        add(QuickOp(GROUP_QUERIES, "Límite de recarga", UssdQuery.LIMITE_RECARGA.code, false))
        add(QuickOp(GROUP_TARIFF, "Activar tarifa", CODE_TARIFA_ACTIVAR, true))
        add(QuickOp(GROUP_TARIFF, "Desactivar tarifa", CODE_TARIFA_DESACTIVAR, true))
        DATA_PLANS.forEach { add(QuickOp(GROUP_DATA, it.title, it.ussdCode, true)) }
        SMS_PLANS.forEach { add(QuickOp(GROUP_SMS, it.title, it.ussdCode, true)) }
        VOICE_PLANS.forEach { add(QuickOp(GROUP_VOICE, it.title, it.ussdCode, true)) }
    }

    fun find(code: String): QuickOp? = all.firstOrNull { it.code == code }
}
