package com.bet.presentation

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bet.domain.*
import kotlinx.coroutines.launch

class BetViewModel(val casos: Casos) : ViewModel() {
    var abierto by mutableStateOf(false)
    var aviso by mutableStateOf<String?>(null)
    var cuentas by mutableStateOf(listOf<ResumenCuenta>()); internal set
    var historial by mutableStateOf(Pagina<Movimiento>(emptyList(), 1, 1)); private set
    var filtro by mutableStateOf<Movimiento.Tipo?>(null); private set
    var dias by mutableStateOf(casos.diasSinRespaldo()); private set
    var cuentaAbierta by mutableStateOf(0L); private set
    var monedaAbierta by mutableStateOf("")
    private var cuentaHistorial = 0L
    private var pagina = 1
    private var filas = 30
    var evolucion by mutableStateOf(listOf<Punto>()); internal set
    var color by mutableStateOf(casos.color()); private set
    var verGrafico by mutableStateOf(casos.verGrafico()); internal set
    var diasGrafico by mutableStateOf(casos.diasGrafico()); private set

    fun aplicarColor(c: Int) { color = c; casos.guardarColor(c) }
    fun alternarGrafico() { verGrafico = !verGrafico; casos.guardarVerGrafico(verGrafico) }
    fun elegirDiasGrafico(dias: Int) { diasGrafico = dias; casos.guardarDiasGrafico(dias); hacer {} }
    fun cargarMas() { if (historial.items.size >= filas) { filas += 30; hacer {} } }

    var fichas by mutableStateOf(listOf<Ficha>()); internal set
    var deporteAbierto by mutableStateOf(0L)
    var listaAbierta by mutableStateOf<Lista?>(null)

    /** Sube un nivel dentro del Catálogo; false si ya está en la raíz. */
    fun volverCatalogo(): Boolean = when {
        listaAbierta != null -> { listaAbierta = null; true }
        deporteAbierto != 0L -> { deporteAbierto = 0L; true }
        else -> false
    }

    var apuestas by mutableStateOf(Apuestas(emptyList(), emptyMap())); internal set
    var papelera by mutableStateOf(listOf<Boleto>()); internal set
    var formulario by mutableStateOf(Borrador())

    init { hacer {} }

    fun abrirCuenta(id: Long) {
        cuentaAbierta = id
        val billeteras = cuentas.firstOrNull { it.cuenta.id == id }?.billeteras.orEmpty()
        monedaAbierta = (billeteras.firstOrNull { it.enInicio } ?: billeteras.firstOrNull())?.moneda.orEmpty()
    }

    fun verHistorial(cuentaId: Long, tipo: Movimiento.Tipo?) {
        cuentaHistorial = cuentaId; filtro = tipo; pagina = 1
        historial = Pagina(emptyList(), 1, 1)
        hacer {}
    }

    fun irAPagina(numero: Int) { pagina = numero; hacer {} }

    /** Ejecuta, recarga y muestra el error si lo hay. */
    fun hacer(alTerminar: () -> Unit = {}, accion: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                accion()
                cuentas = casos.verCuentas()
                fichas = casos.catalogo.ver()
                apuestas = casos.verApuestas()
                papelera = casos.verPapelera()
                if (cuentaHistorial != 0L) historial = casos.verHistorial(cuentaHistorial, monedaAbierta, filtro, pagina, filas)
                dias = casos.diasSinRespaldo()
                val inicio = cuentas.firstOrNull { it.enInicio }
                val billetera = inicio?.billeteras?.firstOrNull { it.enInicio }
                evolucion = billetera?.let { casos.verEvolucion(inicio!!.cuenta.id, it.moneda) }.orEmpty()
                alTerminar()
            } catch (e: Exception) {
                aviso = e.message ?: "No se pudo completar"
            }
        }
    }

    /** Aviso a los 7 días sin respaldar, una vez al día, al abrir la app. */
    fun revisarRespaldo() {
        if (aviso == null) aviso = casos.avisoRespaldo()
    }

    fun avisarSiNegativo(negativo: Boolean) {
        if (negativo) aviso = "La cuenta quedó en negativo: revisa si falta un depósito"
    }
}
