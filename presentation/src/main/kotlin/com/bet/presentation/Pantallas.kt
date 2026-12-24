package com.bet.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.*
import java.time.LocalDate

@Composable
private fun Tarjeta(oscura: Boolean = false, contenido: @Composable ColumnScope.() -> Unit) = Card(
    Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(
        containerColor = if (oscura) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (oscura) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    ),
) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = contenido) }

@Composable
fun Inicio(vm: BetViewModel) {
    if (vm.cuentas.isEmpty()) Text("Crea tu primera cuenta en Ajustes.")
    if (vm.cuentas.isNotEmpty() && (vm.dias ?: 7L) >= 7L) Text("Haz un respaldo en Ajustes.")
    vm.cuentas.forEach { c ->
        val s = saldo(c.id, vm.movimientos, emptyList())
        Tarjeta(oscura = true) {
            Text("${c.nombre} · ${c.moneda}")
            Text(s.texto(), fontSize = 36.sp)
            if (s.centimos < 0) Text("Saldo negativo: revisa si falta un depósito")
        }
    }
}

@Composable
fun Ajustes(vm: BetViewModel) {
    var nombre by remember { mutableStateOf("") }
    var moneda by remember { mutableStateOf("") }
    val context = LocalContext.current
    var porRestaurar by remember { mutableStateOf<android.net.Uri?>(null) }
    val guardar = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) vm.hacer {
            val texto = vm.repo.exportar()
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(texto.toByteArray()) }
            vm.acceso.respaldado()
            vm.aviso = "Respaldo guardado"
        }
    }
    val abrir = rememberLauncherForActivityResult(OpenDocument()) { porRestaurar = it }

    Tarjeta {
        Text("Nueva cuenta", fontSize = 18.sp)
        OutlinedTextField(nombre, { nombre = it }, Modifier.fillMaxWidth(), label = { Text("Nombre") })
        OutlinedTextField(moneda, { moneda = it.uppercase().take(5) }, Modifier.fillMaxWidth(), label = { Text("Moneda (USD, VES…)") })
        Button({
            if (nombre.isBlank() || moneda.isBlank()) vm.aviso = "Faltan datos"
            else {
                val nueva = Cuenta(0, nombre.trim(), moneda.trim())
                vm.hacer { vm.repo.guardar(nueva); nombre = ""; moneda = "" }
            }
        }, Modifier.fillMaxWidth()) { Text("Agregar") }
    }
    vm.cuentas.forEach { c -> key(c.id) { CuentaDetalle(vm, c) } }
    Tarjeta {
        Text("Respaldo", fontSize = 18.sp)
        Button({ guardar.launch("bet-${LocalDate.now()}.json") }, Modifier.fillMaxWidth()) { Text("Guardar respaldo") }
        OutlinedButton({ abrir.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) { Text("Restaurar") }
    }
    porRestaurar?.let { uri ->
        Confirmar("Restaurar reemplaza todos los datos actuales.", { porRestaurar = null }) {
            vm.hacer {
                val texto = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                vm.repo.importar(texto)
                vm.aviso = "Datos restaurados"
            }
        }
    }
}

@Composable
private fun Confirmar(texto: String, cerrar: () -> Unit, aceptar: () -> Unit) = AlertDialog(
    onDismissRequest = cerrar, text = { Text(texto) },
    confirmButton = { TextButton({ aceptar(); cerrar() }) { Text("Confirmar") } },
    dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
)

@Composable
private fun CuentaDetalle(vm: BetViewModel, c: Cuenta) = Tarjeta {
    var monto by remember { mutableStateOf("") }
    var editando by remember { mutableStateOf<Movimiento?>(null) }
    var borrando by remember { mutableStateOf<Movimiento?>(null) }
    var borrarCuenta by remember { mutableStateOf(false) }
    var nombre by remember { mutableStateOf(c.nombre) }

    OutlinedTextField(nombre, { nombre = it }, Modifier.fillMaxWidth(), label = { Text("Cuenta · ${c.moneda}") })
    Row {
        TextButton({ if (nombre.isNotBlank()) { val n = c.copy(nombre = nombre.trim()); vm.hacer { vm.repo.guardar(n) } } }) { Text("Renombrar") }
        TextButton({ borrarCuenta = true }) { Text("Eliminar cuenta") }
    }
    OutlinedTextField(
        monto, { monto = it }, Modifier.fillMaxWidth(),
        label = { Text(if (editando == null) "Monto" else "Nuevo monto") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
    fun aplicar(tipo: Movimiento.Tipo) {
        val d = leerDinero(monto)
        if (d == null) { vm.aviso = "Monto no válido"; return }
        val m = editando?.copy(tipo = tipo, monto = d) ?: Movimiento(c.id, tipo, d)
        vm.hacer { vm.repo.guardar(m); monto = ""; editando = null }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ aplicar(Movimiento.Tipo.DEPOSITO) }, Modifier.weight(1f)) { Text("Depósito") }
        OutlinedButton({ aplicar(Movimiento.Tipo.RETIRO) }, Modifier.weight(1f)) { Text("Retiro") }
    }
    vm.movimientos.filter { it.cuentaId == c.id }.forEach { m ->
        Text("${m.fecha?.toLocalDate()} · ${if (m.tipo == Movimiento.Tipo.DEPOSITO) "Depósito" else "Retiro"} · ${m.monto.texto()}")
        Row {
            TextButton({ editando = m; monto = m.monto.texto() }) { Text("Editar") }
            TextButton({ borrando = m }) { Text("Eliminar") }
        }
    }
    borrando?.let { m -> Confirmar("¿Eliminar este movimiento?", { borrando = null }) { vm.hacer { vm.repo.borrar(m) } } }
    if (borrarCuenta) Confirmar("¿Eliminar la cuenta ${c.nombre}?", { borrarCuenta = false }) { vm.hacer { vm.repo.borrar(c) } }
}

@Composable
fun Principal(vm: BetViewModel) {
    var pestana by remember { mutableStateOf("Inicio") }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(pestana, fontSize = 28.sp)
            if (pestana == "Inicio") Inicio(vm) else Ajustes(vm)
        }
        HorizontalDivider()
        Row {
            listOf("Inicio", "Ajustes").forEach {
                TextButton({ pestana = it }, Modifier.weight(1f).height(64.dp)) {
                    Text(it, fontSize = if (it == pestana) 18.sp else 14.sp)
                }
            }
        }
    }
}
