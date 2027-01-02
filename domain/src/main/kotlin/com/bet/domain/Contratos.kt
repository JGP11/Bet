package com.bet.domain

import java.math.BigDecimal

interface Repositorio {
    suspend fun cuentas(): List<Cuenta>
    suspend fun movimientos(): List<Movimiento>
    suspend fun movimientos(cuentaId: Long, moneda: String, tipo: Movimiento.Tipo?, limite: Int, desde: Int): List<Movimiento>
    suspend fun contar(cuentaId: Long, moneda: String, tipo: Movimiento.Tipo?): Int
    suspend fun movimiento(id: Long): Movimiento?
    /** Una suma por cuenta, moneda y tipo, sin leer cada movimiento. */
    suspend fun totales(): List<Movimiento>
    suspend fun guardar(cuenta: Cuenta)
    suspend fun borrar(cuenta: Cuenta)
    suspend fun guardar(movimiento: Movimiento)
    suspend fun borrar(movimiento: Movimiento)
    suspend fun boletos(): List<Boleto>
    suspend fun eventos(): List<Evento>
    suspend fun guardarApuesta(boleto: Boleto, eventosNuevos: List<Evento>)
    /** Historial de correcciones (Corregir con clave y motivo). */
    suspend fun guardarCorrecciones(correcciones: List<Correccion>) {}
    /** Borrado definitivo desde la papelera, con selecciones y correcciones. */
    suspend fun borrarBoletoDefinitivo(id: Long) {}
    suspend fun exportar(): String
    suspend fun importar(texto: String)
}

interface Acceso {
    fun hayPin(): Boolean
    /** Devuelve el código de recuperación. */
    suspend fun crear(pin: String): String
    suspend fun verificar(pin: String): Boolean
    suspend fun codigoValido(codigo: String): Boolean
    fun fallos(): Int
    fun bloqueadoHasta(): Long
    fun guardarIntentos(fallos: Int, hasta: Long)
    fun diasSinRespaldo(): Long?
    fun respaldado()
}

interface Preferencias {
    fun cuentaInicio(): Long
    fun monedaInicio(): String
    fun elegirInicio(cuentaId: Long, moneda: String)
    /** 0 es el color por defecto. */
    fun color(): Int = 0
    fun guardarColor(color: Int) {}
    fun verGrafico(): Boolean = false
    fun guardarVerGrafico(ver: Boolean) {}
    /** Periodo del gráfico de Inicio: 7, 30 o 0 (todo). */
    fun diasGrafico(): Int = 0
    fun guardarDiasGrafico(dias: Int) {}
    /** Día (epoch day) del último aviso de respaldo; 0 si nunca se avisó. */
    fun ultimoAvisoRespaldo(): Long = 0
    fun guardarAvisoRespaldo(dia: Long) {}
}

/** Acepta "10", "10,5" o "10.50"; null si no es un importe positivo. */
fun leerDinero(texto: String): Dinero? {
    val t = texto.trim().replace(',', '.')
    if (!Regex("\\d{1,12}(\\.\\d{1,2})?").matches(t)) return null
    val centimos = BigDecimal(t).movePointRight(2).longValueExact()
    return if (centimos > 0) Dinero(centimos) else null
}

/** Para mostrar: 1.040,00 */
fun Dinero.texto(): String {
    val partes = BigDecimal.valueOf(centimos, 2).abs().toPlainString().split('.')
    val entero = partes[0].reversed().chunked(3).joinToString(".").reversed()
    return (if (centimos < 0) "-" else "") + entero + "," + partes[1]
}

/** Para rellenar un campo: sin separador de miles. */
fun Dinero.editable(): String = BigDecimal.valueOf(centimos, 2).toPlainString().replace('.', ',')

/** Como leerDinero, pero acepta cero: un retorno o una venta pueden ser 0. */
fun leerDineroOCero(texto: String): Dinero? {
    val t = texto.trim().replace(',', '.')
    if (!Regex("\\d{1,12}(\\.\\d{1,2})?").matches(t)) return null
    return Dinero(BigDecimal(t).movePointRight(2).longValueExact())
}
