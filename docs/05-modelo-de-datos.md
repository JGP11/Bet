# Modelo de datos

## Creado (versión 1 de la base)
| Tabla | Campos |
|---|---|
| cuenta | id, nombre, moneda |
| movimiento | id, cuentaId, tipo, centimos, fecha |

La clave y la fecha del último respaldo se guardan aparte de la base.

## Fase 3 (con migración, sin borrar datos)
Catálogo, evento, boleto, selección, corrección. El respaldo debe incluirlas. Modelo: ver `domain/Modelo.kt` y `domain/Catalogo.kt`.
