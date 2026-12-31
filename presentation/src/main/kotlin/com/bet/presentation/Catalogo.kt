package com.bet.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.*

private fun titulo(l: Lista) = when (l) {
    Lista.DEPORTE -> "Deportes"
    Lista.COMPETICION -> "Competiciones"
    Lista.PARTICIPANTE -> "Equipos"
    Lista.JUGADOR -> "Atletas"
    Lista.MERCADO -> "Mercados"
}

private fun detalle(f: Ficha): String {
    val datos = buildList {
        if (f.tipoEvento == TipoEvento.ENFRENTAMIENTO) add("Enfrentamiento")
        if (f.tipoEvento == TipoEvento.VARIOS_PARTICIPANTES) add("Varios participantes")
        if (f.usaLinea) add("Usa línea")
        if (f.esDeJugador) add("De jugador")
        if (f.oculto) add("Oculto")
    }
    return datos.joinToString(" · ")
}

fun tituloCatalogo(vm: BetViewModel): String = vm.listaAbierta?.let { titulo(it) }
    ?: vm.fichas.firstOrNull { it.id == vm.deporteAbierto }?.nombre ?: "Catálogo"

@Composable
fun Catalogo(vm: BetViewModel) {
    val lista = vm.listaAbierta
    when {
        lista != null -> Nombres(vm, lista, vm.deporteAbierto)
        vm.deporteAbierto != 0L -> listOf(Lista.COMPETICION, Lista.PARTICIPANTE, Lista.JUGADOR, Lista.MERCADO).forEach { l ->
            val cuantos = vm.fichas.count { it.lista == l && it.deporteId == vm.deporteAbierto }
            val icono = when (l) {
                Lista.COMPETICION -> IconoTrofeo
                Lista.PARTICIPANTE -> IconoEscudo
                Lista.JUGADOR -> IconoAtleta
                else -> IconoMercado
            }
            Opcion(icono, titulo(l), "$cuantos") { vm.listaAbierta = l }
        }
        else -> Nombres(vm, Lista.DEPORTE, 0)
    }
}

@Composable
private fun Nombres(vm: BetViewModel, lista: Lista, deporteId: Long) {
    var texto by remember { mutableStateOf("") }
    var nueva by remember { mutableStateOf(false) }
    val deportes = lista == Lista.DEPORTE
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(texto, { texto = it }, Modifier.weight(1f), placeholder = { Text("Buscar") },
            singleLine = true, shape = FormaCampo)
        FilledIconButton({ nueva = true }) { Icon(IconoNueva, "Agregar") }
    }
    val encontradas = buscar(vm.fichas, lista, deporteId, texto, 1, Int.MAX_VALUE / 2).items
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (encontradas.isEmpty()) item { Text("No hay nombres.") }
        if (deportes) items(encontradas.chunked(2)) { par ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                par.forEach { f -> Box(Modifier.weight(1f)) { Fila(vm, f) } }
                if (par.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        else items(encontradas, key = { it.id }) { Fila(vm, it) }
    }
    }
    if (nueva) Editor(vm, Ficha(0, lista, texto, deporteId)) { nueva = false }
}

@Composable
private fun Fila(vm: BetViewModel, f: Ficha) {
    var menu by remember { mutableStateOf(false) }
    var editar by remember { mutableStateOf(false) }
    var unir by remember { mutableStateOf(false) }
    var borrar by remember { mutableStateOf(false) }
    val esDeporte = f.lista == Lista.DEPORTE

    val opciones = @Composable {
        Box {
            IconButton({ menu = true }) { Icon(IconoMas, "Opciones") }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Editar") }, { menu = false; editar = true })
                DropdownMenuItem({ Text("Unir con…") }, { menu = false; unir = true })
                DropdownMenuItem({ Text(if (f.oculto) "Mostrar" else "Ocultar") },
                    { menu = false; vm.hacer { vm.casos.catalogo.guardar(f.copy(oculto = !f.oculto)) } })
                DropdownMenuItem({ Text("Eliminar", color = Perdida) }, { menu = false; borrar = true })
            }
        }
    }
    if (esDeporte) {
        // Recuadro con la cantidad de equipos.
        Surface(
            Modifier.fillMaxWidth().height(120.dp).clickable { vm.deporteAbierto = f.id },
            shape = FormaCampo, color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(start = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(f.nombre, Modifier.weight(1f), fontSize = 16.sp, maxLines = 1)
                    opciones()
                }
                Text("${vm.fichas.count { it.lista == Lista.PARTICIPANTE && it.deporteId == f.id }}", fontSize = 30.sp)
                Text(if (f.oculto) "equipos · oculto" else "equipos", fontSize = 12.sp)
            }
        }
    } else Surface(
        Modifier.fillMaxWidth().height(AltoEstandar).clickable { menu = true },
        shape = FormaCampo, color = MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.fillMaxHeight().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.nombre, fontSize = 16.sp, maxLines = 1)
                if (detalle(f).isNotEmpty()) Text(detalle(f), fontSize = 11.sp, maxLines = 1)
            }
            opciones()
        }
    }
    if (editar) Editor(vm, f) { editar = false }
    if (unir) Union(vm, f) { unir = false }
    if (borrar) Confirmar("¿Eliminar ${f.nombre}?", { borrar = false }) { vm.hacer { vm.casos.catalogo.eliminar(f) } }
}

@Composable
private fun Marca(texto: String, activa: Boolean, cambiar: (Boolean) -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(activa, cambiar)
        Text(texto)
    }

@Composable
private fun Editor(vm: BetViewModel, base: Ficha, cerrar: () -> Unit) {
    if (base.lista == Lista.PARTICIPANTE) {
        EditorEquipo(vm, base, cerrar)
        return
    }
    // Deporte nuevo: enfrentamiento marcado por defecto, para que el
    // control siempre muestre el elegido.
    var f by remember {
        mutableStateOf(
            if (base.lista == Lista.DEPORTE && base.tipoEvento == null)
                base.copy(tipoEvento = TipoEvento.ENFRENTAMIENTO) else base
        )
    }
    // Modal compacto: padding 18dp, título 20sp, separaciones 12dp,
    // sin sobrar por abajo.
    Dialog(onDismissRequest = cerrar) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (base.id == 0L) "Agregar" else "Editar", fontSize = 20.sp)
                CampoFormulario(f.nombre, { f = f.copy(nombre = it.take(60)) }, "Nombre", Modifier.fillMaxWidth())
                if (f.lista == Lista.DEPORTE) {
                    // El tipo no cambia cuando el deporte ya existe.
                    TiposDeporte(f.tipoEvento, habilitado = base.id == 0L) { f = f.copy(tipoEvento = it) }
                }
                if (f.lista == Lista.MERCADO) {
                    Marca("Usa línea", f.usaLinea) { f = f.copy(usaLinea = it) }
                    Marca("Es de jugador", f.esDeJugador) { f = f.copy(esDeJugador = it) }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.End) {
                    TextButton(cerrar) { Text("Cancelar") }
                    TextButton({ vm.hacer(cerrar) { vm.casos.catalogo.guardar(f) } }) { Text("Guardar") }
                }
            }
        }
    }
}

/**
 * Agregar o editar un equipo en hoja de alto según contenido: buscador y lista desplazable de
 * competiciones con casillas, contador de seleccionadas y crear una
 * competición nueva sin salir. Escala con muchas competiciones.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorEquipo(vm: BetViewModel, base: Ficha, cerrar: () -> Unit) {
    var f by remember { mutableStateOf(base) }
    var texto by remember { mutableStateOf("") }
    var creando by remember { mutableStateOf(false) }
    var nombreNueva by remember { mutableStateOf("") }
    val comps = vm.fichas.filter { it.lista == Lista.COMPETICION && it.deporteId == f.deporteId }
    val visibles = comps.filter { normalizar(texto) in normalizar(it.nombre) }
    ModalBottomSheet(onDismissRequest = cerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (base.id == 0L) "Agregar equipo" else "Editar equipo", fontSize = 20.sp)
            CampoFormulario(f.nombre, { f = f.copy(nombre = it.take(60)) }, "Nombre", Modifier.fillMaxWidth())
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CampoFormulario(texto, { texto = it }, "Buscar competición", Modifier.fillMaxWidth())
                Text(
                    if (f.competiciones.size == 1) "1 seleccionada" else "${f.competiciones.size} seleccionadas",
                    Modifier.fillMaxWidth(), fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
            // Alto según contenido; con muchas competiciones crece hasta
            // este máximo y la lista se desplaza.
            LazyColumn(Modifier.heightIn(max = 300.dp)) {
                if (visibles.isEmpty()) item { Text("No hay competiciones.") }
                items(visibles, key = { it.id }) { c ->
                    val marcada = c.id in f.competiciones
                    Row(
                        Modifier.fillMaxWidth().height(48.dp).clickable {
                            f = f.copy(competiciones = if (marcada) f.competiciones - c.id else f.competiciones + c.id)
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(c.nombre, Modifier.weight(1f), fontSize = 16.sp)
                        Checkbox(marcada, {
                            f = f.copy(competiciones = if (it) f.competiciones + c.id else f.competiciones - c.id)
                        })
                    }
                }
            }
            if (creando) Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CampoFormulario(nombreNueva, { nombreNueva = it.take(60) }, "Nueva competición", Modifier.weight(1f))
                Button({
                    val nombre = nombreNueva.trim()
                    if (nombre.isNotEmpty()) vm.hacer {
                        val igual = vm.casos.catalogo.ver().firstOrNull {
                            it.lista == Lista.COMPETICION && it.deporteId == f.deporteId &&
                                normalizar(it.nombre) == normalizar(nombre)
                        }
                        if (igual == null) vm.casos.catalogo.guardar(Ficha(0, Lista.COMPETICION, nombre, f.deporteId))
                        val creada = vm.casos.catalogo.ver().first {
                            it.lista == Lista.COMPETICION && it.deporteId == f.deporteId &&
                                normalizar(it.nombre) == normalizar(nombre)
                        }
                        f = f.copy(competiciones = f.competiciones + creada.id)
                        nombreNueva = ""
                        creando = false
                    }
                }, Modifier.height(AltoCampo), shape = FormaFormulario) { Text("Agregar") }
            } else TextButton({ creando = true }) { Text("+ Nueva competición") }
            Row(Modifier.fillMaxWidth(), Arrangement.End) {
                TextButton(cerrar) { Text("Cancelar") }
                TextButton({ vm.hacer(cerrar) { vm.casos.catalogo.guardar(f) } }) { Text("Guardar") }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Union(vm: BetViewModel, origen: Ficha, cerrar: () -> Unit) {
    var texto by remember { mutableStateOf("") }
    var destino by remember { mutableStateOf<Ficha?>(null) }
    val elegido = destino
    if (elegido != null) {
        Confirmar("\"${origen.nombre}\" desaparecerá y quedará \"${elegido.nombre}\". No se puede deshacer.", cerrar) {
            vm.hacer { vm.casos.catalogo.unir(origen, elegido) }
        }
        return
    }
    val opciones = vm.fichas.filter {
        it.id != origen.id && it.lista == origen.lista && it.deporteId == origen.deporteId &&
            normalizar(texto) in normalizar(it.nombre)
    }.take(5)
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Unir ${origen.nombre} con") },
        text = {
            Column {
                OutlinedTextField(texto, { texto = it }, label = { Text("Buscar") }, singleLine = true)
                opciones.forEach { o -> TextButton({ destino = o }) { Text(o.nombre) } }
                if (opciones.isEmpty()) Text("No hay otro nombre para unir.")
            }
        },
        confirmButton = { TextButton(cerrar) { Text("Cancelar") } },
    )
}
