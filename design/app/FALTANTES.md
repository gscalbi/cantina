# Lo que falta en el diseño elegido

El cliente eligió [La mesa de la sede](../propuesta-gpt/) tal cual está. Esto suma lo que no contemplaba, con el mismo lenguaje visual.
**Nada de lo que ya existe cambia de aspecto.** `propuesta-gpt/` queda como quedó aprobada.

| Hash | Estado | Qué tiene que resolver |
|---|---|---|
| `#confirmar` | Teléfono | Campo obligatorio, para delivery y retiro: la cantina lo usa si necesita llamar. Con su error |
| `#rechazar` | Cantina rechaza un pedido nuevo | Desde la comanda, sin competir con "Aceptar". Pide un motivo: sin stock, muy lejos, cerramos, otro (texto) |
| `#rechazado` | El cliente se entera | Motivo claro. Si pagó con Mercado Pago: "Te devolvemos $ X por Mercado Pago". Volver a la carta |
| `#cargando` | Primera carga de la carta | Sin parpadeos ni bucles llamativos |
| `#sin-conexion` | Falla de red con la carta vacía | Explica y deja reintentar |
| `#error-pedido` | No se pudo enviar el pedido | En `#confirmar`, sin perder nada de lo cargado. Reintentar |
| `#ingreso-error` | Falló o se canceló el ingreso | En `#ingreso`, vuelve a intentar |
| `#cambio-precio` | Cambió un precio o se agotó algo entre el pedido y la confirmación | Muestra qué cambió y el total nuevo antes de confirmar |
| `#cuenta` | Cuenta | Con quién ingresó y salir. Acceso discreto desde la carta |
| `#cantina-vacia` | Sin pedidos nuevos | Estado tranquilo, no un error |

- La comanda muestra el teléfono, con acción para llamar.
- El rol lo define el servidor según la cuenta: quien es de la cantina ve un acceso a "Pedidos" en `#cuenta` y en la carta; el resto no.
- Teléfonos de ejemplo siempre ficticios: `000 000-0000`.

## Etapa 2: Mercado Pago y avisos

Propuesta, falta la aprobación del usuario. Mismo lenguaje visual y nada de lo anterior cambia.

| Hash | Estado | Qué resuelve |
|---|---|---|
| `#pagando` | Volvió de Mercado Pago | Se espera al servidor. Volver a la app no prueba el pago |
| `#pago-pendiente` | Falta acreditar | Hora límite, retomar el pago o pasar a efectivo |
| `#pago-efectivo` | Cambio a efectivo | Pregunta con cuánto paga, para el vuelto, antes de cambiar |
| `#pago-rechazado` | Mercado Pago no lo aprobó | El pedido sigue guardado: probar de nuevo o efectivo |
| `#pago-vencido` | Se terminó el tiempo | Pedido cancelado. Volver a pedir lo mismo, con los precios actuales |
| `#seguimiento-pagado` | Pago acreditado | «Pagado · Mercado Pago» desde Recibido |
| `#cantina-esperando` | Comanda «Esperando pago» | Debajo de las que se pueden aceptar, sin Aceptar. Se puede rechazar |
| `#devolucion`, `#devolucion-confirmada` | Rechazado con devolución | En curso y confirmada, sin prometer plazos |
| `#avisos`, `#avisos-cantina` | Pedir permiso | Después del primer pedido confirmado y al abrir Pedidos |
| `#cuenta-avisos` | Dijo que no | Acceso discreto en Mi cuenta |
| `#notificaciones` | Lámina, no es una pantalla | Texto de los tres avisos. Sin dirección, teléfono ni nombre |
| `#letra-grande` | Letra al 200 % | «Delivery / Retiro en sede» pasa a dos renglones |

- 30 minutos para pagar es un valor propuesto.
- La hora límite del prototipo sale del reloj de quien lo mira.
