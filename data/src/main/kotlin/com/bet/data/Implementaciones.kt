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

class RepositorioRoom(private val dao: BetDao) : Repositorio {
    private fun Cuenta.e() = CuentaE(id, nombre, moneda)
    private fun Movimiento.e() =
        MovimientoE(id, cuentaId, tipo.name, monto.centimos, (fecha ?: LocalDateTime.now()).toString(), nota)

    override suspend fun cuentas() = dao.cuentas().map { Cuenta(it.id, it.nombre, it.moneda) }
    private fun MovimientoE.dominio() =
        Movimiento(cuentaId, Movimiento.Tipo.valueOf(tipo), Dinero(centimos), id, LocalDateTime.parse(fecha), nota)

    override suspend fun movimientos() = dao.movimientos().map { it.dominio() }
    override suspend fun movimientos(cuentaId: Long, tipo: Movimiento.Tipo?, limite: Int, desde: Int) =
        dao.pagina(cuentaId, tipo?.name, limite, desde).map { it.dominio() }
    override suspend fun contar(cuentaId: Long, tipo: Movimiento.Tipo?) = dao.contar(cuentaId, tipo?.name)
    override suspend fun movimiento(id: Long) = dao.porId(id)?.dominio()
    override suspend fun totales() = dao.sumas().map {
        Movimiento(it.cuentaId, Movimiento.Tipo.valueOf(it.tipo), Dinero(it.total))
    }
    override suspend fun guardar(cuenta: Cuenta) = if (cuenta.id == 0L) dao.insertar(cuenta.e()) else dao.actualizar(cuenta.e())
    override suspend fun borrar(cuenta: Cuenta) = dao.borrar(cuenta.e())
    override suspend fun guardar(movimiento: Movimiento) =
        if (movimiento.id == 0L) dao.insertar(movimiento.e()) else dao.actualizar(movimiento.e())
    override suspend fun borrar(movimiento: Movimiento) = dao.borrar(movimiento.e())

    override suspend fun exportar(): String = JSONObject()
        .put("version", 2)
        .put("cuentas", JSONArray(dao.cuentas().map {
            JSONObject().put("id", it.id).put("nombre", it.nombre).put("moneda", it.moneda)
        }))
        .put("movimientos", JSONArray(dao.movimientos().map {
            JSONObject().put("id", it.id).put("cuentaId", it.cuentaId).put("tipo", it.tipo)
                .put("centimos", it.centimos).put("fecha", it.fecha).put("nota", it.nota)
        }))
        .toString()

    /** Se lee todo antes de tocar la base: un archivo malo no borra nada. */
    override suspend fun importar(texto: String) {
        val o = JSONObject(texto)
        require(o.getInt("version") in 1..2) { "Respaldo de otra versión" }
        fun lista(n: String) = o.getJSONArray(n).let { a -> List(a.length()) { a.getJSONObject(it) } }
        val cuentas = lista("cuentas").map { CuentaE(it.getLong("id"), it.getString("nombre"), it.getString("moneda")) }
        val movimientos = lista("movimientos").map {
            Movimiento.Tipo.valueOf(it.getString("tipo"))
            LocalDateTime.parse(it.getString("fecha"))
            MovimientoE(it.getLong("id"), it.getLong("cuentaId"), it.getString("tipo"), it.getLong("centimos"), it.getString("fecha"), it.optString("nota"))
        }
        dao.reemplazar(cuentas, movimientos)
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

    override fun usuario(): String? = p.getString("usuario", null)
    override suspend fun crear(usuario: String, pin: String): String = withContext(Dispatchers.Default) {
        val azar = SecureRandom()
        val sal = ByteArray(16).also { azar.nextBytes(it) }
        val letras = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val codigo = (1..12).map { letras[azar.nextInt(letras.length)] }.joinToString("")
        p.edit().putString("usuario", usuario).putString("sal", Base64.encodeToString(sal, Base64.NO_WRAP))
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
    override fun elegirCuentaInicio(id: Long) { p.edit().putLong("inicio", id).apply() }
    override fun diasSinRespaldo(): Long? = p.getLong("respaldo", 0L).takeIf { it > 0 }
        ?.let { (System.currentTimeMillis() - it) / 86_400_000 }
    override fun respaldado() { p.edit().putLong("respaldo", System.currentTimeMillis()).apply() }
}

object Proveedor {
    @Volatile private var db: BetDb? = null
    fun repositorio(context: Context): Repositorio = RepositorioRoom(
        synchronized(this) {
            db ?: Room.databaseBuilder<BetDb>(context.applicationContext, "bet.db")
                .setDriver(AndroidSQLiteDriver()).build().also { db = it }
        }.dao()
    )
}
