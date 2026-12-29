package com.bet.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.LocalDate

@Composable
fun Inicio(vm: BetViewModel, abrir: (Long) -> Unit) {
    val r = vm.cuentas.firstOrNull()
    val b = r?.billeteras?.firstOrNull { it.enInicio }
    if (r == null || b == null) {
        Text("Crea tu primera cuenta en Ajustes, en Cuentas.")
        return
    }
    Tarjeta(oscura = true) {
        Text("${r.cuenta.nombre} · ${b.moneda}")
        Text(b.saldo.texto(), fontSize = 36.sp)
        if (b.saldo.centimos < 0) Text("Saldo negativo: revisa si falta un depósito")
    }
    if (vm.evolucion.size > 1) Tarjeta {
        Text("Evolución del saldo", fontSize = 13.sp)
        Grafico(vm.evolucion)
    }
    val ultimas = vm.apuestas.boletos.take(3)
    if (ultimas.isNotEmpty()) Text("Últimas apuestas")
    ultimas.forEach { a ->
        Surface(Modifier.fillMaxWidth().clickable { abrir(a.id) }, shape = FormaCampo, color = MaterialTheme.colorScheme.surface) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), Arrangement.SpaceBetween) {
                val tipo = if (a.selecciones.size == 1) "Simple" else "${a.selecciones.size} selecciones"
                Text("$tipo · cuota ${a.cuotaTotal.toPlainString()}", fontSize = 14.sp)
                Text("${a.monto.texto()} ${a.moneda}", fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun Grafico(puntos: List<Dinero>) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(96.dp).padding(vertical = 4.dp)) {
        val minimo = puntos.minOf { it.centimos }
        val rango = (puntos.maxOf { it.centimos } - minimo).coerceAtLeast(1)
        fun punto(i: Int) = Offset(
            size.width * i / (puntos.size - 1),
            size.height * (1 - (puntos[i].centimos - minimo).toFloat() / rango),
        )
        for (i in 1 until puntos.size) drawLine(color, punto(i - 1), punto(i), 2.dp.toPx(), StrokeCap.Round)
    }
}
