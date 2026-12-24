package com.bet.presentation

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bet.domain.*
import kotlinx.coroutines.launch

class BetViewModel(val repo: Repositorio, val acceso: Acceso) : ViewModel() {
    var abierto by mutableStateOf(false)
    var cuentas by mutableStateOf(listOf<Cuenta>()); private set
    var movimientos by mutableStateOf(listOf<Movimiento>()); private set
    var aviso by mutableStateOf<String?>(null)
    var dias by mutableStateOf(acceso.diasSinRespaldo()); private set

    init { hacer {} }

    /** Ejecuta, recarga y muestra el error si lo hay. */
    fun hacer(accion: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                accion()
                cuentas = repo.cuentas()
                movimientos = repo.movimientos()
                dias = acceso.diasSinRespaldo()
            } catch (e: Exception) {
                aviso = e.message ?: "No se pudo completar"
            }
        }
    }
}
