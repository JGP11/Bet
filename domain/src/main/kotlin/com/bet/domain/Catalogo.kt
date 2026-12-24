package com.bet.domain

import java.time.LocalDateTime

enum class TipoEvento { ENFRENTAMIENTO, VARIOS_PARTICIPANTES }

data class Cuenta(val id: Long, val nombre: String, val moneda: String)
data class Deporte(val id: Long, val nombre: String, val tipo: TipoEvento, val oculto: Boolean = false)
data class Competicion(val id: Long, val deporteId: Long, val nombre: String, val oculto: Boolean = false)
data class Participante(
    val id: Long, val deporteId: Long, val nombre: String,
    val competiciones: Set<Long> = emptySet(), val oculto: Boolean = false,
)
data class Jugador(val id: Long, val deporteId: Long, val nombre: String, val oculto: Boolean = false)
data class NombreMercado(val mercado: Mercado, val deporteId: Long, val nombre: String, val oculto: Boolean = false)
data class Casa(val id: Long, val nombre: String, val oculto: Boolean = false)

/** En un enfrentamiento hay local y visitante; en los demás, nombre del evento. */
data class Evento(
    val id: Long,
    val competicionId: Long,
    val fecha: LocalDateTime,
    val nombre: String? = null,
    val localId: Long? = null,
    val visitanteId: Long? = null,
)

/** Fecha que manda en las consultas: la del último evento. */
fun Boleto.fechaPeriodo(eventos: Map<Long, Evento>): LocalDateTime =
    selecciones.maxOf { eventos.getValue(it.eventoId).fecha }
