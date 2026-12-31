package com.bet.presentation

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.bet.domain.*
import java.time.LocalDate

/** La misma distancia entre un icono y su texto en toda la app. */
val SEPARACION = 4.dp

/** Alto estándar de tarjetas y filas de lista; solo el ticket (112dp) es más grande. */
val AltoEstandar = 80.dp

/** Medidas de formulario acordadas: campos y botón de 52dp, mismo radio de 12dp. */
val AltoCampo = 52.dp
val FormaFormulario = RoundedCornerShape(12.dp)

/** Campo de formulario homogéneo: 52dp de alto, radio 12dp, texto guía dentro. */
@Composable
fun CampoFormulario(valor: String, cambiar: (String) -> Unit, guia: String, modifier: Modifier = Modifier) =
    OutlinedTextField(
        valor, cambiar, modifier.height(AltoCampo),
        placeholder = { Text(guia) }, singleLine = true, shape = FormaFormulario,
    )

@Composable
fun Tarjeta(oscura: Boolean = false, alto: Dp? = AltoEstandar, alTocar: (() -> Unit)? = null, contenido: @Composable ColumnScope.() -> Unit) = Card(
    Modifier.fillMaxWidth().then(if (alto != null) Modifier.height(alto) else Modifier)
        .then(if (alTocar != null) Modifier.clickable(onClick = alTocar) else Modifier),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(
        containerColor = if (oscura) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (oscura) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    ),
) {
    Column(
        Modifier.then(if (alto != null) Modifier.fillMaxHeight() else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = if (alto != null) Arrangement.Center else Arrangement.spacedBy(8.dp),
        content = contenido,
    )
}

@Composable
fun Opcion(icono: ImageVector, titulo: String, detalle: String = "", alTocar: () -> Unit) = Tarjeta(alTocar = alTocar) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SEPARACION)) {
        Icon(icono, null)
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 17.sp)
            if (detalle.isNotEmpty()) Text(detalle, fontSize = 13.sp)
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


/** Filtro por periodo, igual en todas las listas. */
@Composable
fun Periodos(dias: Int, elegir: (Int) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    listOf("7 días" to 7, "30 días" to 30, "Todo" to 0).forEach { (t, d) -> FilterChip(dias == d, { elegir(d) }, { Text(t) }) }
}

/**
 * Tipo de deporte compacto: fila "Tipo" con control segmentado chiquito
 * (168x44dp) a la derecha, solo iconos. Enfrentamiento lleva dos banderas
 * enfrentadas; varios, el icono users. El elegido va en grafito con icono
 * blanco bien visible; el nombre va como descripción accesible.
 */
@Composable
fun TiposDeporte(elegido: TipoEvento?, habilitado: Boolean = true, elegir: (TipoEvento) -> Unit) {
    Row(
        Modifier.fillMaxWidth().graphicsLayer(alpha = if (habilitado) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Tipo", Modifier.weight(1f), fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Surface(
            Modifier.width(168.dp).height(44.dp),
            shape = RoundedCornerShape(12.dp),
            // Pista gris neutra de la paleta (secondaryContainer = plata), sin lila.
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Row(Modifier.padding(3.dp)) {
                listOf(
                    TipoEvento.ENFRENTAMIENTO to "Enfrentamiento",
                    TipoEvento.VARIOS_PARTICIPANTES to "Varios participantes",
                ).forEach { (tipo, nombre) ->
                    val activa = elegido == tipo
                    val tinte = if (activa) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                    Surface(
                        Modifier.weight(1f).fillMaxHeight()
                            .semantics { contentDescription = nombre; selected = activa }
                            .clickable(enabled = habilitado) { elegir(tipo) },
                        shape = RoundedCornerShape(9.dp),
                        color = if (activa) MaterialTheme.colorScheme.primary else Color.Transparent,
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            if (tipo == TipoEvento.ENFRENTAMIENTO) Row {
                                Icon(IconoBandera, null, Modifier.size(20.dp), tint = tinte)
                                Icon(IconoBandera, null, Modifier.size(20.dp).graphicsLayer(scaleX = -1f), tint = tinte)
                            } else Icon(IconoParticipantes, null, Modifier.size(20.dp), tint = tinte)
                        }
                    }
                }
            }
        }
    }
}
