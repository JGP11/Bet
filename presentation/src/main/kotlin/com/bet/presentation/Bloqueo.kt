package com.bet.presentation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.Cuenta
import com.bet.domain.LARGO_PIN
import kotlinx.coroutines.delay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape

private enum class Paso { BIENVENIDA, PIN, REPETIR, CODIGO, CUENTA, ENTRAR, RECUPERAR }

@Composable
private fun Boton(texto: String, alTocar: () -> Unit) =
    Button(alTocar, Modifier.fillMaxWidth().height(52.dp)) { Text(texto) }

@Composable
private fun Puntos(pin: String) =
    Text("●".repeat(pin.length) + "○".repeat(LARGO_PIN - pin.length), fontSize = 28.sp, letterSpacing = 8.sp)

@Composable
private fun Teclado(pin: String, cambiar: (String) -> Unit) {
    val sonar = rememberClic()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("123", "456", "789", " 0<").forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                fila.forEach { t ->
                    Box(Modifier.size(68.dp), Alignment.Center) {
                        if (t != ' ') Surface(
                            onClick = {
                                sonar()
                                if (t == '<') cambiar(pin.dropLast(1)) else if (pin.length < LARGO_PIN) cambiar(pin + t)
                            },
                            modifier = Modifier.fillMaxSize(), shape = CircleShape,
                            color = if (t == '<') MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background,
                            border = if (t == '<') null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Box(contentAlignment = Alignment.Center) { if (t == '<') Icon(IconoBorrar, "Borrar") else Text("$t", fontSize = 24.sp) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Bloqueo(vm: BetViewModel) {
    var paso by remember { mutableStateOf(if (vm.casos.hayPin()) Paso.ENTRAR else Paso.BIENVENIDA) }
    var primero by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf("") }
    var escrito by remember { mutableStateOf("") }
    var moneda by remember { mutableStateOf("") }
    val context = LocalContext.current
    val conTeclado = paso == Paso.PIN || paso == Paso.REPETIR || paso == Paso.ENTRAR

    // Espera un instante para que se vea el cuarto punto.
    LaunchedEffect(pin) {
        if (pin.length < LARGO_PIN) return@LaunchedEffect
        delay(250)
        val escritoPin = pin
        pin = ""
        when (paso) {
            Paso.PIN -> { primero = escritoPin; paso = Paso.REPETIR }
            Paso.REPETIR ->
                if (escritoPin != primero) { vm.aviso = "Los PIN no coinciden"; paso = Paso.PIN }
                else vm.hacer { codigo = vm.casos.crearAcceso(primero, escritoPin); paso = Paso.CODIGO }
            Paso.ENTRAR -> vm.hacer { vm.casos.entrar(escritoPin); vm.abierto = true }
            else -> {}
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(logoBet(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary), null, Modifier.size(34.dp, 22.dp))
                Spacer(Modifier.width(3.dp))
                Text("BET", fontSize = 20.sp, letterSpacing = 3.sp)
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (paso) {
                    Paso.BIENVENIDA -> Text("Registro y análisis de apuestas", fontSize = 20.sp, textAlign = TextAlign.Center)
                    Paso.PIN, Paso.REPETIR, Paso.ENTRAR -> {
                        Text(
                            when (paso) { Paso.PIN -> "Crea tu PIN"; Paso.REPETIR -> "Repite tu PIN"; else -> "Ingresa tu PIN" },
                            fontSize = 20.sp,
                        )
                        Puntos(pin)
                    }
                    Paso.CODIGO -> {
                        Text("Guarda este código. Sirve si olvidas tu PIN y no se vuelve a mostrar.", textAlign = TextAlign.Center)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(codigo, fontSize = 24.sp)
                            IconButton({
                                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                    .setPrimaryClip(ClipData.newPlainText("Código BET", codigo))
                                vm.aviso = "Código copiado"
                            }) { Icon(IconoCopiar, "Copiar código") }
                        }
                    }
                    Paso.CUENTA -> {
                        Text("Crea tu primera cuenta", fontSize = 20.sp)
                        OutlinedTextField(escrito, { escrito = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Casa") })
                        OutlinedTextField(moneda, { moneda = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Moneda (USD, VES…)") })
                    }
                    Paso.RECUPERAR ->
                        OutlinedTextField(escrito, { escrito = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Código de recuperación") })
                }
            }
            if (conTeclado) Teclado(pin) { pin = it }
            when (paso) {
                Paso.BIENVENIDA -> Boton("Comenzar") { paso = Paso.PIN }
                Paso.CODIGO -> Boton("Ya lo guardé") { if (vm.cuentas.isEmpty()) paso = Paso.CUENTA else vm.abierto = true }
                Paso.CUENTA -> {
                    Boton("Crear cuenta") { vm.hacer({ vm.abierto = true }) { vm.casos.guardarCuenta(Cuenta(0, escrito, listOf(moneda))) } }
                    TextButton({ vm.abierto = true }) { Text("Omitir") }
                }
                Paso.ENTRAR -> TextButton({ escrito = ""; pin = ""; paso = Paso.RECUPERAR }) { Text("Olvidé mi PIN") }
                Paso.RECUPERAR -> {
                    Boton("Continuar") { vm.hacer { vm.casos.validarCodigo(escrito); pin = ""; paso = Paso.PIN } }
                    TextButton({ paso = Paso.ENTRAR }) { Text("Volver") }
                }
                else -> {}
            }
        }
    }
}
