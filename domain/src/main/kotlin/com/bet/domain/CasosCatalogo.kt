package com.bet.domain

class VerCatalogo(private val repo: CatalogoRepositorio) {
    suspend operator fun invoke() = repo.fichas().sortedBy { normalizar(it.nombre) }
}

fun buscar(fichas: List<Ficha>, lista: Lista, deporteId: Long, texto: String, pagina: Int, tamano: Int = 6): Pagina<Ficha> =
    paginar(
        fichas.filter { it.lista == lista && it.deporteId == deporteId && normalizar(texto) in normalizar(it.nombre) },
        pagina, tamano,
    )

class GuardarFicha(private val repo: CatalogoRepositorio) {
    suspend operator fun invoke(ficha: Ficha) {
        val limpia = ficha.copy(nombre = ficha.nombre.trim().replace(Regex("\\s+"), " "))
        require(limpia.nombre.isNotEmpty()) { "Escribe un nombre" }
        require(limpia.lista != Lista.DEPORTE || limpia.tipoEvento != null) { "Elige el tipo de evento" }
        val repetida = repo.fichas().any {
            it.id != limpia.id && it.lista == limpia.lista && it.deporteId == limpia.deporteId &&
                normalizar(it.nombre) == normalizar(limpia.nombre)
        }
        require(!repetida) { "Ya existe ese nombre" }
        val antes = repo.fichas().firstOrNull { it.id == limpia.id }
        if (antes != null && limpia.id in repo.usadas()) {
            require(antes.esDeJugador == limpia.esDeJugador && antes.usaLinea == limpia.usaLinea) {
                "El mercado ya tiene apuestas: no se cambian sus opciones"
            }
        }
        repo.aplicar(listOf(limpia))
    }
}

class EliminarFicha(private val repo: CatalogoRepositorio) {
    suspend operator fun invoke(ficha: Ficha) {
        val todas = repo.fichas()
        require(todas.none { it.deporteId == ficha.id }) { "El deporte tiene datos" }
        require(todas.none { ficha.id in it.competiciones }) { "La competición tiene participantes" }
        require(ficha.id !in repo.usadas()) { "Está en una apuesta: puedes ocultarlo" }
        repo.aplicar(emptyList(), listOf(ficha.id))
    }
}

/** El origen desaparece y todo lo suyo pasa al destino. No se deshace. */
class UnirFichas(private val repo: CatalogoRepositorio) {
    suspend operator fun invoke(origen: Ficha, destino: Ficha) {
        require(origen.id != destino.id && origen.lista == destino.lista && origen.deporteId == destino.deporteId) {
            "Solo se unen dos nombres de la misma lista"
        }
        require(origen.tipoEvento == destino.tipoEvento) { "Los deportes son de distinto tipo" }
        var actuales = repo.fichas().associateBy { it.id }
        val borradas = mutableListOf<Long>()
        val reemplazos = mutableMapOf<Long, Long>()
        fun unir(de: Long, a: Long) {
            val o = actuales.getValue(de)
            val d = actuales.getValue(a)
            actuales = actuales - de + (a to d.copy(competiciones = d.competiciones + o.competiciones))
            borradas += de
            reemplazos[de] = a
            actuales = actuales.mapValues { (_, f) ->
                if (de in f.competiciones) f.copy(competiciones = f.competiciones - de + a) else f
            }
            // Los hijos de un deporte se mueven; los repetidos también se unen.
            actuales.values.filter { it.deporteId == de }.map { it.id }.forEach { hijo ->
                val h = actuales.getValue(hijo)
                val igual = actuales.values.firstOrNull {
                    it.deporteId == a && it.lista == h.lista && normalizar(it.nombre) == normalizar(h.nombre)
                }
                actuales = actuales + (hijo to h.copy(deporteId = a))
                if (igual != null) unir(hijo, igual.id)
            }
        }
        unir(origen.id, destino.id)
        repo.aplicar(actuales.values.toList(), borradas, reemplazos)
    }
}

class CasosCatalogo(repo: CatalogoRepositorio) {
    val ver = VerCatalogo(repo)
    val guardar = GuardarFicha(repo)
    val eliminar = EliminarFicha(repo)
    val unir = UnirFichas(repo)
}
