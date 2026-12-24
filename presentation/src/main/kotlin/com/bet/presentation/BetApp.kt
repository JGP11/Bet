package com.bet.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bet.domain.Acceso
import com.bet.domain.Repositorio
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

private val Grafito = Color(0xFF3A3D42)
private val Fondo = Color(0xFFF4F5F7)
private val Plata = Color(0xFFD5D7DB)

private val Colores = lightColorScheme(
    primary = Grafito, onPrimary = Color.White,
    background = Fondo, onBackground = Grafito,
    surface = Color.White, onSurface = Grafito,
    outline = Plata,
)

@Composable
fun BetApp(repo: Repositorio, acceso: Acceso) = MaterialTheme(colorScheme = Colores) {
    val vm = viewModel { BetViewModel(repo, acceso) }
    Surface(Modifier.fillMaxSize(), color = Fondo) {
        Box(Modifier.safeDrawingPadding()) {
            if (vm.abierto) Principal(vm) else Bloqueo(vm)
        }
        vm.aviso?.let {
            AlertDialog(
                onDismissRequest = { vm.aviso = null }, text = { Text(it) },
                confirmButton = { TextButton({ vm.aviso = null }) { Text("Entendido") } },
            )
        }
    }
}
