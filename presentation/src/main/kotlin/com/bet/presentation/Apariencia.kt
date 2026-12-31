package com.bet.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Colores = listOf(
    "Grafito" to Grafito, "Azul noche" to Color(0xFF26344A), "Verde bosque" to Color(0xFF2F4A3C),
    "Petróleo" to Color(0xFF1F4A55), "Granate" to Color(0xFF5E2A36),
)

/** Se prueba en la vista previa y solo cambia la app al aplicar. */
@Composable
fun Apariencia(vm: BetViewModel) {
    var elegido by remember { mutableStateOf(if (vm.color == 0) Grafito else Color(vm.color)) }
    var tono by remember { mutableStateOf(210f) }
    var intensidad by remember { mutableStateOf(0.4f) }
    var personalizar by remember { mutableStateOf(false) }
    fun mezclar() { elegido = Color.hsv(tono, 0.55f, 0.75f - intensidad * 0.55f) }

    Surface(Modifier.fillMaxWidth(), shape = FormaCampo, color = elegido, contentColor = sobre(elegido)) {
        Column(Modifier.padding(20.dp)) {
            Text("Vista previa", fontSize = 13.sp)
            Text("217,00", fontSize = 32.sp)
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Colores.forEach { (nombre, c) ->
            Surface(
                onClick = { elegido = c }, modifier = Modifier.size(52.dp), shape = CircleShape, color = c,
                border = BorderStroke(4.dp, if (elegido == c) MaterialTheme.colorScheme.outline else Color.White),
            ) {}
        }
    }
    Text(Colores.firstOrNull { it.second == elegido }?.first ?: "Personalizado")
    TextButton({ personalizar = !personalizar }) { Text("Color personalizado") }
    if (personalizar) {
        Text("Tono", fontSize = 13.sp)
        Slider(tono, { tono = it; mezclar() }, valueRange = 0f..359f)
        Text("Intensidad", fontSize = 13.sp)
        Slider(intensidad, { intensidad = it; mezclar() })
    }
    Button(
        { vm.aplicarColor(if (elegido == Grafito) 0 else elegido.toArgb()) }, Modifier.fillMaxWidth().height(AltoEstandar),
        colors = ButtonDefaults.buttonColors(containerColor = elegido, contentColor = sobre(elegido)),
    ) { Text("Aplicar") }
    OutlinedButton({ elegido = Grafito; vm.aplicarColor(0) }, Modifier.fillMaxWidth().height(AltoEstandar)) { Text("Restaurar grafito") }
}
