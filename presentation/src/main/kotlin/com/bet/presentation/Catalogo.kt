package com.bet.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.*

private fun titulo(l: Lista) = when (l) {
    Lista.DEPORTE -> "Deportes"
    Lista.COMPETICION -> "Competiciones"
    Lista.PARTICIPANTE -> "Equipos y participantes"
    Lista.JUGADOR -> "Jugadores"
    Lista.MERCADO -> "Mercados"
    Lista.CASA -> "Casas"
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
        lista != null -> Nombres(vm, lista, if (lista == Lista.CASA) 0 else vm.deporteAbierto)
        vm.deporteAbierto != 0L -> listOf(Lista.COMPETICION, Lista.PARTICIPANTE, Lista.JUGADOR, Lista.MERCADO).forEach { l ->
            val cuantos = vm.fichas.count { it.lista == l && it.deporteId == vm.deporteAbierto }
            Opcion(IconoCatalogo, titulo(l), "$cuantos") { vm.listaAbierta = l }
        }
        else -> {
            Opcion(IconoCatalogo, "Casas", "${vm.fichas.count { it.lista == Lista.CASA }}") { vm.listaAbierta = Lista.CASA }
            Text("Deportes")
            Nombres(vm, Lista.DEPORTE, 0)
        }
    }
}

@Composable
private fun Nombres(vm: BetViewModel, lista: Lista, deporteId: Long) {
    var texto by remember { mutableStateOf("") }
    var pagina by remember { mutableStateOf(1) }
    var nueva by remember { mutableStateOf(false) }
    val p = buscar(vm.fichas, lista, deporteId, texto, pagina)

    OutlinedTextField(texto, { texto = it; pagina = 1 }, Modifier.fillMaxWidth(), label = { Text("Buscar") }, singleLine = true)
    p.items.forEach { f -> key(f.id) { Fila(vm, f) } }
    if (p.items.isEmpty()) Text("No hay nombres.")
    Paginador(p.numero, p.total) { pagina = it }
    Button({ nueva = true }, Modifier.fillMaxWidth()) { Text("Agregar") }
    if (nueva) Editor(vm, Ficha(0, lista, texto, deporteId)) { nueva = false }
}

@Composable
private fun Fila(vm: BetViewModel, f: Ficha) {
    var menu by remember { mutableStateOf(false) }
    var editar by remember { mutableStateOf(false) }
    var unir by remember { mutableStateOf(false) }
    var borrar by remember { mutableStateOf(false) }
    val esDeporte = f.lista == Lista.DEPORTE

    Tarjeta(alTocar = { if (esDeporte) vm.deporteAbierto = f.id else menu = true }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.nombre, fontSize = 17.sp)
                if (detalle(f).isNotEmpty()) Text(detalle(f), fontSize = 13.sp)
            }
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
                    Text("Competiciones")
                    vm.fichas.filter { it.lista == Lista.COMPETICION && it.deporteId == f.deporteId }.forEach { c ->
                        Marca(c.nombre, c.id in f.competiciones) {
                            f = f.copy(competiciones = if (it) f.competiciones + c.id else f.competiciones - c.id)
                        }
                    }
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
