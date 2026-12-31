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
import androidx.compose.ui.unit.sp
import com.bet.domain.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import java.time.Instant
import java.time.LocalDateTime
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.YearMonth
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.LocalDate

private val es = Locale.forLanguageTag("es")
private val formatoMes = DateTimeFormatter.ofPattern("MMMM yyyy", es)
private val formatoDia = DateTimeFormatter.ofPattern("d MMM yyyy", es)

/** Una línea por movimiento; al tocarla se edita o elimina. */
@Composable
fun Linea(vm: BetViewModel, m: Movimiento) {
    var menu by remember { mutableStateOf(false) }
    var editar by remember { mutableStateOf(false) }
    var borrar by remember { mutableStateOf(false) }
    val deposito = m.tipo == Movimiento.Tipo.DEPOSITO
    Box {
        Surface(Modifier.fillMaxWidth().height(AltoEstandar).clickable { menu = true }, shape = FormaCampo) {
            Row(Modifier.fillMaxHeight().padding(horizontal = 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (deposito) "Depósito" else "Retiro")
                    val nota = if (m.nota.isBlank()) "" else " · ${m.nota}"
                    Text("${m.fecha?.format(formatoDia)}$nota", fontSize = 13.sp, maxLines = 1)
                }
                Text((if (deposito) "+" else "−") + m.monto.texto())
            }
        }
        // Anclado al borde derecho de la tarjeta, no al izquierdo.
        Box(Modifier.align(Alignment.TopEnd)) {
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Editar") }, { menu = false; editar = true })
                DropdownMenuItem({ Text("Eliminar", color = Perdida) }, { menu = false; borrar = true })
            }
        }
    }
    if (editar) EditorMovimiento(vm, m) { editar = false }
    if (borrar) Confirmar("¿Eliminar este movimiento?", { borrar = false }) {
        vm.hacer { vm.avisarSiNegativo(vm.casos.borrarMovimiento(m)) }
    }
}

@Composable
fun EditorMovimiento(vm: BetViewModel, base: Movimiento, cerrar: () -> Unit) {
    var tipo by remember { mutableStateOf(base.tipo) }
    var monto by remember { mutableStateOf(if (base.id == 0L) "" else base.monto.editable()) }
    var nota by remember { mutableStateOf(base.nota) }
    var fecha by remember { mutableStateOf(base.fecha ?: LocalDateTime.now()) }
    var calendario by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(if (base.id != 0L) "Editar movimiento" else if (tipo == Movimiento.Tipo.DEPOSITO) "Nuevo depósito" else "Nuevo retiro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (base.id != 0L) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(tipo == Movimiento.Tipo.DEPOSITO, { tipo = Movimiento.Tipo.DEPOSITO }, { Text("Depósito") })
                    FilterChip(tipo == Movimiento.Tipo.RETIRO, { tipo = Movimiento.Tipo.RETIRO }, { Text("Retiro") })
                }
                OutlinedTextField(monto, { monto = it }, label = { Text("Monto") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), fontSize = 17.sp)
                    Box(Modifier.clickable { calendario = true }.padding(start = SEPARACION, top = 8.dp, bottom = 8.dp, end = 12.dp)) {
                        Icon(IconoCalendario, "Abrir calendario")
                    }
                }
                OutlinedTextField(nota, { nota = it.take(100) }, label = { Text("Nota (opcional)") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton({
                val d = leerDinero(monto)
                if (d == null) vm.aviso = "Monto no válido"
                else vm.hacer(cerrar) {
                    vm.avisarSiNegativo(vm.casos.guardarMovimiento(base.copy(tipo = tipo, monto = d, fecha = fecha, nota = nota)))
                }
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
    )
    if (calendario) Calendario(fecha.toLocalDate(), { calendario = false }) {
        fecha = LocalDateTime.of(it, fecha.toLocalTime())
        calendario = false
    }
}

/** Calendario compacto: un mes, celdas pequeñas. */
@Composable
fun Calendario(actual: LocalDate, cerrar: () -> Unit, elegir: (LocalDate) -> Unit) {
    var mes by remember { mutableStateOf(YearMonth.from(actual)) }
    AlertDialog(
        onDismissRequest = cerrar,
        confirmButton = { TextButton(cerrar) { Text("Cancelar") } },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ mes = mes.minusMonths(1) }) { Text("‹", fontSize = 22.sp) }
                    Text(mes.format(formatoMes))
                    TextButton({ mes = mes.plusMonths(1) }) { Text("›", fontSize = 22.sp) }
                }
                val vacias = mes.atDay(1).dayOfWeek.value - 1
                val celdas = List(vacias) { 0 } + (1..mes.lengthOfMonth()).toList()
                Row { "LMMJVSD".forEach { Box(Modifier.size(34.dp), Alignment.Center) { Text("$it", fontSize = 12.sp) } } }
                celdas.chunked(7).forEach { semana ->
                    Row {
                        (0..6).forEach { i ->
                            val dia = semana.getOrElse(i) { 0 }
                            val marcado = dia != 0 && mes.atDay(dia) == actual
                            Box(
                                Modifier.size(34.dp)
                                    .background(if (marcado) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                                    .clickable(enabled = dia != 0) { elegir(mes.atDay(dia)) },
                                Alignment.Center,
                            ) {
                                if (dia != 0) Text("$dia", fontSize = 13.sp,
                                    color = if (marcado) Color.White else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
fun Historial(vm: BetViewModel) {
    var dias by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Todos" to null, "Depósitos" to Movimiento.Tipo.DEPOSITO, "Retiros" to Movimiento.Tipo.RETIRO)
            .forEach { (nombre, tipo) -> FilterChip(vm.filtro == tipo, { vm.verHistorial(vm.cuentaAbierta, tipo) }, { Text(nombre) }) }
    }
    Periodos(dias) { dias = it }
    val hoy = LocalDate.now()
    val visibles = vm.historial.items.filter { enPeriodo(it.fecha?.toLocalDate(), dias, hoy) }
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(visibles, key = { it.id }) { Linea(vm, it) }
        if (visibles.isEmpty()) item { Text("No hay movimientos.") }
        // Al llegar al final se piden más.
        item(key = "fin-${vm.historial.items.size}") { LaunchedEffect(Unit) { vm.cargarMas() } }
    }
    }
}
