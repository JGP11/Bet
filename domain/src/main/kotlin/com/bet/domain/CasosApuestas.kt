package com.bet.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

data class SeleccionNueva(
    val fecha: LocalDate, val deporteId: Long, val competicionId: Long,
    val localId: Long? = null, val visitanteId: Long? = null, val nombreEvento: String? = null,
    val mercado: Mercado, val objetivo: Objetivo, val linea: BigDecimal? = null,
    val cuota: BigDecimal? = null, val enVivo: Boolean = false,
)

data class ApuestaNueva(
    val cuentaId: Long, val moneda: String, val monto: Dinero, val cuotaTotal: BigDecimal,
    val esGratis: Boolean, val nota: String, val selecciones: List<SeleccionNueva>,
    /** 0 es una apuesta nueva; otro valor edita ese boleto. */
    val id: Long = 0,
)

/** Reutiliza el evento si ya existe; así se reconocen las apuestas del mismo partido. */
class RegistrarApuesta(private val repo: Repositorio) {
    suspend operator fun invoke(a: ApuestaNueva) {
        val cuenta = repo.cuentas().firstOrNull { it.id == a.cuentaId }
        require(cuenta != null && a.moneda in cuenta.monedas) { "Elige la cuenta y la moneda" }
        val conocidos = repo.eventos()
        val nuevos = mutableListOf<Evento>()
        var siguiente = conocidos.maxOfOrNull { it.id } ?: 0L
        val boletos = repo.boletos()
        val anterior = boletos.firstOrNull { it.id == a.id }
        require(a.id == 0L || anterior != null) { "Este boleto ya no se puede editar" }
        // Con selecciones resueltas, monto, cuota total y cuenta quedan
        // bloqueados y solo se editan las pendientes (reglas de edición).
        if (anterior != null && !anterior.puedeEditarBoleto()) {
            require(a.cuentaId == anterior.cuentaId && a.moneda == anterior.moneda &&
                a.monto == anterior.monto && a.esGratis == anterior.esGratis &&
                a.cuotaTotal.compareTo(anterior.cuotaTotal) == 0) {
                "Boleto con resultados: monto, cuota y cuenta están bloqueados"
            }
            require(a.selecciones.size == anterior.selecciones.size) {
                "Boleto con resultados: no se agregan ni quitan selecciones"
            }
        }
        val boletoId = anterior?.id ?: ((boletos.maxOfOrNull { it.id } ?: 0L) + 1)
        val selecciones = a.selecciones.mapIndexed { i, s ->
            require(s.localId == null || s.localId != s.visitanteId) { "Local y visitante no pueden ser iguales" }
            val nombre = s.nombreEvento?.trim()?.takeIf { it.isNotEmpty() }
            require(nombre != null || (s.localId != null && s.visitanteId != null)) { "Falta el evento" }
            val evento = (conocidos + nuevos).firstOrNull {
                it.competicionId == s.competicionId && it.fecha == s.fecha && it.localId == s.localId &&
                    it.visitanteId == s.visitanteId && normalizar(it.nombre.orEmpty()) == normalizar(nombre.orEmpty())
            } ?: Evento(++siguiente, s.competicionId, s.fecha, nombre, s.localId, s.visitanteId).also { nuevos += it }
            Seleccion(i + 1L, evento.id, s.mercado, s.objetivo, s.cuota, s.linea, s.enVivo)
        }
        val cuotas = selecciones.filter { it.cuota != null }.associate { it.eventoId to it.cuota }
        val porPartido = selecciones.map { it.copy(cuota = cuotas[it.eventoId]) }
        require(porPartido.all { it.cuota != null }) { "Falta la cuota de un partido" }
        val conResultados = porPartido.mapIndexed { i, s ->
            val previa = anterior?.selecciones?.getOrNull(i)
            if (previa == null || previa.resultado == Resultado.PENDIENTE) s
            else {
                require(s.eventoId == previa.eventoId && s.mercado == previa.mercado &&
                    s.objetivo == previa.objetivo && s.linea == previa.linea &&
                    s.enVivo == previa.enVivo &&
                    (s.cuota == null && previa.cuota == null ||
                        s.cuota != null && previa.cuota != null && s.cuota.compareTo(previa.cuota) == 0)) {
                    "Selección resuelta: usa Corregir"
                }
                s.copy(resultado = previa.resultado)
            }
        }
        val boleto = Boleto(
            boletoId, a.cuentaId, a.monto, a.cuotaTotal, conResultados, esGratis = a.esGratis,
            venta = anterior?.venta, pagoReal = anterior?.pagoReal,
            eliminado = anterior?.eliminado ?: false,
            creado = anterior?.creado ?: LocalDateTime.now(), editado = anterior != null, nota = a.nota.trim(), moneda = a.moneda,
        )
        val errores = boleto.validar()
        require(errores.isEmpty()) { errores.joinToString("\n") }
        val disponible = saldo(a.cuentaId, repo.totales(), boletos.filter { it.id != a.id }, a.moneda)
        require(a.esGratis || a.monto.centimos <= disponible.centimos) { "No tienes saldo suficiente en ${a.moneda}" }
        repo.guardarApuesta(boleto, nuevos)
    }
}

class BorrarApuesta(private val repo: Repositorio) {
    suspend operator fun invoke(boleto: Boleto) = repo.guardarApuesta(boleto.eliminar(), emptyList())
}

data class Apuestas(val boletos: List<Boleto>, val eventos: Map<Long, Evento>)

class VerApuestas(private val repo: Repositorio) {
    suspend operator fun invoke() = Apuestas(
        repo.boletos().filter { !it.eliminado }.sortedByDescending { it.id },
        repo.eventos().associateBy { it.id },
    )
}

data class Punto(val fecha: java.time.LocalDate, val saldo: Dinero)

/** Un punto por día con el saldo de cierre; empieza en el primer saldo real.
 *  Varios cambios el mismo día se resumen en su cierre: si no, el primer
 *  depósito pequeño y el grande comparten fecha y el gráfico cae en vertical. */
class VerEvolucion(private val repo: Repositorio) {
    suspend operator fun invoke(cuentaId: Long, moneda: String): List<Punto> {
        val cambios = repo.movimientos()
            .filter { it.cuentaId == cuentaId && it.moneda == moneda }
            .map { it.fecha to (if (it.tipo == Movimiento.Tipo.DEPOSITO) it.monto.centimos else -it.monto.centimos) } +
            repo.boletos()
                .filter { it.cuentaId == cuentaId && it.moneda == moneda && !it.eliminado }
                .map { it.creado to ((it.retorno()?.centimos ?: 0) - it.montoPropio().centimos) }
        val orden = cambios.sortedBy { it.first }
        // Los cambios sin fecha quedan primeros al ordenar; se ubican en la
        // primera fecha conocida en vez de descartar toda la serie.
        val inicio = orden.firstNotNullOfOrNull { it.first }?.toLocalDate() ?: return emptyList()
        var total = 0L
        val diario = linkedMapOf<LocalDate, Dinero>()
        orden.forEach { (fecha, c) ->
            total += c
            diario[fecha?.toLocalDate() ?: inicio] = Dinero(total)
        }
        return diario.map { (fecha, saldo) -> Punto(fecha, saldo) }
    }
}

/** dias = 0 es todo. El recorte conserva el saldo con el que empieza el periodo. */
fun recortar(puntos: List<Punto>, dias: Int, hoy: java.time.LocalDate): List<Punto> {
    if (dias == 0 || puntos.isEmpty()) return puntos
    val desde = hoy.minusDays(dias - 1L)
    val dentro = puntos.filter { it.fecha >= desde }
    val previo = puntos.lastOrNull { it.fecha < desde } ?: return dentro
    return listOf(Punto(desde, previo.saldo)) + dentro.ifEmpty { listOf(Punto(hoy, previo.saldo)) }
}

fun enPeriodo(fecha: java.time.LocalDate?, dias: Int, hoy: java.time.LocalDate) =
    dias == 0 || (fecha != null && fecha >= hoy.minusDays(dias - 1L))

/** Fase 4: marcar, liquidar, vender, corregir y papelera. */
class MarcarResultado(private val repo: Repositorio) {
    suspend operator fun invoke(boleto: Boleto, seleccionId: Long, resultado: Resultado) =
        repo.guardarApuesta(boleto.marcar(seleccionId, resultado), emptyList())
}

class Liquidar(private val repo: Repositorio) {
    suspend operator fun invoke(boleto: Boleto, retorno: Dinero) =
        repo.guardarApuesta(boleto.registrarPago(retorno), emptyList())
}

class VenderBoleto(private val repo: Repositorio) {
    suspend operator fun invoke(boleto: Boleto, cobrado: Dinero) =
        repo.guardarApuesta(boleto.vender(cobrado), emptyList())
}

/** Corregir exige la clave de la app; sin ella no se toca nada. */
class CorregirResultado(private val repo: Repositorio, private val acceso: Acceso) {
    suspend operator fun invoke(boleto: Boleto, seleccionId: Long, resultado: Resultado, clave: String, motivo: String) {
        require(acceso.verificar(clave)) { "Clave incorrecta" }
        val (nuevo, cambios) = boleto.corregir(seleccionId, resultado, motivo)
        repo.guardarApuesta(nuevo, emptyList())
        repo.guardarCorrecciones(cambios)
    }
}

class CorregirCobro(private val repo: Repositorio, private val acceso: Acceso) {
    suspend operator fun invoke(boleto: Boleto, nuevo: Dinero, clave: String, motivo: String) {
        require(acceso.verificar(clave)) { "Clave incorrecta" }
        val (actualizado, cambio) = boleto.corregirCobro(nuevo, motivo)
        repo.guardarApuesta(actualizado, emptyList())
        repo.guardarCorrecciones(listOf(cambio))
    }
}

class VerPapelera(private val repo: Repositorio) {
    suspend operator fun invoke() = repo.boletos().filter { it.eliminado }.sortedByDescending { it.id }
}

class RestaurarBoleto(private val repo: Repositorio) {
    suspend operator fun invoke(boleto: Boleto) =
        repo.guardarApuesta(boleto.restaurar(), emptyList())
}

class EliminarDefinitivo(private val repo: Repositorio) {
    suspend operator fun invoke(boleto: Boleto) {
        require(boleto.eliminado) { "El boleto no está en la papelera" }
        repo.borrarBoletoDefinitivo(boleto.id)
    }
}
