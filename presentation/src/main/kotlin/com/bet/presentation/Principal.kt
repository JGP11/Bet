package com.bet.presentation

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.LocalDate

@Composable
fun Principal(vm: BetViewModel) {
    var pestana by remember { mutableStateOf("Inicio") }
    var ruta by remember { mutableStateOf("") }
    var boletoId by remember { mutableStateOf(0L) }
    var menu by remember { mutableStateOf(false) }
    var renombrar by remember { mutableStateOf(false) }
    var borrar by remember { mutableStateOf(false) }
    val r = vm.cuentas.firstOrNull { it.cuenta.id == vm.cuentaAbierta }
    val atras = {
        if (ruta != "catalogo" || !vm.volverCatalogo())
            ruta = when (ruta) { "historial" -> "detalle"; "detalle", "todas" -> "cuentas"; else -> "" }
    }
    BackHandler(enabled = ruta.isNotEmpty(), onBack = atras)

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.statusBarsPadding().fillMaxWidth().height(64.dp).padding(start = if (ruta.isEmpty()) 12.dp else 0.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (ruta.isNotEmpty()) Box(Modifier.clickable { atras() }.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = SEPARACION)) {
                Icon(IconoVolver, "Volver")
            }
            if (pestana == "Inicio" && ruta.isEmpty()) {
                Image(logoBet(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary), null, Modifier.size(34.dp, 22.dp))
                Spacer(Modifier.width(3.dp))
            }
            Text(
                when {
                    pestana == "Inicio" && ruta.isEmpty() -> "BET"
                    ruta == "apuesta" -> if (vm.formulario.id == 0L) "Nueva apuesta" else "Editar apuesta"
                    ruta == "boleto" -> "Boleto"
                    pestana == "Registros" -> "Registros"
                    pestana == "Consultas" -> "Consultas"
                    ruta == "cuentas" -> "Cuentas"
                    ruta == "todas" -> "Todas las cuentas"
                                        ruta == "detalle" -> r?.cuenta?.nombre.orEmpty()
                    ruta == "historial" -> "Movimientos"
                    ruta == "respaldo" -> "Respaldo"
                    ruta == "papelera" -> "Papelera"
                    ruta == "apariencia" -> "Apariencia"
                    ruta == "catalogo" -> tituloCatalogo(vm)
                    else -> "Ajustes"
                },
                Modifier.weight(1f), fontSize = 24.sp, maxLines = 1,
            )
            if (ruta == "boleto") Box {
                var opciones by remember { mutableStateOf(false) }
                var quitar by remember { mutableStateOf(false) }
                var vendiendo by remember { mutableStateOf(false) }
                var corrigiendoCobro by remember { mutableStateOf(false) }
                val b = vm.apuestas.boletos.firstOrNull { it.id == boletoId }
                IconButton({ opciones = true }) { Icon(IconoMas, "Opciones") }
                DropdownMenu(opciones, { opciones = false }) {
                    if (b != null && b.selecciones.any { it.resultado == Resultado.PENDIENTE }) {
                        DropdownMenuItem({ Text("Editar datos del boleto") }, {
                            opciones = false
                            editarBoleto(vm, b, -1); ruta = "apuesta"
                        })
                    }
                    if (b != null && b.puedeVender()) {
                        DropdownMenuItem({ Text("Vender boleto") }, {
                            opciones = false; vendiendo = true
                        })
                    }
                    if (b != null && (b.venta != null || b.pagoReal != null)) {
                        DropdownMenuItem({ Text("Corregir retorno") }, {
                            opciones = false; corrigiendoCobro = true
                        })
                    }
                    if (b != null && b.puedeEliminar()) {
                        DropdownMenuItem({ Text("Eliminar boleto", color = Perdida) }, {
                            opciones = false; quitar = true
                        })
                    }
                }
                if (quitar && b != null) Confirmar(
                    "¿Eliminar esta apuesta? Va a la papelera y el monto vuelve al saldo.",
                    { quitar = false },
                ) {
                    vm.hacer({ ruta = "" }) { vm.casos.borrarApuesta(b) }
                }
                if (vendiendo && b != null) ModalVender(cerrar = { vendiendo = false }) { cobrado ->
                    vm.hacer({ vendiendo = false }) { vm.casos.venderBoleto(b, cobrado) }
                }
                if (corrigiendoCobro && b != null) ModalCorregir(
                    etiquetaImporte = if (b.venta != null) "Cobrado" else "Retorno",
                    importeInicial = (b.venta ?: b.pagoReal)?.editable().orEmpty(),
                    cerrar = { corrigiendoCobro = false },
                ) { importe, clave, motivo ->
                    if (importe != null) vm.hacer({ corrigiendoCobro = false }) {
                        vm.casos.corregirCobro(b, importe, clave, motivo)
                    }
                }
            }
            if (ruta == "detalle") Box {
                IconButton({ menu = true }) { Icon(IconoMas, "Opciones") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Renombrar") }, { menu = false; renombrar = true })
                    DropdownMenuItem({ Text("Quitar ${vm.monedaAbierta}") }, {
                        menu = false
                        r?.let { vm.hacer { vm.casos.quitarMoneda(it.cuenta, vm.monedaAbierta) } }
                    })
                    DropdownMenuItem({ Text("Eliminar cuenta", color = Perdida) }, { menu = false; borrar = true })
                }
            }
        }
        key(pestana, ruta, vm.deporteAbierto, vm.listaAbierta) {
            Column(
                Modifier.weight(1f).imePadding().then(
                    // Las listas del catálogo no se desplazan: tienen la paginación fija.
                    if ((ruta == "catalogo" && (vm.listaAbierta != null || vm.deporteAbierto == 0L)) ||
                        ruta == "historial" || (ruta == "" && pestana == "Registros")) Modifier
                    else Modifier.verticalScroll(rememberScrollState())
                )
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp, top = if (pestana == "Inicio") 0.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when {
                    ruta == "apuesta" -> NuevaApuesta(vm) { ruta = ""; pestana = "Registros" }
                    ruta == "boleto" -> DetalleBoleto(vm, boletoId) { ruta = "apuesta" }
                    pestana == "Inicio" -> Inicio(vm, { boletoId = it; ruta = "boleto" }) { pestana = "Registros" }
                    pestana == "Consultas" -> Text("En construcción.")
                    pestana == "Registros" -> Registros(vm) { boletoId = it; ruta = "boleto" }
                    ruta == "cuentas" -> Cuentas(vm, { vm.abrirCuenta(it); ruta = "detalle" }) { ruta = "todas" }
                    ruta == "todas" -> TodasCuentas(vm) { vm.abrirCuenta(it); ruta = "detalle" }
                                        ruta == "historial" -> Historial(vm)
                    ruta == "detalle" -> r?.let { Detalle(vm, it) { vm.verHistorial(it.cuenta.id, null); ruta = "historial" } }
                    ruta == "respaldo" -> Respaldo(vm)
                    ruta == "papelera" -> Papelera(vm)
                    ruta == "apariencia" -> Apariencia(vm)
                    ruta == "catalogo" -> Catalogo(vm)
                    else -> {
                        Opcion(IconoCuentas, "Cuentas") { ruta = "cuentas" }
                                                Opcion(IconoCatalogo, "Catálogo") {
                            vm.deporteAbierto = 0; vm.listaAbierta = null; ruta = "catalogo"
                        }
                        Opcion(IconoColor, "Apariencia") { ruta = "apariencia" }
                        Opcion(IconoRespaldo, "Respaldo") { ruta = "respaldo" }
                        Opcion(IconoPapelera, "Papelera") { ruta = "papelera" }
                    }
                }
            }
        }
        NavigationBar(containerColor = Color.White) {
            @Composable
            fun RowScope.ir(nombre: String, icono: ImageVector) = NavigationBarItem(
                selected = pestana == nombre && ruta != "apuesta", onClick = { pestana = nombre; ruta = "" },
                icon = { Icon(icono, null) }, label = { Text(nombre) },
            )
            ir("Inicio", IconoInicio)
            ir("Registros", IconoRegistros)
            NavigationBarItem(
                selected = false,
                onClick = {
                    if (vm.formulario.id != 0L) vm.formulario = Borrador()
                    ruta = "apuesta"
                },
                icon = {
                    Surface(Modifier.size(52.dp), shape = FormaCampo, color = MaterialTheme.colorScheme.primary) {
                        Icon(IconoBoletoNuevo, "Nueva apuesta", Modifier.padding(10.dp), tint = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                label = { Text("Nueva") },
            )
            ir("Consultas", IconoConsultas)
            ir("Ajustes", IconoAjustes)
        }
    }
    if (renombrar && r != null) Formulario("Renombrar", listOf("Nombre"), listOf(r.cuenta.nombre), false, { renombrar = false }) { v ->
        vm.hacer({ renombrar = false }) { vm.casos.guardarCuenta(r.cuenta.copy(nombre = v[0])) }
    }
    if (borrar && r != null) Confirmar("¿Eliminar la cuenta ${r.cuenta.nombre}?", { borrar = false }) {
        vm.hacer({ ruta = "cuentas" }) { vm.casos.borrarCuenta(r.cuenta) }
    }
}
