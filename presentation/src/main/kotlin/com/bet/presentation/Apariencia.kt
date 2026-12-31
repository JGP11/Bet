package com.bet.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Colores = listOf(
    "Grafito" to Grafito, "Azul noche" to Color(0xFF26344A), "Verde bosque" to Color(0xFF2F4A3C),
    "Petróleo" to Color(0xFF1F4A55), "Granate" to Color(0xFF5E2A36),
)

/**
 * Sección de ajustes con encabezado: la pantalla crece añadiendo
 * secciones como esta, sin rediseñarla. Hoy solo existe Color principal;
 * Tema se agregará en el futuro como otra sección.
 */
@Composable
private fun Seccion(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(titulo, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            contenido()
        }
    }
}

/** Fila de color: muestra, nombre y marca si es el elegido. */
@Composable
private fun FilaColor(nombre: String, color: Color, elegido: Boolean, alTocar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(AltoFilaModal)
            .semantics { contentDescription = nombre; selected = elegido }
            .clickable(onClick = alTocar),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            Modifier.size(36.dp), shape = CircleShape, color = color,
            border = BorderStroke(2.dp, if (elegido) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        ) {}
        Text(nombre, Modifier.weight(1f), fontSize = 16.sp)
        if (elegido) Text("✓", fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
    }
}

/** Se prueba en la vista previa y solo cambia la app al aplicar. */
@Composable
fun Apariencia(vm: BetViewModel) {
    var elegido by remember { mutableStateOf(if (vm.color == 0) Grafito else Color(vm.color)) }
    var tono by remember { mutableStateOf(210f) }
    var intensidad by remember { mutableStateOf(0.4f) }
    var personalizar by remember { mutableStateOf(false) }
    fun mezclar() { elegido = Color.hsv(tono, 0.55f, 0.75f - intensidad * 0.55f) }
    val esPersonalizado = Colores.none { it.second == elegido }

    // Vista previa arriba, igual que el panel de Inicio.
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = elegido, contentColor = sobre(elegido)) {
        Column(Modifier.padding(20.dp)) {
            Text("Vista previa", fontSize = 13.sp)
            Text("217,00", fontSize = 32.sp)
        }
    }
    Seccion("Color principal") {
        Column {
            Colores.forEach { (nombre, c) ->
                FilaColor(nombre, c, elegido == c) { elegido = c; personalizar = false }
                HorizontalDivider()
            }
            FilaColor(
                "Personalizado",
                if (esPersonalizado) elegido else MaterialTheme.colorScheme.secondaryContainer,
                esPersonalizado,
            ) {
                personalizar = !personalizar
                if (personalizar && !esPersonalizado) mezclar()
            }
        }
        if (personalizar) {
            Text("Tono", fontSize = 13.sp)
            Slider(tono, { tono = it; mezclar() }, valueRange = 0f..359f)
            Text("Intensidad", fontSize = 13.sp)
            Slider(intensidad, { intensidad = it; mezclar() })
        }
        Button(
            { vm.aplicarColor(if (elegido == Grafito) 0 else elegido.toArgb()) },
            Modifier.fillMaxWidth().height(AltoCampo), shape = FormaFormulario,
            colors = ButtonDefaults.buttonColors(containerColor = elegido, contentColor = sobre(elegido)),
        ) { Text("Aplicar") }
    }
    OutlinedButton(
        { elegido = Grafito; personalizar = false; vm.aplicarColor(0) },
        Modifier.fillMaxWidth().height(AltoCampo), shape = FormaFormulario,
    ) { Text("Restaurar grafito") }
}
