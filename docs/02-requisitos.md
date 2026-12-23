# Requisitos

## Navegación
Inicio, Registros, Consultas, Ajustes (configuración).

## Inicio
Saldo, gráfico del saldo y últimas 5 apuestas.

## Registro
Se llena en vertical y cada selección se ve como una fila.

Orden: Fecha del evento → Deporte → Competición → Local → Visitante → Mercado → Línea (opcional) → Cuota → Selección.

En eventos de varios participantes, Local y Visitante se sustituyen por Evento y Participante.

Selección:
| Tipo | Opciones |
|---|---|
| Enfrentamiento | Local + mercado, Visitante + mercado, Mercado |
| Varios participantes | Participante + mercado, A sobre B, varios en orden, Mercado |

Además, por selección: "En vivo" o "Previo".

Mercado de jugador: muestra el campo Jugador y arma sola la selección "Jugador + mercado". La línea aparece solo si el mercado la usa. "Altas goles", "Bajas goles", "Ambos marcan" son mercados.

Boleto: cuenta, casa, fecha y hora de registro, dinero propio o apuesta gratis, monto, cuota total, estado, retorno y nota.

## Listas
Desplegables con autocompletado en cascada (deporte → competición → equipos y mercados). Empiezan en blanco.

Se habilita en Ajustes > Catálogo > Mercados, o al agregar un mercado desde el registro. "Es de jugador" no se cambia si el mercado ya tiene apuestas (propuesta).

Cuota por selección: obligatoria, salvo en selecciones del mismo partido.

## Cuentas
Nombre y moneda. Depósitos y retiros. El saldo inicial se registra como depósito.

## Catálogo (en Ajustes)
| Lista | Depende de | Dato extra |
|---|---|---|
| Deportes | - | Tipo de evento |
| Competiciones | Deporte | - |
| Equipos y participantes | Deporte; varias competiciones | - |
| Jugadores | Deporte | Se sugieren los usados con esos equipos |
| Mercados | Deporte | Es de jugador; usa línea |
| Casas | - | - |

Acciones: agregar, renombrar (afecta todo el historial), unir (con confirmación, sin deshacer), ocultar, eliminar solo si no se usa.
