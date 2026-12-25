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
import com.bet.domain.validarUsuario

private enum class Paso { BIENVENIDA, USUARIO, PIN, REPETIR, CODIGO, CUENTA, ENTRAR, RECUPERAR }

@Composable
private fun Boton(texto: String, alTocar: () -> Unit) =
    Button(alTocar, Modifier.fillMaxWidth().height(52.dp)) { Text(texto) }

@Composable
private fun Teclado(pin: String, cambiar: (String) -> Unit) = Column(
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    Text("●".repeat(pin.length) + "○".repeat(LARGO_PIN - pin.length), fontSize = 28.sp, letterSpacing = 8.sp)
    Spacer(Modifier.height(8.dp))
    listOf("123", "456", "789", " 0<").forEach { fila ->
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            fila.forEach { t ->
                Box(Modifier.size(72.dp, 60.dp), contentAlignment = Alignment.Center) {
                    if (t != ' ') TextButton({
                        if (t == '<') cambiar(pin.dropLast(1)) else if (pin.length < LARGO_PIN) cambiar(pin + t)
                    }, Modifier.fillMaxSize()) { Text(if (t == '<') "⌫" else "$t", fontSize = 24.sp) }
                }
            }
        }
    }
}

@Composable
fun Bloqueo(vm: BetViewModel) {
    var paso by remember { mutableStateOf(if (vm.casos.usuario() == null) Paso.BIENVENIDA else Paso.ENTRAR) }
    var usuario by remember { mutableStateOf(vm.casos.usuario().orEmpty()) }
    var primero by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf("") }
    var escrito by remember { mutableStateOf("") }
    var moneda by remember { mutableStateOf("") }
    val context = LocalContext.current

    fun escribirPin(nuevo: String) {
        pin = nuevo
        if (nuevo.length < LARGO_PIN) return
        when (paso) {
            Paso.PIN -> { primero = nuevo; pin = ""; paso = Paso.REPETIR }
            Paso.REPETIR -> {
                pin = ""
                if (nuevo != primero) { vm.aviso = "Los PIN no coinciden"; paso = Paso.PIN }
                else vm.hacer { codigo = vm.casos.crearAcceso(usuario, primero, nuevo); paso = Paso.CODIGO }
            }
            Paso.ENTRAR -> { pin = ""; vm.hacer { vm.casos.entrar(nuevo); vm.abierto = true } }
            else -> {}
        }
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Image(LogoBet, null, Modifier.size(80.dp))
        Text("BET", fontSize = 40.sp, letterSpacing = 6.sp)
        when (paso) {
            Paso.BIENVENIDA -> {
                Text("Registro y análisis de apuestas")
                Spacer(Modifier.height(48.dp))
                Boton("Comenzar") { paso = Paso.USUARIO }
            }
            Paso.USUARIO -> {
                Text("Elige tu nombre de usuario")
                OutlinedTextField(usuario, { usuario = it.take(20) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Usuario") })
                Boton("Continuar") {
                    try { usuario = validarUsuario(usuario); paso = Paso.PIN }
                    catch (e: IllegalArgumentException) { vm.aviso = e.message }
                }
            }
            Paso.PIN, Paso.REPETIR -> {
                Text(if (paso == Paso.PIN) "Crea tu PIN" else "Repite tu PIN")
                Teclado(pin, ::escribirPin)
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
                Boton("Ya lo guardé") { if (vm.cuentas.isEmpty()) paso = Paso.CUENTA else vm.abierto = true }
            }
            Paso.CUENTA -> {
                Text("Crea tu primera cuenta")
                OutlinedTextField(escrito, { escrito = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Nombre") })
                OutlinedTextField(moneda, { moneda = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Moneda (USD, VES…)") })
                Boton("Crear cuenta") { vm.hacer({ vm.abierto = true }) { vm.casos.guardarCuenta(Cuenta(0, escrito, moneda)) } }
                TextButton({ vm.abierto = true }) { Text("Omitir") }
            }
            Paso.ENTRAR -> {
                Text("Hola, $usuario", fontSize = 20.sp)
                Text("Ingresa tu PIN")
                Teclado(pin, ::escribirPin)
                TextButton({ escrito = ""; paso = Paso.RECUPERAR }) { Text("Olvidé mi PIN") }
            }
            Paso.RECUPERAR -> {
                OutlinedTextField(escrito, { escrito = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Código de recuperación") })
                Boton("Continuar") { vm.hacer { vm.casos.validarCodigo(escrito); pin = ""; paso = Paso.PIN } }
                TextButton({ paso = Paso.ENTRAR }) { Text("Volver") }
            }
        }
    }
}
