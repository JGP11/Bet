package com.bet.presentation

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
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
fun CampoFormulario(
    valor: String, cambiar: (String) -> Unit, guia: String, modifier: Modifier = Modifier,
    numerico: Boolean = false, clave: Boolean = false,
) = OutlinedTextField(
    valor, cambiar, modifier.height(AltoCampo),
    placeholder = { Text(guia) }, singleLine = true, shape = FormaFormulario,
    visualTransformation = if (clave) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
    keyboardOptions = KeyboardOptions(
        keyboardType = when {
            clave -> KeyboardType.NumberPassword
            numerico -> KeyboardType.Decimal
            else -> KeyboardType.Text
        }
    ),
)

/**
 * Texto largo (motivo, nota): crece hasta 3 líneas visibles y se desplaza
 * por dentro, para que el modal o el formulario no crezca sin límite ni
 * tape los botones con textos grandes.
 */
@Composable
fun CampoTextoLargo(
    valor: String, cambiar: (String) -> Unit, guia: String, modifier: Modifier = Modifier,
    maximo: Int = 500,
) = OutlinedTextField(
    valor, { cambiar(it.take(maximo)) }, modifier.heightIn(min = AltoCampo),
    placeholder = { Text(guia) }, shape = FormaFormulario, maxLines = 3,
)

/**
 * Estándar único de modales en todo el programa: contenedor radio 20dp
 * (hojas con esquinas superiores de 20dp), padding 18dp, separación 12dp,
 * título 20sp y filas de opción de 56dp. Sin esto, cada modal caía en el
 * Material por defecto (radio 28dp, título 24sp, campos radio 4dp) y los
 * bordes no coincidían entre pantallas.
 */
val FormaModal = RoundedCornerShape(20.dp)
val FormaHoja = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
val AltoFilaModal = 56.dp

/**
 * Modal homogéneo con Cancelar y Guardar. [confirmar] nulo deja solo
 * Cancelar (elegir una opción ya es la acción); [cancelar] falso deja un
 * solo botón de aceptar, para avisos. El verbo de confirmación se puede
 * cambiar sin perder la forma.
 */
@Composable
fun Modal(
    titulo: String?, cerrar: () -> Unit, confirmar: (() -> Unit)? = null,
    textoConfirmar: String = "Guardar", cancelar: Boolean = true,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = cerrar) {
        Surface(shape = FormaModal, color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.padding(18.dp).imePadding()
                    .heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (titulo != null) Text(titulo, fontSize = 20.sp)
                contenido()
                if (cancelar || confirmar != null) Row(Modifier.fillMaxWidth(), Arrangement.End) {
                    if (cancelar) TextButton(cerrar) { Text("Cancelar") }
                    if (confirmar != null) TextButton(confirmar) { Text(textoConfirmar) }
                }
            }
        }
    }
}

/** Hoja inferior con el mismo estándar: esquinas superiores de 20dp. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaModal(
    cerrar: () -> Unit, modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    contenido: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = cerrar, modifier = modifier, sheetState = sheetState,
        shape = FormaHoja, containerColor = MaterialTheme.colorScheme.surface,
    ) { contenido() }
}

/** Fila de opción de modal: 56dp, texto a la izquierda e interruptor. */
@Composable
fun FilaInterruptor(texto: String, activa: Boolean, cambiar: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = AltoFilaModal).clickable { cambiar(!activa) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, Modifier.weight(1f), fontSize = 16.sp)
        Switch(activa, cambiar)
    }
}

/**
 * Agregar o editar un mercado: el mismo modal desde Catálogo y desde
 * Nueva apuesta, con los textos cortos "Línea" y "Jugador".
 */
@Composable
fun ModalMercado(
    nombreInicial: String, lineaInicial: Boolean, jugadorInicial: Boolean, editando: Boolean,
    cerrar: () -> Unit, guardar: (nombre: String, linea: Boolean, jugador: Boolean) -> Unit,
) {
    var nombre by remember { mutableStateOf(nombreInicial) }
    var linea by remember { mutableStateOf(lineaInicial) }
    var jugador by remember { mutableStateOf(jugadorInicial) }
    Modal(
        if (editando) "Editar mercado" else "Agregar mercado", cerrar,
        confirmar = { guardar(nombre, linea, jugador) },
    ) {
        CampoFormulario(nombre, { nombre = it.take(60) }, "Nombre", Modifier.fillMaxWidth())
        Column {
            FilaInterruptor("Línea", linea) { linea = it }
            HorizontalDivider()
            FilaInterruptor("Jugador", jugador) { jugador = it }
        }
    }
}

/**
 * Agregar o editar un deporte: el mismo modal desde Catálogo y desde
 * Nueva apuesta, con el diseño del de mercado. El tipo se elige en filas
 * de 56dp con icono y marca de selección, sin switch porque es una
 * elección exclusiva. Enfrentamiento marcado por defecto; al editar un
 * deporte que ya existe el tipo no cambia y las filas van deshabilitadas.
 */
@Composable
fun ModalDeporte(
    nombreInicial: String, tipoInicial: TipoEvento?, editando: Boolean,
    cerrar: () -> Unit, guardar: (nombre: String, tipo: TipoEvento) -> Unit,
) {
    var nombre by remember { mutableStateOf(nombreInicial) }
    var tipo by remember { mutableStateOf(tipoInicial ?: TipoEvento.ENFRENTAMIENTO) }
    Modal(
        if (editando) "Editar deporte" else "Agregar deporte", cerrar,
        confirmar = { guardar(nombre, tipo) },
    ) {
        CampoFormulario(nombre, { nombre = it.take(60) }, "Nombre", Modifier.fillMaxWidth())
        Column(Modifier.graphicsLayer(alpha = if (editando) 0.5f else 1f)) {
            FilaTipoDeporte(TipoEvento.ENFRENTAMIENTO, "Enfrentamiento", tipo, !editando) { tipo = it }
            HorizontalDivider()
            FilaTipoDeporte(TipoEvento.VARIOS_PARTICIPANTES, "Varios participantes", tipo, !editando) { tipo = it }
        }
    }
}

/** Fila de tipo de deporte: icono, nombre y marca de selección en círculo. */
@Composable
private fun FilaTipoDeporte(
    valor: TipoEvento, texto: String, elegido: TipoEvento, habilitado: Boolean,
    elegir: (TipoEvento) -> Unit,
) {
    val activa = elegido == valor
    Row(
        Modifier.fillMaxWidth().heightIn(min = AltoFilaModal)
            .semantics { selected = activa }
            .clickable(enabled = habilitado) { elegir(valor) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (valor == TipoEvento.ENFRENTAMIENTO) Row {
            Icon(IconoBandera, null, Modifier.size(22.dp))
            Icon(IconoBandera, null, Modifier.size(22.dp).graphicsLayer(scaleX = -1f))
        } else Icon(IconoParticipantes, null, Modifier.size(24.dp))
        Text(texto, Modifier.weight(1f), fontSize = 16.sp)
        Box(
            Modifier.size(24.dp).then(
                if (activa) Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                else Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f), CircleShape)
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (activa) Text("✓", color = MaterialTheme.colorScheme.onPrimary, fontSize = 14.sp)
        }
    }
}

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
fun Confirmar(texto: String, cerrar: () -> Unit, aceptar: () -> Unit) =
    Modal(null, cerrar, confirmar = { aceptar(); cerrar() }, textoConfirmar = "Confirmar") {
        Text(texto)
    }

/** Aviso de un solo botón, con la misma forma que el resto de modales. */
@Composable
fun Aviso(texto: String, cerrar: () -> Unit) =
    Modal(null, cerrar, confirmar = cerrar, textoConfirmar = "Entendido", cancelar = false) {
        Text(texto)
    }

/** Ventana corta con uno o dos campos, en el modal homogéneo. */
@Composable
fun Formulario(
    titulo: String, etiquetas: List<String>, iniciales: List<String>, numerico: Boolean,
    cerrar: () -> Unit, guardar: (List<String>) -> Unit,
) {
    var valores by remember { mutableStateOf(iniciales) }
    Modal(titulo, cerrar, confirmar = { guardar(valores) }) {
        etiquetas.forEachIndexed { i, etiqueta ->
            CampoFormulario(
                valores[i], { nuevo -> valores = valores.mapIndexed { j, v -> if (i == j) nuevo else v } },
                etiqueta, Modifier.fillMaxWidth(), numerico = numerico,
            )
        }
    }
}


/** Filtro por periodo, igual en todas las listas. */
@Composable
fun Periodos(dias: Int, elegir: (Int) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    listOf("7 días" to 7, "30 días" to 30, "Todo" to 0).forEach { (t, d) -> FilterChip(dias == d, { elegir(d) }, { Text(t) }) }
}


/** Marca de selección en círculo, la misma del modal de deporte. */
@Composable
fun MarcaSeleccion(activa: Boolean) {
    Box(
        Modifier.size(24.dp).then(
            if (activa) Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
            else Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f), CircleShape)
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (activa) Text("✓", color = MaterialTheme.colorScheme.onPrimary, fontSize = 14.sp)
    }
}

/** Fila de elección exclusiva de modal: texto sin color y marca a la derecha. */
@Composable
fun FilaSeleccion(texto: String, activa: Boolean, elegir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = AltoFilaModal)
            .semantics { selected = activa }
            .clickable { elegir() }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(texto, Modifier.weight(1f), fontSize = 16.sp)
        MarcaSeleccion(activa)
    }
}
