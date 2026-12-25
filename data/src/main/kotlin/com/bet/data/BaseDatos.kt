package com.bet.data

import androidx.room3.*

@Entity(tableName = "cuenta")
data class CuentaE(@PrimaryKey(autoGenerate = true) val id: Long, val nombre: String, val moneda: String)

@Entity(tableName = "movimiento")
data class MovimientoE(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val cuentaId: Long, val tipo: String, val centimos: Long, val fecha: String,
    @ColumnInfo(defaultValue = "''") val nota: String,
)

data class SumaE(val cuentaId: Long, val tipo: String, val total: Long)

@Dao
interface BetDao {
    @Query("SELECT * FROM cuenta ORDER BY nombre") suspend fun cuentas(): List<CuentaE>
    @Query("SELECT * FROM movimiento ORDER BY fecha DESC, id DESC") suspend fun movimientos(): List<MovimientoE>
    @Query("SELECT * FROM movimiento WHERE cuentaId = :cuentaId AND (:tipo IS NULL OR tipo = :tipo) ORDER BY fecha DESC, id DESC LIMIT :limite OFFSET :desde")
    suspend fun pagina(cuentaId: Long, tipo: String?, limite: Int, desde: Int): List<MovimientoE>
    @Query("SELECT COUNT(*) FROM movimiento WHERE cuentaId = :cuentaId AND (:tipo IS NULL OR tipo = :tipo)")
    suspend fun contar(cuentaId: Long, tipo: String?): Int
    @Query("SELECT * FROM movimiento WHERE id = :id") suspend fun porId(id: Long): MovimientoE?
    @Query("SELECT cuentaId, tipo, SUM(centimos) AS total FROM movimiento GROUP BY cuentaId, tipo")
    suspend fun sumas(): List<SumaE>
    @Insert suspend fun insertar(c: CuentaE)
    @Insert suspend fun insertar(m: MovimientoE)
    @Update suspend fun actualizar(c: CuentaE)
    @Update suspend fun actualizar(m: MovimientoE)
    @Delete suspend fun borrar(c: CuentaE)
    @Delete suspend fun borrar(m: MovimientoE)
    @Query("DELETE FROM cuenta") suspend fun vaciarCuentas()
    @Query("DELETE FROM movimiento") suspend fun vaciarMovimientos()

    @Transaction
    suspend fun reemplazar(cuentas: List<CuentaE>, movimientos: List<MovimientoE>) {
        vaciarMovimientos()
        vaciarCuentas()
        cuentas.forEach { insertar(it) }
        movimientos.forEach { insertar(it) }
    }
}

@Database(entities = [CuentaE::class, MovimientoE::class], version = 2, exportSchema = false)
abstract class BetDb : RoomDatabase() {
    abstract fun dao(): BetDao
}

