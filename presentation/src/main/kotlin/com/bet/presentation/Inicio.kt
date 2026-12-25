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

@Composable
fun Inicio(vm: BetViewModel) {
    Spacer(Modifier.height(12.dp))
    val r = vm.cuentas.firstOrNull()
    if (r == null) Text("Crea tu primera cuenta en Ajustes, en Cuentas.")
    else Tarjeta(oscura = true) {
        Text("${r.cuenta.nombre} · ${r.cuenta.moneda}")
        Text(r.saldo.texto(), fontSize = 36.sp)
        if (r.saldo.centimos < 0) Text("Saldo negativo: revisa si falta un depósito")
    }
}

/** Ajustes: elegir la cuenta que se ve en Inicio. */
@Composable
fun CuentaInicio(vm: BetViewModel) {
    var pagina by remember { mutableStateOf(1) }
    val p = paginar(vm.cuentas, pagina, 5)
    p.items.forEach { r ->
        val elegida = r.cuenta.id == vm.cuentas.firstOrNull()?.cuenta?.id
        Opcion(IconoCuentas, r.cuenta.nombre, if (elegida) "Se muestra en Inicio" else r.cuenta.moneda) {
            vm.hacer { vm.casos.elegirCuentaInicio(r.cuenta.id) }
        }
    }
    Paginador(p.numero, p.total) { pagina = it }
}
