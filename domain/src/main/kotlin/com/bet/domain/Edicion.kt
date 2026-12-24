package com.bet.domain

import java.math.BigDecimal

private fun Boleto.exigirValido() = also { b ->
    val errores = b.validar()
    require(errores.isEmpty()) { errores.joinToString() }
}

private fun Boleto.con(nueva: Seleccion): Boleto {
    require(selecciones.any { it.id == nueva.id }) { "No existe la selección" }
    return copy(selecciones = selecciones.map { if (it.id == nueva.id) nueva else it })
}

/** Selección pendiente: edición libre, sin tocar el resultado. */
fun Boleto.editarSeleccion(nueva: Seleccion): Boleto {
    require(puedeEditar(nueva.id)) { "Selección resuelta: usa Corregir" }
    require(nueva.resultado == Resultado.PENDIENTE) { "El resultado se marca aparte" }
    return con(nueva).exigirValido()
}

fun Boleto.editarImportes(monto: Dinero, cuotaTotal: BigDecimal, cuentaId: Long, esGratis: Boolean): Boleto {
    require(puedeEditarBoleto()) { "Boleto bloqueado: usa Corregir" }
    return copy(monto = monto, cuotaTotal = cuotaTotal, cuentaId = cuentaId, esGratis = esGratis).exigirValido()
}

/** Corrige cualquier dato de una selección resuelta. La clave se pide en la pantalla. */
fun Boleto.corregirSeleccion(nueva: Seleccion, motivo: String): Pair<Boleto, List<Correccion>> {
    require(motivo.isNotBlank()) { "Falta el motivo" }
    require(!puedeEditar(nueva.id)) { "La selección está pendiente" }
    val anterior = selecciones.first { it.id == nueva.id }
    val cambios = buildList {
        add(Correccion(id, "seleccion:${nueva.id}", anterior.toString(), motivo))
        pagoReal?.let { add(Correccion(id, "pagoReal", it.centimos.toString(), motivo)) }
    }
    return con(nueva).copy(pagoReal = null, editado = true).exigirValido() to cambios
}

/** Corrige monto, cuota total, cuenta o apuesta gratis de un boleto bloqueado. */
fun Boleto.corregirImportes(
    monto: Dinero, cuotaTotal: BigDecimal, cuentaId: Long, esGratis: Boolean, motivo: String,
): Pair<Boleto, List<Correccion>> {
    require(motivo.isNotBlank()) { "Falta el motivo" }
    require(!puedeEditarBoleto()) { "El boleto se puede editar directamente" }
    val cambios = buildList {
        add(Correccion(id, "importes", "${this@corregirImportes.monto.centimos};${this@corregirImportes.cuotaTotal};${this@corregirImportes.cuentaId};${this@corregirImportes.esGratis}", motivo))
        pagoReal?.let { add(Correccion(id, "pagoReal", it.centimos.toString(), motivo)) }
    }
    val nuevo = copy(monto = monto, cuotaTotal = cuotaTotal, cuentaId = cuentaId,
        esGratis = esGratis, pagoReal = null, editado = true)
    return nuevo.exigirValido() to cambios
}

fun Boleto.eliminar(): Boleto {
    require(puedeEliminar()) { "No se puede eliminar" }
    return copy(eliminado = true)
}

fun Boleto.restaurar() = copy(eliminado = false)
