# Reglas de negocio

## Estados
Boleto: pendiente, ganada, perdida, nula, media ganada, media perdida, vendida. Selección: los mismos sin "vendida".

## Retorno sugerido (dinero propio, simple), editable
| Estado | Retorno |
|---|---|
| Ganada | monto × cuota |
| Perdida | 0 |
| Nula | monto |
| Media ganada | (monto/2 × cuota) + monto/2 |
| Media perdida | monto/2 |

Ganancia = retorno − dinero propio apostado.

## Combinadas
Una selección perdida deja el boleto perdido. Las selecciones restantes se pueden marcar, porque cuentan para el acierto. En el mismo partido la cuota total es la que da la casa.

Selección nula: sale de la combinada, como si no hubiera participado. La app sugiere la cuota sin ella y se puede corregir. En el mismo partido se escribe el retorno que pague la casa. Si todas son nulas, el boleto es nulo.

Cuota efectiva por selección al multiplicar: ganada = cuota; media ganada = (cuota + 1) / 2; nula = 1; media perdida = 0,5; perdida = 0.

## Apuesta gratis
Si gana, retorno = monto × (cuota − 1). Si pierde, 0. Cuenta en la ganancia y no en el ROI.

## Saldo
depósitos − retiros + retornos − montos propios (incluidos los pendientes).

## Respaldo
Manual, en la ubicación que se elija, con aviso a los 7 días sin respaldar.

## Edición
- Selección pendiente: se edita libremente.
- Selección resuelta: bloqueada. Solo "Corregir": pide clave y motivo, y guarda el valor anterior.
- Boleto con pendientes y resueltas: se editan las pendientes; monto, cuota total y cuenta quedan bloqueados.
- Eliminar boleto: solo si todas sus selecciones están pendientes. Va a una papelera recuperable.
- Vender: solo boletos abiertos con alguna selección pendiente. Solo venta total: se anota lo cobrado. Las selecciones pendientes se pueden marcar después.
- Duplicar: crea un boleto pendiente con los mismos datos.
- Depósitos y retiros: se editan y eliminan.
- Todo cambio recalcula saldo, estadísticas y gráficos. Si una cuenta queda negativa, se avisa.

## Dinero
Céntimos como enteros. Las monedas nunca se suman entre sí.

## Pago real de la casa
Al liquidar o vender, el retorno sugerido se puede reemplazar por lo que pagó la casa. Ese valor manda en saldo y ganancia. Después de confirmar, cambiarlo requiere "Corregir".
