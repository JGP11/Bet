package com.bet.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class DineroTest {
    @Test
    fun sumaSinErrorDeRedondeo() = assertEquals(Dinero(30), Dinero(10) + Dinero(20))
}
