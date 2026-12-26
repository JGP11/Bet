package com.bet.domain

import kotlin.test.*
import kotlinx.coroutines.runBlocking

internal class Memoria : Repositorio {
    val c = mutableListOf(Cuenta(1, "Principal", listOf("USD")))
    val m = mutableListOf<Movimiento>()
    private var id = 0L
    override suspend fun cuentas() = c.toList()
    override suspend fun movimientos() = m.toList()
    override suspend fun movimientos(cuentaId: Long, moneda: String, tipo: Movimiento.Tipo?, limite: Int, desde: Int) =
        m.filter { it.cuentaId == cuentaId && it.moneda == moneda && (tipo == null || it.tipo == tipo) }.drop(desde).take(limite)
    override suspend fun contar(cuentaId: Long, moneda: String, tipo: Movimiento.Tipo?) =
        movimientos(cuentaId, moneda, tipo, m.size, 0).size
    override suspend fun movimiento(id: Long) = m.firstOrNull { it.id == id }
    override suspend fun totales() = m.groupBy { Triple(it.cuentaId, it.moneda, it.tipo) }
        .map { (k, v) -> Movimiento(k.first, k.third, Dinero(v.sumOf { it.monto.centimos }), moneda = k.second) }
    override suspend fun guardar(cuenta: Cuenta) { c.removeAll { it.id == cuenta.id }; c.add(cuenta) }
    override suspend fun borrar(cuenta: Cuenta) { c.removeAll { it.id == cuenta.id } }
    override suspend fun guardar(movimiento: Movimiento) {
        val nuevo = if (movimiento.id == 0L) movimiento.copy(id = ++id) else movimiento
        m.removeAll { it.id == nuevo.id }; m.add(nuevo)
    }
    override suspend fun borrar(movimiento: Movimiento) { m.removeAll { it.id == movimiento.id } }
    val b = mutableListOf<Boleto>()
    val e = mutableListOf<Evento>()
    override suspend fun boletos() = b.toList()
    override suspend fun eventos() = e.toList()
    override suspend fun guardarApuesta(boleto: Boleto, eventosNuevos: List<Evento>) {
        b.removeAll { it.id == boleto.id }; b.add(boleto); e.addAll(eventosNuevos)
    }
    override suspend fun exportar() = ""
    override suspend fun importar(texto: String) {}
}

class CasosTest {
    private fun dep(c: Long) = Movimiento(1, Movimiento.Tipo.DEPOSITO, Dinero(c), moneda = "USD")
    private fun ret(c: Long) = Movimiento(1, Movimiento.Tipo.RETIRO, Dinero(c), moneda = "USD")

    @Test fun bloqueaRetiroMayorQueElSaldo() = runBlocking {
        val repo = Memoria()
        GuardarMovimiento(repo)(dep(1000))
        assertFailsWith<IllegalArgumentException> { GuardarMovimiento(repo)(ret(1001)) }
        assertFalse(GuardarMovimiento(repo)(ret(1000)))
        assertEquals(2, repo.m.size)
    }

    @Test fun editarOBorrarSoloAvisa() = runBlocking {
        val repo = Memoria()
        GuardarMovimiento(repo)(dep(1000))
        GuardarMovimiento(repo)(ret(800))
        assertTrue(GuardarMovimiento(repo)(repo.m.first().copy(monto = Dinero(500))))
        assertTrue(BorrarMovimiento(repo)(repo.m.first { it.tipo == Movimiento.Tipo.DEPOSITO }))
    }

    @Test fun cuentaConMovimientosNoSeBorra() = runBlocking {
        val repo = Memoria()
        GuardarMovimiento(repo)(dep(100))
        assertFailsWith<IllegalArgumentException> { BorrarCuenta(repo)(repo.c.first()) }
        assertEquals(1, repo.c.size)
    }

    @Test fun cuentaNecesitaDatos() = runBlocking {
        assertFailsWith<IllegalArgumentException> { GuardarCuenta(Memoria())(Cuenta(0, " ", listOf("usd"))) }
        Unit
    }

    @Test fun paginas() = runBlocking {
        val repo = Memoria()
        repeat(13) { GuardarMovimiento(repo)(dep(100)) }
        val ultima = VerHistorial(repo)(1, "USD", null, 9)
        assertEquals(3, ultima.numero)
        assertEquals(1, ultima.items.size)
    }

    @Test fun cuentaDeInicioPrimero() = runBlocking {
        val repo = Memoria().apply { c.add(Cuenta(2, "Otra", listOf("BS"))) }
        var elegida = 0L
        val prefs = object : Preferencias {
            override fun cuentaInicio() = elegida
            override fun monedaInicio() = ""
            override fun elegirInicio(cuentaId: Long, moneda: String) { elegida = cuentaId }
        }
        assertEquals(1L, VerCuentas(repo, prefs)().first().cuenta.id)
        prefs.elegirInicio(2, "BS")
        assertEquals(2L, VerCuentas(repo, prefs)().first().cuenta.id)
    }

    @Test fun cincoFallosBloquean() = runBlocking {
        var fallos = 0
        var hasta = 0L
        val acceso = object : Acceso {
            override fun hayPin() = true
            override suspend fun crear(pin: String) = "X"
            override suspend fun verificar(pin: String) = pin == "1234"
            override suspend fun codigoValido(codigo: String) = false
            override fun fallos() = fallos
            override fun bloqueadoHasta() = hasta
            override fun guardarIntentos(f: Int, h: Long) { fallos = f; hasta = h }
            override fun diasSinRespaldo(): Long? = null
            override fun respaldado() {}
        }
        var reloj = 1000L
        val entrar = Entrar(acceso) { reloj }
        repeat(5) { assertFailsWith<IllegalArgumentException> { entrar("0000") } }
        assertFailsWith<IllegalArgumentException> { entrar("1234") }
        reloj += 30_000
        entrar("1234")
        assertFailsWith<IllegalArgumentException> { CrearAcceso(acceso)("12", "12") }
        Unit
    }

    @Test fun monedasSeparadas() = runBlocking {
        val repo = Memoria()
        AgregarMoneda(repo)(repo.c.first(), "bs")
        GuardarMovimiento(repo)(dep(1000))
        assertFailsWith<IllegalArgumentException> { GuardarMovimiento(repo)(ret(100).copy(moneda = "BS")) }
        assertFailsWith<IllegalArgumentException> { QuitarMoneda(repo)(repo.c.first(), "USD") }
        QuitarMoneda(repo)(repo.c.first(), "BS")
        assertEquals(listOf("USD"), repo.c.first().monedas)
    }

    @Test fun miles() {
        assertEquals("1.040,00", Dinero(104000).texto())
        assertEquals("1040,00", Dinero(104000).editable())
    }
}
