package com.bet.domain

import kotlin.test.*
import kotlinx.coroutines.runBlocking

private class Memoria : Repositorio {
    val c = mutableListOf(Cuenta(1, "Principal", "USD"))
    val m = mutableListOf<Movimiento>()
    private var id = 0L
    override suspend fun cuentas() = c.toList()
    override suspend fun movimientos() = m.toList()
    override suspend fun movimientos(cuentaId: Long, tipo: Movimiento.Tipo?, limite: Int) =
        m.filter { it.cuentaId == cuentaId && (tipo == null || it.tipo == tipo) }.take(limite)
    override suspend fun guardar(cuenta: Cuenta) { c.removeAll { it.id == cuenta.id }; c.add(cuenta) }
    override suspend fun borrar(cuenta: Cuenta) { c.removeAll { it.id == cuenta.id } }
    override suspend fun guardar(movimiento: Movimiento) {
        val nuevo = if (movimiento.id == 0L) movimiento.copy(id = ++id) else movimiento
        m.removeAll { it.id == nuevo.id }; m.add(nuevo)
    }
    override suspend fun borrar(movimiento: Movimiento) { m.removeAll { it.id == movimiento.id } }
    override suspend fun exportar() = ""
    override suspend fun importar(texto: String) {}
}

class CasosTest {
    private fun dep(c: Long) = Movimiento(1, Movimiento.Tipo.DEPOSITO, Dinero(c))
    private fun ret(c: Long) = Movimiento(1, Movimiento.Tipo.RETIRO, Dinero(c))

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
        assertFailsWith<IllegalArgumentException> { GuardarCuenta(Memoria())(Cuenta(0, " ", "usd")) }
        Unit
    }

    @Test fun miles() {
        assertEquals("1.040,00", Dinero(104000).texto())
        assertEquals("1040,00", Dinero(104000).editable())
    }
}
