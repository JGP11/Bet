package com.bet.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val formatoFecha = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es"))

@Composable
fun Inicio(vm: BetViewModel, abrir: (Long) -> Unit, verTodas: () -> Unit) {
    val r = vm.cuentas.firstOrNull()
    val b = r?.billeteras?.firstOrNull { it.enInicio }
    if (r == null || b == null) {
        Text("Crea tu primera cuenta en Ajustes, en Cuentas.")
        return
    }
    // El gráfico vive dentro del panel y se puede ocultar; la elección y el
    // periodo se recuerdan. Cerrado, la pantalla se rellena con más registros.
    Surface(Modifier.fillMaxWidth(), shape = FormaCampo, color = MaterialTheme.colorScheme.surface) {
        Column {
            Surface(color = MaterialTheme.colorScheme.primary) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, top = 8.dp, bottom = 12.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${r.cuenta.nombre} · ${b.moneda}", fontSize = 14.sp)
                        Row {
                            Text(b.saldo.texto(), fontSize = if (vm.verGrafico) 24.sp else 36.sp)
                            // Solo el número, chiquito arriba al lado del saldo.
                            vm.rendimiento?.let { Metrica(it) }
                        }
                        if (b.saldo.centimos < 0) Text("Saldo negativo", fontSize = 12.sp)
                    }
                    Surface(
                        Modifier.size(52.dp).clickable { vm.alternarGrafico() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (vm.verGrafico) IconoBilletera else IconoGrafico,
                                if (vm.verGrafico) "Ocultar gráfico" else "Ver gráfico",
                                Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
            if (vm.verGrafico) Column(Modifier.padding(12.dp)) {
                val hoy = LocalDate.now()
                val recortados = recortar(vm.evolucion, vm.diasGrafico, hoy)
                // La línea llega hasta hoy aunque el último cambio sea anterior.
                val puntos = if (recortados.isNotEmpty() && recortados.last().fecha < hoy)
                    recortados + Punto(hoy, recortados.last().saldo) else recortados
                if (puntos.size > 1) Grafico(puntos) else Text("Aún no hay actividad.")
                Periodos(vm.diasGrafico) { vm.elegirDiasGrafico(it) }
            }
        }
    }
    val ultimas = vm.apuestas.boletos.take(if (vm.verGrafico) 3 else 5)
    if (ultimas.isNotEmpty()) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("Últimas apuestas")
        TextButton(verTodas) { Text("Ver todas") }
    }
    ultimas.forEach { Boletin(vm, it) { abrir(it.id) } }
}

/** +18,7 % en verde si sube, −4,2 % en rojo apagado si baja. */
@Composable
private fun Metrica(porcentaje: Double) {
    val oscuro = sobre(MaterialTheme.colorScheme.primary) == Color.White
    val color = when {
        porcentaje > 0 -> if (oscuro) GananciaClaro else Ganancia
        porcentaje < 0 -> if (oscuro) PerdidaClaro else Perdida
        else -> MaterialTheme.colorScheme.onPrimary
    }
    val numero = String.format(Locale.forLanguageTag("es"), "%.1f", abs(porcentaje))
    val signo = if (porcentaje > 0) "+" else if (porcentaje < 0) "−" else ""
    Text("$signo$numero%", Modifier.padding(start = 6.dp, top = 4.dp), fontSize = 13.sp, color = color)
}

/**
 * Línea suavizada con área plana translúcida y fechas, dibujada con Canvas:
 * la escala es el rango de los datos con margen, sin eje desde cero que
 * aplaste la línea. Al tocar o arrastrar se marca el punto con fecha y saldo.
 */
@Composable
private fun Grafico(puntos: List<Punto>) {
    val linea = MaterialTheme.colorScheme.primary
    var elegido by remember(puntos) { mutableStateOf<Int?>(null) }
    var tamano by remember { mutableStateOf(IntSize.Zero) }

    fun coordenadas(size: IntSize): List<Offset> {
        val margen = 8f
        val ancho = (size.width - margen * 2).coerceAtLeast(1f)
        val alto = (size.height - margen * 2).coerceAtLeast(1f)
        val desde = puntos.first().fecha.toEpochDay()
        val span = (puntos.last().fecha.toEpochDay() - desde).coerceAtLeast(1)
        var minimo = puntos.minOf { it.saldo.centimos }.toDouble()
        var maximo = puntos.maxOf { it.saldo.centimos }.toDouble()
        val holgura = ((maximo - minimo) * 0.1).coerceAtLeast(100.0)
        minimo -= holgura; maximo += holgura
        return puntos.map {
            Offset(
                margen + ancho * (it.fecha.toEpochDay() - desde) / span,
                margen + alto * (1 - (it.saldo.centimos - minimo) / (maximo - minimo)).toFloat(),
            )
        }
    }
    fun elegir(x: Float) {
        if (tamano == IntSize.Zero) return
        val pts = coordenadas(tamano)
        elegido = pts.indices.minByOrNull { abs(pts[it].x - x) }
    }

    Column {
        Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.CenterEnd) {
            elegido?.let {
                Text("${puntos[it].fecha.format(formatoFecha)} · ${puntos[it].saldo.texto()}", fontSize = 12.sp)
            }
        }
        Canvas(
            Modifier.fillMaxWidth().height(150.dp)
                .onSizeChanged { tamano = it }
                .pointerInput(puntos) { detectTapGestures { elegir(it.x) } }
                .pointerInput(puntos) {
                    detectHorizontalDragGestures { cambio, _ -> elegir(cambio.position.x) }
                },
        ) {
            val pts = coordenadas(IntSize(size.width.toInt(), size.height.toInt()))
            // Curva suavizada (Catmull-Rom) entre los puntos reales.
            val camino = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 0 until pts.size - 1) {
                    val p0 = pts.getOrElse(i - 1) { pts[i] }
                    val p1 = pts[i]
                    val p2 = pts[i + 1]
                    val p3 = pts.getOrElse(i + 2) { p2 }
                    cubicTo(
                        p1.x + (p2.x - p0.x) / 6, p1.y + (p2.y - p0.y) / 6,
                        p2.x - (p3.x - p1.x) / 6, p2.y - (p3.y - p1.y) / 6,
                        p2.x, p2.y,
                    )
                }
            }
            val area = Path().apply {
                addPath(camino)
                lineTo(pts.last().x, size.height)
                lineTo(pts.first().x, size.height)
                close()
            }
            drawPath(area, linea.copy(alpha = 0.12f))
            drawPath(camino, linea, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(linea, radius = 4.dp.toPx(), center = pts.last())
            elegido?.let { i ->
                drawCircle(linea, radius = 5.dp.toPx(), center = pts[i])
                drawCircle(Color.White, radius = 2.5.dp.toPx(), center = pts[i])
            }
        }
        val fechas = listOfNotNull(
            puntos.first().fecha,
            if (puntos.size > 2) puntos[puntos.size / 2].fecha else null,
            puntos.last().fecha,
        ).distinct()
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            fechas.forEach { Text(it.format(formatoFecha), fontSize = 11.sp) }
        }
    }
}
