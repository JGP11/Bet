package com.bet.data

import androidx.room3.*

@Entity(tableName = "cuenta")
data class CuentaE(@PrimaryKey(autoGenerate = true) val id: Long, val nombre: String)

@Entity(tableName = "moneda", primaryKeys = ["cuentaId", "codigo"])
data class MonedaE(val cuentaId: Long, val codigo: String)

@Entity(tableName = "movimiento")
data class MovimientoE(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val cuentaId: Long, val tipo: String, val centimos: Long, val fecha: String,
    val nota: String, val moneda: String,
)

data class SumaE(val cuentaId: Long, val moneda: String, val tipo: String, val total: Long)

@Entity(tableName = "ficha")
data class FichaE(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val lista: String, val nombre: String, val deporteId: Long, val tipoEvento: String,
    val usaLinea: Boolean, val esDeJugador: Boolean, val oculto: Boolean,
)

@Entity(tableName = "ficha_competicion", primaryKeys = ["fichaId", "competicionId"])
data class FichaCompeticionE(val fichaId: Long, val competicionId: Long)

@Entity(tableName = "evento")
data class EventoE(
    @PrimaryKey val id: Long, val competicionId: Long, val fecha: String,
    val nombre: String, val localId: Long, val visitanteId: Long,
)

@Entity(tableName = "boleto")
data class BoletoE(
    @PrimaryKey val id: Long, val cuentaId: Long, val moneda: String, val centimos: Long, val cuota: String,
    val gratis: Boolean, val creado: String, val nota: String, val eliminado: Boolean,
    // Fase 4: venta, pago real y marca de editado. Nulos si no aplica.
    val ventaCentimos: Long? = null, val pagoRealCentimos: Long? = null,
    @ColumnInfo(defaultValue = "0") val editado: Boolean = false,
)

@Entity(tableName = "seleccion", primaryKeys = ["boletoId", "id"])
data class SeleccionE(
    val boletoId: Long, val id: Long, val eventoId: Long, val mercadoId: Long,
    val usaLinea: Boolean, val esDeJugador: Boolean, val objetivo: String, val ids: String,
    val cuota: String, val linea: String, val enVivo: Boolean,
    @ColumnInfo(defaultValue = "'PENDIENTE'") val resultado: String = "PENDIENTE",
)

/** Historial de Corregir: valor anterior y motivo, con fecha. */
@Entity(tableName = "correccion")
data class CorreccionE(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val boletoId: Long, val campo: String, val valorAnterior: String,
    val motivo: String, val fecha: String,
)

@Dao
interface BetDao {
    @Query("SELECT * FROM evento") suspend fun eventos(): List<EventoE>
    @Query("SELECT * FROM boleto") suspend fun boletos(): List<BoletoE>
    @Query("SELECT * FROM seleccion ORDER BY id") suspend fun selecciones(): List<SeleccionE>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun poner(e: EventoE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun poner(b: BoletoE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun poner(s: SeleccionE)
    @Query("DELETE FROM seleccion WHERE boletoId = :id") suspend fun quitarSelecciones(id: Long)
    @Insert suspend fun poner(c: CorreccionE)
    @Query("SELECT * FROM correccion ORDER BY id") suspend fun correcciones(): List<CorreccionE>
    @Query("DELETE FROM correccion") suspend fun vaciarCorrecciones()
    @Query("DELETE FROM correccion WHERE boletoId = :id") suspend fun quitarCorrecciones(id: Long)
    @Query("DELETE FROM boleto WHERE id = :id") suspend fun quitarBoleto(id: Long)

    /** Borrado definitivo desde la papelera: boleto, selecciones y correcciones. */
    @Transaction
    suspend fun eliminarDefinitivo(id: Long) {
        quitarSelecciones(id); quitarCorrecciones(id); quitarBoleto(id)
    }
    @Query("DELETE FROM evento") suspend fun vaciarEventos()
    @Query("DELETE FROM boleto") suspend fun vaciarBoletos()
    @Query("DELETE FROM seleccion") suspend fun vaciarSelecciones()

    @Transaction
    suspend fun guardarApuesta(boleto: BoletoE, selecciones: List<SeleccionE>, eventos: List<EventoE>) {
        eventos.forEach { poner(it) }
        poner(boleto)
        quitarSelecciones(boleto.id)
        selecciones.forEach { poner(it) }
    }

    @Query("SELECT * FROM ficha") suspend fun fichas(): List<FichaE>
    @Query("SELECT * FROM ficha_competicion") suspend fun vinculos(): List<FichaCompeticionE>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun poner(f: FichaE): Long
    @Insert suspend fun vincular(v: FichaCompeticionE)
    @Query("DELETE FROM ficha WHERE id = :id") suspend fun borrarFicha(id: Long)
    @Query("DELETE FROM ficha_competicion WHERE fichaId = :id") suspend fun desvincular(id: Long)
    @Query("DELETE FROM ficha") suspend fun vaciarFichas()
    @Query("DELETE FROM ficha_competicion") suspend fun vaciarVinculos()

    @Transaction
    suspend fun guardarCuenta(c: CuentaE, codigos: List<String>) {
        val id = if (c.id == 0L) insertar(c) else { actualizar(c); c.id }
        quitarMonedas(id)
        codigos.forEach { insertar(MonedaE(id, it)) }
    }

    @Transaction
    suspend fun borrarCuenta(c: CuentaE) {
        quitarMonedas(c.id)
        borrar(c)
    }

    @Transaction
    suspend fun aplicar(guardar: List<Pair<FichaE, Set<Long>>>, borrar: List<Long>) {
        borrar.forEach { desvincular(it); borrarFicha(it) }
        guardar.forEach { (ficha, competiciones) ->
            val id = poner(ficha)
            desvincular(id)
            competiciones.forEach { vincular(FichaCompeticionE(id, it)) }
        }
    }

    @Query("SELECT * FROM cuenta ORDER BY nombre") suspend fun cuentas(): List<CuentaE>
    @Query("SELECT * FROM movimiento ORDER BY fecha DESC, id DESC") suspend fun movimientos(): List<MovimientoE>
    @Query("SELECT * FROM movimiento WHERE cuentaId = :cuentaId AND moneda = :moneda AND (:tipo IS NULL OR tipo = :tipo) ORDER BY fecha DESC, id DESC LIMIT :limite OFFSET :desde")
    suspend fun pagina(cuentaId: Long, moneda: String, tipo: String?, limite: Int, desde: Int): List<MovimientoE>
    @Query("SELECT COUNT(*) FROM movimiento WHERE cuentaId = :cuentaId AND moneda = :moneda AND (:tipo IS NULL OR tipo = :tipo)")
    suspend fun contar(cuentaId: Long, moneda: String, tipo: String?): Int
    @Query("SELECT * FROM moneda ORDER BY rowid") suspend fun monedas(): List<MonedaE>
    @Insert suspend fun insertar(m: MonedaE)
    @Query("DELETE FROM moneda WHERE cuentaId = :cuentaId") suspend fun quitarMonedas(cuentaId: Long)
    @Query("DELETE FROM moneda") suspend fun vaciarMonedas()
    @Query("SELECT * FROM movimiento WHERE id = :id") suspend fun porId(id: Long): MovimientoE?
    @Query("SELECT cuentaId, moneda, tipo, SUM(centimos) AS total FROM movimiento GROUP BY cuentaId, moneda, tipo")
    suspend fun sumas(): List<SumaE>
    @Insert suspend fun insertar(c: CuentaE): Long
    @Insert suspend fun insertar(m: MovimientoE)
    @Update suspend fun actualizar(c: CuentaE)
    @Update suspend fun actualizar(m: MovimientoE)
    @Delete suspend fun borrar(c: CuentaE)
    @Delete suspend fun borrar(m: MovimientoE)
    @Query("DELETE FROM cuenta") suspend fun vaciarCuentas()
    @Query("DELETE FROM movimiento") suspend fun vaciarMovimientos()

    /**
     * Restaurar un respaldo es todo o nada: una sola transacción para
     * apuestas, cuentas, catálogo y movimientos. Si algo falla al insertar,
     * Room revierte y los datos actuales quedan intactos.
     */
    @Transaction
    suspend fun reemplazarTodo(
        eventos: List<EventoE>, boletos: List<BoletoE>, selecciones: List<SeleccionE>,
        correcciones: List<CorreccionE>, cuentas: List<CuentaE>, monedas: List<MonedaE>,
        movimientos: List<MovimientoE>, fichas: List<FichaE>, vinculos: List<FichaCompeticionE>,
    ) {
        vaciarCorrecciones(); vaciarEventos(); vaciarBoletos(); vaciarSelecciones()
        vaciarVinculos(); vaciarFichas(); vaciarMovimientos(); vaciarCuentas(); vaciarMonedas()

        cuentas.forEach { insertar(it) }
        monedas.forEach { insertar(it) }
        movimientos.forEach { insertar(it) }
        fichas.forEach { poner(it) }
        vinculos.forEach { vincular(it) }
        eventos.forEach { poner(it) }
        boletos.forEach { poner(it) }
        selecciones.forEach { poner(it) }
        correcciones.forEach { poner(it) }
    }
}

@Database(
    entities = [EventoE::class, BoletoE::class, SeleccionE::class, CorreccionE::class, MonedaE::class,
        CuentaE::class, MovimientoE::class, FichaE::class, FichaCompeticionE::class],
    version = 6, exportSchema = false,
)
abstract class BetDb : RoomDatabase() {
    abstract fun dao(): BetDao
}

