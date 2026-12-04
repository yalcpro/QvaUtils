package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumbersTest {
    @Test fun quitaPrefijos() {
        assertEquals("52345678", cleanCubanNumber("+53 5234 5678"))
        assertEquals("52345678", cleanCubanNumber("0053-52345678"))
        assertEquals("52345678", cleanCubanNumber("5234-5678"))
    }

    @Test fun contactosConPrefijo() {
        assertEquals("52345678", cleanCubanNumber("(+53) 5234-5678"))
        assertEquals("52345678", cleanCubanNumber("+535 2345678"))
        assertEquals("52345678", cleanCubanNumber("5352345678"))
        assertEquals("53123456", cleanCubanNumber("53123456")) // 8 dígitos que empiezan por 53: no se toca
    }

    @Test fun validaMoviles() {
        assertTrue(isValidCubanMobile("52345678"))
        assertFalse(isValidCubanMobile("42345678"))
        assertFalse(isValidCubanMobile("5234567"))
        assertFalse(isValidCubanMobile("5234567a"))
    }
}
