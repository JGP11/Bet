package com.bet.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
fun BetApp() = MaterialTheme(colorScheme = Colores) {
    Surface(Modifier.fillMaxSize(), color = Fondo) {
        Column(Modifier.safeDrawingPadding().padding(20.dp)) {
            Text("bet", fontSize = 28.sp)
            Spacer(Modifier.height(20.dp))
            Column(
                Modifier.fillMaxWidth()
                    .background(Grafito, RoundedCornerShape(20.dp))
                    .padding(24.dp)
            ) {
                Text("Saldo", color = Plata)
                Text("0,00", color = Color.White, fontSize = 36.sp)
            }
        }
    }
}
