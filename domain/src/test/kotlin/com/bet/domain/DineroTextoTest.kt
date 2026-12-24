package com.bet.domain

import kotlin.test.*

class DineroTextoTest {
    @Test fun lee() {
        assertEquals(Dinero(1050), leerDinero("10,5"))
        assertEquals(Dinero(1000), leerDinero(" 10 "))
        listOf("", "0", "-1", "1,234", "abc").forEach { assertNull(leerDinero(it), it) }
    }
    @Test fun escribe() {
        assertEquals("10,50", Dinero(1050).texto())
        assertEquals("-0,05", Dinero(-5).texto())
    }
}
