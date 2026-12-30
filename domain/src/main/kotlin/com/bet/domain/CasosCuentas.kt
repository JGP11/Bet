package com.bet.domain

import java.time.LocalDateTime

data class Billetera(val moneda: String, val saldo: Dinero, val ultimos: List<Movimiento>, val enInicio: Boolean)
data class ResumenCuenta(val cuenta: Cuenta, val billeteras: List<Billetera>, val enInicio: Boolean)
data class Pagina<T>(val items: List<T>, val numero: Int, val total: Int)

private fun paginas(cantidad: Int, tamano: Int) = maxOf(1, (cantidad + tamano - 1) / tamano)

fun <T> paginar(lista: List<T>, numero: Int, tamano: Int): Pagina<T> {
    val total = paginas(lista.size, tamano)
    val n = numero.coerceIn(1, total)
    return Pagina(lista.drop((n - 1) * tamano).take(tamano), n, total)
}

fun codigoMoneda(texto: String) = texto.trim().uppercase().take(5)

/** La cuenta de Inicio va primero; si la elegida no existe, la primera creada. */
class VerCuentas(private val repo: Repositorio, private val prefs: Preferencias) {
    suspend operator fun invoke(): List<ResumenCuenta> {
        val cuentas = repo.cuentas()
        val totales = repo.totales()
        val boletos = repo.boletos()
        val inicio = cuentas.firstOrNull { it.id == prefs.cuentaInicio() } ?: cuentas.minByOrNull { it.id }
        val moneda = prefs.monedaInicio().takeIf { inicio != null && it in inicio.monedas }
            ?: inicio?.monedas?.firstOrNull()
        return cuentas.sortedBy { it.id != inicio?.id }.map { c ->
            val billeteras = c.monedas.map { m ->
                Billetera(m, saldo(c.id, totales, boletos, m), repo.movimientos(c.id, m, null, 3, 0),
                    c.id == inicio?.id && m == moneda)
            }
            ResumenCuenta(c, billeteras, c.id == inicio?.id)
        }
    }
}

class VerHistorial(private val repo: Repositorio) {
    suspend operator fun invoke(cuentaId: Long, moneda: String, tipo: Movimiento.Tipo?, pagina: Int, tamano: Int = 6): Pagina<Movimiento> {
        val total = paginas(repo.contar(cuentaId, moneda, tipo), tamano)
        val n = pagina.coerceIn(1, total)
        return Pagina(repo.movimientos(cuentaId, moneda, tipo, tamano, (n - 1) * tamano), n, total)
    }
}

class GuardarCuenta(private val repo: Repositorio) {
    suspend operator fun invoke(cuenta: Cuenta) {
        val limpia = cuenta.copy(
            nombre = cuenta.nombre.trim(),
            monedas = cuenta.monedas.map(::codigoMoneda).filter { it.isNotEmpty() }.distinct(),
        )
        require(limpia.nombre.isNotEmpty() && limpia.monedas.isNotEmpty()) { "Faltan datos" }
        repo.guardar(limpia)
    }
}

class AgregarMoneda(private val repo: Repositorio) {
    suspend operator fun invoke(cuenta: Cuenta, moneda: String) {
        val codigo = codigoMoneda(moneda)
        require(codigo.isNotEmpty()) { "Escribe la moneda" }
        require(codigo !in cuenta.monedas) { "La cuenta ya tiene esa moneda" }
        repo.guardar(cuenta.copy(monedas = cuenta.monedas + codigo))
    }
}

class QuitarMoneda(private val repo: Repositorio) {
    suspend operator fun invoke(cuenta: Cuenta, moneda: String) {
        require(cuenta.monedas.size > 1) { "La cuenta necesita al menos una moneda" }
        require(repo.totales().none { it.cuentaId == cuenta.id && it.moneda == moneda } &&
            repo.boletos().none { it.cuentaId == cuenta.id && it.moneda == moneda }) { "La moneda tiene movimientos o apuestas" }
        repo.guardar(cuenta.copy(monedas = cuenta.monedas - moneda))
    }
}

class BorrarCuenta(private val repo: Repositorio) {
    suspend operator fun invoke(cuenta: Cuenta) {
        require(repo.totales().none { it.cuentaId == cuenta.id } && repo.boletos().none { it.cuentaId == cuenta.id }) {
            "La cuenta tiene movimientos o apuestas"
        }
        repo.borrar(cuenta)
    }
}

/** Devuelve true si la billetera queda en negativo tras editar o borrar. */
class GuardarMovimiento(private val repo: Repositorio) {
    suspend operator fun invoke(movimiento: Movimiento): Boolean {
        require(movimiento.monto.centimos > 0) { "Monto no válido" }
        // El movimiento anterior se anula sumando su contrario.
        val anulado = if (movimiento.id == 0L) null else repo.movimiento(movimiento.id)?.let {
            it.copy(tipo = if (it.tipo == Movimiento.Tipo.DEPOSITO) Movimiento.Tipo.RETIRO else Movimiento.Tipo.DEPOSITO)
        }
        val despues = saldo(movimiento.cuentaId, repo.totales() + listOfNotNull(anulado) + movimiento,
            repo.boletos(), movimiento.moneda)
        val retiroNuevo = movimiento.id == 0L && movimiento.tipo == Movimiento.Tipo.RETIRO
        require(!retiroNuevo || despues.centimos >= 0) { "No puedes retirar más que el saldo" }
        repo.guardar(movimiento.copy(nota = movimiento.nota.trim(), fecha = movimiento.fecha ?: LocalDateTime.now()))
        return despues.centimos < 0
    }
}

class BorrarMovimiento(private val repo: Repositorio) {
    suspend operator fun invoke(movimiento: Movimiento): Boolean {
        repo.borrar(movimiento)
        return saldo(movimiento.cuentaId, repo.totales(), repo.boletos(), movimiento.moneda).centimos < 0
    }
}
