package com.example.data

/**
 * Catálogo de paquetes de la pestaña Operaciones.
 * Si ETECSA cambia códigos o precios, se editan solo aquí.
 */
data class PlanItem(
    val title: String,
    val price: String,
    val ussdCode: String,
    val description: String = ""
)

val DATA_PLANS = listOf(
    PlanItem("4.5 GB", "240.00 CUP", "*133*1*4*1*1#", "Datos principales (todas las redes)"),
    PlanItem("2 GB + 15 min + 20 SMS", "120.00 CUP", "*133*1*4*2*1#", "Combo Básico"),
    PlanItem("4 GB + 35 min + 20 SMS", "240.00 CUP", "*133*1*4*3*1#", "Combo Plus"),
    PlanItem("6 GB + 60 min + 70 SMS", "360.00 CUP", "*133*1*4*4*1#", "Combo Extra")
)

val SMS_PLANS = listOf(
    PlanItem("20 SMS", "15.00 CUP", "*133*2*1*1#", "Mensajes nacionales"),
    PlanItem("50 SMS", "30.00 CUP", "*133*2*2*1#", "Mensajes nacionales"),
    PlanItem("90 SMS", "50.00 CUP", "*133*2*3*1#", "Mensajes nacionales"),
    PlanItem("120 SMS", "60.00 CUP", "*133*2*4*1#", "Mensajes nacionales")
)

val VOICE_PLANS = listOf(
    PlanItem("5 minutos", "37.50 CUP", "*133*3*1*1#", "Voz nacional"),
    PlanItem("10 minutos", "72.50 CUP", "*133*3*2*1#", "Voz nacional"),
    PlanItem("15 minutos", "105.00 CUP", "*133*3*3*1#", "Voz nacional"),
    PlanItem("25 minutos", "162.50 CUP", "*133*3*4*1#", "Voz nacional"),
    PlanItem("40 minutos", "250.00 CUP", "*133*3*5*1#", "Voz nacional")
)

const val CODE_TARIFA_ACTIVAR = "*133*1*1*1#"
const val CODE_TARIFA_DESACTIVAR = "*133*1*1*2#"

/** Código de transferencia de saldo. El PIN nunca debe mostrarse: usar [maskedTransferCode]. */
fun transferCode(phone: String, pin: String) = "*234*1*$phone*$pin#"

fun maskedTransferCode(phone: String) = "*234*1*$phone*••••#"
