package com.bet.presentation

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.bet.domain.*
import java.time.LocalDate

/** La misma distancia entre un icono y su texto en toda la app. */
val SEPARACION = 4.dp

@Composable
fun Tarjeta(oscura: Boolean = false, alTocar: (() -> Unit)? = null, contenido: @Composable ColumnScope.() -> Unit) = Card(
    Modifier.fillMaxWidth().then(if (alTocar != null) Modifier.clickable(onClick = alTocar) else Modifier),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(
        containerColor = if (oscura) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (oscura) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    ),
) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = contenido) }

@Composable
fun Opcion(icono: ImageVector, titulo: String, detalle: String, alTocar: () -> Unit) = Tarjeta(alTocar = alTocar) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SEPARACION)) {
        Icon(icono, null)
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 17.sp)
            Text(detalle, fontSize = 13.sp)
        }
        Icon(IconoAbrir, null)
    }
}

@Composable
fun Confirmar(texto: String, cerrar: () -> Unit, aceptar: () -> Unit) = AlertDialog(
    onDismissRequest = cerrar, text = { Text(texto) },
    confirmButton = { TextButton({ aceptar(); cerrar() }) { Text("Confirmar") } },
    dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
)

/** Ventana corta con uno o dos campos. */
@Composable
fun Formulario(
    titulo: String, etiquetas: List<String>, iniciales: List<String>, numerico: Boolean,
    cerrar: () -> Unit, guardar: (List<String>) -> Unit,
) {
    var valores by remember { mutableStateOf(iniciales) }
    AlertDialog(
        onDismissRequest = cerrar, title = { Text(titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                etiquetas.forEachIndexed { i, etiqueta ->
                    OutlinedTextField(
                        valores[i], { nuevo -> valores = valores.mapIndexed { j, v -> if (i == j) nuevo else v } },
                        label = { Text(etiqueta) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = if (numerico) KeyboardType.Decimal else KeyboardType.Text),
                    )
                }
            }
        },
        confirmButton = { TextButton({ guardar(valores) }) { Text("Guardar") } },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
    )
}


/** El mismo control para todas las listas. */
@Composable
fun Paginador(numero: Int, total: Int, ir: (Int) -> Unit) {
    if (total > 1) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        TextButton({ ir(numero - 1) }, enabled = numero > 1) { Text("Anterior") }
        Text("Página $numero de $total", fontSize = 13.sp)
        TextButton({ ir(numero + 1) }, enabled = numero < total) { Text("Siguiente") }
    }
}

/** Ocupa el espacio libre y dice cuántas filas de ese alto caben. */
@Composable
fun ColumnScope.Llenar(alto: Dp, contenido: @Composable ColumnScope.(Int) -> Unit) =
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val caben = ((maxHeight + 8.dp) / (alto + 8.dp)).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { contenido(caben) }
    }
