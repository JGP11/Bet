package com.bet.domain

import java.math.BigDecimal
import java.math.RoundingMode

private val UNO = BigDecimal.ONE
private val DOS = BigDecimal(2)
private val MEDIO = BigDecimal("0.5")

/** Por cuánto multiplica una selección resuelta. */
fun factor(resultado: Resultado, cuota: BigDecimal): BigDecimal = when (resultado) {
    Resultado.GANADA -> cuota
    Resultado.MEDIA_GANADA -> (cuota + UNO).divide(DOS)
    Resultado.NULA -> UNO
    Resultado.MEDIA_PERDIDA -> MEDIO
    Resultado.PERDIDA -> BigDecimal.ZERO
    Resultado.PENDIENTE -> error("Selección pendiente")
}

/** Factor del boleto; null si no se puede calcular y hay que escribir el pago. */
fun Boleto.factorSugerido(): BigDecimal? {
    val resultados = selecciones.map { it.resultado }
    if (Resultado.PERDIDA in resultados) return BigDecimal.ZERO
    if (Resultado.PENDIENTE in resultados) return null
    if (resultados.all { it == Resultado.GANADA }) return cuotaTotal
    if (resultados.all { it == Resultado.NULA }) return UNO
    if (selecciones.size == 1) return factor(resultados.first(), cuotaTotal)
    // Con nulas o medias, un partido con varios mercados no se puede calcular.
    val mismoEvento = selecciones.map { it.eventoId }.toSet().size < selecciones.size
    if (mismoEvento || selecciones.any { it.cuota == null }) return null
    return selecciones.fold(UNO) { total, s -> total * factor(s.resultado, s.cuota!!) }
}

fun Boleto.retornoSugerido(): Dinero? {
    val f = factorSugerido() ?: return null
    val efectivo = if (esGratis) (f - UNO).max(BigDecimal.ZERO) else f
    val centimos = BigDecimal(monto.centimos) * efectivo
    return Dinero(centimos.setScale(0, RoundingMode.HALF_UP).longValueExact())
}

fun Boleto.estado(): EstadoBoleto {
    if (venta != null) return EstadoBoleto.VENDIDA
    val resultados = selecciones.map { it.resultado }
    if (Resultado.PERDIDA in resultados) return EstadoBoleto.PERDIDA
    if (Resultado.PENDIENTE in resultados) return EstadoBoleto.PENDIENTE
    if (selecciones.size == 1) return EstadoBoleto.valueOf(resultados.first().name)
    if (resultados.all { it == Resultado.NULA }) return EstadoBoleto.NULA
    val f = factorSugerido() ?: pagoReal?.let {
        BigDecimal(it.centimos).divide(BigDecimal(monto.centimos), 6, RoundingMode.HALF_UP) +
            if (esGratis) UNO else BigDecimal.ZERO
    } ?: return EstadoBoleto.PENDIENTE
    return when (f.compareTo(UNO)) {
        1 -> EstadoBoleto.GANADA
        0 -> EstadoBoleto.NULA
        else -> EstadoBoleto.MEDIA_PERDIDA
    }
}

/** Lo que volvió a la cuenta; null mientras no se sepa. */
fun Boleto.retorno(): Dinero? = venta ?: pagoReal ?: retornoSugerido()

fun Boleto.montoPropio(): Dinero = if (esGratis) Dinero(0) else monto

fun Boleto.ganancia(): Dinero? = retorno()?.let { it - montoPropio() }

fun saldo(cuentaId: Long, movimientos: List<Movimiento>, boletos: List<Boleto>, moneda: String? = null): Dinero {
    var total = Dinero(0)
    movimientos.filter { it.cuentaId == cuentaId && (moneda == null || it.moneda == moneda) }.forEach {
        total = if (it.tipo == Movimiento.Tipo.DEPOSITO) total + it.monto else total - it.monto
    }
    boletos.filter { it.cuentaId == cuentaId && !it.eliminado && (moneda == null || it.moneda == moneda) }.forEach {
        total = total - it.montoPropio() + (it.retorno() ?: Dinero(0))
    }
    return total
}

fun retornoPosible(monto: Dinero, cuota: BigDecimal, gratis: Boolean): Dinero {
    val factor = if (gratis) cuota - UNO else cuota
    return Dinero((BigDecimal(monto.centimos) * factor).setScale(0, RoundingMode.HALF_UP).longValueExact())
}
