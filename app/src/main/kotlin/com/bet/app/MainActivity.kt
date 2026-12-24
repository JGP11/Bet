package com.bet.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bet.data.AccesoLocal
import com.bet.data.Proveedor
import com.bet.presentation.BetApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = Proveedor.repositorio(applicationContext)
        val acceso = AccesoLocal(applicationContext)
        setContent { BetApp(repo, acceso) }
    }
}
