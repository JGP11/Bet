# Modelo de datos (borrador)

| Tabla | Campos principales |
|---|---|
| cuenta | id, nombre, moneda |
| movimiento | id, cuenta, tipo (depósito/retiro), monto, fecha |
| deporte | id, nombre, tipo_evento |
| competicion | id, deporte, nombre |
| participante | id, deporte, nombre |
| participante_competicion | participante, competicion |
| mercado | id, deporte, nombre, usa_linea, es_de_jugador |
| mercado_opcion | id, mercado, nombre |
| casa | id, nombre |
| jugador | id, deporte, nombre |
| evento | id, competicion, fecha, nombre |
| evento_participante | evento, participante, rol (local/visitante/otro) |
| boleto | id, cuenta, casa, creado, monto, cuota_total, es_gratis, estado, retorno, nota, editado, eliminado |
| seleccion | id, boleto, evento, mercado, opcion, linea, cuota, jugador (opcional), en_vivo, estado |
| seleccion_participante | seleccion, participante, orden |
| venta | id, boleto, cobrado, fecha |
| correccion | id, entidad, registro, campo, valor_anterior, motivo, fecha |
| consulta_guardada | id, nombre, filtros, metricas, agrupacion, graficos |

Dinero en céntimos (entero). Cuotas y líneas como enteros escalados.
