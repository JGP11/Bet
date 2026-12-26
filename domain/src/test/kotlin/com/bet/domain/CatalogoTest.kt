package com.bet.domain

import kotlin.test.*
import kotlinx.coroutines.runBlocking

private class Fichas : CatalogoRepositorio {
    val datos = mutableMapOf<Long, Ficha>()
    private var siguiente = 100L
    override suspend fun fichas() = datos.values.toList()
    override suspend fun usadas() = emptySet<Long>()
    override suspend fun aplicar(guardar: List<Ficha>, borrar: List<Long>, reemplazos: Map<Long, Long>) {
        borrar.forEach { datos.remove(it) }
        guardar.forEach { val id = if (it.id == 0L) ++siguiente else it.id; datos[id] = it.copy(id = id) }
    }
}

class CatalogoTest {
    private fun deporte(id: Long, n: String) = Ficha(id, Lista.DEPORTE, n, tipoEvento = TipoEvento.ENFRENTAMIENTO)
    private fun repo(vararg f: Ficha) = Fichas().apply { f.forEach { datos[it.id] = it } }

    @Test fun noRepiteNombres() = runBlocking {
        val r = repo(deporte(1, "Fútbol"))
        assertFailsWith<IllegalArgumentException> { GuardarFicha(r)(deporte(0, "  futbol ")) }
        assertEquals(1, r.datos.size)
    }

    @Test fun noEliminaLoUsado() = runBlocking {
        val r = repo(deporte(1, "Fútbol"), Ficha(2, Lista.COMPETICION, "La Liga", 1))
        assertFailsWith<IllegalArgumentException> { EliminarFicha(r)(r.datos.getValue(1)) }
        Unit
    }

    @Test fun unirCompeticionesMueveParticipantes() = runBlocking {
        val r = repo(
            Ficha(2, Lista.COMPETICION, "Liga", 1), Ficha(3, Lista.COMPETICION, "La Liga", 1),
            Ficha(4, Lista.PARTICIPANTE, "Sevilla", 1, competiciones = setOf(2)),
        )
        UnirFichas(r)(r.datos.getValue(2), r.datos.getValue(3))
        assertEquals(setOf(3L), r.datos.getValue(4).competiciones)
        assertNull(r.datos[2])
    }

    @Test fun unirDeportesJuntaRepetidos() = runBlocking {
        val r = repo(
            deporte(1, "Futbol"), deporte(2, "Fútbol"),
            Ficha(3, Lista.COMPETICION, "La Liga", 1), Ficha(4, Lista.COMPETICION, "la liga", 2),
        )
        UnirFichas(r)(r.datos.getValue(1), r.datos.getValue(2))
        assertEquals(setOf(2L, 4L), r.datos.keys)
    }

    @Test fun buscaPorPaginas() {
        val f = (1L..8L).map { Ficha(it, Lista.JUGADOR, "Jugador $it") }
        assertEquals(2, buscar(f, Lista.JUGADOR, 0, "jugador", 2).items.size)
    }
}
