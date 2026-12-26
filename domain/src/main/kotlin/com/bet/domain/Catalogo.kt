package com.bet.domain

import java.text.Normalizer
import java.time.LocalDate

enum class TipoEvento { ENFRENTAMIENTO, VARIOS_PARTICIPANTES }
enum class Lista { DEPORTE, COMPETICION, PARTICIPANTE, JUGADOR, MERCADO }

/** La cuenta es la casa de apuestas; tiene una billetera por moneda. */
data class Cuenta(val id: Long, val nombre: String, val monedas: List<String>)

/** Un nombre del Catálogo. deporteId es 0 en los deportes. */
data class Ficha(
    val id: Long,
    val lista: Lista,
    val nombre: String,
    val deporteId: Long = 0,
    val tipoEvento: TipoEvento? = null,
    val usaLinea: Boolean = false,
    val esDeJugador: Boolean = false,
    val oculto: Boolean = false,
    val competiciones: Set<Long> = emptySet(),
)

interface CatalogoRepositorio {
    suspend fun fichas(): List<Ficha>
    /** Todo o nada. */
    suspend fun aplicar(guardar: List<Ficha>, borrar: List<Long> = emptyList(), reemplazos: Map<Long, Long> = emptyMap())
    /** Fichas que aparecen en alguna apuesta. */
    suspend fun usadas(): Set<Long>
}

/** En un enfrentamiento hay local y visitante; en los demás, nombre del evento. */
data class Evento(
    val id: Long,
    val competicionId: Long,
    val fecha: LocalDate,
    val nombre: String? = null,
    val localId: Long? = null,
    val visitanteId: Long? = null,
)

/** Fecha que manda en las consultas: la del último evento. */
fun Boleto.fechaPeriodo(eventos: Map<Long, Evento>): LocalDate =
    selecciones.maxOf { eventos.getValue(it.eventoId).fecha }

/** Para comparar nombres sin mayúsculas, acentos ni espacios de más. */
fun normalizar(texto: String): String = Normalizer.normalize(texto, Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "").lowercase().trim().replace(Regex("\\s+"), " ")
