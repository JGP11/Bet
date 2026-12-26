package com.bet.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.normalizar

data class Elemento(val id: Long, val nombre: String)

/** Lista desplegable con buscador; "+ Agregar" crea sin salir del formulario. */
@Composable
fun Selector(
    etiqueta: String, opciones: List<Elemento>, elegido: Long, elegir: (Long) -> Unit,
    agregar: ((String) -> Unit)? = null,
) {
    var abierto by remember { mutableStateOf(false) }
    var texto by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().clickable { texto = ""; abierto = true }.padding(vertical = 6.dp)) {
        Text(etiqueta, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(opciones.firstOrNull { it.id == elegido }?.nombre ?: "Elegir", Modifier.weight(1f), fontSize = 17.sp)
            Text("▾")
        }
        HorizontalDivider()
    }
    if (abierto) {
        val vistas = opciones.filter { normalizar(texto) in normalizar(it.nombre) }.take(6)
        AlertDialog(
            onDismissRequest = { abierto = false },
            title = { Text(etiqueta) },
            text = {
                Column {
                    OutlinedTextField(texto, { texto = it }, label = { Text("Buscar") }, singleLine = true)
                    vistas.forEach { o -> TextButton({ elegir(o.id); abierto = false }) { Text(o.nombre) } }
                    val repetido = opciones.any { normalizar(it.nombre) == normalizar(texto) }
                    if (agregar != null && texto.isNotBlank() && !repetido)
                        Button({ agregar(texto); abierto = false }, Modifier.fillMaxWidth()) { Text("+ Agregar «$texto»") }
                }
            },
            confirmButton = { TextButton({ abierto = false }) { Text("Cerrar") } },
        )
    }
}
