package com.bet.data

import androidx.room3.*
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.async.executeSQL

@Entity(tableName = "cuenta")
data class CuentaE(@PrimaryKey(autoGenerate = true) val id: Long, val nombre: String, val moneda: String)

@Entity(tableName = "movimiento")
data class MovimientoE(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val cuentaId: Long, val tipo: String, val centimos: Long, val fecha: String,
    @ColumnInfo(defaultValue = "''") val nota: String,
)

@Dao
interface BetDao {
    @Query("SELECT * FROM cuenta ORDER BY nombre") suspend fun cuentas(): List<CuentaE>
    @Query("SELECT * FROM movimiento ORDER BY fecha DESC, id DESC") suspend fun movimientos(): List<MovimientoE>
    @Query("SELECT * FROM movimiento WHERE cuentaId = :cuentaId AND (:tipo IS NULL OR tipo = :tipo) ORDER BY fecha DESC, id DESC LIMIT :limite")
    suspend fun pagina(cuentaId: Long, tipo: String?, limite: Int): List<MovimientoE>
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

/** Agrega la nota sin borrar nada. */
val DE_1_A_2 = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.executeSQL("ALTER TABLE movimiento ADD COLUMN nota TEXT NOT NULL DEFAULT ''")
    }
}
