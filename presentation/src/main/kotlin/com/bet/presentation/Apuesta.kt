package com.bet.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bet.domain.*
import java.time.format.DateTimeFormatter

private val dia = DateTimeFormatter.ofPattern("dd/MM/yyyy")

fun textoSeleccion(s: Objetivo, mercado: Long, linea: java.math.BigDecimal?, local: Long?, visitante: Long?, fichas: List<Ficha>): String {
    fun n(id: Long?) = fichas.firstOrNull { it.id == id }?.nombre.orEmpty()
    val m = listOfNotNull(n(mercado), linea?.toPlainString()).joinToString(" ")
    return when (s) {
        Objetivo.Local -> "${n(local)} · $m"
        Objetivo.Visitante -> "${n(visitante)} · $m"
        Objetivo.Evento -> if (local != null) "${n(visitante)} @ ${n(local)} · $m" else m
        is Objetivo.Jugador -> "${n(s.id)} · $m"
        is Objetivo.Participante -> "${n(s.id)} · $m"
        is Objetivo.Duelo -> "${n(s.aFavor)} sobre ${n(s.contra)} · $m"
        is Objetivo.EnOrden -> "${s.participantes.joinToString(", ") { n(it) }} · $m"
    }
}

@Composable
private fun Campo(
    etiqueta: String, valor: String, numero: Boolean = true, habilitado: Boolean = true,
    cambiar: (String) -> Unit,
) = OutlinedTextField(
    valor, cambiar, Modifier.fillMaxWidth(), label = { Text(etiqueta) }, singleLine = true, shape = FormaCampo,
    enabled = habilitado,
    colors = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface,
    ),
    keyboardOptions = KeyboardOptions(keyboardType = if (numero) KeyboardType.Decimal else KeyboardType.Text),
)

/** Guarda el boleto tras cambiar o quitar una selección. */
private fun guardarUna(vm: BetViewModel, todas: List<SeleccionNueva>, alGuardar: () -> Unit) {
    val f = vm.formulario
    val anterior = vm.apuestas.boletos.firstOrNull { it.id == f.id } ?: return
    val monto = leerDinero(f.monto) ?: return
    val antes = anterior.selecciones.associate { it.eventoId to it.cuota }.values
        .filterNotNull().fold(java.math.BigDecimal.ONE) { a, c -> a * c }.setScale(2, java.math.RoundingMode.HALF_UP)
    val ahora = f.cuotaSugerida(todas)
    if (ahora == null) { vm.aviso = "Falta la cuota de un partido"; return }
    // Si las cuotas no cambiaron, se respeta la cuota total que escribiste.
    val total = if (antes.compareTo(ahora) == 0) anterior.cuotaTotal else ahora
    vm.hacer({ vm.formulario = Borrador(); alGuardar() }) {
        vm.casos.registrarApuesta(ApuestaNueva(f.cuenta, f.moneda, monto, total, f.gratis, f.nota, todas, f.id))
    }
}

private fun nombre(fichas: List<Ficha>, id: Long?) = fichas.firstOrNull { it.id == id }?.nombre.orEmpty()

/** Dentro de un evento no hace falta repetir los equipos. */
private fun corto(o: Objetivo, mercado: Long, linea: java.math.BigDecimal?, local: Long?, visitante: Long?, fichas: List<Ficha>) =
    if (o == Objetivo.Evento) listOfNotNull(nombre(fichas, mercado), linea?.toPlainString()).joinToString(" ")
    else textoSeleccion(o, mercado, linea, local, visitante, fichas)

@Composable
private fun ListaAgregadas(f: Borrador, fichas: List<Ficha>, avisar: (String) -> Unit) {
    f.agregadas.withIndex().groupBy { it.value.partido() }.values.forEach { grupo ->
        val e = grupo.first().value
        Tarjeta {
            Text(
                e.nombreEvento ?: "${nombre(fichas, e.visitanteId)} @ ${nombre(fichas, e.localId)}",
                fontSize = 15.sp,
            )
            grupo.forEach { (i, s) ->
                val abierta = i == f.editando
                val resultado = f.resultados.getOrNull(i) ?: Resultado.PENDIENTE
                val resuelta = resultado != Resultado.PENDIENTE
                Row(
                    Modifier.fillMaxWidth().background(
                        if (abierta) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface, FormaCampo,
                    ).clickable(enabled = !resuelta) {
                        if (!f.actualizar(fichas)) avisar("Completa la selección abierta") else f.editar(i)
                    }.padding(start = 8.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(corto(s.objetivo, s.mercado.id, s.linea, s.localId, s.visitanteId, fichas), Modifier.weight(1f))
                    if (resuelta) Text(
                        textoResultado(resultado),
                        color = colorEstado(EstadoBoleto.valueOf(resultado.name)),
                    ) else TextButton({ f.quitar(i) }) { Text("✕") }
                }
            }
        }
    }
}

@Composable
fun NuevaApuesta(vm: BetViewModel, alGuardar: () -> Unit) {
    val f = vm.formulario
    val fichas = vm.fichas
    var calendario by remember { mutableStateOf(false) }
    var mercadoNuevo by remember { mutableStateOf<String?>(null) }
    var deporteNuevo by remember { mutableStateOf<String?>(null) }

    val recientes = vm.apuestas.boletos.flatMap { it.selecciones }.flatMap { s ->
        val e = vm.apuestas.eventos[s.eventoId]
        listOfNotNull(s.mercado.id, e?.competicionId, e?.localId, e?.visitanteId,
            fichas.firstOrNull { it.id == e?.competicionId }?.deporteId)
    }.distinct()
    fun de(lista: Lista, filtro: (Ficha) -> Boolean = { true }) = fichas
        .filter { it.lista == lista && !it.oculto && filtro(it) }
        .sortedBy { recientes.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }
        .map { Elemento(it.id, it.nombre) }
    fun crear(ficha: Ficha, listo: (Long) -> Unit) = vm.hacer {
        val igual = vm.casos.catalogo.ver().firstOrNull {
            it.lista == ficha.lista && it.deporteId == ficha.deporteId && normalizar(it.nombre) == normalizar(ficha.nombre)
        }
        // Si ya existe en el deporte, solo se le suma la competición.
        if (igual == null) vm.casos.catalogo.guardar(ficha)
        else vm.casos.catalogo.guardar(igual.copy(competiciones = igual.competiciones + ficha.competiciones, oculto = false))
        listo(vm.casos.catalogo.ver().first {
            it.lista == ficha.lista && it.deporteId == ficha.deporteId && normalizar(it.nombre) == normalizar(ficha.nombre)
        }.id)
    }

    val deporte = fichas.firstOrNull { it.id == f.deporte }
    val duelo = deporte?.tipoEvento == TipoEvento.ENFRENTAMIENTO
    val mercado = fichas.firstOrNull { it.id == f.mercado }

    if (!f.soloUna) Text(if (f.paso == 1) "Paso 1 de 2 · Selecciones" else "Paso 2 de 2 · Boleto", fontSize = 13.sp)
    if (f.paso == 1) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(f.fecha.format(dia), fontSize = 17.sp)
        Box(Modifier.clickable { calendario = true }.padding(start = SEPARACION, top = 8.dp, bottom = 8.dp, end = 12.dp)) {
            Icon(IconoCalendario, "Abrir calendario")
        }
        Spacer(Modifier.weight(1f))
        FilterChip(!f.enVivo, { f.enVivo = false }, { Text("Previo") })
        Spacer(Modifier.width(6.dp))
        FilterChip(f.enVivo, { f.enVivo = true }, { Text("En vivo") })
    }
    if (calendario) Calendario(f.fecha, { calendario = false }) { f.fecha = it; calendario = false }

    val conDeporte = deporte != null
    Selector("Deporte", de(Lista.DEPORTE), f.deporte, { f.elegirDeporte(it) }) { deporteNuevo = it }
    Selector("Competición", de(Lista.COMPETICION) { it.deporteId == f.deporte }, f.competicion,
        { f.competicion = it; f.local = 0; f.visitante = 0 }, conDeporte) { n ->
        crear(Ficha(0, Lista.COMPETICION, n, f.deporte)) { f.competicion = it }
    }
    if (duelo || !conDeporte) {
        val equipos = de(Lista.PARTICIPANTE) { it.deporteId == f.deporte && f.competicion in it.competiciones }
        fun nuevo(n: String) = Ficha(0, Lista.PARTICIPANTE, n, f.deporte, competiciones = setOf(f.competicion))
        val listo = f.competicion != 0L
        Selector("Local", equipos.filter { it.id != f.visitante }, f.local, { f.local = it }, listo) { n -> crear(nuevo(n)) { f.local = it } }
        Selector("Visitante", equipos.filter { it.id != f.local }, f.visitante, { f.visitante = it }, listo) { n ->
            crear(nuevo(n)) { f.visitante = it }
        }
    } else Campo("Evento (ej. Carrera 5)", f.evento, false) { f.evento = it }
    Selector("Mercado", de(Lista.MERCADO) { it.deporteId == f.deporte }, f.mercado, { f.mercado = it; f.jugador = 0; f.linea = "" }, conDeporte) {
        mercadoNuevo = it
    }
    if (deporte != null) {
        if (mercado?.esDeJugador == true) {
            // Primero los jugadores ya usados con estos equipos.
            val equipos = setOf(f.local, f.visitante)
            val usados = vm.apuestas.boletos.flatMap { it.selecciones }.filter {
                val e = vm.apuestas.eventos[it.eventoId]
                e?.localId in equipos || e?.visitanteId in equipos
            }.mapNotNull { (it.objetivo as? Objetivo.Jugador)?.id }.toSet()
            Selector("Jugador", de(Lista.JUGADOR) { it.deporteId == f.deporte }.sortedBy { it.id !in usados }, f.jugador,
                { f.jugador = it }) { n -> crear(Ficha(0, Lista.JUGADOR, n, f.deporte)) { f.jugador = it } }
        }
        if (mercado?.usaLinea == true) Campo("Línea (+/-)", f.linea, false) { f.linea = it }
    }
    Campo("Cuota del partido", f.cuota) { f.cuota = it }
    if (deporte != null) {
        // La selección va al final y sale de lo ya elegido.
        if (mercado != null && !mercado.esDeJugador) {
            Text("Selección", fontSize = 13.sp)
            val m = listOfNotNull(mercado.nombre, f.linea.takeIf { mercado.usaLinea && it.isNotBlank() }).joinToString(" ")
            fun n(id: Long, si: String) = fichas.firstOrNull { it.id == id }?.nombre ?: si
            val textos = if (duelo) listOf(n(f.local, "Local"), n(f.visitante, "Visitante"), "${n(f.visitante, "Visitante")} @ ${n(f.local, "Local")}")
                else listOf("Participante", "A sobre B", "Varios en orden", "Todo el evento")
            Selector("Selección", textos.mapIndexed { i, t -> Elemento(i + 1L, t) }, f.opcion + 1L, { f.opcion = (it - 1).toInt() })
            if (!duelo) {
                val todos = de(Lista.PARTICIPANTE) { it.deporteId == f.deporte }
                fun nuevo(nombre: String) = Ficha(0, Lista.PARTICIPANTE, nombre, f.deporte, competiciones = setOf(f.competicion))
                if (f.opcion == 0 || f.opcion == 1)
                    Selector("Participante", todos, f.participante, { f.participante = it }) { x -> crear(nuevo(x)) { f.participante = it } }
                if (f.opcion == 1)
                    Selector("Contra", todos.filter { it.id != f.participante }, f.rival, { f.rival = it }) { x ->
                        crear(nuevo(x)) { f.rival = it }
                    }
                if (f.opcion == 2) {
                    f.orden.forEachIndexed { i, id -> Text("${i + 1}. ${n(id, "")}") }
                    Selector("Añadir en orden", todos.filter { it.id !in f.orden }, 0, { f.orden = f.orden + it }) { x ->
                        crear(nuevo(x)) { f.orden = f.orden + it }
                    }
                    if (f.orden.isNotEmpty()) TextButton({ f.orden = f.orden.dropLast(1) }) { Text("Quitar último") }
                }
            }
        }
    }

    fun tomar(accion: (SeleccionNueva) -> Unit) {
        val s = f.seleccion(fichas)
        if (s == null) vm.aviso = "Faltan datos de la selección" else accion(s)
    }
    if (f.soloUna) {
        Button({ tomar { s -> guardarUna(vm, f.agregadas.filterIndexed { j, _ -> j != f.editando } + s, alGuardar) } }, Modifier.fillMaxWidth()) { Text("Guardar cambios") }
        TextButton({
            if (f.agregadas.size < 2) vm.aviso = "Es la única selección: elimina el boleto"
            else guardarUna(vm, f.agregadas.filterIndexed { j, _ -> j != f.editando }, alGuardar)
        }, Modifier.fillMaxWidth()) { Text("Quitar esta selección") }
    } else {
        ListaAgregadas(f, fichas) { vm.aviso = it }
        if (f.editando >= 0) Button(
            { if (!f.actualizar(fichas)) vm.aviso = "Faltan datos de la selección" }, Modifier.fillMaxWidth(),
        ) { Text("Actualizar") }
        else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ tomar { f.agregarMercado(it) } }, Modifier.weight(1f)) { Text("+ Mercado") }
            OutlinedButton({ tomar { f.agregar(it) } }, Modifier.weight(1f)) { Text("+ Evento") }
        }
        Button({
            if (!f.actualizar(fichas)) vm.aviso = "Faltan datos de la selección"
            else {
                val s = if (f.mercado != 0L) f.seleccion(fichas) else null
                when {
                    f.mercado != 0L && s == null -> vm.aviso = "Faltan datos de la selección"
                    s == null && f.agregadas.isEmpty() -> vm.aviso = "Falta la selección"
                    else -> { if (s != null) f.agregar(s); f.paso = 2 }
                }
            }
        }, Modifier.fillMaxWidth()) { Text("Continuar al boleto") }
    }
    } else {
    TextButton({ f.paso = 1 }) { Text("‹ Volver a las selecciones (${f.agregadas.size})") }
    Selector(
        "Cuenta", vm.cuentas.map { Elemento(it.cuenta.id, it.cuenta.nombre) }, f.cuenta,
        { f.cuenta = it; f.moneda = "" }, activo = !f.bloqueado,
    )
    val monedas = vm.cuentas.firstOrNull { it.cuenta.id == f.cuenta }?.billeteras.orEmpty()
    Selector(
        "Moneda", monedas.mapIndexed { i, b -> Elemento(i + 1L, "${b.moneda} · ${b.saldo.texto()}") },
        monedas.indexOfFirst { it.moneda == f.moneda } + 1L,
        { f.moneda = monedas[(it - 1).toInt()].moneda }, activo = !f.bloqueado,
    )
    Campo("Monto", f.monto, habilitado = !f.bloqueado) { f.monto = it }

    val todas = f.agregadas
    val sugerida = f.cuotaSugerida(todas)
    if (todas.size > 1) Campo(
        "Cuota total${sugerida?.let { " (calculada $it)" } ?: ""}", f.cuotaTotal,
        habilitado = !f.bloqueado,
    ) { f.cuotaTotal = it }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(f.gratis, { f.gratis = it }, enabled = !f.bloqueado)
        Text("Apuesta gratis")
    }
    OutlinedTextField(
        f.nota, { f.nota = it.take(500) }, Modifier.fillMaxWidth().heightIn(min = AltoCampo),
        label = { Text("Nota (opcional)") }, shape = FormaCampo, maxLines = 3,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
    )
    val monto = leerDinero(f.monto)
    val total = if (todas.size > 1) decimal(f.cuotaTotal) ?: sugerida else todas.firstOrNull()?.cuota
    if (monto != null && total != null) {
        Text("Retorno posible: ${retornoPosible(monto, total, f.gratis).texto()} ${f.moneda}")
    }
    Button({
        when {
            todas.isEmpty() -> vm.aviso = "Falta la selección"
            monto == null -> vm.aviso = "Monto no válido"
            total == null -> vm.aviso = "Falta la cuota"
            else -> vm.hacer({ vm.formulario = Borrador(); alGuardar() }) {
                vm.casos.registrarApuesta(
                    ApuestaNueva(f.cuenta, f.moneda, monto, total, f.gratis, f.nota, todas, f.id)
                )
            }
        }
    }, Modifier.fillMaxWidth()) { Text("Guardar boleto") }
    }

    deporteNuevo?.let { inicial ->
        // El mismo modal de deporte que en Catálogo.
        ModalDeporte(inicial, tipoInicial = null, editando = false, { deporteNuevo = null }) { nombre, tipo ->
            crear(Ficha(0, Lista.DEPORTE, nombre, tipoEvento = tipo)) { f.elegirDeporte(it) }
            deporteNuevo = null
        }
    }
    mercadoNuevo?.let { nombre ->
        // El mismo modal de mercado que en Catálogo, ahora con Cancelar.
        ModalMercado(nombre, lineaInicial = false, jugadorInicial = false, editando = false, { mercadoNuevo = null }) { n, linea, jugador ->
            crear(Ficha(0, Lista.MERCADO, n, f.deporte, usaLinea = linea, esDeJugador = jugador)) { f.mercado = it }
            mercadoNuevo = null
        }
    }
}

/** Boleto con talón lateral; el mismo en Registros, Inicio y el detalle. */
@Composable
fun textoEstado(e: EstadoBoleto) = when (e) {
    EstadoBoleto.PENDIENTE -> "Pendiente"
    EstadoBoleto.GANADA -> "Ganada"
    EstadoBoleto.MEDIA_GANADA -> "Media ganada"
    EstadoBoleto.PERDIDA -> "Perdida"
    EstadoBoleto.MEDIA_PERDIDA -> "Media perdida"
    EstadoBoleto.NULA -> "Nula"
    EstadoBoleto.VENDIDA -> "Vendida"
}

@Composable
fun colorEstado(e: EstadoBoleto) = when (e) {
    EstadoBoleto.GANADA, EstadoBoleto.MEDIA_GANADA -> Ganancia
    EstadoBoleto.PERDIDA, EstadoBoleto.MEDIA_PERDIDA -> Perdida
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Solo el estado del ticket: mismo criterio, color más intenso. */
fun colorEstadoTicket(e: EstadoBoleto) = when (e) {
    EstadoBoleto.GANADA, EstadoBoleto.MEDIA_GANADA -> GananciaIntensa
    EstadoBoleto.PERDIDA, EstadoBoleto.MEDIA_PERDIDA -> PerdidaIntensa
    else -> NeutroIntenso
}

fun textoResultado(r: Resultado) = when (r) {
    Resultado.PENDIENTE -> "Pendiente"
    Resultado.GANADA -> "Ganada"
    Resultado.MEDIA_GANADA -> "Media ganada"
    Resultado.PERDIDA -> "Perdida"
    Resultado.MEDIA_PERDIDA -> "Media perdida"
    Resultado.NULA -> "Nula"
}

@Composable
fun Boletin(
    vm: BetViewModel, b: Boleto, alTocar: (() -> Unit)? = null,
    opciones: (@Composable () -> Unit)? = null,
) {
    val cuenta = vm.cuentas.firstOrNull { it.cuenta.id == b.cuentaId }?.cuenta?.nombre.orEmpty()
    val n = b.selecciones.size
    val tipo = if (n == 1) "Simple" else if (b.selecciones.map { it.eventoId }.distinct().size == 1) "Partido" else "Comb."
    Surface(
        Modifier.fillMaxWidth().height(112.dp).then(if (alTocar != null) Modifier.clickable(onClick = alTocar) else Modifier),
        shape = FormaCampo, color = MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.fillMaxHeight()) {
            Column(
                Modifier.width(64.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary),
                Arrangement.Center, Alignment.CenterHorizontally,
            ) {
                Text("×$n", fontSize = 22.sp, color = MaterialTheme.colorScheme.onPrimary)
                Text(tipo, fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimary)
            }
            // Costura del talón: punteado grueso y oscuro, de borde a borde.
            val linea = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            Box(Modifier.width(12.dp).fillMaxHeight().drawBehind {
                drawLine(
                    linea, Offset(size.width / 2, 6.dp.toPx()), Offset(size.width / 2, size.height - 6.dp.toPx()),
                    strokeWidth = 3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                )
            })
            Column(Modifier.weight(1f).padding(14.dp), Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${b.creado?.toLocalDate()?.format(dia).orEmpty()} · $cuenta",
                        Modifier.weight(1f), fontSize = 12.sp, maxLines = 1,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(textoEstado(b.estado()), fontSize = 14.sp, color = colorEstadoTicket(b.estado()), maxLines = 1)
                    opciones?.invoke()
                }
                Text("${b.monto.texto()} ${b.moneda}", fontSize = 20.sp)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text("Cuota ${b.cuotaTotal.toPlainString()}", fontSize = 12.sp)
                    // Resuelto pero incalculable (mismo partido con nula): no se inventa.
                    val retorno = b.retorno()
                        ?: retornoPosible(b.monto, b.cuotaTotal, b.esGratis)
                            .takeIf { b.selecciones.any { it.resultado == Resultado.PENDIENTE } }
                    Text("Retorno ${retorno?.texto() ?: "—"}", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun Registros(vm: BetViewModel, abrir: (Long) -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }
    var dias by rememberSaveable { mutableStateOf(0) }
    val hoy = java.time.LocalDate.now()
    val vistas = vm.apuestas.boletos.filter { b ->
        enPeriodo(b.creado?.toLocalDate(), dias, hoy) && (texto.isBlank() || b.selecciones.any { s ->
            val e = vm.apuestas.eventos[s.eventoId]
            val nombres = "${e?.nombre.orEmpty()} ${nombre(vm.fichas, e?.localId)} ${nombre(vm.fichas, e?.visitanteId)} ${nombre(vm.fichas, s.mercado.id)}"
            normalizar(texto) in normalizar(nombres)
        })
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(texto, { texto = it }, Modifier.fillMaxWidth(), placeholder = { Text("Buscar equipo o mercado") },
            singleLine = true, shape = FormaCampo)
        Periodos(dias) { dias = it }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vistas, key = { it.id }) { b -> Boletin(vm, b, alTocar = { abrir(b.id) }) }
            if (vistas.isEmpty()) item { Text("No hay apuestas.") }
        }
    }
}

/** Abre el formulario con los datos del boleto; indice >= 0 edita solo esa selección. */
fun editarBoleto(vm: BetViewModel, b: Boleto, indice: Int) {
    val f = Borrador()
    f.cargar(b, vm.apuestas.eventos, vm.fichas)
    if (indice >= 0) { f.editar(indice); f.soloUna = true } else f.paso = 2
    vm.formulario = f
}

/** Orden acordado con Jose para el modal de resultado. */
val ORDEN_RESULTADOS = listOf(
    Resultado.GANADA, Resultado.MEDIA_GANADA, Resultado.PERDIDA,
    Resultado.MEDIA_PERDIDA, Resultado.NULA,
)

/** Modal de resultado como el de deporte: filas, raya y marca; textos sin color. */
@Composable
fun ModalResultado(actual: Resultado, cerrar: () -> Unit, elegir: (Resultado) -> Unit) {
    Modal("Resultado", cerrar) {
        Column {
            ORDEN_RESULTADOS.forEachIndexed { i, r ->
                if (i > 0) HorizontalDivider()
                FilaSeleccion(textoResultado(r), activa = r == actual) { elegir(r) }
            }
        }
    }
}

/** Modal limpio de venta: solo el campo Cobrado. */
@Composable
fun ModalVender(cerrar: () -> Unit, vender: (Dinero) -> Unit) {
    var cobrado by remember { mutableStateOf("") }
    Modal("Vender boleto", cerrar, confirmar = {
        leerDineroOCero(cobrado)?.let(vender)
    }, textoConfirmar = "Vender") {
        CampoFormulario(cobrado, { cobrado = it }, "Cobrado", Modifier.fillMaxWidth(), numerico = true)
    }
}

/** Modal de liquidación: retorno sugerido editable, vacío si no se puede calcular. */
@Composable
fun ModalLiquidar(boleto: Boleto, cerrar: () -> Unit, liquidar: (Dinero) -> Unit) {
    var retorno by remember(boleto.id) {
        mutableStateOf(boleto.retornoSugerido()?.editable().orEmpty())
    }
    Modal("Liquidar", cerrar, confirmar = {
        leerDineroOCero(retorno)?.let(liquidar)
    }, textoConfirmar = "Liquidar") {
        CampoFormulario(retorno, { retorno = it }, "Retorno", Modifier.fillMaxWidth(), numerico = true)
    }
}

/**
 * Corregir con clave y motivo. Si [etiquetaImporte] no es nula, también
 * pide el importe nuevo (corregir retorno o cobrado).
 */
@Composable
fun ModalCorregir(
    etiquetaImporte: String? = null, importeInicial: String = "",
    cerrar: () -> Unit, corregir: (importe: Dinero?, clave: String, motivo: String) -> Unit,
) {
    var importe by remember { mutableStateOf(importeInicial) }
    var clave by remember { mutableStateOf("") }
    var motivo by remember { mutableStateOf("") }
    Modal("Corregir", cerrar, confirmar = {
        val dinero = if (etiquetaImporte == null) null else leerDineroOCero(importe)
        if (etiquetaImporte == null || dinero != null) corregir(dinero, clave, motivo)
    }, textoConfirmar = "Corregir") {
        if (etiquetaImporte != null) {
            CampoFormulario(importe, { importe = it }, etiquetaImporte, Modifier.fillMaxWidth(), numerico = true)
        }
        CampoFormulario(clave, { clave = it.take(4) }, "Clave", Modifier.fillMaxWidth(), clave = true)
        CampoTextoLargo(motivo, { motivo = it }, "Motivo", Modifier.fillMaxWidth())
    }
}

@Composable
fun DetalleBoleto(vm: BetViewModel, id: Long, editar: () -> Unit) {
    val b = vm.apuestas.boletos.firstOrNull { it.id == id } ?: return
    DetalleBoletoContenido(vm, b)
}

/** Contenido del detalle, separado para poder capturarlo en Paparazzi. */
@Composable
internal fun DetalleBoletoContenido(vm: BetViewModel, b: Boleto) {
    var tocada by remember { mutableStateOf<Seleccion?>(null) }
    var correccion by remember { mutableStateOf<Pair<Seleccion, Resultado>?>(null) }
    var liquidando by remember { mutableStateOf(false) }

    Boletin(vm, b, null)
    b.selecciones.groupBy { it.eventoId }.values.forEach { grupo ->
        val e = vm.apuestas.eventos[grupo.first().eventoId]
        // Sin alto fijo: si el evento ocupa dos líneas, lo jugado no se corta.
        Tarjeta(alto = null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    e?.nombre ?: "${nombre(vm.fichas, e?.visitanteId)} @ ${nombre(vm.fichas, e?.localId)}",
                    Modifier.weight(1f), fontSize = 16.sp,
                )
                Text(grupo.first().cuota?.toPlainString() ?: "-")
            }
            HorizontalDivider()
            grupo.forEach { s ->
                Row(
                    Modifier.fillMaxWidth().clickable { tocada = s }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        corto(s.objetivo, s.mercado.id, s.linea, e?.localId, e?.visitanteId, vm.fichas),
                        Modifier.weight(1f),
                    )
                    Text(
                        textoResultado(s.resultado),
                        color = colorEstado(EstadoBoleto.valueOf(s.resultado.name)),
                    )
                }
            }
        }
    }
    if (b.nota.isNotBlank()) Text("Nota: ${b.nota}")
    if (b.puedeLiquidar()) {
        Button({ liquidando = true }, Modifier.fillMaxWidth()) { Text("Liquidar") }
    }

    tocada?.let { s ->
        ModalResultado(s.resultado, cerrar = { tocada = null }) { elegido ->
            tocada = null
            when {
                elegido == s.resultado -> Unit
                s.resultado == Resultado.PENDIENTE ->
                    vm.hacer { vm.casos.marcarResultado(b, s.id, elegido) }
                else -> correccion = s to elegido
            }
        }
    }
    correccion?.let { (s, elegido) ->
        ModalCorregir(cerrar = { correccion = null }) { _, clave, motivo ->
            vm.hacer({ correccion = null }) {
                vm.casos.corregirResultado(b, s.id, elegido, clave, motivo)
            }
        }
    }
    if (liquidando) {
        ModalLiquidar(b, cerrar = { liquidando = false }) { retorno ->
            vm.hacer({ liquidando = false }) { vm.casos.liquidar(b, retorno) }
        }
    }
}

/** Papelera: boletos eliminados con el mismo ticket, restaurar o borrar definitivo. */
@Composable
fun Papelera(vm: BetViewModel) = PapeleraContenido(vm, vm.papelera)

/** Contenido de la papelera, separado para poder capturarlo en Paparazzi. */
@Composable
internal fun PapeleraContenido(vm: BetViewModel, boletos: List<Boleto>) {
    if (boletos.isEmpty()) {
        Text("No hay boletos en la papelera.")
        return
    }
    boletos.forEach { b ->
        var menu by remember(b.id) { mutableStateOf(false) }
        var confirmar by remember(b.id) { mutableStateOf(false) }
        Boletin(vm, b, opciones = {
            Box {
                Box(Modifier.clickable { menu = true }.padding(start = 8.dp, top = 2.dp, bottom = 2.dp)) {
                    Icon(IconoMas, "Opciones")
                }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Restaurar") }, {
                        menu = false
                        vm.hacer { vm.casos.restaurarBoleto(b) }
                    })
                    DropdownMenuItem({ Text("Eliminar definitivo", color = Perdida) }, {
                        menu = false; confirmar = true
                    })
                }
            }
        })
        if (confirmar) {
            Confirmar("¿Eliminar definitivo? No se puede recuperar.", { confirmar = false }) {
                vm.hacer { vm.casos.eliminarDefinitivo(b) }
            }
        }
    }
}
