package com.bet.domain

data class ResumenCuenta(val cuenta: Cuenta, val saldo: Dinero, val ultimos: List<Movimiento>, val enInicio: Boolean)
data class Pagina<T>(val items: List<T>, val numero: Int, val total: Int)

private fun paginas(cantidad: Int, tamano: Int) = maxOf(1, (cantidad + tamano - 1) / tamano)

fun <T> paginar(lista: List<T>, numero: Int, tamano: Int): Pagina<T> {
    val total = paginas(lista.size, tamano)
    val n = numero.coerceIn(1, total)
    return Pagina(lista.drop((n - 1) * tamano).take(tamano), n, total)
}

/** La de Inicio va primero; si no se eligió o ya no existe, la primera creada. */
class VerCuentas(private val repo: Repositorio, private val prefs: Preferencias) {
    suspend operator fun invoke(): List<ResumenCuenta> {
        val cuentas = repo.cuentas()
        val totales = repo.totales()
        val inicio = cuentas.firstOrNull { it.id == prefs.cuentaInicio() } ?: cuentas.minByOrNull { it.id }
        return cuentas.sortedBy { it.id != inicio?.id }.map {
            ResumenCuenta(it, saldo(it.id, totales, emptyList()), repo.movimientos(it.id, null, 3, 0), it.id == inicio?.id)
        }
    }
}

class VerHistorial(private val repo: Repositorio) {
    suspend operator fun invoke(cuentaId: Long, tipo: Movimiento.Tipo?, pagina: Int): Pagina<Movimiento> {
        val total = paginas(repo.contar(cuentaId, tipo), 6)
        val n = pagina.coerceIn(1, total)
        return Pagina(repo.movimientos(cuentaId, tipo, 6, (n - 1) * 6), n, total)
    }
}

class GuardarCuenta(private val repo: Repositorio) {
    suspend operator fun invoke(cuenta: Cuenta) {
        val limpia = cuenta.copy(nombre = cuenta.nombre.trim(), moneda = cuenta.moneda.trim().uppercase().take(5))
        require(limpia.nombre.isNotEmpty() && limpia.moneda.isNotEmpty()) { "Faltan datos" }
        repo.guardar(limpia)
    }
}

class BorrarCuenta(private val repo: Repositorio) {
    suspend operator fun invoke(cuenta: Cuenta) {
        require(repo.totales().none { it.cuentaId == cuenta.id }) { "La cuenta tiene movimientos" }
        repo.borrar(cuenta)
    }
}

/** Devuelve true si la cuenta queda en negativo tras editar o borrar. */
class GuardarMovimiento(private val repo: Repositorio) {
    suspend operator fun invoke(movimiento: Movimiento): Boolean {
        require(movimiento.monto.centimos > 0) { "Monto no válido" }
        // El movimiento anterior se anula sumando su contrario.
        val anulado = if (movimiento.id == 0L) null else repo.movimiento(movimiento.id)?.let {
            it.copy(tipo = if (it.tipo == Movimiento.Tipo.DEPOSITO) Movimiento.Tipo.RETIRO else Movimiento.Tipo.DEPOSITO)
        }
        val despues = saldo(movimiento.cuentaId, repo.totales() + listOfNotNull(anulado) + movimiento, emptyList())
        val retiroNuevo = movimiento.id == 0L && movimiento.tipo == Movimiento.Tipo.RETIRO
        require(!retiroNuevo || despues.centimos >= 0) { "No puedes retirar más que el saldo" }
        repo.guardar(movimiento.copy(nota = movimiento.nota.trim()))
        return despues.centimos < 0
    }
}

class BorrarMovimiento(private val repo: Repositorio) {
    suspend operator fun invoke(movimiento: Movimiento): Boolean {
        repo.borrar(movimiento)
        return saldo(movimiento.cuentaId, repo.totales(), emptyList()).centimos < 0
    }
}
