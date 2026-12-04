package com.example.data

/** Deja solo los 8 dígitos del número cubano (quita +53, 0053 y separadores). */
fun cleanCubanNumber(raw: String): String {
    var digits = raw.filter { it.isDigit() }
    if (digits.startsWith("0053")) {
        digits = digits.drop(4)
    } else if (digits.startsWith("53") && digits.length == 10) {
        digits = digits.drop(2)
    }
    return digits
}

/** Un móvil Cubacel válido: 8 dígitos que empiezan por 5. */
fun isValidCubanMobile(number: String): Boolean =
    number.length == 8 && number.all { it.isDigit() } && number.startsWith("5")
