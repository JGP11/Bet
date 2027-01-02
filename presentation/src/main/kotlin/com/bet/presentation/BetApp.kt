package com.bet.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bet.domain.Casos

val Grafito = Color(0xFF3A3D42)
/** Verde y rojo apagados, solo para ganancia y pérdida. */
val Ganancia = Color(0xFF35705A)
val Perdida = Color(0xFFA4443C)
/** Los mismos, más intensos, solo para el estado del ticket. */
val GananciaIntensa = Color(0xFF177245)
val PerdidaIntensa = Color(0xFFB3261E)
val NeutroIntenso = Color(0xFF1F2226)
/** Los mismos, aclarados para leerse sobre el panel de color principal. */
val GananciaClaro = Color(0xFF7FC8A9)
val PerdidaClaro = Color(0xFFE8A49C)
internal val Fondo = Color(0xFFF4F5F7)
private val Plata = Color(0xFFD5D7DB)
private val Texto = Color(0xFF2B2E33)

/** Texto claro u oscuro según el color, para que siempre se lea. */
fun sobre(c: Color) = if (c.luminance() > 0.4f) Texto else Color.White

internal fun colores(principal: Color) = lightColorScheme(
    primary = principal, onPrimary = sobre(principal),
    secondaryContainer = Plata, onSecondaryContainer = Texto,
    background = Fondo, onBackground = Texto,
    surface = Color.White, onSurface = Texto, surfaceVariant = Plata, onSurfaceVariant = Texto,
    surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White, surfaceContainerHighest = Color.White,
    outline = Plata, outlineVariant = Plata,
)

@Composable
fun BetApp(casos: Casos) {
    val vm = viewModel { BetViewModel(casos) }
    MaterialTheme(colorScheme = colores(if (vm.color == 0) Grafito else Color(vm.color))) {
        Surface(Modifier.fillMaxSize(), color = Fondo) {
            LaunchedEffect(vm.abierto) { if (vm.abierto) vm.revisarRespaldo() }
            if (vm.abierto) Principal(vm) else Bloqueo(vm)
            vm.aviso?.let { Aviso(it) { vm.aviso = null } }
        }
    }
}
