package com.bet.domain

import java.math.BigDecimal

/** Lista de problemas; vacía si el boleto se puede registrar. */
fun Boleto.validar(): List<String> = buildList {
    if (monto.centimos <= 0) add("El monto debe ser mayor que 0")
    if (cuotaTotal <= BigDecimal.ONE) add("La cuota total debe ser mayor que 1")
    if (selecciones.isEmpty()) add("Falta la selección")
    val porEvento = selecciones.groupingBy { it.eventoId }.eachCount()
    selecciones.forEach { s ->
        if (s.cuota == null && porEvento[s.eventoId] == 1 && selecciones.size > 1) add("Falta la cuota de una selección")
        if (s.cuota != null && s.cuota <= BigDecimal.ONE) add("La cuota debe ser mayor que 1")
        if (s.mercado.usaLinea && s.linea == null) add("Falta la línea")
        if (!s.mercado.usaLinea && s.linea != null) add("Este mercado no usa línea")
        if (s.mercado.esDeJugador != (s.objetivo is Objetivo.Jugador)) add("La selección no corresponde al mercado")
    }
}

private fun Boleto.seleccion(id: Long) = selecciones.first { it.id == id }

fun Boleto.puedeEditar(seleccionId: Long) = seleccion(seleccionId).resultado == Resultado.PENDIENTE

/** Monto, cuota total y cuenta. */
fun Boleto.puedeEditarBoleto() = venta == null && selecciones.all { it.resultado == Resultado.PENDIENTE }

fun Boleto.puedeEliminar() = puedeEditarBoleto()

fun Boleto.puedeVender() =
    estado() == EstadoBoleto.PENDIENTE && selecciones.any { it.resultado == Resultado.PENDIENTE }

/** Se puede cerrar: todo resuelto, o una perdida que ya lo cierra. */
fun Boleto.puedeLiquidar() = venta == null && pagoReal == null && !eliminado &&
    (selecciones.none { it.resultado == Resultado.PENDIENTE } ||
        selecciones.any { it.resultado == Resultado.PERDIDA })

private fun Boleto.conResultado(id: Long, r: Resultado) =
    copy(selecciones = selecciones.map { if (it.id == id) it.copy(resultado = r) else it })

fun Boleto.marcar(seleccionId: Long, resultado: Resultado): Boleto {
    require(puedeEditar(seleccionId)) { "Selección resuelta: usa Corregir" }
    return conResultado(seleccionId, resultado)
}

/** La clave se comprueba antes, en la pantalla. Recalcula el pago. */
fun Boleto.corregir(seleccionId: Long, resultado: Resultado, motivo: String): Pair<Boleto, List<Correccion>> {
    require(motivo.isNotBlank()) { "Falta el motivo" }
    require(!puedeEditar(seleccionId)) { "La selección está pendiente" }
    val cambios = buildList {
        add(Correccion(id, "resultado:$seleccionId", seleccion(seleccionId).resultado.name, motivo))
        pagoReal?.let { add(Correccion(id, "pagoReal", it.centimos.toString(), motivo)) }
    }
    return conResultado(seleccionId, resultado).copy(pagoReal = null, editado = true) to cambios
}

fun Boleto.vender(cobrado: Dinero): Boleto {
    require(puedeVender()) { "No se puede vender" }
    require(cobrado.centimos >= 0) { "Importe no válido" }
    return copy(venta = cobrado)
}

fun Boleto.registrarPago(pago: Dinero): Boleto {
    require(venta == null && pagoReal == null) { "Pago ya registrado: usa Corregir" }
    val resuelto = selecciones.none { it.resultado == Resultado.PENDIENTE } ||
        selecciones.any { it.resultado == Resultado.PERDIDA }
    require(resuelto) { "El boleto sigue pendiente" }
    require(pago.centimos >= 0) { "Importe no válido" }
    return copy(pagoReal = pago)
}

/** Corrige lo cobrado, sea pago o venta. */
fun Boleto.corregirCobro(nuevo: Dinero, motivo: String): Pair<Boleto, Correccion> {
    require(motivo.isNotBlank()) { "Falta el motivo" }
    require(nuevo.centimos >= 0) { "Importe no válido" }
    val anterior = requireNotNull(venta ?: pagoReal) { "No hay cobro registrado" }
    val boleto = if (venta != null) copy(venta = nuevo) else copy(pagoReal = nuevo)
    return boleto.copy(editado = true) to Correccion(id, "cobro", anterior.centimos.toString(), motivo)
}

fun Boleto.duplicar(nuevoId: Long) = copy(
    id = nuevoId, venta = null, pagoReal = null, eliminado = false, editado = false,
    selecciones = selecciones.map { it.copy(resultado = Resultado.PENDIENTE) },
)
