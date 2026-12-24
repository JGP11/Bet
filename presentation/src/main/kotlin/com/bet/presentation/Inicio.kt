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
    if (vm.cuentas.isEmpty()) Text("Crea tu primera cuenta en Ajustes, en Cuentas.")
    else if ((vm.dias ?: 7L) >= 7L) Text("Tienes un respaldo pendiente.")
    vm.cuentas.forEach { r ->
        Tarjeta(oscura = true) {
            Text("${r.cuenta.nombre} · ${r.cuenta.moneda}")
            Text(r.saldo.texto(), fontSize = 36.sp)
            if (r.saldo.centimos < 0) Text("Saldo negativo: revisa si falta un depósito")
        }
    }
}
