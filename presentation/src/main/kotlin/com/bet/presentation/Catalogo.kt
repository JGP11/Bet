package com.bet.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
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
    var pagina by remember { mutableStateOf(1) }
    var nueva by remember { mutableStateOf(false) }
    // Las filas que caben en esta pantalla; la paginación queda fija abajo.
    val alto = LocalConfiguration.current.screenHeightDp
    val deportes = lista == Lista.DEPORTE
    val caben = if (deportes) ((alto - 300) / 128).coerceIn(2, 6) * 2 else ((alto - 320) / 60).coerceIn(4, 14)
    val p = buscar(vm.fichas, lista, deporteId, texto, pagina, caben)

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(texto, { texto = it; pagina = 1 }, Modifier.weight(1f), placeholder = { Text("Buscar") },
            singleLine = true, shape = FormaCampo)
        FilledIconButton({ nueva = true }) { Icon(IconoNueva, "Agregar") }
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (p.items.isEmpty()) Text("No hay nombres.")
        if (deportes) p.items.chunked(2).forEach { par ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                par.forEach { f -> key(f.id) { Box(Modifier.weight(1f)) { Fila(vm, f) } } }
                if (par.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        else p.items.forEach { f -> key(f.id) { Fila(vm, f) } }
    }
    Paginador(p.numero, p.total) { pagina = it }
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
                DropdownMenuItem({ Text("Eliminar") }, { menu = false; borrar = true })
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
        Modifier.fillMaxWidth().height(52.dp).clickable { menu = true },
        shape = FormaCampo, color = MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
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
    var f by remember { mutableStateOf(base) }
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(if (base.id == 0L) "Agregar" else "Editar") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(f.nombre, { f = f.copy(nombre = it.take(60)) }, label = { Text("Nombre") }, singleLine = true)
                if (f.lista == Lista.DEPORTE) {
                    // El tipo no cambia cuando el deporte ya existe.
                    listOf("Enfrentamiento" to TipoEvento.ENFRENTAMIENTO, "Varios participantes" to TipoEvento.VARIOS_PARTICIPANTES)
                        .forEach { (nombre, tipo) ->
                            FilterChip(f.tipoEvento == tipo, { f = f.copy(tipoEvento = tipo) }, { Text(nombre) }, enabled = base.id == 0L)
                        }
                }
                if (f.lista == Lista.MERCADO) {
                    Marca("Usa línea", f.usaLinea) { f = f.copy(usaLinea = it) }
                    Marca("Es de jugador", f.esDeJugador) { f = f.copy(esDeJugador = it) }
                }
                if (f.lista == Lista.PARTICIPANTE) {
                    Text("Juega en", fontSize = 13.sp)
                    val comps = vm.fichas.filter { it.lista == Lista.COMPETICION && it.deporteId == f.deporteId }
                    comps.filter { it.id in f.competiciones }.forEach { c ->
                        InputChip(true, { f = f.copy(competiciones = f.competiciones - c.id) }, { Text("${c.nombre}  ✕") })
                    }
                    Selector("Agregar competición", comps.filter { it.id !in f.competiciones }.map { Elemento(it.id, it.nombre) },
                        0, { f = f.copy(competiciones = f.competiciones + it) })
                }
            }
        },
        confirmButton = { TextButton({ vm.hacer(cerrar) { vm.casos.catalogo.guardar(f) } }) { Text("Guardar") } },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
    )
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
