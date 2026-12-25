package com.bet.presentation

import android.net.Uri
import androidx.compose.runtime.saveable.rememberSaveable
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

@Composable
fun Cuentas(vm: BetViewModel, abrir: (Long) -> Unit, verTodas: () -> Unit) {
    var nueva by remember { mutableStateOf(false) }
    vm.cuentas.take(3).forEach { r -> FilaCuenta(vm, r, abrir) }
    if (vm.cuentas.size > 3) TextButton(verTodas, Modifier.fillMaxWidth()) { Text("Ver todas (${vm.cuentas.size})") }
    Button({ nueva = true }, Modifier.fillMaxWidth()) { Text("Nueva cuenta") }
    if (nueva) Formulario("Nueva cuenta", listOf("Nombre", "Moneda (USD, VES…)"), listOf("", ""), false, { nueva = false }) { v ->
        vm.hacer({ nueva = false }) { vm.casos.guardarCuenta(Cuenta(0, v[0], v[1])) }
    }
}

@Composable
fun TodasCuentas(vm: BetViewModel, abrir: (Long) -> Unit) {
    var pagina by rememberSaveable { mutableStateOf(1) }
    val p = paginar(vm.cuentas, pagina, 5)
    p.items.forEach { r -> FilaCuenta(vm, r, abrir) }
    Paginador(p.numero, p.total) { pagina = it }
}

@Composable
private fun FilaCuenta(vm: BetViewModel, r: ResumenCuenta, abrir: (Long) -> Unit) = Tarjeta(alTocar = { abrir(r.cuenta.id) }) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(r.cuenta.nombre, fontSize = 17.sp)
            Text("${r.saldo.texto()} ${r.cuenta.moneda}", fontSize = 13.sp)
        }
        IconButton({ vm.hacer { vm.casos.elegirCuentaInicio(r.cuenta.id) } }) {
            Icon(
                if (r.enInicio) IconoEstrella else IconoEstrellaVacia,
                if (r.enInicio) "Se muestra en Inicio" else "Mostrar en Inicio",
            )
        }
    }
}
