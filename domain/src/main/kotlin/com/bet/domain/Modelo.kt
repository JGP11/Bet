package com.bet.domain

import java.math.BigDecimal
import java.time.LocalDateTime

enum class Resultado { PENDIENTE, GANADA, PERDIDA, NULA, MEDIA_GANADA, MEDIA_PERDIDA }

enum class EstadoBoleto { PENDIENTE, GANADA, PERDIDA, NULA, MEDIA_GANADA, MEDIA_PERDIDA, VENDIDA }

/** A quién o a qué se aplica el mercado. */
sealed interface Objetivo {
    data object Local : Objetivo
    data object Visitante : Objetivo
    data object Evento : Objetivo
    data class Jugador(val id: Long) : Objetivo
    data class Participante(val id: Long) : Objetivo
    data class Duelo(val aFavor: Long, val contra: Long) : Objetivo
    data class EnOrden(val participantes: List<Long>) : Objetivo
}

data class Mercado(val id: Long, val usaLinea: Boolean = false, val esDeJugador: Boolean = false)

data class Seleccion(
    val id: Long,
    val eventoId: Long,
    val mercado: Mercado,
    val objetivo: Objetivo,
    val cuota: BigDecimal?,
    val linea: BigDecimal? = null,
    val enVivo: Boolean = false,
    val resultado: Resultado = Resultado.PENDIENTE,
)

data class Boleto(
    val id: Long,
    val cuentaId: Long,
    val monto: Dinero,
    val cuotaTotal: BigDecimal,
    val selecciones: List<Seleccion>,
    val esGratis: Boolean = false,
    /** Lo cobrado al vender; null si no se vendió. */
    val venta: Dinero? = null,
    /** Lo que realmente pagó la casa; manda sobre el cálculo. */
    val pagoReal: Dinero? = null,
    val eliminado: Boolean = false,
    val editado: Boolean = false,
    val moneda: String = "",
    val creado: LocalDateTime? = null,
    val nota: String = "",
)

data class Movimiento(
    val cuentaId: Long,
    val tipo: Tipo,
    val monto: Dinero,
    val id: Long = 0,
    val fecha: LocalDateTime? = null,
    val nota: String = "",
    val moneda: String = "",
) {
    enum class Tipo { DEPOSITO, RETIRO }
}

data class Correccion(val boletoId: Long, val campo: String, val valorAnterior: String, val motivo: String)
