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
fun Respaldo(vm: BetViewModel) {
    val context = LocalContext.current
    var porRestaurar by remember { mutableStateOf<Uri?>(null) }
    val guardar = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) vm.hacer {
            val texto = vm.casos.exportar()
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(texto.toByteArray()) }
            vm.casos.respaldoGuardado()
            vm.aviso = "Respaldo guardado"
        }
    }
    val abrir = rememberLauncherForActivityResult(OpenDocument()) { porRestaurar = it }

    // Contenedor, no fila de lista: alto libre; los botones van a 80dp.
    Tarjeta(alto = null) {
        Text(vm.dias?.let { "Último respaldo hace $it días" } ?: "Aún no hay respaldos")
        Button({ guardar.launch("bet-${LocalDate.now()}.json") }, Modifier.fillMaxWidth().height(AltoEstandar)) { Text("Guardar respaldo") }
        OutlinedButton({ abrir.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth().height(AltoEstandar)) { Text("Restaurar") }
    }
    porRestaurar?.let { uri ->
        Confirmar("Restaurar reemplaza todos los datos actuales.", { porRestaurar = null }) {
            vm.hacer {
                val texto = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                vm.casos.restaurar(texto)
                vm.aviso = "Datos restaurados"
            }
        }
    }
}

