package com.bet.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bet.domain.normalizar

val FormaCampo = RoundedCornerShape(14.dp)

data class Elemento(val id: Long, val nombre: String)

/**
 * Campo único de la app: al tocarlo abre el selector a pantalla completa,
 * con buscador arriba que el teclado nunca tapa y filas de 56dp.
 */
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
    if (abierto) Dialog(
        onDismissRequest = { abierto = false },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .imePadding().padding(horizontal = 18.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton({ abierto = false }) { Icon(IconoVolver, "Volver") }
                    Text(etiqueta, fontSize = 20.sp)
                }
                CampoFormulario(texto, { texto = it }, "Buscar", Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                val visibles = opciones.filter { normalizar(texto) in normalizar(it.nombre) }
                LazyColumn(Modifier.weight(1f)) {
                    items(visibles, key = { it.id }) { o ->
                        Row(
                            Modifier.fillMaxWidth().height(56.dp)
                                .clickable { elegir(o.id); abierto = false },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(o.nombre, Modifier.weight(1f), fontSize = 17.sp)
                            if (o.id == elegido) Text("✓", fontSize = 17.sp)
                        }
                        HorizontalDivider()
                    }
                    val repetido = opciones.any { normalizar(it.nombre) == normalizar(texto) }
                    if (agregar != null && texto.isNotBlank() && !repetido) item {
                        Row(
                            Modifier.fillMaxWidth().height(56.dp)
                                .clickable { agregar(texto); abierto = false },
                            verticalAlignment = Alignment.CenterVertically,
                        ) { Text("+ Agregar «$texto»", fontSize = 17.sp) }
                    } else if (agregar != null && opciones.isEmpty()) item {
                        Text("Escribe un nombre para agregarlo.", Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
}
