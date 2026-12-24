package com.bet.domain

data class ResumenCuenta(val cuenta: Cuenta, val saldo: Dinero, val ultimos: List<Movimiento>)

class VerCuentas(private val repo: Repositorio) {
    suspend operator fun invoke(): List<ResumenCuenta> {
        val todos = repo.movimientos()
        return repo.cuentas().map {
            ResumenCuenta(it, saldo(it.id, todos, emptyList()), repo.movimientos(it.id, null, 5))
        }
    }
}

class VerHistorial(private val repo: Repositorio) {
    suspend operator fun invoke(cuentaId: Long, tipo: Movimiento.Tipo?, limite: Int) =
        repo.movimientos(cuentaId, tipo, limite)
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
        require(repo.movimientos().none { it.cuentaId == cuenta.id }) { "La cuenta tiene movimientos" }
        repo.borrar(cuenta)
    }
}

/** Devuelve true si la cuenta queda en negativo tras editar o borrar. */
class GuardarMovimiento(private val repo: Repositorio) {
    suspend operator fun invoke(movimiento: Movimiento): Boolean {
        require(movimiento.monto.centimos > 0) { "Monto no válido" }
        val otros = repo.movimientos().filter { it.cuentaId == movimiento.cuentaId && (movimiento.id == 0L || it.id != movimiento.id) }
        val despues = saldo(movimiento.cuentaId, otros + movimiento, emptyList())
        val retiroNuevo = movimiento.id == 0L && movimiento.tipo == Movimiento.Tipo.RETIRO
        require(!retiroNuevo || despues.centimos >= 0) { "No puedes retirar más que el saldo" }
        repo.guardar(movimiento.copy(nota = movimiento.nota.trim()))
        return despues.centimos < 0
    }
}

class BorrarMovimiento(private val repo: Repositorio) {
    suspend operator fun invoke(movimiento: Movimiento): Boolean {
        repo.borrar(movimiento)
        return saldo(movimiento.cuentaId, repo.movimientos(), emptyList()).centimos < 0
    }
}
