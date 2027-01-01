package com.bet.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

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
                    Modifier.fillMaxWidth().padding(start = 20.dp, top = 16.dp, bottom = 18.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${r.cuenta.nombre} · ${b.moneda}", fontSize = 14.sp)
                        Text(b.saldo.texto(), fontSize = if (vm.verGrafico) 28.sp else 40.sp)
                        if (b.saldo.centimos < 0) Text("Saldo negativo", fontSize = 12.sp)
                    }
                    // Icono grande sin círculo; el área táctil sigue siendo amplia.
                    Box(
                        Modifier.size(52.dp).clickable { vm.alternarGrafico() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (vm.verGrafico) IconoBilletera else IconoGrafico,
                            if (vm.verGrafico) "Ocultar gráfico" else "Ver gráfico",
                            Modifier.size(30.dp),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
            if (vm.verGrafico) Column(Modifier.padding(16.dp)) {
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
    ultimas.forEach { Boletin(vm, it, alTocar = { abrir(it.id) }) }
}

/**
 * Línea suavizada entre los puntos diarios, dentro de un marco redondeado
 * visible: rayas punteadas de referencia y sus valores sin centavos en una
 * franja propia dentro del marco, para que la línea no los tape. Todo el
 * dibujo se recorta al marco: nada se superpone sobre el saldo, las fechas
 * ni los botones de periodo. La escala es el rango de los datos con
 * margen, sin eje desde cero que aplaste la línea. Al tocar o arrastrar se
 * marca el punto con fecha y saldo.
 */
@Composable
private fun Grafico(puntos: List<Punto>) {
    val linea = MaterialTheme.colorScheme.primary
    val textoEje = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    val raya = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val marco = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
    var elegido by remember(puntos) { mutableStateOf<Int?>(null) }
    var tamano by remember { mutableStateOf(IntSize.Zero) }
    val densidad = LocalDensity.current
    // Franja de números dentro del marco: el dibujo empieza después de ella
    // y termina con margen para que el punto final con su anillo quepa
    // completo dentro del marco, sin montar sobre el borde.
    val franja = with(densidad) { 38.dp.toPx() }
    val derecha = with(densidad) { 14.dp.toPx() }
    val arriba = with(densidad) { 14.dp.toPx() }
    val abajo = with(densidad) { 14.dp.toPx() }

    var minimo = puntos.minOf { it.saldo.centimos }.toDouble()
    var maximo = puntos.maxOf { it.saldo.centimos }.toDouble()
    val holgura = ((maximo - minimo) * 0.1).coerceAtLeast(100.0)
    minimo -= holgura; maximo += holgura
    // Cinco rayas de referencia entre el mínimo y el máximo de la escala.
    val valores = (0..4).map { minimo + (maximo - minimo) * it / 4 }

    fun coordenadas(size: IntSize): List<Offset> {
        val ancho = (size.width - franja - derecha).coerceAtLeast(1f)
        val alto = (size.height - arriba - abajo).coerceAtLeast(1f)
        val desde = puntos.first().fecha.toEpochDay()
        val span = (puntos.last().fecha.toEpochDay() - desde).coerceAtLeast(1)
        return puntos.map {
            Offset(
                franja + ancho * (it.fecha.toEpochDay() - desde) / span,
                arriba + alto * (1 - (it.saldo.centimos - minimo) / (maximo - minimo)).toFloat(),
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
            Modifier.fillMaxWidth().height(174.dp)
                .onSizeChanged { tamano = it }
                .pointerInput(puntos) { detectTapGestures { elegir(it.x) } }
                .pointerInput(puntos) {
                    detectHorizontalDragGestures { cambio, _ -> elegir(cambio.position.x) }
                },
        ) {
            val pts = coordenadas(IntSize(size.width.toInt(), size.height.toInt()))
            val alto = (size.height - arriba - abajo).coerceAtLeast(1f)
            val radioMarco = 12.dp.toPx()
            // Línea suavizada como antes (Catmull-Rom convertido a Bézier),
            // pasando por cada cierre diario real.
            val camino = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 0 until pts.size - 1) {
                    val p0 = pts[maxOf(i - 1, 0)]
                    val p1 = pts[i]
                    val p2 = pts[i + 1]
                    val p3 = pts[minOf(i + 2, pts.lastIndex)]
                    val c1 = p1 + (p2 - p0) / 6f
                    val c2 = p2 - (p3 - p1) / 6f
                    cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
                }
            }
            val area = Path().apply {
                addPath(camino)
                lineTo(pts.last().x, size.height)
                lineTo(pts.first().x, size.height)
                close()
            }
            // Todo el dibujo recortado al marco: nada sale de él.
            val recorte = Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radioMarco)))
            }
            clipPath(recorte) {
                val pintura = android.graphics.Paint().apply {
                    color = textoEje.toArgb()
                    textSize = 11.sp.toPx()
                    textAlign = android.graphics.Paint.Align.RIGHT
                    isAntiAlias = true
                }
                // Rayas punteadas desde la franja de números, sin cruzarlos.
                valores.forEach { valor ->
                    val y = arriba + alto * (1 - (valor - minimo) / (maximo - minimo)).toFloat()
                    drawLine(
                        raya, Offset(franja, y), Offset(size.width - 8.dp.toPx(), y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())),
                    )
                    // Valor sin centavos, en su franja; si es muy largo se
                    // achica para que nunca invada el dibujo ni salga del marco.
                    val texto = (valor / 100).roundToLong().toString()
                    val disponible = franja - 12.dp.toPx()
                    val medido = pintura.measureText(texto)
                    if (medido > disponible) pintura.textSize *= disponible / medido
                    drawContext.canvas.nativeCanvas.drawText(
                        texto, franja - 6.dp.toPx(), y + pintura.textSize / 3, pintura,
                    )
                    pintura.textSize = 11.sp.toPx()
                }
                drawPath(area, linea.copy(alpha = 0.10f))
                drawPath(camino, linea, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                // Punto final con anillo blanco, completo dentro del marco.
                drawCircle(Color.White, radius = 7.5.dp.toPx(), center = pts.last())
                drawCircle(linea, radius = 5.dp.toPx(), center = pts.last())
                elegido?.let { i ->
                    drawCircle(Color.White, radius = 7.5.dp.toPx(), center = pts[i])
                    drawCircle(linea, radius = 5.dp.toPx(), center = pts[i])
                }
            }
            // Borde del marco visible, sobre el recorte.
            val trazo = 1.5.dp.toPx()
            drawRoundRect(
                marco,
                topLeft = Offset(trazo / 2, trazo / 2),
                size = Size(size.width - trazo, size.height - trazo),
                cornerRadius = CornerRadius(radioMarco),
                style = Stroke(width = trazo),
            )
        }
        val fechas = listOfNotNull(
            puntos.first().fecha,
            if (puntos.size > 2) puntos[puntos.size / 2].fecha else null,
            puntos.last().fecha,
        ).distinct()
        // Fechas debajo y fuera del marco, alineadas con el área de dibujo.
        Row(
            Modifier.fillMaxWidth().padding(start = 38.dp, end = 14.dp, top = 6.dp),
            Arrangement.SpaceBetween,
        ) {
            fechas.forEach { Text(it.format(formatoFecha), fontSize = 11.sp) }
        }
    }
}
