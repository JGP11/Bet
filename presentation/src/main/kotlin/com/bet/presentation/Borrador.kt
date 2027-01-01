package com.bet.presentation

import androidx.compose.runtime.*
import com.bet.domain.*
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** Lo que identifica a un evento. */
fun SeleccionNueva.partido() = listOf(competicionId, fecha, localId, visitanteId, nombreEvento)

fun decimal(texto: String) = texto.trim().replace(',', '.').toBigDecimalOrNull()

/** Lo que se está escribiendo. Vive en el ViewModel para no perderse al cambiar de pestaña. */
class Borrador {
    var fecha by mutableStateOf(LocalDate.now())
    var deporte by mutableStateOf(0L)
    var competicion by mutableStateOf(0L)
    var local by mutableStateOf(0L)
    var visitante by mutableStateOf(0L)
    var evento by mutableStateOf("")
    var mercado by mutableStateOf(0L)
    var jugador by mutableStateOf(0L)
    var linea by mutableStateOf("")
    var cuota by mutableStateOf("")
    var enVivo by mutableStateOf(false)
    var opcion by mutableStateOf(0)
    var participante by mutableStateOf(0L)
    var rival by mutableStateOf(0L)
    var orden by mutableStateOf(listOf<Long>())
    var paso by mutableStateOf(1)
    var id by mutableStateOf(0L)
    var soloUna by mutableStateOf(false)
    var editando by mutableStateOf(-1)
    var agregadas by mutableStateOf(listOf<SeleccionNueva>())
    /** Resultado de cada selección al editar un boleto que ya existe. */
    var resultados by mutableStateOf(listOf<Resultado>())
    /** Con resultados, monto/cuota/cuenta quedan bloqueados. */
    val bloqueado get() = id != 0L && resultados.any { it != Resultado.PENDIENTE }

    var cuenta by mutableStateOf(0L)
    var moneda by mutableStateOf("")
    var monto by mutableStateOf("")
    var cuotaTotal by mutableStateOf("")
    var gratis by mutableStateOf(false)
    var nota by mutableStateOf("")

    fun elegirDeporte(id: Long) {
        deporte = id; competicion = 0; local = 0; visitante = 0; mercado = 0; jugador = 0
        participante = 0; rival = 0; orden = emptyList(); opcion = 0
    }

    /** null si todavía falta algo de la selección. */
    fun seleccion(fichas: List<Ficha>): SeleccionNueva? {
        val tipo = fichas.firstOrNull { it.id == deporte }?.tipoEvento ?: return null
        val m = fichas.firstOrNull { it.id == mercado } ?: return null
        if (competicion == 0L) return null
        val duelo = tipo == TipoEvento.ENFRENTAMIENTO
        if (duelo && (local == 0L || visitante == 0L)) return null
        if (!duelo && evento.isBlank()) return null
        val objetivo = when {
            m.esDeJugador -> if (jugador == 0L) return null else Objetivo.Jugador(jugador)
            duelo -> listOf(Objetivo.Local, Objetivo.Visitante, Objetivo.Evento)[opcion.coerceIn(0, 2)]
            opcion == 0 -> if (participante == 0L) return null else Objetivo.Participante(participante)
            opcion == 1 -> if (participante == 0L || rival == 0L || participante == rival) return null
                else Objetivo.Duelo(participante, rival)
            opcion == 2 -> if (orden.size < 2) return null else Objetivo.EnOrden(orden)
            else -> Objetivo.Evento
        }
        return SeleccionNueva(
            fecha, deporte, competicion, local.takeIf { duelo }, visitante.takeIf { duelo }, evento.takeIf { !duelo },
            Mercado(m.id, m.usaLinea, m.esDeJugador), objetivo, decimal(linea).takeIf { m.usaLinea },
            decimal(cuota), enVivo,
        )
    }

    fun cargar(b: Boleto, eventos: Map<Long, Evento>, fichas: List<Ficha>) {
        agregadas = b.selecciones.map { s ->
            val e = eventos.getValue(s.eventoId)
            SeleccionNueva(e.fecha, fichas.firstOrNull { it.id == e.competicionId }?.deporteId ?: 0, e.competicionId,
                e.localId, e.visitanteId, e.nombre, s.mercado, s.objetivo, s.linea, s.cuota, s.enVivo)
        }
        resultados = b.selecciones.map { it.resultado }
        id = b.id; paso = 1
        agregadas.lastOrNull()?.let { fecha = it.fecha; deporte = it.deporteId; competicion = it.competicionId }
        cuenta = b.cuentaId; moneda = b.moneda; monto = b.monto.editable()
        cuotaTotal = b.cuotaTotal.toPlainString(); gratis = b.esGratis; nota = b.nota
    }

    /** Deja deporte, competición y fecha para la siguiente. */
    fun limpiarSeleccion() {
        local = 0; visitante = 0; evento = ""; mercado = 0; jugador = 0; linea = ""; cuota = ""
        enVivo = false; opcion = 0; participante = 0; rival = 0; orden = emptyList()
    }

    /** Otro mercado del mismo partido: se conserva el partido y su cuota. */
    fun agregarMercado(s: SeleccionNueva) {
        agregadas = agregadas + s
        mercado = 0; jugador = 0; linea = ""; opcion = 0; participante = 0; rival = 0; orden = emptyList()
    }

    fun agregar(s: SeleccionNueva) { agregadas = agregadas + s; limpiarSeleccion() }

    /** Guarda lo del formulario sobre la selección abierta. La cuota vale para todo su evento. */
    fun actualizar(fichas: List<Ficha>): Boolean {
        if (editando < 0) return true
        val s = seleccion(fichas) ?: return false
        agregadas = agregadas.mapIndexed { j, x ->
            if (j == editando) s else if (x.partido() == s.partido() && s.cuota != null) x.copy(cuota = s.cuota) else x
        }
        editando = -1
        limpiarSeleccion()
        return true
    }

    fun quitar(i: Int) {
        agregadas = agregadas.filterIndexed { j, _ -> j != i }
        if (i == editando) { editando = -1; limpiarSeleccion() } else if (i < editando) editando--
    }

    fun editar(i: Int) {
        val s = agregadas[i]
        editando = i
        fecha = s.fecha; deporte = s.deporteId; competicion = s.competicionId
        local = s.localId ?: 0; visitante = s.visitanteId ?: 0; evento = s.nombreEvento.orEmpty()
        mercado = s.mercado.id; linea = s.linea?.toPlainString().orEmpty()
        cuota = s.cuota?.toPlainString().orEmpty(); enVivo = s.enVivo
        jugador = 0; participante = 0; rival = 0; orden = emptyList(); opcion = 0
        when (val o = s.objetivo) {
            Objetivo.Local -> opcion = 0
            Objetivo.Visitante -> opcion = 1
            Objetivo.Evento -> opcion = if (s.localId != null) 2 else 3
            is Objetivo.Jugador -> jugador = o.id
            is Objetivo.Participante -> participante = o.id
            is Objetivo.Duelo -> { opcion = 1; participante = o.aFavor; rival = o.contra }
            is Objetivo.EnOrden -> { opcion = 2; orden = o.participantes }
        }
    }

    /** Multiplica una cuota por partido. */
    fun cuotaSugerida(todas: List<SeleccionNueva>): BigDecimal? {
        val partidos = todas.groupBy { it.partido() }
        val cuotas = partidos.values.map { g -> g.lastOrNull { it.cuota != null }?.cuota ?: return null }
        if (cuotas.isEmpty()) return null
        return cuotas.fold(BigDecimal.ONE) { a, c -> a * c }.setScale(2, RoundingMode.HALF_UP)
    }
}
