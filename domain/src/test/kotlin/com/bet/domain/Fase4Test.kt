package com.bet.domain

import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.*
import kotlinx.coroutines.runBlocking

class Fase4Test {
    private fun sel(id: Long, cuota: String, r: Resultado = Resultado.PENDIENTE, evento: Long = id) =
        Seleccion(id, evento, Mercado(1), Objetivo.Local, BigDecimal(cuota), resultado = r)

    private fun boleto(vararg s: Seleccion, cuota: String = "2.00") =
        Boleto(1, 1, Dinero(1000), BigDecimal(cuota), s.toList(), moneda = "USD")

    private class AccesoFalso : Acceso {
        override fun hayPin() = true
        override suspend fun crear(pin: String) = "X"
        override suspend fun verificar(pin: String) = pin == "1234"
        override suspend fun codigoValido(codigo: String) = false
        override fun fallos() = 0
        override fun bloqueadoHasta() = 0L
        override fun guardarIntentos(fallos: Int, hasta: Long) {}
        override fun diasSinRespaldo(): Long? = null
        override fun respaldado() {}
    }

    @Test fun liquidarCombinadaConNula() = runBlocking {
        val repo = Memoria()
        var b = boleto(
            sel(1, "2.00"), sel(2, "1.50"), sel(3, "1.80"), cuota = "5.40",
        )
        repo.b.add(b)
        MarcarResultado(repo)(b, 1, Resultado.GANADA); b = repo.b.first()
        MarcarResultado(repo)(b, 2, Resultado.NULA); b = repo.b.first()
        assertFalse(b.puedeLiquidar())
        MarcarResultado(repo)(b, 3, Resultado.GANADA); b = repo.b.first()
        assertTrue(b.puedeLiquidar())
        // La nula sale: 10,00 x 2,00 x 1,80 = 36,00.
        assertEquals(Dinero(3600), b.retornoSugerido())
        Liquidar(repo)(b, Dinero(3550))
        b = repo.b.first()
        assertEquals(Dinero(3550), b.retorno())
        assertEquals(EstadoBoleto.GANADA, b.estado())
        assertFalse(b.puedeLiquidar())
    }

    @Test fun venderYSeguirMarcando() = runBlocking {
        val repo = Memoria()
        val b = boleto(sel(1, "2.00"), sel(2, "1.80"), cuota = "3.60")
        repo.b.add(b)
        VenderBoleto(repo)(b, Dinero(1500))
        var vendido = repo.b.first()
        assertEquals(EstadoBoleto.VENDIDA, vendido.estado())
        assertEquals(Dinero(1500), vendido.retorno())
        MarcarResultado(repo)(vendido, 1, Resultado.GANADA)
        vendido = repo.b.first()
        assertEquals(Resultado.GANADA, vendido.selecciones[0].resultado)
        assertEquals(EstadoBoleto.VENDIDA, vendido.estado())
    }

    @Test fun corregirExigeClaveYGuardaAnterior() = runBlocking {
        val repo = Memoria()
        val correcciones = mutableListOf<Correccion>()
        val repoConHistorial = object : Repositorio by repo {
            override suspend fun guardarCorrecciones(c: List<Correccion>) { correcciones += c }
        }
        val b = boleto(sel(1, "2.00", Resultado.GANADA)).registrarPago(Dinero(2000))
        repo.b.add(b)
        val corregir = CorregirResultado(repoConHistorial, AccesoFalso())
        assertFailsWith<IllegalArgumentException> {
            corregir(b, 1, Resultado.PERDIDA, "0000", "error")
        }
        assertEquals(Resultado.GANADA, repo.b.first().selecciones[0].resultado)
        corregir(b, 1, Resultado.PERDIDA, "1234", "error al marcar")
        val nuevo = repo.b.first()
        assertEquals(Resultado.PERDIDA, nuevo.selecciones[0].resultado)
        assertNull(nuevo.pagoReal)
        assertEquals(Dinero(0), nuevo.retorno())
        assertTrue(correcciones.any { it.campo == "resultado:1" && it.valorAnterior == "GANADA" && it.motivo == "error al marcar" })
        assertTrue(correcciones.any { it.campo == "pagoReal" && it.valorAnterior == "2000" })
    }

    @Test fun corregirCobroConClave() = runBlocking {
        val repo = Memoria()
        val b = boleto(sel(1, "2.00")).vender(Dinero(800))
        repo.b.add(b)
        val corregir = CorregirCobro(repo, AccesoFalso())
        assertFailsWith<IllegalArgumentException> { corregir(b, Dinero(850), "0000", "error") }
        corregir(b, Dinero(850), "1234", "cobré más")
        assertEquals(Dinero(850), repo.b.first().venta)
    }

    @Test fun papeleraYSaldo() = runBlocking {
        val repo = Memoria()
        val b = boleto(sel(1, "2.00"))
        repo.b.add(b)
        val movimientos = listOf(Movimiento(1, Movimiento.Tipo.DEPOSITO, Dinero(5000), moneda = "USD"))
        assertEquals(Dinero(4000), saldo(1, movimientos, repo.b, "USD"))
        BorrarApuesta(repo)(b)
        assertEquals(Dinero(5000), saldo(1, movimientos, repo.b, "USD"))
        assertEquals(1, VerPapelera(repo)().size)
        RestaurarBoleto(repo)(repo.b.first())
        assertEquals(Dinero(4000), saldo(1, movimientos, repo.b, "USD"))
        assertTrue(VerPapelera(repo)().isEmpty())
        // Con resultado no se puede eliminar.
        val resuelto = repo.b.first().marcar(1, Resultado.GANADA)
        assertFailsWith<IllegalArgumentException> { resuelto.eliminar() }
        Unit
    }

    @Test fun avisoRespaldoUnaVezAlDia() {
        var ultimo = 0L
        val prefs = object : Preferencias {
            override fun cuentaInicio() = 0L
            override fun monedaInicio() = ""
            override fun elegirInicio(cuentaId: Long, moneda: String) {}
            override fun ultimoAvisoRespaldo() = ultimo
            override fun guardarAvisoRespaldo(dia: Long) { ultimo = dia }
        }
        val catalogo = object : CatalogoRepositorio {
            override suspend fun fichas() = emptyList<Ficha>()
            override suspend fun aplicar(guardar: List<Ficha>, borrar: List<Long>, reemplazos: Map<Long, Long>) {}
            override suspend fun usadas() = emptySet<Long>()
        }
        val casos = Casos(Memoria(), AccesoFalso(), prefs, catalogo)
        val hoy = LocalDate.of(2027, 1, 1)
        assertEquals("Aún no hay respaldos", casos.avisoRespaldo(hoy))
        assertNull(casos.avisoRespaldo(hoy))
        assertEquals("Aún no hay respaldos", casos.avisoRespaldo(hoy.plusDays(1)))
    }

    @Test fun editarMixtoConservaResultadosYBloqueaImportes() = runBlocking {
        val repo = Memoria()
        repo.m.add(Movimiento(1, Movimiento.Tipo.DEPOSITO, Dinero(5000), moneda = "USD"))
        val b = boleto(sel(1, "2.00", Resultado.GANADA), sel(2, "1.80"), cuota = "3.60")
        repo.b.add(b)
        fun nueva(monto: Long, mercado2: Long) = ApuestaNueva(
            1, "USD", Dinero(monto), BigDecimal("3.60"), false, "",
            listOf(
                SeleccionNueva(LocalDate.of(2026, 12, 28), 1, 1, 10, 11, null, Mercado(1), Objetivo.Local, cuota = BigDecimal("2.00")),
                SeleccionNueva(LocalDate.of(2026, 12, 28), 1, 1, 12, 13, null, Mercado(mercado2), Objetivo.Local, cuota = BigDecimal("1.80")),
            ),
            id = 1,
        )
        // Cambiar el monto con una resuelta: bloqueado.
        assertFailsWith<IllegalArgumentException> { RegistrarApuesta(repo)(nueva(2000, 1)) }
        // Editar solo la pendiente: el resultado se conserva.
        RegistrarApuesta(repo)(nueva(1000, 2))
        val editado = repo.b.first()
        assertEquals(Resultado.GANADA, editado.selecciones[0].resultado)
        assertEquals(2L, editado.selecciones[1].mercado.id)
    }
}
