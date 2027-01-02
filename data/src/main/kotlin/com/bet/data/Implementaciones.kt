package com.bet.data

import android.content.Context
import android.util.Base64
import androidx.room3.Room
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import com.bet.domain.*
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalDateTime
import java.time.LocalDate
import java.math.BigDecimal
import java.math.BigInteger
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class RepositorioRoom(private val dao: BetDao) : Repositorio, CatalogoRepositorio {
    private fun Ficha.e() = FichaE(id, lista.name, nombre, deporteId, tipoEvento?.name.orEmpty(), usaLinea, esDeJugador, oculto)

    override suspend fun fichas(): List<Ficha> {
        val vinculos = dao.vinculos().groupBy({ it.fichaId }, { it.competicionId })
        return dao.fichas().map {
            Ficha(it.id, Lista.valueOf(it.lista), it.nombre, it.deporteId,
                TipoEvento.entries.firstOrNull { t -> t.name == it.tipoEvento },
                it.usaLinea, it.esDeJugador, it.oculto, vinculos[it.id].orEmpty().toSet())
        }
    }

    override suspend fun aplicar(guardar: List<Ficha>, borrar: List<Long>, reemplazos: Map<Long, Long>) {
        dao.aplicar(guardar.map { it.e() to it.competiciones }, borrar)
        if (reemplazos.isEmpty()) return
        fun nuevo(id: Long) = generateSequence(id) { reemplazos[it] }.last()
        dao.eventos().forEach {
            dao.poner(it.copy(competicionId = nuevo(it.competicionId), localId = nuevo(it.localId), visitanteId = nuevo(it.visitanteId)))
        }
        dao.selecciones().forEach { s ->
            val ids = ids(s.ids).joinToString(",") { nuevo(it).toString() }
            dao.poner(s.copy(mercadoId = nuevo(s.mercadoId), ids = ids))
        }
    }

    private fun ids(texto: String) = texto.split(",").filter { it.isNotEmpty() }.map { it.toLong() }

    override suspend fun usadas(): Set<Long> {
        val vivos = dao.boletos().filter { !it.eliminado }.map { it.id }.toSet()
        val selecciones = dao.selecciones().filter { it.boletoId in vivos }
        val eventoIds = selecciones.map { it.eventoId }.toSet()
        return buildSet {
            selecciones.forEach { add(it.mercadoId); addAll(ids(it.ids)) }
            dao.eventos().filter { it.id in eventoIds }.forEach { add(it.competicionId); add(it.localId); add(it.visitanteId) }
            remove(0L)
        }
    }

    override suspend fun eventos() = dao.eventos().map {
        Evento(it.id, it.competicionId, LocalDate.parse(it.fecha), it.nombre.ifEmpty { null },
            it.localId.takeIf { x -> x != 0L }, it.visitanteId.takeIf { x -> x != 0L })
    }

    private fun objetivo(tipo: String, ids: List<Long>): Objetivo = when (tipo) {
        "local" -> Objetivo.Local
        "visitante" -> Objetivo.Visitante
        "jugador" -> Objetivo.Jugador(ids[0])
        "participante" -> Objetivo.Participante(ids[0])
        "duelo" -> Objetivo.Duelo(ids[0], ids[1])
        "orden" -> Objetivo.EnOrden(ids)
        else -> Objetivo.Evento
    }

    private fun Objetivo.partes(): Pair<String, List<Long>> = when (this) {
        Objetivo.Local -> "local" to emptyList()
        Objetivo.Visitante -> "visitante" to emptyList()
        Objetivo.Evento -> "evento" to emptyList()
        is Objetivo.Jugador -> "jugador" to listOf(id)
        is Objetivo.Participante -> "participante" to listOf(id)
        is Objetivo.Duelo -> "duelo" to listOf(aFavor, contra)
        is Objetivo.EnOrden -> "orden" to participantes
    }

    override suspend fun boletos(): List<Boleto> {
        val selecciones = dao.selecciones().groupBy { it.boletoId }
        return dao.boletos().map { b ->
            Boleto(
                b.id, b.cuentaId, Dinero(b.centimos), BigDecimal(b.cuota),
                selecciones[b.id].orEmpty().map { s ->
                    Seleccion(s.id, s.eventoId, Mercado(s.mercadoId, s.usaLinea, s.esDeJugador),
                        objetivo(s.objetivo, ids(s.ids)), s.cuota.toBigDecimalOrNull(), s.linea.toBigDecimalOrNull(), s.enVivo,
                        Resultado.entries.firstOrNull { it.name == s.resultado } ?: Resultado.PENDIENTE)
                },
                esGratis = b.gratis, venta = b.ventaCentimos?.let { Dinero(it) },
                pagoReal = b.pagoRealCentimos?.let { Dinero(it) },
                eliminado = b.eliminado, editado = b.editado, creado = LocalDateTime.parse(b.creado),
                nota = b.nota, moneda = b.moneda,
            )
        }
    }

    override suspend fun guardarApuesta(boleto: Boleto, eventosNuevos: List<Evento>) = dao.guardarApuesta(
        BoletoE(boleto.id, boleto.cuentaId, boleto.moneda, boleto.monto.centimos, boleto.cuotaTotal.toPlainString(),
            boleto.esGratis, (boleto.creado ?: LocalDateTime.now()).toString(), boleto.nota, boleto.eliminado,
            boleto.venta?.centimos, boleto.pagoReal?.centimos, boleto.editado),
        boleto.selecciones.map { s ->
            val (tipo, lista) = s.objetivo.partes()
            SeleccionE(boleto.id, s.id, s.eventoId, s.mercado.id, s.mercado.usaLinea, s.mercado.esDeJugador, tipo,
                lista.joinToString(","), s.cuota?.toPlainString().orEmpty(), s.linea?.toPlainString().orEmpty(), s.enVivo,
                s.resultado.name)
        },
        eventosNuevos.map {
            EventoE(it.id, it.competicionId, it.fecha.toString(), it.nombre.orEmpty(), it.localId ?: 0, it.visitanteId ?: 0)
        },
    )

    override suspend fun guardarCorrecciones(correcciones: List<Correccion>) {
        val fecha = LocalDateTime.now().toString()
        correcciones.forEach { dao.poner(CorreccionE(0, it.boletoId, it.campo, it.valorAnterior, it.motivo, fecha)) }
    }

    override suspend fun borrarBoletoDefinitivo(id: Long) = dao.eliminarDefinitivo(id)

    private fun Cuenta.e() = CuentaE(id, nombre)
    private fun Movimiento.e() =
        MovimientoE(id, cuentaId, tipo.name, monto.centimos, (fecha ?: LocalDateTime.now()).toString(), nota, moneda)

    override suspend fun cuentas(): List<Cuenta> {
        val monedas = dao.monedas().groupBy({ it.cuentaId }, { it.codigo })
        return dao.cuentas().map { Cuenta(it.id, it.nombre, monedas[it.id].orEmpty()) }
    }
    private fun MovimientoE.dominio() = Movimiento(
        cuentaId, Movimiento.Tipo.valueOf(tipo), Dinero(centimos), id, LocalDateTime.parse(fecha), nota, moneda)

    override suspend fun movimientos() = dao.movimientos().map { it.dominio() }
    override suspend fun movimientos(cuentaId: Long, moneda: String, tipo: Movimiento.Tipo?, limite: Int, desde: Int) =
        dao.pagina(cuentaId, moneda, tipo?.name, limite, desde).map { it.dominio() }
    override suspend fun contar(cuentaId: Long, moneda: String, tipo: Movimiento.Tipo?) =
        dao.contar(cuentaId, moneda, tipo?.name)
    override suspend fun movimiento(id: Long) = dao.porId(id)?.dominio()
    override suspend fun totales() = dao.sumas().map {
        Movimiento(it.cuentaId, Movimiento.Tipo.valueOf(it.tipo), Dinero(it.total), moneda = it.moneda)
    }
    override suspend fun guardar(cuenta: Cuenta) = dao.guardarCuenta(cuenta.e(), cuenta.monedas)
    override suspend fun borrar(cuenta: Cuenta) = dao.borrarCuenta(cuenta.e())
    override suspend fun guardar(movimiento: Movimiento) =
        if (movimiento.id == 0L) dao.insertar(movimiento.e()) else dao.actualizar(movimiento.e())
    override suspend fun borrar(movimiento: Movimiento) = dao.borrar(movimiento.e())

    override suspend fun exportar(): String = JSONObject()
        .put("version", 6)
        .put("eventos", JSONArray(dao.eventos().map {
            JSONObject().put("id", it.id).put("competicionId", it.competicionId).put("fecha", it.fecha)
                .put("nombre", it.nombre).put("localId", it.localId).put("visitanteId", it.visitanteId)
        }))
        .put("boletos", JSONArray(dao.boletos().map {
            JSONObject().put("id", it.id).put("cuentaId", it.cuentaId).put("moneda", it.moneda).put("centimos", it.centimos)
                .put("cuota", it.cuota).put("gratis", it.gratis).put("creado", it.creado).put("nota", it.nota)
                .put("eliminado", it.eliminado).put("ventaCentimos", it.ventaCentimos ?: JSONObject.NULL)
                .put("pagoRealCentimos", it.pagoRealCentimos ?: JSONObject.NULL).put("editado", it.editado)
        }))
        .put("selecciones", JSONArray(dao.selecciones().map {
            JSONObject().put("boletoId", it.boletoId).put("id", it.id).put("eventoId", it.eventoId)
                .put("mercadoId", it.mercadoId).put("usaLinea", it.usaLinea).put("esDeJugador", it.esDeJugador)
                .put("objetivo", it.objetivo).put("ids", it.ids).put("cuota", it.cuota).put("linea", it.linea)
                .put("enVivo", it.enVivo).put("resultado", it.resultado)
        }))
        .put("correcciones", JSONArray(dao.correcciones().map {
            JSONObject().put("boletoId", it.boletoId).put("campo", it.campo)
                .put("valorAnterior", it.valorAnterior).put("motivo", it.motivo).put("fecha", it.fecha)
        }))
        .put("monedas", JSONArray(dao.monedas().map { JSONObject().put("cuentaId", it.cuentaId).put("codigo", it.codigo) }))
        .put("fichas", JSONArray(dao.fichas().map {
            JSONObject().put("id", it.id).put("lista", it.lista).put("nombre", it.nombre).put("deporteId", it.deporteId)
                .put("tipoEvento", it.tipoEvento).put("usaLinea", it.usaLinea).put("esDeJugador", it.esDeJugador)
                .put("oculto", it.oculto)
        }))
        .put("vinculos", JSONArray(dao.vinculos().map {
            JSONObject().put("fichaId", it.fichaId).put("competicionId", it.competicionId)
        }))
        .put("cuentas", JSONArray(dao.cuentas().map {
            JSONObject().put("id", it.id).put("nombre", it.nombre)
        }))
        .put("movimientos", JSONArray(dao.movimientos().map {
            JSONObject().put("id", it.id).put("cuentaId", it.cuentaId).put("tipo", it.tipo)
                .put("centimos", it.centimos).put("fecha", it.fecha).put("nota", it.nota).put("moneda", it.moneda)
        }))
        .toString()

    private data class RespaldoLeido(
        val eventos: List<EventoE>, val boletos: List<BoletoE>, val selecciones: List<SeleccionE>,
        val correcciones: List<CorreccionE>, val cuentas: List<CuentaE>, val monedas: List<MonedaE>,
        val movimientos: List<MovimientoE>, val fichas: List<FichaE>, val vinculos: List<FichaCompeticionE>,
    )

    /**
     * Se lee y se valida TODO antes de tocar la base, y se aplica en una
     * sola transacción: un archivo malo o corrupto no borra ni reemplaza
     * nada, ni siquiera una mitad.
     */
    override suspend fun importar(texto: String) {
        val datos = try {
            leerRespaldo(texto)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.message == "Respaldo de otra versión") throw e
            throw IllegalArgumentException("Respaldo no válido", e)
        }
        try {
            dao.reemplazarTodo(
                datos.eventos, datos.boletos, datos.selecciones, datos.correcciones,
                datos.cuentas, datos.monedas, datos.movimientos, datos.fichas, datos.vinculos,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw IllegalStateException("No se pudo restaurar el respaldo", e)
        }
    }

    private fun leerRespaldo(texto: String): RespaldoLeido {
        fun invalido(): Nothing = throw IllegalArgumentException("Respaldo no válido")
        fun exigir(condicion: Boolean) { if (!condicion) invalido() }

        val o = JSONObject(texto)
        fun campo(obj: JSONObject, nombre: String): Any {
            if (!obj.has(nombre) || obj.isNull(nombre)) invalido()
            return obj.get(nombre)
        }
        fun entero(obj: JSONObject, nombre: String): Long = when (val v = campo(obj, nombre)) {
            is Int -> v.toLong()
            is Long -> v
            is BigInteger -> try { v.longValueExact() } catch (e: ArithmeticException) { invalido() }
            else -> invalido()
        }
        fun id(obj: JSONObject, nombre: String = "id"): Long = entero(obj, nombre).also { exigir(it > 0) }
        fun referencia(obj: JSONObject, nombre: String): Long = entero(obj, nombre).also { exigir(it >= 0) }
        fun texto(obj: JSONObject, nombre: String, maximo: Int = 5_000): String {
            val v = campo(obj, nombre)
            if (v !is String || v.length > maximo) invalido()
            return v
        }
        fun textoOpcional(obj: JSONObject, nombre: String, defecto: String = "", maximo: Int = 5_000): String =
            if (!obj.has(nombre)) defecto else texto(obj, nombre, maximo)
        fun nombre(obj: JSONObject, nombre: String = "nombre"): String =
            texto(obj, nombre, 1_000).also { exigir(it.isNotBlank()) }
        fun booleano(obj: JSONObject, nombre: String): Boolean {
            val v = campo(obj, nombre)
            if (v !is Boolean) invalido()
            return v
        }
        fun booleanoOpcional(obj: JSONObject, nombre: String): Boolean =
            if (!obj.has(nombre)) false else booleano(obj, nombre)
        fun lista(nombre: String, requerida: Boolean): List<JSONObject> {
            if (!o.has(nombre)) {
                if (requerida) invalido()
                return emptyList()
            }
            val v = campo(o, nombre)
            if (v !is JSONArray) invalido()
            return List(v.length()) { i ->
                val item = v.get(i)
                if (item !is JSONObject) invalido()
                item
            }
        }
        fun <T> sinDuplicados(items: List<T>, clave: (T) -> Any) {
            exigir(items.map(clave).toSet().size == items.size)
        }
        fun fecha(obj: JSONObject, nombre: String): String {
            val v = texto(obj, nombre, 40)
            val parsed = try { LocalDate.parse(v) } catch (e: Exception) { invalido() }
            exigir(parsed.year in 1900..2200)
            return v
        }
        fun fechaHora(obj: JSONObject, nombre: String): String {
            val v = texto(obj, nombre, 60)
            val parsed = try { LocalDateTime.parse(v) } catch (e: Exception) { invalido() }
            exigir(parsed.year in 1900..2200)
            return v
        }
        fun centimos(obj: JSONObject, nombre: String, minimo: Long): Long =
            entero(obj, nombre).also { exigir(it in minimo..99_999_999_999_999L) }
        fun centimosOpcionales(obj: JSONObject, nombre: String): Long? =
            if (!obj.has(nombre) || obj.isNull(nombre)) null else centimos(obj, nombre, 0)
        fun decimal(texto: String): BigDecimal {
            exigir(Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?").matches(texto))
            val valor = try { BigDecimal(texto) } catch (e: Exception) { invalido() }
            exigir(valor.scale() <= 30)
            return valor
        }
        fun cuota(texto: String): BigDecimal =
            decimal(texto).also { exigir(it > BigDecimal.ONE && it <= BigDecimal(999_999_999)) }
        fun codigoMoneda(valor: String): String =
            valor.also { exigir(it.length in 1..5 && it.none { c -> c.isWhitespace() || c.isISOControl() }) }

        val version = entero(o, "version")
        require(version in 1..6) { "Respaldo de otra versión" }

        val cuentasJson = lista("cuentas", requerida = true)
        val cuentas = cuentasJson.map { CuentaE(id(it), nombre(it)) }
        exigir(cuentas.isNotEmpty())
        sinDuplicados(cuentas) { it.id }
        val cuentaIds = cuentas.map { it.id }.toSet()

        // Antes de la versión 4 cada cuenta tenía una sola moneda.
        val monedas = if (o.has("monedas")) {
            lista("monedas", requerida = version >= 4).map {
                MonedaE(id(it, "cuentaId"), codigoMoneda(texto(it, "codigo", 5)))
            }
        } else {
            exigir(version < 4)
            cuentasJson.map { MonedaE(id(it), codigoMoneda(texto(it, "moneda", 5))) }
        }
        sinDuplicados(monedas) { it.cuentaId to it.codigo }
        exigir(monedas.all { it.cuentaId in cuentaIds })
        val monedasPorCuenta = monedas.groupBy({ it.cuentaId }, { it.codigo })
        exigir(cuentas.all { !monedasPorCuenta[it.id].isNullOrEmpty() })

        val movimientos = lista("movimientos", requerida = true).map {
            val cuentaId = id(it, "cuentaId")
            val moneda = if (version >= 4 || it.has("moneda")) codigoMoneda(texto(it, "moneda", 5))
                else monedasPorCuenta[cuentaId]?.singleOrNull() ?: invalido()
            MovimientoE(
                id(it), cuentaId,
                texto(it, "tipo", 20).also { tipo ->
                    exigir(Movimiento.Tipo.entries.any { t -> t.name == tipo })
                },
                centimos(it, "centimos", 1), fechaHora(it, "fecha"),
                textoOpcional(it, "nota"), moneda,
            )
        }
        sinDuplicados(movimientos) { it.id }
        exigir(movimientos.all { it.cuentaId in cuentaIds && it.moneda in monedasPorCuenta[it.cuentaId].orEmpty() })

        val fichas = lista("fichas", requerida = version >= 3).mapNotNull {
            val listaNombre = texto(it, "lista", 20)
            // Las casas viejas se descartan, como hasta ahora.
            if (listaNombre == "CASA") {
                id(it); nombre(it); referencia(it, "deporteId"); texto(it, "tipoEvento", 30)
                booleano(it, "usaLinea"); booleano(it, "esDeJugador"); booleano(it, "oculto")
                null
            } else {
                exigir(Lista.entries.any { l -> l.name == listaNombre })
                val tipoEvento = texto(it, "tipoEvento", 30)
                if (listaNombre == Lista.DEPORTE.name) {
                    exigir(TipoEvento.entries.any { t -> t.name == tipoEvento })
                } else {
                    exigir(tipoEvento.isEmpty() || TipoEvento.entries.any { t -> t.name == tipoEvento })
                }
                FichaE(
                    id(it), listaNombre, nombre(it), referencia(it, "deporteId"), tipoEvento,
                    booleano(it, "usaLinea"), booleano(it, "esDeJugador"), booleano(it, "oculto"),
                )
            }
        }
        sinDuplicados(fichas) { it.id }
        sinDuplicados(fichas) { Triple(it.lista, it.deporteId, normalizar(it.nombre)) }
        val fichaPorId = fichas.associateBy { it.id }
        fun ficha(id: Long, lista: Lista? = null): FichaE {
            val f = fichaPorId[id] ?: invalido()
            if (lista != null && f.lista != lista.name) invalido()
            return f
        }
        fichas.forEach {
            if (it.lista == Lista.DEPORTE.name) exigir(it.deporteId == 0L)
            else ficha(it.deporteId, Lista.DEPORTE)
        }

        val vinculos = lista("vinculos", requerida = version >= 3).map {
            FichaCompeticionE(id(it, "fichaId"), id(it, "competicionId"))
        }
        sinDuplicados(vinculos) { it.fichaId to it.competicionId }
        vinculos.forEach {
            val participante = ficha(it.fichaId, Lista.PARTICIPANTE)
            val competicion = ficha(it.competicionId, Lista.COMPETICION)
            exigir(participante.deporteId == competicion.deporteId)
        }

        val eventos = lista("eventos", requerida = version >= 5).map {
            EventoE(
                id(it), id(it, "competicionId"), fecha(it, "fecha"), texto(it, "nombre", 1_000),
                referencia(it, "localId"), referencia(it, "visitanteId"),
            )
        }
        sinDuplicados(eventos) { it.id }
        val eventoPorId = eventos.associateBy { it.id }
        eventos.forEach { evento ->
            val competicion = ficha(evento.competicionId, Lista.COMPETICION)
            exigir((evento.localId == 0L) == (evento.visitanteId == 0L))
            if (evento.localId == 0L) {
                exigir(evento.nombre.isNotBlank())
            } else {
                exigir(evento.localId != evento.visitanteId)
                listOf(evento.localId, evento.visitanteId).forEach { equipoId ->
                    exigir(ficha(equipoId, Lista.PARTICIPANTE).deporteId == competicion.deporteId)
                }
            }
        }

        val boletos = lista("boletos", requerida = version >= 5).map {
            val cuotaTexto = texto(it, "cuota", 40)
            cuota(cuotaTexto)
            val venta = centimosOpcionales(it, "ventaCentimos")
            val pagoReal = centimosOpcionales(it, "pagoRealCentimos")
            exigir(venta == null || pagoReal == null)
            BoletoE(
                id(it), id(it, "cuentaId"), codigoMoneda(texto(it, "moneda", 5)),
                centimos(it, "centimos", 1), cuotaTexto, booleano(it, "gratis"),
                fechaHora(it, "creado"), texto(it, "nota"), booleano(it, "eliminado"),
                venta, pagoReal,
                if (version >= 6) booleano(it, "editado") else booleanoOpcional(it, "editado"),
            )
        }
        sinDuplicados(boletos) { it.id }
        val boletoPorId = boletos.associateBy { it.id }
        exigir(boletos.all { it.cuentaId in cuentaIds && it.moneda in monedasPorCuenta[it.cuentaId].orEmpty() })

        val selecciones = lista("selecciones", requerida = version >= 5).map {
            val resultado = if (version >= 6 || it.has("resultado")) texto(it, "resultado", 20) else "PENDIENTE"
            exigir(Resultado.entries.any { r -> r.name == resultado })
            val cuotaTexto = texto(it, "cuota", 40)
            if (cuotaTexto.isNotEmpty()) cuota(cuotaTexto)
            val lineaTexto = texto(it, "linea", 40)
            if (lineaTexto.isNotEmpty()) {
                exigir(decimal(lineaTexto).abs() <= BigDecimal(999_999_999))
            }
            SeleccionE(
                id(it, "boletoId"), id(it), id(it, "eventoId"), id(it, "mercadoId"),
                booleano(it, "usaLinea"), booleano(it, "esDeJugador"), texto(it, "objetivo", 20),
                texto(it, "ids", 500), cuotaTexto, lineaTexto, booleano(it, "enVivo"), resultado,
            )
        }
        sinDuplicados(selecciones) { it.boletoId to it.id }
        exigir(boletos.all { boleto -> selecciones.any { it.boletoId == boleto.id } })

        fun idsObjetivo(seleccion: SeleccionE): List<Long> {
            if (seleccion.ids.isEmpty()) return emptyList()
            return seleccion.ids.split(",").map { parte ->
                exigir(Regex("[1-9][0-9]*").matches(parte))
                parte.toLongOrNull() ?: invalido()
            }
        }
        selecciones.forEach { seleccion ->
            exigir(seleccion.boletoId in boletoPorId)
            val evento = eventoPorId[seleccion.eventoId] ?: invalido()
            val competicion = ficha(evento.competicionId, Lista.COMPETICION)
            val mercado = ficha(seleccion.mercadoId, Lista.MERCADO)
            exigir(mercado.deporteId == competicion.deporteId)
            exigir(seleccion.usaLinea == mercado.usaLinea && seleccion.esDeJugador == mercado.esDeJugador)
            exigir(seleccion.usaLinea == seleccion.linea.isNotEmpty())

            val ids = idsObjetivo(seleccion)
            fun referenciaObjetivo(id: Long, lista: Lista) =
                exigir(ficha(id, lista).deporteId == competicion.deporteId)
            when (seleccion.objetivo) {
                "local", "visitante" -> {
                    exigir(ids.isEmpty() && evento.localId != 0L && evento.visitanteId != 0L)
                }
                "evento" -> exigir(ids.isEmpty())
                "jugador" -> {
                    exigir(ids.size == 1)
                    referenciaObjetivo(ids[0], Lista.JUGADOR)
                }
                "participante" -> {
                    exigir(ids.size == 1)
                    referenciaObjetivo(ids[0], Lista.PARTICIPANTE)
                }
                "duelo" -> {
                    exigir(ids.size == 2 && ids[0] != ids[1])
                    ids.forEach { referenciaObjetivo(it, Lista.PARTICIPANTE) }
                }
                "orden" -> {
                    exigir(ids.size >= 2 && ids.toSet().size == ids.size)
                    ids.forEach { referenciaObjetivo(it, Lista.PARTICIPANTE) }
                }
                else -> invalido()
            }
            exigir(seleccion.esDeJugador == (seleccion.objetivo == "jugador"))
        }

        // Las reglas de dominio también mandan al restaurar.
        boletos.forEach { boleto ->
            val deDominio = Boleto(
                boleto.id, boleto.cuentaId, Dinero(boleto.centimos), BigDecimal(boleto.cuota),
                selecciones.filter { it.boletoId == boleto.id }.map { s ->
                    Seleccion(
                        s.id, s.eventoId, Mercado(s.mercadoId, s.usaLinea, s.esDeJugador),
                        objetivo(s.objetivo, idsObjetivo(s)),
                        s.cuota.takeIf { it.isNotEmpty() }?.let { BigDecimal(it) },
                        s.linea.takeIf { it.isNotEmpty() }?.let { BigDecimal(it) },
                        s.enVivo, Resultado.valueOf(s.resultado),
                    )
                },
                esGratis = boleto.gratis,
                venta = boleto.ventaCentimos?.let { Dinero(it) },
                pagoReal = boleto.pagoRealCentimos?.let { Dinero(it) },
                eliminado = boleto.eliminado, editado = boleto.editado,
                moneda = boleto.moneda, creado = LocalDateTime.parse(boleto.creado), nota = boleto.nota,
            )
            exigir(deDominio.validar().isEmpty())
        }

        val correcciones = lista("correcciones", requerida = version >= 6).map {
            val fecha = textoOpcional(it, "fecha", "", 60)
            if (fecha.isNotEmpty()) {
                val parsed = try { LocalDateTime.parse(fecha) } catch (e: Exception) { invalido() }
                exigir(parsed.year in 1900..2200)
            } else {
                exigir(version < 6)
            }
            CorreccionE(
                0, id(it, "boletoId"), texto(it, "campo", 100).also { campo -> exigir(campo.isNotBlank()) },
                texto(it, "valorAnterior"), texto(it, "motivo").also { motivo -> exigir(motivo.isNotBlank()) },
                fecha,
            )
        }
        exigir(correcciones.all { it.boletoId in boletoPorId })

        return RespaldoLeido(
            eventos, boletos, selecciones, correcciones, cuentas, monedas, movimientos, fichas, vinculos,
        )
    }
}

class AccesoLocal(context: Context) : Acceso, Preferencias {
    private val p = context.getSharedPreferences("acceso", Context.MODE_PRIVATE)

    private fun hash(valor: String, sal: ByteArray): String {
        val spec = PBEKeySpec(valor.toCharArray(), sal, 120_000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
    private fun coincide(nombre: String, valor: String): Boolean {
        val sal = Base64.decode(p.getString("sal", null) ?: return false, Base64.NO_WRAP)
        return MessageDigest.isEqual(hash(valor, sal).toByteArray(), p.getString(nombre, "")!!.toByteArray())
    }

    override fun hayPin() = p.contains("pin") || p.contains("usuario")
    override suspend fun crear(pin: String): String = withContext(Dispatchers.Default) {
        val azar = SecureRandom()
        val sal = ByteArray(16).also { azar.nextBytes(it) }
        val letras = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val codigo = (1..12).map { letras[azar.nextInt(letras.length)] }.joinToString("")
        p.edit().putBoolean("pin", true).putString("sal", Base64.encodeToString(sal, Base64.NO_WRAP))
            .putString("clave", hash(pin, sal)).putString("codigo", hash(codigo, sal))
            .putInt("fallos", 0).putLong("hasta", 0L).commit()
        codigo
    }
    override suspend fun verificar(clave: String) = withContext(Dispatchers.Default) { coincide("clave", clave) }
    override suspend fun codigoValido(codigo: String) =
        withContext(Dispatchers.Default) { coincide("codigo", codigo.trim().uppercase()) }
    override fun fallos() = p.getInt("fallos", 0)
    override fun bloqueadoHasta() = p.getLong("hasta", 0L)
    override fun guardarIntentos(fallos: Int, hasta: Long) { p.edit().putInt("fallos", fallos).putLong("hasta", hasta).commit() }
    override fun color() = p.getInt("color", 0)
    override fun guardarColor(color: Int) { p.edit().putInt("color", color).apply() }
    override fun verGrafico() = p.getBoolean("grafico", false)
    override fun guardarVerGrafico(ver: Boolean) { p.edit().putBoolean("grafico", ver).apply() }
    override fun diasGrafico() = p.getInt("graficoDias", 0)
    override fun guardarDiasGrafico(dias: Int) { p.edit().putInt("graficoDias", dias).apply() }
    override fun cuentaInicio() = p.getLong("inicio", 0L)
    override fun monedaInicio() = p.getString("moneda", "").orEmpty()
    override fun elegirInicio(cuentaId: Long, moneda: String) {
        p.edit().putLong("inicio", cuentaId).putString("moneda", moneda).apply()
    }
    override fun diasSinRespaldo(): Long? = p.getLong("respaldo", 0L).takeIf { it > 0 }
        ?.let { (System.currentTimeMillis() - it) / 86_400_000 }
    override fun respaldado() { p.edit().putLong("respaldo", System.currentTimeMillis()).apply() }
    override fun ultimoAvisoRespaldo() = p.getLong("avisoRespaldo", 0L)
    override fun guardarAvisoRespaldo(dia: Long) { p.edit().putLong("avisoRespaldo", dia).apply() }
}

/** Fase 4: resultados, venta, pago real, editado y correcciones, sin perder datos. */
private val MIGRACION_5_6 = object : Migration(5, 6) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE boleto ADD COLUMN ventaCentimos INTEGER")
        connection.execSQL("ALTER TABLE boleto ADD COLUMN pagoRealCentimos INTEGER")
        connection.execSQL("ALTER TABLE boleto ADD COLUMN editado INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE seleccion ADD COLUMN resultado TEXT NOT NULL DEFAULT 'PENDIENTE'")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS correccion (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, boletoId INTEGER NOT NULL, " +
                "campo TEXT NOT NULL, valorAnterior TEXT NOT NULL, motivo TEXT NOT NULL, fecha TEXT NOT NULL)"
        )
    }
}

object Proveedor {
    @Volatile private var db: BetDb? = null
    fun repositorio(context: Context): RepositorioRoom = RepositorioRoom(
        synchronized(this) {
            db ?: Room.databaseBuilder<BetDb>(context.applicationContext, "bet.db")
                .setDriver(AndroidSQLiteDriver())
                .addMigrations(MIGRACION_5_6)
                .build().also { db = it }
        }.dao()
    )
}
