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
        Surface(Modifier.fillMaxWidth().clickable { menu = true }, shape = RoundedCornerShape(12.dp)) {
            Row(Modifier.padding(16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (deposito) "Depósito" else "Retiro")
                    val nota = if (m.nota.isBlank()) "" else " · ${m.nota}"
                    Text("${m.fecha?.format(formatoDia)}$nota", fontSize = 13.sp, maxLines = 1)
                }
                Text((if (deposito) "+" else "−") + m.monto.texto())
            }
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text("Editar") }, { menu = false; editar = true })
            DropdownMenuItem({ Text("Eliminar") }, { menu = false; borrar = true })
        }
    }
    if (editar) EditorMovimiento(vm, m) { editar = false }
    if (borrar) Confirmar("¿Eliminar este movimiento?", { borrar = false }) {
        vm.hacer { vm.avisarSiNegativo(vm.casos.borrarMovimiento(m)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
                OutlinedButton({ calendario = true }, Modifier.fillMaxWidth()) { Text("Fecha: ${fecha.format(formatoDia)}") }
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
    if (calendario) {
        val estado = rememberDatePickerState(fecha.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { calendario = false },
            confirmButton = {
                TextButton({
                    estado.selectedDateMillis?.let {
                        fecha = LocalDateTime.of(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate(), fecha.toLocalTime())
                    }
                    calendario = false
                }) { Text("Aceptar") }
            },
        ) { DatePicker(estado) }
    }
}

@Composable
fun Historial(vm: BetViewModel, modifier: Modifier) = LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Todos" to null, "Depósitos" to Movimiento.Tipo.DEPOSITO, "Retiros" to Movimiento.Tipo.RETIRO)
                .forEach { (nombre, tipo) -> FilterChip(vm.filtro == tipo, { vm.verHistorial(vm.cuentaAbierta, tipo) }, { Text(nombre) }) }
        }
    }
    vm.historial.groupBy { it.fecha?.format(formatoMes).orEmpty() }.forEach { (mes, lista) ->
        item(key = mes) { Text(mes.replaceFirstChar { it.uppercase() }, Modifier.padding(top = 8.dp)) }
        items(lista, key = { it.id }) { Linea(vm, it) }
    }
    item(key = "fin-${vm.historial.size}") { LaunchedEffect(Unit) { vm.cargarMas() } }
}
