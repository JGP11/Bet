# Consultas

## Flujo
1. Filtros (vacío = todo)
2. Métricas a elección (por defecto: ganancia, ROI, acierto)
3. Agrupar por (opcional)
4. Gráficos a elección (opcional)

Se guardan con nombre. Métricas y gráficos van en un panel "Personalizar". Sin arrastrar y soltar.

## Vistas
- Boletos: dinero.
- Selecciones: acierto. El dinero solo se atribuye con apuestas simples.

Un mercado del partido (altas, ambos marcan) suma a las estadísticas de los dos equipos y cuenta una sola vez en el total.

## Filtros
Fechas, cuenta, casa, deporte, competición, evento, equipo o participante, local/visitante, jugador, mercado, opción, línea, cuota, monto, número de selecciones, tipo de boleto, estado, en vivo/previo, apuesta gratis.

## Tipos de consulta
Resultado, acierto, comparación, ranking, evolución, riesgo, combinadas, detalle, simulación (monto fijo) y fiabilidad.

## Métricas (sobre liquidadas, salvo "en riesgo")
| Métrica | Cálculo |
|---|---|
| Ganancia neta | retorno − dinero propio |
| ROI | ganancia ÷ dinero propio; sin apuestas gratis |
| Acierto | ganadas ÷ (ganadas + perdidas); media ganada suma 0,5 a ganadas y media perdida 0,5 a perdidas; sin nulas; en la vista Boletos, sin vendidas |
| Acierto necesario | promedio de 1 ÷ cuota |
| Ventaja | acierto − acierto necesario |
| Cuota y monto medios | promedio |
| Rachas | mayor de ganadas, de perdidas y actual |
| Peor caída | mayor bajada de la ganancia acumulada desde un máximo |
| En riesgo | suma de pendientes |
| Fiabilidad | intervalo de Wilson al 95% (12 de 20: 39% a 78%) |

## Gráficos
Línea, barras, barras horizontales, barras pareadas y dona. El usuario elige cualquiera; no se bloquean. Una dona con valores negativos no se puede dibujar y se muestra el motivo.

## Fecha para periodos
Manda la fecha del evento; en combinadas, la del último.
