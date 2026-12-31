package com.bet.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

data class SeleccionNueva(
    val fecha: LocalDate, val deporteId: Long, val competicionId: Long,
    val localId: Long? = null, val visitanteId: Long? = null, val nombreEvento: String? = null,
    val mercado: Mercado, val objetivo: Objetivo, val linea: BigDecimal? = null,
    val cuota: BigDecimal? = null, val enVivo: Boolean = false,
)

data class ApuestaNueva(
    val cuentaId: Long, val moneda: String, val monto: Dinero, val cuotaTotal: BigDecimal,
    val esGratis: Boolean, val nota: String, val selecciones: List<SeleccionNueva>,
    /** 0 es una apuesta nueva; otro valor edita ese boleto. */
    val id: Long = 0,
)

/** Reutiliza el evento si ya existe; así se reconocen las apuestas del mismo partido. */
class RegistrarApuesta(private val repo: Repositorio) {
    suspend operator fun invoke(a: ApuestaNueva) {
        val cuenta = repo.cuentas().firstOrNull { it.id == a.cuentaId }
        require(cuenta != null && a.moneda in cuenta.monedas) { "Elige la cuenta y la moneda" }
        val conocidos = repo.eventos()
        val nuevos = mutableListOf<Evento>()
        var siguiente = conocidos.maxOfOrNull { it.id } ?: 0L
        val boletos = repo.boletos()
        val anterior = boletos.firstOrNull { it.id == a.id }
        require(a.id == 0L || anterior?.puedeEditarBoleto() == true) { "Este boleto ya no se puede editar" }
        val boletoId = anterior?.id ?: ((boletos.maxOfOrNull { it.id } ?: 0L) + 1)
        val selecciones = a.selecciones.mapIndexed { i, s ->
            require(s.localId == null || s.localId != s.visitanteId) { "Local y visitante no pueden ser iguales" }
            val nombre = s.nombreEvento?.trim()?.takeIf { it.isNotEmpty() }
            require(nombre != null || (s.localId != null && s.visitanteId != null)) { "Falta el evento" }
            val evento = (conocidos + nuevos).firstOrNull {
                it.competicionId == s.competicionId && it.fecha == s.fecha && it.localId == s.localId &&
                    it.visitanteId == s.visitanteId && normalizar(it.nombre.orEmpty()) == normalizar(nombre.orEmpty())
            } ?: Evento(++siguiente, s.competicionId, s.fecha, nombre, s.localId, s.visitanteId).also { nuevos += it }
            Seleccion(i + 1L, evento.id, s.mercado, s.objetivo, s.cuota, s.linea, s.enVivo)
        }
        val cuotas = selecciones.filter { it.cuota != null }.associate { it.eventoId to it.cuota }
        val porPartido = selecciones.map { it.copy(cuota = cuotas[it.eventoId]) }
        require(porPartido.all { it.cuota != null }) { "Falta la cuota de un partido" }
        val boleto = Boleto(
            boletoId, a.cuentaId, a.monto, a.cuotaTotal, porPartido, esGratis = a.esGratis,
            creado = anterior?.creado ?: LocalDateTime.now(), editado = anterior != null, nota = a.nota.trim(), moneda = a.moneda,
        )
        val errores = boleto.validar()
        require(errores.isEmpty()) { errores.joinToString("\n") }
        val disponible = saldo(a.cuentaId, repo.totales(), boletos.filter { it.id != a.id }, a.moneda)
        require(a.esGratis || a.monto.centimos <= disponible.centimos) { "No tienes saldo suficiente en ${a.moneda}" }
        repo.guardarApuesta(boleto, nuevos)
    }
}

class BorrarApuesta(private val repo: Repositorio) {
    suspend operator fun invoke(boleto: Boleto) = repo.guardarApuesta(boleto.eliminar(), emptyList())
}

data class Apuestas(val boletos: List<Boleto>, val eventos: Map<Long, Evento>)

class VerApuestas(private val repo: Repositorio) {
    suspend operator fun invoke() = Apuestas(
        repo.boletos().filter { !it.eliminado }.sortedByDescending { it.id },
        repo.eventos().associateBy { it.id },
    )
}

data class Punto(val fecha: java.time.LocalDate, val saldo: Dinero)

/** Un punto por cada depósito, retiro o apuesta; empieza en cero. */
class VerEvolucion(private val repo: Repositorio) {
    suspend operator fun invoke(cuentaId: Long, moneda: String): List<Punto> {
        val cambios = repo.movimientos()
            .filter { it.cuentaId == cuentaId && it.moneda == moneda }
            .map { it.fecha to (if (it.tipo == Movimiento.Tipo.DEPOSITO) it.monto.centimos else -it.monto.centimos) } +
            repo.boletos()
                .filter { it.cuentaId == cuentaId && it.moneda == moneda && !it.eliminado }
                .map { it.creado to ((it.retorno()?.centimos ?: 0) - it.montoPropio().centimos) }
        val orden = cambios.sortedBy { it.first }
        // Los cambios sin fecha quedan primeros al ordenar; se ubican en la
        // primera fecha conocida en vez de descartar toda la serie.
        val inicio = orden.firstNotNullOfOrNull { it.first }?.toLocalDate() ?: return emptyList()
        var total = 0L
        return listOf(Punto(inicio, Dinero(0))) + orden.map { (fecha, c) ->
            total += c
            Punto(fecha?.toLocalDate() ?: inicio, Dinero(total))
        }
    }
}

/** dias = 0 es todo. El recorte conserva el saldo con el que empieza el periodo. */
fun recortar(puntos: List<Punto>, dias: Int, hoy: java.time.LocalDate): List<Punto> {
    if (dias == 0 || puntos.isEmpty()) return puntos
    val desde = hoy.minusDays(dias - 1L)
    val dentro = puntos.filter { it.fecha >= desde }
    val previo = puntos.lastOrNull { it.fecha < desde } ?: return dentro
    return listOf(Punto(desde, previo.saldo)) + dentro.ifEmpty { listOf(Punto(hoy, previo.saldo)) }
}

fun enPeriodo(fecha: java.time.LocalDate?, dias: Int, hoy: java.time.LocalDate) =
    dias == 0 || (fecha != null && fecha >= hoy.minusDays(dias - 1L))

/**
 * Variación porcentual del periodo, como la de un índice: cuánto creció el
 * dinero apostando, sin contar depósitos ni retiros como ganancia.
 *
 * Fórmula (Modified Dietz): ganancia = saldoFinal − saldoInicial − flujos,
 * donde flujos es depósitos menos retiros del periodo. La base es el saldo
 * inicial más cada flujo ponderado por la fracción del periodo que estuvo
 * dentro (un depósito del último día casi no pesa). Devuelve el porcentaje
 * (18.7 es +18,7 %) o null si la base no es positiva: sin capital no hay
 * porcentaje honesto que mostrar.
 */
fun variacionPorcentual(
    saldoInicial: Dinero,
    flujos: List<Pair<LocalDate, Dinero>>,
    saldoFinal: Dinero,
    desde: LocalDate,
    hoy: LocalDate,
): Double? {
    val totalDias = (hoy.toEpochDay() - desde.toEpochDay()).coerceAtLeast(1)
    val neto = flujos.sumOf { it.second.centimos }
    val base = saldoInicial.centimos + flujos.sumOf { (fecha, monto) ->
        val dentro = (hoy.toEpochDay() - fecha.toEpochDay()).coerceIn(0, totalDias)
        monto.centimos * dentro.toDouble() / totalDias
    }
    if (base <= 0) return null
    val ganancia = saldoFinal.centimos - saldoInicial.centimos - neto
    return ganancia * 100.0 / base
}

/** La métrica de Inicio para el periodo elegido; dias = 0 es todo. */
class VerRendimiento(private val repo: Repositorio) {
    suspend operator fun invoke(cuentaId: Long, moneda: String, dias: Int, hoy: LocalDate = LocalDate.now()): Double? {
        val movimientos = repo.movimientos().filter { it.cuentaId == cuentaId && it.moneda == moneda }
        val boletos = repo.boletos().filter { it.cuentaId == cuentaId && it.moneda == moneda && !it.eliminado }
        if (movimientos.isEmpty() && boletos.isEmpty()) return null
        val primera = (movimientos.mapNotNull { it.fecha?.toLocalDate() } +
            boletos.mapNotNull { it.creado?.toLocalDate() }).minOrNull() ?: hoy
        val desde = if (dias == 0) primera else hoy.minusDays(dias - 1L)
        // Saldo con el que empieza el periodo: todo lo anterior a `desde`.
        // Los cambios sin fecha cuentan como anteriores, igual que en la evolución.
        fun saldoHasta(limite: LocalDate?): Dinero {
            var total = 0L
            movimientos.filter { limite == null || (it.fecha?.toLocalDate()?.isBefore(limite) ?: true) }
                .forEach { total += if (it.tipo == Movimiento.Tipo.DEPOSITO) it.monto.centimos else -it.monto.centimos }
            boletos.filter { limite == null || (it.creado?.toLocalDate()?.isBefore(limite) ?: true) }
                .forEach { total += (it.retorno()?.centimos ?: 0) - it.montoPropio().centimos }
            return Dinero(total)
        }
        val flujos = movimientos
            .filter { it.fecha?.toLocalDate()?.let { f -> !f.isBefore(desde) } == true }
            .map {
                it.fecha!!.toLocalDate() to
                    Dinero(if (it.tipo == Movimiento.Tipo.DEPOSITO) it.monto.centimos else -it.monto.centimos)
            }
        return variacionPorcentual(saldoHasta(desde), flujos, saldoHasta(null), desde, hoy)
    }
}
