package com.bet.domain

import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.*
import kotlinx.coroutines.runBlocking

class ApuestasTest {
    private val sel = SeleccionNueva(
        LocalDate.of(2026, 12, 27), 1, 2, localId = 3, visitanteId = 4,
        mercado = Mercado(5), objetivo = Objetivo.Local, cuota = BigDecimal("2.00"),
    )
    private fun apuesta(monto: Long, vararg s: SeleccionNueva) =
        ApuestaNueva(1, "USD", Dinero(monto), BigDecimal("2.00"), false, "", s.toList())

    private suspend fun conSaldo() = Memoria().also {
        GuardarMovimiento(it)(Movimiento(1, Movimiento.Tipo.DEPOSITO, Dinero(1000), moneda = "USD"))
    }

    @Test fun descuentaYBloqueaSinSaldo() = runBlocking {
        val r = conSaldo()
        RegistrarApuesta(r)(apuesta(600, sel))
        assertFailsWith<IllegalArgumentException> { RegistrarApuesta(r)(apuesta(600, sel)) }
        assertEquals(Dinero(400), saldo(1, r.totales(), r.boletos(), "USD"))
        BorrarApuesta(r)(r.b.first())
        assertEquals(Dinero(1000), saldo(1, r.totales(), r.boletos(), "USD"))
    }

    @Test fun editarNoCuentaDosVeces() = runBlocking {
        val r = conSaldo()
        RegistrarApuesta(r)(apuesta(900, sel))
        RegistrarApuesta(r)(apuesta(1000, sel).copy(id = 1))
        assertEquals(1, r.b.size)
        assertEquals(Dinero(0), saldo(1, r.totales(), r.boletos(), "USD"))
    }

    @Test fun evolucionDescuentaLoApostado() = runBlocking {
        val r = conSaldo()
        RegistrarApuesta(r)(apuesta(400, sel))
        val puntos = VerEvolucion(r)(1, "USD")
        assertEquals(Dinero(600), puntos.last().saldo)
        // Sin punto inicial en cero: empieza en el primer saldo real.
        assertEquals(Dinero(1000), puntos.first().saldo)
        assertEquals(2, puntos.size)
    }

    @Test fun mismoPartidoCompartenEvento() = runBlocking {
        val r = conSaldo()
        RegistrarApuesta(r)(apuesta(100, sel, sel.copy(objetivo = Objetivo.Visitante)))
        assertEquals(1, r.e.size)
    }

    @Test fun rendimientoNoCuentaDepositosComoGanancia() {
        val desde = LocalDate.of(2026, 12, 1)
        val hoy = LocalDate.of(2026, 12, 31)
        // Depositó 237,00 el primer día y tiene 20,00 apostados sin liquidar:
        // saldo 217,00, ganancia −20,00 sobre base 237,00.
        val r = variacionPorcentual(
            Dinero(0), listOf(desde to Dinero(23700)), Dinero(21700), desde, hoy,
        )
        assertEquals(-20.0 * 100 / 237, r!!, 0.001)
        // Solo depositar no es ganar: sin apuestas el rendimiento es 0.
        assertEquals(0.0, variacionPorcentual(Dinero(0), listOf(desde to Dinero(10000)), Dinero(10000), desde, hoy))
        // Sin capital no hay porcentaje.
        assertNull(variacionPorcentual(Dinero(0), emptyList(), Dinero(0), desde, hoy))
    }

    @Test fun rendimientoDelPeriodoUsaElSaldoInicial() = runBlocking {
        val r = Memoria()
        r.guardar(Movimiento(1, Movimiento.Tipo.DEPOSITO, Dinero(10000), moneda = "USD",
            fecha = java.time.LocalDateTime.of(2026, 11, 1, 12, 0)))
        // Boleto pendiente de 10,00 creado dentro del periodo de 30 días.
        r.b += Boleto(1, 1, Dinero(1000), BigDecimal("2.00"),
            listOf(Seleccion(1, 1, Mercado(5), Objetivo.Local, BigDecimal("2.00"))),
            moneda = "USD", creado = java.time.LocalDateTime.of(2026, 12, 20, 12, 0))
        val hoy = LocalDate.of(2026, 12, 30)
        // En 30 días: −10,00 sobre los 100,00 con los que empezó = −10 %.
        assertEquals(-10.0, VerRendimiento(r)(1, "USD", 30, hoy)!!, 0.001)
        // En todo el historial la base es el depósito y la cuenta es la misma.
        assertEquals(-10.0, VerRendimiento(r)(1, "USD", 0, hoy)!!, 0.001)
    }
}
