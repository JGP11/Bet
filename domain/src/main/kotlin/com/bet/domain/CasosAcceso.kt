package com.bet.domain

const val LARGO_PIN = 4
private const val INTENTOS = 5
private const val ESPERA_MS = 30_000L

fun validarUsuario(usuario: String): String {
    val limpio = usuario.trim()
    require(limpio.length in 1..20) { "Escribe un usuario de hasta 20 letras" }
    return limpio
}

class CrearAcceso(private val acceso: Acceso) {
    suspend operator fun invoke(usuario: String, pin: String, repetido: String): String {
        require(pin.length == LARGO_PIN && pin.all { it.isDigit() }) { "El PIN son $LARGO_PIN números" }
        require(pin == repetido) { "Los PIN no coinciden" }
        return acceso.crear(validarUsuario(usuario), pin)
    }
}

/** Tras 5 fallos seguidos hay que esperar 30 segundos. */
class Entrar(private val acceso: Acceso, private val ahora: () -> Long = System::currentTimeMillis) {
    suspend operator fun invoke(pin: String) {
        val falta = acceso.bloqueadoHasta() - ahora()
        require(falta <= 0) { "Espera ${(falta + 999) / 1000} segundos" }
        if (acceso.verificar(pin)) return acceso.guardarIntentos(0, 0)
        val fallos = acceso.fallos() + 1
        val bloquear = fallos >= INTENTOS
        acceso.guardarIntentos(if (bloquear) 0 else fallos, if (bloquear) ahora() + ESPERA_MS else 0)
        throw IllegalArgumentException(if (bloquear) "Demasiados intentos. Espera 30 segundos" else "PIN incorrecto")
    }
}

class ValidarCodigo(private val acceso: Acceso) {
    suspend operator fun invoke(codigo: String) = require(acceso.codigoValido(codigo)) { "Código incorrecto" }
}

class Casos(private val repo: Repositorio, private val acceso: Acceso, private val prefs: Preferencias) {
    val verCuentas = VerCuentas(repo, prefs)
    val verHistorial = VerHistorial(repo)
    val guardarCuenta = GuardarCuenta(repo)
    val borrarCuenta = BorrarCuenta(repo)
    val guardarMovimiento = GuardarMovimiento(repo)
    val borrarMovimiento = BorrarMovimiento(repo)
    val crearAcceso = CrearAcceso(acceso)
    val entrar = Entrar(acceso)
    val validarCodigo = ValidarCodigo(acceso)

    fun usuario() = acceso.usuario()
    fun elegirCuentaInicio(id: Long) = prefs.elegirCuentaInicio(id)
    fun diasSinRespaldo() = acceso.diasSinRespaldo()
    suspend fun exportar() = repo.exportar()
    fun respaldoGuardado() = acceso.respaldado()
    suspend fun restaurar(texto: String) = repo.importar(texto)
}
