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
fun Detalle(vm: BetViewModel, r: ResumenCuenta, verTodos: () -> Unit) {
    var nuevo by remember { mutableStateOf<Movimiento.Tipo?>(null) }
    Tarjeta(oscura = true) {
        Text("Saldo · ${r.cuenta.moneda}")
        Text(r.saldo.texto(), fontSize = 36.sp)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ nuevo = Movimiento.Tipo.DEPOSITO }, Modifier.weight(1f)) { Text("Depósito") }
        OutlinedButton({ nuevo = Movimiento.Tipo.RETIRO }, Modifier.weight(1f)) { Text("Retiro") }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("Últimos movimientos")
        TextButton(verTodos) { Text("Ver todos") }
    }
    if (r.ultimos.isEmpty()) Text("Aún no hay movimientos.")
    r.ultimos.forEach { m -> key(m.id) { Linea(vm, m) } }
    nuevo?.let { t -> EditorMovimiento(vm, Movimiento(r.cuenta.id, t, Dinero(0), fecha = LocalDateTime.now())) { nuevo = null } }
}
