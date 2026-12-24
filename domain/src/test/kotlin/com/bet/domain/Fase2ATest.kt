package com.bet.domain

import java.math.BigDecimal
import java.time.LocalDateTime
import kotlin.test.*

class Fase2ATest {
    private val sel = Seleccion(1, 1, Mercado(1), Objetivo.Local, BigDecimal("2.00"))
    private val boleto = Boleto(1, 1, Dinero(1000), BigDecimal("2.00"), listOf(sel))
    private val ganado = boleto.marcar(1, Resultado.GANADA)

    @Test fun corrigeCuotaYMontoResueltos() {
        val (b, cambios) = ganado.corregirImportes(Dinero(2000), BigDecimal("1.50"), 1, false, "tecleo")
        assertEquals(Dinero(3000), b.retorno())
        assertEquals(1, cambios.size)
        val (c, _) = b.corregirSeleccion(sel.copy(cuota = BigDecimal("1.50"), resultado = Resultado.GANADA), "tecleo")
        assertEquals(BigDecimal("1.50"), c.selecciones.first().cuota)
    }

    @Test fun editarSoloPendientes() {
        assertEquals(Dinero(500), boleto.editarImportes(Dinero(500), BigDecimal("2.00"), 1, false).monto)
        assertFailsWith<IllegalArgumentException> { ganado.editarSeleccion(sel) }
        assertFailsWith<IllegalArgumentException> { ganado.editarImportes(Dinero(1), BigDecimal("2.00"), 1, false) }
    }

    @Test fun papelera() {
        assertTrue(boleto.eliminar().eliminado)
        assertFalse(boleto.eliminar().restaurar().eliminado)
        assertFailsWith<IllegalArgumentException> { ganado.eliminar() }
    }

    @Test fun corregirCobro() {
        val (b, c) = ganado.registrarPago(Dinero(1980)).corregirCobro(Dinero(1990), "error")
        assertEquals(Dinero(1990), b.retorno())
        assertEquals("1980", c.valorAnterior)
    }

    @Test fun avisosDeValidacion() {
        val malo = boleto.copy(monto = Dinero(0), cuotaTotal = BigDecimal.ONE,
            selecciones = listOf(sel.copy(mercado = Mercado(2, esDeJugador = true))))
        assertEquals(3, malo.validar().size)
    }

    @Test fun retirosYCuentasSeparadas() {
        val m = listOf(
            Movimiento(1, Movimiento.Tipo.DEPOSITO, Dinero(5000)),
            Movimiento(1, Movimiento.Tipo.RETIRO, Dinero(1000)),
            Movimiento(2, Movimiento.Tipo.DEPOSITO, Dinero(700)),
        )
        assertEquals(Dinero(4000), saldo(1, m, emptyList()))
        assertEquals(Dinero(700), saldo(2, m, emptyList()))
    }

    @Test fun fechaDelUltimoEvento() {
        val d = LocalDateTime.of(2026, 12, 27, 16, 0)
        val eventos = mapOf(1L to Evento(1, 1, d), 2L to Evento(2, 1, d.plusDays(5)))
        val b = boleto.copy(selecciones = listOf(sel, sel.copy(id = 2, eventoId = 2)))
        assertEquals(d.plusDays(5), b.fechaPeriodo(eventos))
    }
}
