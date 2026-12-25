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
