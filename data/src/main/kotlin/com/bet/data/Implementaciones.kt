package com.bet.data

import android.content.Context
import android.util.Base64
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.bet.domain.*
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalDateTime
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

    override suspend fun aplicar(guardar: List<Ficha>, borrar: List<Long>) =
        dao.aplicar(guardar.map { it.e() to it.competiciones }, borrar)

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
        .put("version", 4)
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
        require(o.getInt("version") in 1..4) { "Respaldo de otra versión" }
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
    override fun cuentaInicio() = p.getLong("inicio", 0L)
    override fun monedaInicio() = p.getString("moneda", "").orEmpty()
    override fun elegirInicio(cuentaId: Long, moneda: String) {
        p.edit().putLong("inicio", cuentaId).putString("moneda", moneda).apply()
    }
    override fun diasSinRespaldo(): Long? = p.getLong("respaldo", 0L).takeIf { it > 0 }
        ?.let { (System.currentTimeMillis() - it) / 86_400_000 }
    override fun respaldado() { p.edit().putLong("respaldo", System.currentTimeMillis()).apply() }
}

object Proveedor {
    @Volatile private var db: BetDb? = null
    fun repositorio(context: Context): RepositorioRoom = RepositorioRoom(
        synchronized(this) {
            db ?: Room.databaseBuilder<BetDb>(context.applicationContext, "bet.db")
                .setDriver(AndroidSQLiteDriver()).build().also { db = it }
        }.dao()
    )
}
