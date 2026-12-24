package com.bet.domain

/** Dinero en céntimos para evitar errores de redondeo. */
@JvmInline
value class Dinero(val centimos: Long) {
    operator fun plus(otro: Dinero) = Dinero(Math.addExact(centimos, otro.centimos))
    operator fun minus(otro: Dinero) = Dinero(Math.subtractExact(centimos, otro.centimos))
}
