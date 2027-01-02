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
        // Un punto por día: depósito y apuesta del mismo día dan su cierre.
        assertEquals(1, puntos.size)
    }

    @Test fun mismoPartidoCompartenEvento() = runBlocking {
        val r = conSaldo()
        RegistrarApuesta(r)(apuesta(100, sel, sel.copy(objetivo = Objetivo.Visitante)))
        assertEquals(1, r.e.size)
    }

    @Test fun evolucionResumeElPrimerDiaEnSuCierre() = runBlocking {
        // Caso real: depósitos pequeños y uno grande el primer día; sin
        // resumir, el gráfico cae en vertical en el borde izquierdo.
        val r = Memoria()
        fun deposito(monto: Long, dia: Int, hora: Int) = Movimiento(
            1, Movimiento.Tipo.DEPOSITO, Dinero(monto), moneda = "USD",
            fecha = java.time.LocalDateTime.of(2026, 12, dia, hora, 0),
        )
        r.guardar(deposito(300, 27, 9))
        r.guardar(deposito(100, 27, 10))
        r.guardar(deposito(21500, 27, 11))
        r.guardar(deposito(300, 29, 9))
        val puntos = VerEvolucion(r)(1, "USD")
        assertEquals(2, puntos.size)
        assertEquals(Dinero(21900), puntos.first().saldo)
        assertEquals(Dinero(22200), puntos.last().saldo)
    }
}
