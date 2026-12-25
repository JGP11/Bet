package com.bet.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bet.data.AccesoLocal
import com.bet.data.Proveedor
import com.bet.domain.Casos
import com.bet.presentation.BetApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La app es clara: iconos oscuros en las barras del teléfono.
        val barra = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = barra, navigationBarStyle = barra)
        window.isNavigationBarContrastEnforced = false
        val repo = Proveedor.repositorio(applicationContext)
        val acceso = AccesoLocal(applicationContext)
        val casos = Casos(repo, acceso, acceso, repo)
        setContent { BetApp(casos) }
    }
}
