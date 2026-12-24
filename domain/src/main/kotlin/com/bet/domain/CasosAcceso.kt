package com.bet.domain

class CrearClave(private val acceso: Acceso) {
    suspend operator fun invoke(clave: String, repetida: String): String {
        require(clave.length >= 4) { "La clave necesita al menos 4 caracteres" }
        require(clave == repetida) { "Las claves no coinciden" }
        return acceso.crear(clave)
    }
}

class Entrar(private val acceso: Acceso) {
    suspend operator fun invoke(clave: String) = require(acceso.verificar(clave)) { "Clave incorrecta" }
}

class ValidarCodigo(private val acceso: Acceso) {
    suspend operator fun invoke(codigo: String) = require(acceso.codigoValido(codigo)) { "Código incorrecto" }
}

class Casos(private val repo: Repositorio, private val acceso: Acceso) {
    val verCuentas = VerCuentas(repo)
    val verHistorial = VerHistorial(repo)
    val guardarCuenta = GuardarCuenta(repo)
    val borrarCuenta = BorrarCuenta(repo)
    val guardarMovimiento = GuardarMovimiento(repo)
    val borrarMovimiento = BorrarMovimiento(repo)
    val crearClave = CrearClave(acceso)
    val entrar = Entrar(acceso)
    val validarCodigo = ValidarCodigo(acceso)

    fun hayClave() = acceso.hayClave()
    fun diasSinRespaldo() = acceso.diasSinRespaldo()
    suspend fun exportar() = repo.exportar()
    fun respaldoGuardado() = acceso.respaldado()
    suspend fun restaurar(texto: String) = repo.importar(texto)
}
