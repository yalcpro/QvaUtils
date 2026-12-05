package com.example.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UssdParserTest {
    @Test fun saldoVacioNoSeInterpreta() {
        assertFalse(UssdParser.parseSaldo("   ").isParsedSuccessfully)
    }

    @Test fun saldoContieneMonto() {
        val r = UssdParser.parseSaldo("Saldo: 125.50 CUP")
        assertTrue(r.saldo.contains("125.50"))
    }

    @Test fun bonosVaciosNoTienenBonos() {
        val r = UssdParser.parseBonos("Usted tiene 0 bonos activos")
        assertFalse(r.tieneBonos)
    }

    @Test fun diezBonosNoSonSinBonos() {
        val r = UssdParser.parseBonos("Usted tiene 10 bonos activos")
        assertTrue(r.tieneBonos)
    }
}
