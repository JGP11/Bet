package com.bet.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.normalizar

val FormaCampo = RoundedCornerShape(14.dp)

data class Elemento(val id: Long, val nombre: String)

/** Campo único de la app: al tocarlo sube un panel con buscador y sugerencias. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Selector(
    etiqueta: String, opciones: List<Elemento>, elegido: Long, elegir: (Long) -> Unit,
    activo: Boolean = true, agregar: ((String) -> Unit)? = null,
) {
    var abierto by remember { mutableStateOf(false) }
    var texto by remember { mutableStateOf("") }
    Surface(
        onClick = { texto = ""; abierto = true }, enabled = activo, modifier = Modifier.fillMaxWidth(), shape = FormaCampo,
        color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).alpha(if (activo) 1f else 0.4f)) {
                Text(etiqueta, fontSize = 12.sp)
                Text(opciones.firstOrNull { it.id == elegido }?.nombre ?: "Elegir", fontSize = 17.sp)
            }
            Text("▾")
        }
    }
    // Mismo panel de siempre, a media pantalla (estado parcial normal).
    // El imePadding va en la hoja, no dentro del contenido: así la hoja
    // entera sube sobre el teclado y se ve lo que se escribe en el buscador.
    if (abierto) HojaModal({ abierto = false }, modifier = Modifier.imePadding()) {
        // Filas de 52dp: título + buscador + 3 sugerencias + "+ Agregar"
        // caben en media pantalla sin hacer scroll. Solo cambian al
        // estándar de modales las esquinas, el padding y el buscador.
        Column(Modifier.fillMaxHeight(0.5f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 12.dp)) {
            Text(etiqueta, fontSize = 20.sp)
            Spacer(Modifier.height(12.dp))
            CampoFormulario(texto, { texto = it }, "Buscar", Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            opciones.filter { normalizar(texto) in normalizar(it.nombre) }.take(3).forEach { o ->
                Box(Modifier.fillMaxWidth().height(52.dp).clickable { elegir(o.id); abierto = false }, contentAlignment = Alignment.CenterStart) { Text(o.nombre, fontSize = 17.sp) }
                HorizontalDivider()
            }
            val repetido = opciones.any { normalizar(it.nombre) == normalizar(texto) }
            if (agregar != null && texto.isNotBlank() && !repetido)
                TextButton({ agregar(texto); abierto = false }) { Text("+ Agregar «$texto»") }
            else if (agregar != null && opciones.isEmpty()) Text("Escribe un nombre para agregarlo.", Modifier.padding(top = 8.dp))
        }
    }
}
