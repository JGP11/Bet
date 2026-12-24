package com.bet.domain

import com.bet.domain.Resultado.*
import java.math.BigDecimal
import kotlin.test.*

class ReglasTest {
    private fun sel(id: Long, cuota: String, r: Resultado = PENDIENTE, evento: Long = id) =
        Seleccion(id, evento, Mercado(1), Objetivo.Local, BigDecimal(cuota), resultado = r)

    private fun boleto(vararg s: Seleccion, cuota: String = "2.00", gratis: Boolean = false) =
        Boleto(1, 1, Dinero(1000), BigDecimal(cuota), s.toList(), esGratis = gratis)

    @Test fun retornosSimples() {
        val esperado = mapOf(GANADA to 2000L, MEDIA_GANADA to 1500L, NULA to 1000L, MEDIA_PERDIDA to 500L, PERDIDA to 0L)
        esperado.forEach { (r, c) -> assertEquals(Dinero(c), boleto(sel(1, "2.00", r)).retorno(), r.name) }
    }

    @Test fun mediasEnCombinada() {
        assertEquals(Dinero(2700), boleto(sel(1, "2.00", MEDIA_GANADA), sel(2, "1.80", GANADA), cuota = "3.60").retorno())
        assertEquals(Dinero(900), boleto(sel(1, "2.00", MEDIA_PERDIDA), sel(2, "1.80", GANADA), cuota = "3.60").retorno())
    }

    @Test fun nulaSaleDeLaCombinada() {
        val b = boleto(sel(1, "2.00", GANADA), sel(2, "1.50", NULA), sel(3, "1.80", GANADA), cuota = "5.40")
        assertEquals(Dinero(3600), b.retorno())
    }

    @Test fun mismoEventoConNulaPideElPago() {
        val b = boleto(sel(1, "2.00", GANADA, 7), sel(2, "1.50", NULA, 7))
        assertNull(b.retorno())
        assertEquals(EstadoBoleto.GANADA, b.registrarPago(Dinero(1800)).estado())
    }

    @Test fun apuestaGratisNoDevuelveElMonto() {
        val b = boleto(sel(1, "3.00", GANADA), cuota = "3.00", gratis = true)
        assertEquals(Dinero(2000), b.retorno())
        assertEquals(Dinero(2000), b.ganancia())
    }

    @Test fun perdidaCierraPeroSePuedenMarcarLasDemas() {
        val b = boleto(sel(1, "2.00", PERDIDA), sel(2, "1.80"))
        assertEquals(EstadoBoleto.PERDIDA, b.estado())
        assertFalse(b.puedeVender())
        assertEquals(GANADA, b.marcar(2, GANADA).selecciones[1].resultado)
    }

    @Test fun resueltaSoloSeCorrige() {
        val b = boleto(sel(1, "2.00", GANADA)).registrarPago(Dinero(1980))
        assertFailsWith<IllegalArgumentException> { b.marcar(1, PERDIDA) }
        assertFalse(b.puedeEliminar())
        val (nuevo, cambios) = b.corregir(1, PERDIDA, "error al marcar")
        assertEquals(Dinero(0), nuevo.retorno())
        assertEquals(2, cambios.size)
    }

    @Test fun ventaYDuplicado() {
        val vendido = boleto(sel(1, "2.00")).vender(Dinero(800))
        assertEquals(EstadoBoleto.VENDIDA, vendido.estado())
        assertEquals(Dinero(-200), vendido.ganancia())
        assertEquals(EstadoBoleto.PENDIENTE, vendido.duplicar(2).estado())
    }

    @Test fun saldoDescuentaPendientes() {
        val movimientos = listOf(Movimiento(1, Movimiento.Tipo.DEPOSITO, Dinero(5000)))
        assertEquals(Dinero(4000), saldo(1, movimientos, listOf(boleto(sel(1, "2.00")))))
    }

    @Test fun validaciones() {
        assertTrue(boleto(sel(1, "2.00")).validar().isEmpty())
        val sinLinea = sel(1, "2.00").copy(mercado = Mercado(2, usaLinea = true))
        assertEquals(listOf("Falta la línea"), boleto(sinLinea).validar())
    }
}
