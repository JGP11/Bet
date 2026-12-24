package com.bet.presentation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun CampoClave(valor: String, etiqueta: String, cambiar: (String) -> Unit) = OutlinedTextField(
    valor, cambiar, Modifier.fillMaxWidth(), label = { Text(etiqueta) }, singleLine = true,
    visualTransformation = PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
)

@Composable
fun Bloqueo(vm: BetViewModel) {
    var nueva by remember { mutableStateOf(!vm.acceso.hayClave()) }
    var clave by remember { mutableStateOf("") }
    var repetida by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf<String?>(null) }
    var recuperando by remember { mutableStateOf(false) }
    var escrito by remember { mutableStateOf("") }
    val context = LocalContext.current
    val mostrado = codigo

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("BET", fontSize = 44.sp, letterSpacing = 6.sp)
            when {
                mostrado != null -> {
                    Text("Anota este código. Sirve si olvidas la clave y no se vuelve a mostrar.")
                    Text(mostrado, fontSize = 28.sp)
                    OutlinedButton({
                        context.getSystemService(Context.CLIPBOARD_SERVICE).let { it as ClipboardManager }
                            .setPrimaryClip(ClipData.newPlainText("Código BET", mostrado))
                        vm.aviso = "Código copiado. Pégalo en un lugar seguro."
                    }, Modifier.fillMaxWidth()) { Text("Copiar código") }
                    Button({ vm.abierto = true }, Modifier.fillMaxWidth()) { Text("Ya lo guardé") }
                }
                nueva -> {
                    CampoClave(clave, "Clave nueva (mínimo 4)") { clave = it }
                    CampoClave(repetida, "Repite la clave") { repetida = it }
                    Button({
                        if (clave.length < 4 || clave != repetida) vm.aviso = "Las claves no coinciden o son muy cortas"
                        else vm.hacer { codigo = vm.acceso.crear(clave) }
                    }, Modifier.fillMaxWidth()) { Text("Crear clave") }
                }
                recuperando -> {
                    OutlinedTextField(escrito, { escrito = it }, Modifier.fillMaxWidth(), label = { Text("Código de recuperación") })
                    Button({
                        vm.hacer {
                            require(vm.acceso.codigoValido(escrito)) { "Código incorrecto" }
                            clave = ""; repetida = ""; nueva = true
                        }
                    }, Modifier.fillMaxWidth()) { Text("Continuar") }
                }
                else -> {
                    CampoClave(clave, "Clave") { clave = it }
                    Button({
                        vm.hacer {
                            require(vm.acceso.verificar(clave)) { "Clave incorrecta" }
                            vm.abierto = true
                        }
                    }, Modifier.fillMaxWidth()) { Text("Entrar") }
                }
            }
        }
        if (mostrado == null && !nueva) TextButton({ recuperando = !recuperando }) {
            Text(if (recuperando) "Volver" else "Olvidé mi clave")
        }
    }
}
