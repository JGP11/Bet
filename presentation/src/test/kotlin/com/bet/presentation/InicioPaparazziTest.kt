package com.bet.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Rule
import org.junit.Test
import com.bet.domain.*
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

// Datos de ejemplo para capturas: depósito de 237,00 y una apuesta de 20,00
// a cuota 2.25, así el saldo de Inicio queda en 217,00.
private val cuentaEjemplo = Cuenta(1, "Casa principal", listOf("USD"))
private val depositoEjemplo = Movimiento(
    cuentaId = 1, tipo = Movimiento.Tipo.DEPOSITO, monto = Dinero(23700),
    id = 1, fecha = LocalDateTime.of(2026, 12, 1, 12, 0), moneda = "USD",
)
private val boletoEjemplo = Boleto(
    id = 1, cuentaId = 1, monto = Dinero(2000), cuotaTotal = BigDecimal("2.25"),
    selecciones = listOf(
        Seleccion(1, 1, Mercado(1), Objetivo.Visitante, BigDecimal("2.25"))
    ),
    moneda = "USD", creado = LocalDateTime.of(2026, 12, 28, 12, 0),
)
private val eventoEjemplo = Evento(
    id = 1, competicionId = 1, fecha = LocalDate.of(2026, 12, 28),
    localId = 10, visitanteId = 11,
)
private val fichasEjemplo = listOf(
    Ficha(10, Lista.PARTICIPANTE, "Real Madrid"),
    Ficha(11, Lista.PARTICIPANTE, "Barcelona"),
    Ficha(20, Lista.MERCADO, "Ganador", deporteId = 5),
) + (1L..6L).map { Ficha(it, Lista.COMPETICION, "Competición $it", deporteId = 5) }

// Cinco boletos, el primero ganado: en Inicio solo deben verse 3, con o
// sin gráfico, y se ve el estado del ticket. Van en el repo de ejemplo
// para que la recarga del ViewModel no pise la captura con un solo boleto.
private val boletosEjemplo = (1L..5L).map {
    if (it == 1L) boletoEjemplo.copy(
        id = it,
        selecciones = boletoEjemplo.selecciones.map { s -> s.copy(resultado = Resultado.GANADA) },
    ) else boletoEjemplo.copy(id = it)
}

private class RepoEjemplo : Repositorio {
    override suspend fun cuentas() = listOf(cuentaEjemplo)
    override suspend fun movimientos() = listOf(depositoEjemplo)
    override suspend fun movimientos(cuentaId: Long, moneda: String, tipo: Movimiento.Tipo?, limite: Int, desde: Int) =
        listOf(depositoEjemplo)
    override suspend fun contar(cuentaId: Long, moneda: String, tipo: Movimiento.Tipo?) = 1
    override suspend fun movimiento(id: Long) = depositoEjemplo
    override suspend fun totales() = listOf(depositoEjemplo)
    override suspend fun guardar(cuenta: Cuenta) {}
    override suspend fun borrar(cuenta: Cuenta) {}
    override suspend fun guardar(movimiento: Movimiento) {}
    override suspend fun borrar(movimiento: Movimiento) {}
    override suspend fun boletos() = boletosEjemplo
    override suspend fun eventos() = listOf(eventoEjemplo)
    override suspend fun guardarApuesta(boleto: Boleto, eventosNuevos: List<Evento>) {}
    override suspend fun exportar() = ""
    override suspend fun importar(texto: String) {}
}

private class AccesoEjemplo : Acceso {
    override fun hayPin() = true
    override suspend fun crear(pin: String) = ""
    override suspend fun verificar(pin: String) = true
    override suspend fun codigoValido(codigo: String) = true
    override fun fallos() = 0
    override fun bloqueadoHasta() = 0L
    override fun guardarIntentos(fallos: Int, hasta: Long) {}
    override fun diasSinRespaldo(): Long? = null
    override fun respaldado() {}
}

private class PrefsEjemplo(private val grafico: Boolean) : Preferencias {
    override fun cuentaInicio() = 1L
    override fun monedaInicio() = "USD"
    override fun elegirInicio(cuentaId: Long, moneda: String) {}
    override fun verGrafico() = grafico
    override fun diasGrafico() = 30
}

private class CatalogoEjemplo : CatalogoRepositorio {
    override suspend fun fichas() = fichasEjemplo
    override suspend fun aplicar(guardar: List<Ficha>, borrar: List<Long>, reemplazos: Map<Long, Long>) {}
    override suspend fun usadas() = emptySet<Long>()
}

class InicioPaparazziTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6)

    @Test fun inicio() = captura(grafico = true)

    @Test fun inicioSinGrafico() = captura(grafico = false)

    @Test fun apariencia() {
        val vm = crearVm(grafico = true)
        paparazzi.snapshot {
            MaterialTheme(colorScheme = colores(Grafito)) {
                Surface(Modifier.fillMaxSize(), color = Fondo) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Apariencia(vm)
                    }
                }
            }
        }
    }

    @Test fun modalEquipo() {
        val vm = crearVm(grafico = true)
        // Las fichas de ejemplo traen seis competiciones: solo deben verse
        // 3, el resto con desplazamiento dentro de la lista.
        paparazzi.snapshot {
            MaterialTheme(colorScheme = colores(Grafito)) {
                Surface(Modifier.fillMaxSize(), color = Fondo) {
                    Column(Modifier.padding(top = 24.dp)) {
                        EditorEquipoContenido(vm, Ficha(0, Lista.PARTICIPANTE, "", deporteId = 5)) {}
                    }
                }
            }
        }
    }

    @Test fun modalDeposito() {
        val vm = crearVm(grafico = true)
        paparazzi.snapshot {
            MaterialTheme(colorScheme = colores(Grafito)) {
                Surface(Modifier.fillMaxSize(), color = Fondo) {
                    EditorMovimiento(
                        vm,
                        Movimiento(
                            cuentaId = 1, tipo = Movimiento.Tipo.DEPOSITO, monto = Dinero(0),
                            fecha = LocalDateTime.of(2026, 12, 31, 12, 0), moneda = "USD",
                        ),
                    ) {}
                }
            }
        }
    }

    @Test fun modalMercado() {
        paparazzi.snapshot {
            MaterialTheme(colorScheme = colores(Grafito)) {
                Surface(Modifier.fillMaxSize(), color = Fondo) {
                    ModalMercado("Alta runs", lineaInicial = true, jugadorInicial = false, editando = false, {}) { _, _, _ -> }
                }
            }
        }
    }

    @Test fun modalDeporte() {
        paparazzi.snapshot {
            MaterialTheme(colorScheme = colores(Grafito)) {
                Surface(Modifier.fillMaxSize(), color = Fondo) {
                    ModalDeporte("Baseball", TipoEvento.ENFRENTAMIENTO, editando = false, {}) { _, _ -> }
                }
            }
        }
    }

    @Test fun detalleLiquidacion() {
        val vm = crearVm(grafico = true)
        val boleto = boletoEjemplo.copy(
            id = 9, cuotaTotal = BigDecimal("3.60"),
            selecciones = listOf(
                Seleccion(1, 1, Mercado(20), Objetivo.Visitante, BigDecimal("2.00"), resultado = Resultado.GANADA),
                Seleccion(2, 1, Mercado(20), Objetivo.Local, BigDecimal("1.80"), resultado = Resultado.NULA),
            ),
            nota = "Nota completa del boleto, sin cortarse aunque ocupe más de dos líneas en la pantalla del teléfono.",
        )
        vm.apuestas = Apuestas(listOf(boleto), mapOf(1L to eventoEjemplo))
        vm.fichas = fichasEjemplo
        paparazzi.snapshot {
            MaterialTheme(colorScheme = colores(Grafito)) {
                Surface(Modifier.fillMaxSize(), color = Fondo) {
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) { DetalleBoletoContenido(vm, boleto) }
                }
            }
        }
    }

    @Test fun modalResultado() {
        paparazzi.snapshot {
            MaterialTheme(colorScheme = colores(Grafito)) {
                Surface(Modifier.fillMaxSize(), color = Fondo) {
                    ModalResultado(Resultado.GANADA, cerrar = {}) {}
                }
            }
        }
    }

    @Test fun modalVender() {
        paparazzi.snapshot {
            MaterialTheme(colorScheme = colores(Grafito)) {
                Surface(Modifier.fillMaxSize(), color = Fondo) {
                    ModalVender(cerrar = {}) {}
                }
            }
        }
    }

    @Test fun modalCorregir() {
        paparazzi.snapshot {
            MaterialTheme(colorScheme = colores(Grafito)) {
                Surface(Modifier.fillMaxSize(), color = Fondo) {
                    ModalCorregir(cerrar = {}) { _, _, _ -> }
                }
            }
        }
    }

    @Test fun papelera() {
        val vm = crearVm(grafico = true)
        val eliminado = boletoEjemplo.copy(id = 7, eliminado = true)
        paparazzi.snapshot {
            MaterialTheme(colorScheme = colores(Grafito)) {
                Surface(Modifier.fillMaxSize(), color = Fondo) {
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) { PapeleraContenido(vm, listOf(eliminado)) }
                }
            }
        }
    }

    private fun captura(grafico: Boolean) {
        val vm = crearVm(grafico)
        paparazzi.snapshot {
            MaterialTheme(colorScheme = colores(Grafito)) {
                Surface(Modifier.fillMaxSize(), color = Fondo) {
                    Principal(vm)
                }
            }
        }
    }

    private fun crearVm(grafico: Boolean): BetViewModel {
        val vm = BetViewModel(Casos(RepoEjemplo(), AccesoEjemplo(), PrefsEjemplo(grafico), CatalogoEjemplo()))
        // Estado ya cargado, el mismo que producirían los datos de ejemplo.
        vm.cuentas = listOf(
            ResumenCuenta(
                cuentaEjemplo,
                listOf(Billetera("USD", Dinero(21700), listOf(depositoEjemplo), enInicio = true)),
                enInicio = true,
            )
        )
        vm.fichas = fichasEjemplo
        vm.apuestas = Apuestas(boletosEjemplo, mapOf(1L to eventoEjemplo))
        vm.evolucion = listOf(
            Punto(LocalDate.of(2026, 12, 1), Dinero(18000)),
            Punto(LocalDate.of(2026, 12, 10), Dinero(19500)),
            Punto(LocalDate.of(2026, 12, 18), Dinero(19000)),
            Punto(LocalDate.of(2026, 12, 28), Dinero(21700)),
        )
        return vm
    }
}
