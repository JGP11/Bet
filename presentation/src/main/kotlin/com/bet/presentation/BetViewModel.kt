package com.bet.presentation

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bet.domain.*
import kotlinx.coroutines.launch

private const val PAGINA = 30

class BetViewModel(val casos: Casos) : ViewModel() {
    var abierto by mutableStateOf(false)
    var aviso by mutableStateOf<String?>(null)
    var cuentas by mutableStateOf(listOf<ResumenCuenta>()); private set
    var historial by mutableStateOf(listOf<Movimiento>()); private set
    var filtro by mutableStateOf<Movimiento.Tipo?>(null); private set
    var dias by mutableStateOf(casos.diasSinRespaldo()); private set
    var cuentaAbierta by mutableStateOf(0L); private set
    private var cuentaHistorial = 0L
    private var limite = PAGINA

    init { hacer {} }

    fun abrirCuenta(id: Long) { cuentaAbierta = id }

    fun verHistorial(cuentaId: Long, tipo: Movimiento.Tipo?) {
        cuentaHistorial = cuentaId; filtro = tipo; limite = PAGINA; historial = emptyList()
        hacer {}
    }

    fun cargarMas() {
        if (historial.size >= limite) { limite += PAGINA; hacer {} }
    }

    /** Ejecuta, recarga y muestra el error si lo hay. */
    fun hacer(alTerminar: () -> Unit = {}, accion: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                accion()
                cuentas = casos.verCuentas()
                if (cuentaHistorial != 0L) historial = casos.verHistorial(cuentaHistorial, filtro, limite)
                dias = casos.diasSinRespaldo()
                alTerminar()
            } catch (e: Exception) {
                aviso = e.message ?: "No se pudo completar"
            }
        }
    }

    fun avisarSiNegativo(negativo: Boolean) {
        if (negativo) aviso = "La cuenta quedó en negativo: revisa si falta un depósito"
    }
}
