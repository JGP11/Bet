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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Detalle(vm: BetViewModel, r: ResumenCuenta, verTodos: () -> Unit) {
    var nuevo by remember { mutableStateOf<Movimiento.Tipo?>(null) }
    var lista by remember { mutableStateOf(false) }
    var agregar by remember { mutableStateOf(false) }
    val b = r.billeteras.firstOrNull { it.moneda == vm.monedaAbierta } ?: r.billeteras.firstOrNull() ?: return
    if (b.moneda != vm.monedaAbierta) vm.monedaAbierta = b.moneda

    Tarjeta(oscura = true, alto = null, alTocar = { lista = true }) {
        Text("${b.moneda}  ▾", fontSize = 15.sp)
        Text(b.saldo.texto(), fontSize = 36.sp)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ nuevo = Movimiento.Tipo.DEPOSITO }, Modifier.weight(1f)) { Text("Depósito") }
        OutlinedButton({ nuevo = Movimiento.Tipo.RETIRO }, Modifier.weight(1f)) { Text("Retiro") }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("Últimos movimientos")
        TextButton(verTodos) { Text("Ver todos") }
    }
    if (b.ultimos.isEmpty()) Text("Aún no hay movimientos.")
    b.ultimos.forEach { m -> key(m.id) { Linea(vm, m) } }
    nuevo?.let { t ->
        val base = Movimiento(r.cuenta.id, t, Dinero(0), fecha = LocalDateTime.now(), moneda = b.moneda)
        EditorMovimiento(vm, base) { nuevo = null }
    }
    if (lista) HojaModal({ lista = false }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Moneda", fontSize = 20.sp)
                Text("En Inicio", fontSize = 13.sp)
            }
            Spacer(Modifier.height(12.dp))
            r.billeteras.forEach { w ->
                Row(Modifier.fillMaxWidth().height(AltoFilaModal), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${w.moneda} · ${w.saldo.texto()}",
                        Modifier.weight(1f).clickable { vm.monedaAbierta = w.moneda; lista = false },
                        fontSize = 17.sp,
                    )
                    RadioButton(w.enInicio, { vm.hacer { vm.casos.elegirInicio(r.cuenta.id, w.moneda) } })
                }
                HorizontalDivider()
            }
            TextButton({ lista = false; agregar = true }) { Text("+ Agregar moneda") }
        }
    }
    if (agregar) Formulario("Agregar moneda", listOf("Moneda (USD, BS…)"), listOf(""), false, { agregar = false }) { v ->
        vm.hacer({ agregar = false; vm.monedaAbierta = v[0].trim().uppercase().take(5) }) {
            vm.casos.agregarMoneda(r.cuenta, v[0])
        }
    }
}
