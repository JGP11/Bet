package com.bet.domain

import java.math.BigDecimal

interface Repositorio {
    suspend fun cuentas(): List<Cuenta>
    suspend fun movimientos(): List<Movimiento>
    suspend fun guardar(cuenta: Cuenta)
    suspend fun borrar(cuenta: Cuenta)
    suspend fun guardar(movimiento: Movimiento)
    suspend fun borrar(movimiento: Movimiento)
    suspend fun exportar(): String
    suspend fun importar(texto: String)
}

interface Acceso {
    fun hayClave(): Boolean
    /** Devuelve el código de recuperación. */
    suspend fun crear(clave: String): String
    suspend fun verificar(clave: String): Boolean
    suspend fun codigoValido(codigo: String): Boolean
    fun diasSinRespaldo(): Long?
    fun respaldado()
}

/** Acepta "10", "10,5" o "10.50"; null si no es un importe positivo. */
fun leerDinero(texto: String): Dinero? {
    val t = texto.trim().replace(',', '.')
    if (!Regex("\\d{1,12}(\\.\\d{1,2})?").matches(t)) return null
    val centimos = BigDecimal(t).movePointRight(2).longValueExact()
    return if (centimos > 0) Dinero(centimos) else null
}

fun Dinero.texto(): String = BigDecimal.valueOf(centimos, 2).toPlainString().replace('.', ',')
