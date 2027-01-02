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
- El rol lo define el servidor según la cuenta: quien es de la cantina ve «Cantina» en la barra de abajo; el resto no.
- Teléfonos de ejemplo siempre ficticios: `000 000-0000`.

## Etapa 2: Mercado Pago y avisos

Aprobada por el usuario, con los ajustes de esta tabla. Mismo lenguaje visual y nada de lo anterior cambia.

| Hash | Estado | Qué resuelve |
|---|---|---|
| `#pagando` | Volvió de Mercado Pago | Se espera al servidor. Volver a la app no prueba el pago |
| `#pago-pendiente` | Falta acreditar | Hora límite, retomar el pago o pasar a efectivo |
| `#pago-efectivo` | Cambio a efectivo | Pregunta con cuánto paga, para el vuelto, antes de cambiar |
| `#pago-rechazado` | Mercado Pago no lo aprobó | El pedido sigue guardado: probar de nuevo o efectivo |
| `#pago-vencido` | Se terminó el tiempo | Pedido cancelado. Volver a pedir lo mismo, con los precios actuales |
| `#pago-tarde`, `#pago-tarde-devuelto` | El pago llegó con el pedido vencido | «Tu pago llegó tarde. Te devolvemos $ X por Mercado Pago». En curso y confirmada, sin prometer plazos |
| `#devolucion-tarde` | El pago llegó con el pedido rechazado | El mismo texto, debajo del motivo. Al confirmarse pasa a `#devolucion-confirmada` |
| `#seguimiento-pagado` | Pago acreditado | «Pagado · Mercado Pago» desde Recibido |
| `#cantina-esperando` | Comanda «Esperando pago» | Debajo de las que se pueden aceptar, sin Aceptar. Se puede rechazar. No suma en «Nuevos» |
| `#devolucion`, `#devolucion-confirmada` | Rechazado con devolución | En curso y confirmada, sin prometer plazos |
| `#avisos`, `#avisos-cantina` | Pedir permiso | Después del primer pedido confirmado y al abrir Pedidos |
| `#cuenta-avisos` | Dijo que no | Acceso discreto en Mi cuenta |
| `#cantina-sin-avisos` | La cantina no activó los avisos | Recordatorio en Pedidos, en un renglón que se desplaza con las comandas |
| `#notificaciones` | Lámina, no es una pantalla | Texto de los tres avisos. Sin dirección, teléfono ni nombre |
| `#letra-grande` | Letra al 200 % | «Delivery / Retiro en sede» pasa a dos renglones |

- Las decisiones del usuario sobre pagos y avisos están en [NOTAS.md](NOTAS.md#decisiones-del-usuario).
- Falta definir dónde ve el cliente una devolución por pago tarde si ya hizo otro pedido: la carta muestra solo el último.
- La cantina ve las devoluciones con problema arriba de Pedidos: un recuadro por pedido (`.note`) entre el encabezado y
  las pestañas, visible en las tres y también sin pedidos. «No se pudo devolver $ X del pedido N. Devolvelo desde Mercado
  Pago.» Sin botones: se va solo cuando Mercado Pago la informa devuelta.
- El prototipo usa siempre el sábado 5 de diciembre de 2026 a las 20:45, así las horas de los ejemplos no cambian.

## MVP 4: pedir de nuevo, horarios y los dos aspectos

Se suma a lo aprobado. Todas se abren por hash y en los dos aspectos: `?aspecto=iphone` antes del `#`, o el botón «Ver como
iPhone» debajo del teléfono. «Letra al 200 %» ahora sirve en cualquier pantalla.

| Hash | Estado | Qué resuelve |
|---|---|---|
| `#inicio-aviso`, `#inicio-plato`, `#inicio-siempre` | Arriba de la carta | Aviso de la cantina, plato del día y «Lo de siempre». Solo si hay algo que mostrar |
| `#favoritos` | Primera solapa | Aparece con el primer corazón y se va con el último. Uno sin stock se ve, pero no se puede sumar |
| `#buscar`, `#buscar-resultados`, `#buscar-nada` | Buscar | Sin escribir, con resultados y sin ninguno |
| `#inicio-contextual` | Solo iPhone | Menú al mantener apretado un plato. Repite lo que ya está a la vista |
| `#cerrada-hoy`, `#cerrada-manana`, `#horarios` | Horarios | Cuándo abre, hasta cuándo y la semana entera |
| `#horarios-sin-cargar` | Límite | Sin horarios ni teléfono: «Abierta» o «Cerrada» a secas, sin «Para una hora» ni botones de contacto |
| `#pedido-vacio`, `#pedido-repetido` | Pedido | Vacío, con acceso a los anteriores, y repetido con lo que no se pudo sumar y por qué |
| `#repetir`, `#repetir-lista`, `#repetir-nada` | Volver a pedir | Sumar o reemplazar si había algo armado; nada para sumar |
| `#mis-pedidos`, `-cargando`, `-vacio`, `-sin-conexion`, `-error`, `-mas`, `-mas-error`, `-sin-sesion` | Mis pedidos | De a 20. Si falla traer más, lo que ya se ve queda |
| `#pedido-anterior` | Uno de antes | La pantalla de seguimiento, con «Volver a pedir» |
| `#cuenta-sin-sesion` | Cuenta | La barra lleva ahí aunque nadie haya ingresado |
| `#confirmar-mas-tarde`, `#confirmar-hora`, `#confirmar-dos-turnos`, `#hora-vencida` | Para más tarde | Elegida, la lista, los dos turnos del día y la hora que el servidor ya no acepta |
| `#confirmar-teclado` | Solo iPhone | El teclado numérico con «Listo» para cerrarlo |
| `#seguimiento-hora`, `#seguimiento-demorado`, `#seguimiento-programado` | Hora | Estimada, pasada y pedida para más tarde |
| `#cancelar`, `#cancelar-pago`, `#cancelando`, `#cancelar-error`, `#cancelar-tarde` | Cancelar | En efectivo, pagado, enviando, sin conexión y cuando la cantina lo aceptó antes |
| `#cancelado`, `#cancelado-devolucion`, `#cancelado-devuelto` | Cancelado | Sin cobro, devolución en curso y confirmada |
| `#cantina-aceptar`, `-error`, `-cancelado` | Aceptar | Elegir la demora, sin conexión y lo cancelaron recién |
| `#cantina-en-cocina`, `#cantina-programados`, `#cantina-cancelado` | Pedidos | Hora prometida con «Sumar 10 min», «PARA LAS 22:00» y el aviso de un cancelado |
| `#cantina-datos`, `-cargando`, `-sin-conexion` | Datos | Aviso, horarios, teléfono y costo de envío |
| `#cantina-aviso`, `-limite`, `-publicado`, `-error` | Aviso | Escribir, 140 letras, sacarlo y falla al guardar |
| `#cantina-horarios`, `-vacio`, `#cantina-dia`, `-cerrado`, `-superpuesto` | Horarios | La semana y un día: hasta dos turnos, el que pasa de medianoche y los que se pisan |
| `#cantina-telefono`, `-error`, `#cantina-envio` | Datos sueltos | Un campo por pantalla. El costo de envío ya estaba en la app y pasa a esta lista |
| `#cantina-producto`, `-fuera`, `-nuevo`, `-nuevo-error`, `#cantina-menu-fuera` | Productos | Plato del día, sacar y volver a poner, agregar |

Lo que se decidió para cerrar cada caso está en [NOTAS.md](NOTAS.md#mvp-4).
