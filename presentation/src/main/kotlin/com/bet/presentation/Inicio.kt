package com.bet.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.*
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import java.time.LocalDate

@Composable
fun Inicio(vm: BetViewModel, abrir: (Long) -> Unit, verTodas: () -> Unit) {
    val r = vm.cuentas.firstOrNull()
    val b = r?.billeteras?.firstOrNull { it.enInicio }
    if (r == null || b == null) {
        Text("Crea tu primera cuenta en Ajustes, en Cuentas.")
        return
    }
    var dias by rememberSaveable { mutableStateOf(0) }
    // El icono cambia entre saldo y gráfico en el mismo panel.
    Surface(Modifier.fillMaxWidth(), shape = FormaCampo, color = MaterialTheme.colorScheme.surface) {
        Column {
            Surface(color = MaterialTheme.colorScheme.primary) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${r.cuenta.nombre} · ${b.moneda}", fontSize = 14.sp)
                        Text(b.saldo.texto(), fontSize = if (vm.verGrafico) 24.sp else 36.sp)
                        if (b.saldo.centimos < 0) Text("Saldo negativo", fontSize = 12.sp)
                    }
                    IconButton({ vm.alternarGrafico() }) {
                        Icon(if (vm.verGrafico) IconoDinero else IconoGrafico, if (vm.verGrafico) "Ver saldo" else "Ver gráfico")
                    }
                }
            }
            if (vm.verGrafico) Column(Modifier.padding(12.dp)) {
                val puntos = recortar(vm.evolucion, dias, LocalDate.now())
                if (puntos.size > 1) Grafico(puntos) else Text("Aún no hay actividad.")
                Periodos(dias) { dias = it }
            }
        }
    }
    val ultimas = vm.apuestas.boletos.take(3)
    if (ultimas.isNotEmpty()) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("Últimas apuestas")
        TextButton(verTodas) { Text("Ver todas") }
    }
    ultimas.forEach { Ultima(vm, it) { abrir(it.id) } }
}

/** El retorno posible es lo principal. */
@Composable
private fun Ultima(vm: BetViewModel, a: Boleto, alTocar: () -> Unit) {
    fun n(id: Long?) = vm.fichas.firstOrNull { it.id == id }?.nombre.orEmpty()
    val eventos = a.selecciones.map { it.eventoId }.distinct()
    val e = vm.apuestas.eventos[eventos.firstOrNull()]
    val titulo = if (eventos.size > 1) "Combinada · ${eventos.size} eventos" else e?.nombre ?: "${n(e?.visitanteId)} @ ${n(e?.localId)}"
    Surface(Modifier.fillMaxWidth().clickable(onClick = alTocar), shape = FormaCampo, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(titulo, Modifier.weight(1f), fontSize = 13.sp, maxLines = 1)
                Text("Pendiente", fontSize = 12.sp)
            }
            Text("${retornoPosible(a.monto, a.cuotaTotal, a.esGratis).texto()} ${a.moneda}", fontSize = 22.sp)
            val mercados = if (a.selecciones.size == 1) "1 mercado" else "${a.selecciones.size} mercados"
            Text("${a.monto.texto()} a cuota ${a.cuotaTotal.toPlainString()} · $mercados", fontSize = 12.sp)
        }
    }
}

/** Gráfico de Vico; al tocar un punto muestra su valor. */
@Composable
private fun Grafico(puntos: List<Punto>) {
    val modelo = remember { CartesianChartModelProducer() }
    LaunchedEffect(puntos) {
        modelo.runTransaction { lineModel { series(puntos.map { it.saldo.centimos / 100.0 }) } }
    }
    ProvideVicoTheme(rememberM3VicoTheme()) {
        CartesianChartHost(
            rememberCartesianChart(
                rememberLineCartesianLayer(),
                startAxis = VerticalAxis.rememberStart(),
                marker = rememberDefaultCartesianMarker(rememberTextComponent()),
            ),
            modelo,
            Modifier.fillMaxWidth().height(150.dp),
        )
    }
}
