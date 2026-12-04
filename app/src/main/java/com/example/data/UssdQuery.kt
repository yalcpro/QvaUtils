package com.example.data

/** Consultas USSD de solo lectura que usa la pantalla de Consultas. */
enum class UssdQuery(val code: String) {
    SALDO("*222#"),
    DATOS_TARIFA("*222*328#"),
    BONOS("*222*266#"),
    LIMITE_RECARGA("*222*732#")
}
