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
import java.time.LocalDate

@Composable
private fun Tarjeta(oscura: Boolean = false, alTocar: (() -> Unit)? = null, contenido: @Composable ColumnScope.() -> Unit) = Card(
    Modifier.fillMaxWidth().then(if (alTocar != null) Modifier.clickable(onClick = alTocar) else Modifier),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(
        containerColor = if (oscura) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (oscura) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    ),
) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = contenido) }

@Composable
private fun Opcion(icono: ImageVector, titulo: String, detalle: String, alTocar: () -> Unit) = Tarjeta(alTocar = alTocar) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(icono, null)
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 17.sp)
            Text(detalle, fontSize = 13.sp)
        }
        Icon(IconoAbrir, null)
    }
}

@Composable
private fun Confirmar(texto: String, cerrar: () -> Unit, aceptar: () -> Unit) = AlertDialog(
    onDismissRequest = cerrar, text = { Text(texto) },
    confirmButton = { TextButton({ aceptar(); cerrar() }) { Text("Confirmar") } },
    dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
)

/** Ventana corta con uno o dos campos. */
@Composable
private fun Formulario(
    titulo: String, etiquetas: List<String>, iniciales: List<String>, numerico: Boolean,
    cerrar: () -> Unit, guardar: (List<String>) -> Boolean,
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
        confirmButton = { TextButton({ if (guardar(valores)) cerrar() }) { Text("Guardar") } },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
    )
}

private fun saldoDe(vm: BetViewModel, c: Cuenta) = saldo(c.id, vm.movimientos, emptyList())

@Composable
private fun Inicio(vm: BetViewModel) {
    if (vm.cuentas.isEmpty()) Text("Crea tu primera cuenta en Ajustes, en Cuentas.")
    else if ((vm.dias ?: 7L) >= 7L) Text("Tienes un respaldo pendiente.")
    vm.cuentas.forEach { c ->
        Tarjeta(oscura = true) {
            Text("${c.nombre} · ${c.moneda}")
            Text(saldoDe(vm, c).texto(), fontSize = 36.sp)
            if (saldoDe(vm, c).centimos < 0) Text("Saldo negativo: revisa si falta un depósito")
        }
    }
}

@Composable
private fun Cuentas(vm: BetViewModel, abrir: (Long) -> Unit) {
    var nueva by remember { mutableStateOf(false) }
    vm.cuentas.forEach { c -> Opcion(IconoCuentas, c.nombre, "${saldoDe(vm, c).texto()} ${c.moneda}") { abrir(c.id) } }
    Button({ nueva = true }, Modifier.fillMaxWidth()) { Text("Nueva cuenta") }
    if (nueva) Formulario("Nueva cuenta", listOf("Nombre", "Moneda (USD, VES…)"), listOf("", ""), false, { nueva = false }) { v ->
        val ok = v.all { it.isNotBlank() }
        if (ok) vm.hacer { vm.repo.guardar(Cuenta(0, v[0].trim(), v[1].trim().uppercase().take(5))) }
        else vm.aviso = "Faltan datos"
        ok
    }
}

@Composable
private fun Detalle(vm: BetViewModel, c: Cuenta) {
    var nuevo by remember { mutableStateOf<Movimiento.Tipo?>(null) }
    var editando by remember { mutableStateOf<Movimiento?>(null) }
    var borrando by remember { mutableStateOf<Movimiento?>(null) }
    var renombrar by remember { mutableStateOf(false) }
    var borrarCuenta by remember { mutableStateOf(false) }

    Tarjeta(oscura = true) {
        Text("Saldo · ${c.moneda}")
        Text(saldoDe(vm, c).texto(), fontSize = 36.sp)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ nuevo = Movimiento.Tipo.DEPOSITO }, Modifier.weight(1f)) { Text("Depósito") }
        OutlinedButton({ nuevo = Movimiento.Tipo.RETIRO }, Modifier.weight(1f)) { Text("Retiro") }
    }
    vm.movimientos.filter { it.cuentaId == c.id }.forEach { m ->
        Tarjeta {
            val tipo = if (m.tipo == Movimiento.Tipo.DEPOSITO) "Depósito" else "Retiro"
            Text("$tipo · ${m.monto.texto()}", fontSize = 17.sp)
            Text("${m.fecha?.toLocalDate()}", fontSize = 13.sp)
            Row {
                TextButton({ editando = m }) { Text("Editar") }
                TextButton({ borrando = m }) { Text("Eliminar") }
            }
        }
    }
    Row {
        TextButton({ renombrar = true }) { Text("Renombrar cuenta") }
        TextButton({ borrarCuenta = true }) { Text("Eliminar cuenta") }
    }

    fun guardar(texto: String, base: Movimiento): Boolean {
        val d = leerDinero(texto)
        if (d == null) vm.aviso = "Monto no válido" else vm.hacer { vm.repo.guardar(base.copy(monto = d)) }
        return d != null
    }
    nuevo?.let { t ->
        val titulo = if (t == Movimiento.Tipo.DEPOSITO) "Depósito" else "Retiro"
        Formulario(titulo, listOf("Monto"), listOf(""), true, { nuevo = null }) { guardar(it[0], Movimiento(c.id, t, Dinero(0))) }
    }
    editando?.let { m ->
        Formulario("Editar monto", listOf("Monto"), listOf(m.monto.texto()), true, { editando = null }) { guardar(it[0], m) }
    }
    if (renombrar) Formulario("Renombrar", listOf("Nombre"), listOf(c.nombre), false, { renombrar = false }) { v ->
        val ok = v[0].isNotBlank()
        if (ok) vm.hacer { vm.repo.guardar(c.copy(nombre = v[0].trim())) }
        ok
    }
    borrando?.let { m -> Confirmar("¿Eliminar este movimiento?", { borrando = null }) { vm.hacer { vm.repo.borrar(m) } } }
    if (borrarCuenta) Confirmar("¿Eliminar la cuenta ${c.nombre}?", { borrarCuenta = false }) { vm.hacer { vm.repo.borrar(c) } }
}

@Composable
private fun Respaldo(vm: BetViewModel) {
    val context = LocalContext.current
    var porRestaurar by remember { mutableStateOf<Uri?>(null) }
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
        Text(vm.dias?.let { "Último respaldo hace $it días" } ?: "Aún no hay respaldos")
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
fun Principal(vm: BetViewModel) {
    var pestana by remember { mutableStateOf("Inicio") }
    var ruta by remember { mutableStateOf("") }
    var cuentaId by remember { mutableStateOf(0L) }
    val cuenta = vm.cuentas.firstOrNull { it.id == cuentaId }
    if (ruta == "detalle" && cuenta == null) ruta = "cuentas"
    val atras = { ruta = if (ruta == "detalle") "cuentas" else "" }
    BackHandler(enabled = ruta.isNotEmpty(), onBack = atras)

    Column(Modifier.fillMaxSize()) {
        key(pestana, ruta) {
            Column(
                Modifier.weight(1f).statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (ruta.isNotEmpty()) IconButton(atras) { Icon(IconoVolver, "Volver") }
                    Text(
                        when {
                            pestana == "Inicio" -> "BET"
                            ruta == "cuentas" -> "Cuentas"
                            ruta == "detalle" -> cuenta?.nombre.orEmpty()
                            ruta == "respaldo" -> "Respaldo"
                            else -> "Ajustes"
                        },
                        fontSize = 28.sp,
                    )
                }
                when {
                    pestana == "Inicio" -> Inicio(vm)
                    ruta == "cuentas" -> Cuentas(vm) { cuentaId = it; ruta = "detalle" }
                    ruta == "detalle" -> cuenta?.let { Detalle(vm, it) }
                    ruta == "respaldo" -> Respaldo(vm)
                    else -> {
                        Opcion(IconoCuentas, "Cuentas", "Saldos, depósitos y retiros") { ruta = "cuentas" }
                        Opcion(IconoRespaldo, "Respaldo", "Guardar y restaurar tus datos") { ruta = "respaldo" }
                    }
                }
            }
        }
        NavigationBar(containerColor = Color.White) {
            listOf("Inicio" to IconoInicio, "Ajustes" to IconoAjustes).forEach { (nombre, icono) ->
                NavigationBarItem(
                    selected = pestana == nombre, onClick = { pestana = nombre; ruta = "" },
                    icon = { Icon(icono, null) }, label = { Text(nombre) },
                )
            }
        }
    }
}
