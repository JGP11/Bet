package com.bet.presentation

import android.net.Uri
import androidx.compose.foundation.border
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
    vm.cuentas.take(3).forEach { r -> FilaCuenta(r, abrir) }
    if (vm.cuentas.size > 3) TextButton(verTodas, Modifier.fillMaxWidth()) { Text("Ver todas (${vm.cuentas.size})") }
    Button({ nueva = true }, Modifier.fillMaxWidth()) { Text("Nueva cuenta") }
    if (nueva) Formulario("Nueva cuenta", listOf("Casa", "Moneda (USD, BS…)"), listOf("", ""), false, { nueva = false }) { v ->
        vm.hacer({ nueva = false }) { vm.casos.guardarCuenta(Cuenta(0, v[0], listOf(v[1]))) }
    }
}

@Composable
fun TodasCuentas(vm: BetViewModel, abrir: (Long) -> Unit) {
    var pagina by rememberSaveable { mutableStateOf(1) }
    var total by remember { mutableStateOf(1) }
    Column(Modifier.fillMaxSize()) {
        Llenar(84.dp) { caben ->
            val p = paginar(vm.cuentas, pagina, caben)
            total = p.total
            p.items.forEach { r -> Box(Modifier.height(84.dp)) { FilaCuenta(r, abrir) } }
        }
        Paginador(pagina.coerceAtMost(total), total) { pagina = it }
    }
}

@Composable
private fun FilaCuenta(r: ResumenCuenta, abrir: (Long) -> Unit) {
    val borde = if (r.enInicio) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp)) else Modifier
    Box(borde) {
        Opcion(IconoCuentas, r.cuenta.nombre, r.cuenta.monedas.joinToString(" · ")) { abrir(r.cuenta.id) }
    }
}
