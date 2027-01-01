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
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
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

    /** Se lee todo antes de tocar la base: un archivo malo no borra nada. */
    override suspend fun importar(texto: String) {
        val o = JSONObject(texto)
        require(o.getInt("version") in 1..6) { "Respaldo de otra versión" }
        fun lista(n: String) = o.getJSONArray(n).let { a -> List(a.length()) { a.getJSONObject(it) } }
        val cuentas = lista("cuentas").map { CuentaE(it.getLong("id"), it.getString("nombre")) }
        // Antes de la versión 4 cada cuenta tenía una sola moneda.
        val anterior = if (o.has("monedas")) emptyMap() else
            lista("cuentas").associate { it.getLong("id") to it.getString("moneda") }
        val monedas = if (o.has("monedas")) lista("monedas").map { MonedaE(it.getLong("cuentaId"), it.getString("codigo")) }
            else anterior.map { MonedaE(it.key, it.value) }
        val movimientos = lista("movimientos").map {
            Movimiento.Tipo.valueOf(it.getString("tipo"))
            LocalDateTime.parse(it.getString("fecha"))
            val cuentaId = it.getLong("cuentaId")
            MovimientoE(it.getLong("id"), cuentaId, it.getString("tipo"), it.getLong("centimos"), it.getString("fecha"),
                it.optString("nota"), it.optString("moneda", anterior[cuentaId].orEmpty()))
        }
        val fichas = (if (o.has("fichas")) lista("fichas") else emptyList())
            .filter { it.getString("lista") != "CASA" }.map {
            Lista.valueOf(it.getString("lista"))
            FichaE(it.getLong("id"), it.getString("lista"), it.getString("nombre"), it.getLong("deporteId"),
                it.getString("tipoEvento"), it.getBoolean("usaLinea"), it.getBoolean("esDeJugador"), it.getBoolean("oculto"))
        }
        val vinculos = (if (o.has("vinculos")) lista("vinculos") else emptyList()).map {
            FichaCompeticionE(it.getLong("fichaId"), it.getLong("competicionId"))
        }
        fun opcional(n: String) = if (o.has(n)) lista(n) else emptyList()
        val eventos = opcional("eventos").map {
            EventoE(it.getLong("id"), it.getLong("competicionId"), it.getString("fecha"), it.getString("nombre"),
                it.getLong("localId"), it.getLong("visitanteId"))
        }
        fun centimosOpcionales(o: JSONObject, nombre: String) =
            if (o.has(nombre) && !o.isNull(nombre)) o.getLong(nombre) else null
        val boletos = opcional("boletos").map {
            BoletoE(it.getLong("id"), it.getLong("cuentaId"), it.getString("moneda"), it.getLong("centimos"), it.getString("cuota"),
                it.getBoolean("gratis"), it.getString("creado"), it.getString("nota"), it.getBoolean("eliminado"),
                centimosOpcionales(it, "ventaCentimos"), centimosOpcionales(it, "pagoRealCentimos"),
                it.optBoolean("editado"))
        }
        val selecciones = opcional("selecciones").map {
            val resultado = it.optString("resultado", "PENDIENTE")
            require(Resultado.entries.any { r -> r.name == resultado }) { "Respaldo con resultado no válido" }
            SeleccionE(it.getLong("boletoId"), it.getLong("id"), it.getLong("eventoId"), it.getLong("mercadoId"),
                it.getBoolean("usaLinea"), it.getBoolean("esDeJugador"), it.getString("objetivo"), it.getString("ids"),
                it.getString("cuota"), it.getString("linea"), it.getBoolean("enVivo"), resultado)
        }
        val correcciones = opcional("correcciones").map {
            CorreccionE(0, it.getLong("boletoId"), it.getString("campo"), it.getString("valorAnterior"),
                it.getString("motivo"), it.optString("fecha"))
        }
        dao.reemplazarApuestas(eventos, boletos, selecciones, correcciones)
        dao.reemplazar(cuentas, monedas, movimientos, fichas, vinculos)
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
