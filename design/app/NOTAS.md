# La mesa de la sede

La carta descansa sobre un mantel a cuadros celeste y blanco. Cuando elegís una milanesa, el mismo plato se acomoda entre los cubiertos y cambia de guarnición con vos. Al confirmar, tu renglón se vuelve una comanda que la cocina puede aceptar, preparar y entregar.

## Ocho decisiones

En la carta se ve qué hay y cuánto sale. En el detalle se elige cómo servirlo. El pedido permite corregir cantidades y ver el envío. Recién entonces se pide una cuenta. Al confirmar se resuelven entrega, pago y vuelto. El seguimiento muestra si ya se puede pasar por la sede o si el pedido salió. En la cantina se ve qué preparar y qué cobrar. En edición se cambia lo que está a la venta.

## Sistema visual

- **Color.** Blanco de vajilla, tinta `#102D42`, texto secundario `#485E6B`, líneas `#D7E2E7`. Celeste `#00C8FF` para el paso actual, `#E1F6FD` para sumar, `#006780` para acciones de texto. Verde `#146442` y rojo `#9B2C21` siempre con palabras. Mantel de 36 dp con dos franjas de 18 dp.
- **Tipo.** Fraunces 680 para identidad, títulos y platos de 19 a 30 sp. DM Sans de 16 sp para leer, 17–18 sp para acciones y precios, cifras tabulares. Ambas fuentes latinas se incluyen con licencia OFL. Escudo original sin cambios y diez dibujos SVG propios.
- **Espacio.** Base de 4 dp, margen de 20, separación de 8–12, grupos de 16–20. Toque mínimo de 48 dp, acción principal de 56. Radios de 10 para campos, 14 para acciones y 16 para comandas. Toda la fila del plato se puede tocar.

## Movimiento en Compose

Todas las transiciones usan `tween` con `CubicBezierEasing(.2f, 0f, 0f, 1f)`. Con movimiento reducido se muestra directamente el estado final.

| Gesto | Duración | Implementación |
| --- | ---: | --- |
| Presionar | 150 ms | `graphicsLayer` escala a 0,978 y vuelve al soltar |
| Elegir entrega en la carta | 220 ms | Desplazar el fondo al ancho de la opción y escalar X desde la izquierda |
| Cambiar categoría, abrir el editor, mostrar «Otro» o recuperar la carta | 200 ms | Entrada con Y de 6 dp a 0 y alfa de 0,25 a 1 |
| Servir un plato | 350 ms | `SharedTransitionLayout` con clave de producto y `sharedElement` entre carta y mesa |
| Mostrar opciones | 260 ms | Y de 10 dp a 0 y alfa de 0 a 1 |
| Cambiar guarnición | 210 ms | Sustituir solo su capa con Y desde −6 dp y alfa desde 0,2 |
| Recalcular precio | 180 ms | Y desde 4 dp y alfa desde 0,35 |
| Sumar o guardar | 300 ms | Mostrar la fila modificada con Y desde −16 dp y alfa desde 0,2 |
| Cambiar etapa en cocina | 260 ms | Entrada de comanda con X desde 12 dp y alfa desde 0,15 |
| Actualizar seguimiento | 220 ms | Escala del indicador desde 0,7 y alfa desde 0 |
| Sumar el primero de un plato | 400 ms | El «+» se estira de 48 a 120 dp y pasa a contador, con `CubicBezierEasing(.3f, 1.3f, .5f, 1f)` |
| Abrir la lista de datos guardados | 300 ms | La hoja sube desde abajo y el fondo aparece en 220 ms |
| Aparecer «Guardar para la próxima» | 280 ms | Y desde −8 dp y alfa de 0 a 1 |
| Abrir, cerrar o cambiar stock | 200 ms | Desplazar el interruptor 18 dp en X |

## Estados y recorridos

El plato vacío acompaña la espera, la falta de conexión y los pedidos rechazados. La carta en carga reserva las filas sin parpadeos. El teléfono se valida junto al campo y se vuelve enlace de llamada en la comanda. Para rechazar se elige un motivo o se escribe uno. En Seguimiento aparece el motivo y, si corresponde, la devolución.

Desde el selector, **Pedidos de cantina** simula el rol que habilita Pedidos en la carta y en Mi cuenta. **Seguimiento** vuelve a la vista del cliente. Para probar cambios, armá un pedido, editá precio o stock en **Editar menú** y volvé a **Confirmar**. El total anterior y el nuevo se comparan antes de enviar. Los errores se pueden abrir desde el selector y reintentar sin perder el pedido.

Los dos roles comparten el pedido en esta pestaña. Debajo del teléfono se simula el avance. Recargar reinicia la demostración. Ingreso, roles, pagos y devoluciones son simulados. Productos, importes, envío, nombres, domicilios, teléfonos y comandas son ejemplos.

Dirección *Framed sheet* (semilla 756491435). El mantel enmarca el contenido. Se conservan el título grande, el espacio exterior del teléfono centrado y los signos de suma sobre celeste para facilitar el reconocimiento.

## Pago y avisos

El estado del pago lo define el servidor y decide qué pantalla se ve, sin importar por dónde se entre. Si el pago se acredita mientras el cliente pasa a efectivo, vale el pago. En esos estados el plato está vacío; con el pago acreditado aparece la comida. La espera de la carta muestra un desfile de platos; con movimiento reducido queda un plato quieto.

La comanda sin acreditar usa el fondo `#EEF6F8` de los avisos y el punto de estado en `#485E6B`. No muestra Aceptar. Al acreditarse pasa a ser una comanda común, con la entrada de 260 ms que ya existe.

«Activar avisos» abre el permiso de Android. Si Android ya no lo muestra, el acceso de Mi cuenta abre los ajustes del sistema. En iOS estas pantallas no aparecen por ahora. El ícono chico de la notificación tiene que ser de un solo color, como pide Android.

Con letra grande, si una opción de entrega no entra en un renglón, las dos se apilan a lo ancho, de 56 dp o más. El fondo se desplaza en Y con los mismos 220 ms. Con letra normal el selector no cambia. El ejemplo usa la escala de Android 14.

«Nuevos» cuenta solo los pedidos que se pueden aceptar. Los que esperan el pago se ven debajo, pero no suman.

Si la cantina no activó los avisos, Pedidos lo recuerda en un renglón de 48 dp arriba de las comandas, con el fondo de los avisos. Se desplaza con ellas y no queda fijo. «Activar avisos» hace lo mismo que en Mi cuenta y deja abierta la misma pestaña. Con los avisos activados no aparece.

Si un pago llega tarde, el pedido sigue cancelado o rechazado y la pantalla agrega la devolución, con el mismo bloque que un rechazo pagado. En el vencido, «No se acreditó el pago» deja de mostrarse porque ya no es cierto.

Debajo del teléfono, «Simular» reemplaza las respuestas de Mercado Pago.

### Textos de los avisos

Ningún aviso lleva dirección, teléfono ni nombre.

| Aviso | Título | Cuerpo |
| --- | --- | --- |
| Cantina, con sonido | Pedido nuevo · N | Delivery o Retiro en sede · X productos · $ total |
| En cocina | Ya está en cocina | Estamos preparando tu pedido N. |
| En camino | ¡Ya salió tu pedido! | El pedido N está en camino. |
| Listo para retirar | ¡Ya podés pasar! | Retirá el pedido N en la cantina del club. |
| Entregado | ¡Que lo disfrutes! | Gracias por elegir la cantina del club. |
| Rechazado | Pedido rechazado | La cantina no pudo aceptar tu pedido N. Si estaba pagado: Te devolvemos $ X por Mercado Pago. |
| Vencido sin pago | Se terminó el tiempo para pagar | No se acreditó el pago y cancelamos el pedido N. |
| Pago tardío | Tu pago llegó tarde | Te devolvemos $ X por Mercado Pago. Pedido N. |
| Devolución confirmada | Devolución confirmada | Te devolvimos $ X por Mercado Pago. Pedido N. |

El pedido de la cantina llega al entrar, en efectivo, y al acreditarse, con Mercado Pago. No hay aviso de pedido
recibido, pago acreditado o rechazado (se ven en pantalla) ni de devolución en curso o con problema.

### Decisiones del usuario

- Hay 30 minutos para pagar con Mercado Pago.
- El aviso sonoro a la cantina suena cuando se acredita el pago. En efectivo, apenas entra el pedido.
- Un pago que se acredita tarde, con el pedido vencido o rechazado, se devuelve solo.
- Las devoluciones son siempre por el total.


## Datos y seguimiento aprobados

El inicio muestra una franja mientras el pedido está en curso. Seguimiento usa las escenas propias de `esc.js` y `esc.css`: recibido, cocina, camino o listo para retirar y entregado. Cada paso alcanzado muestra solo su hora; en la comanda figura fecha y hora `dd/mm - hh:mm`. Los pedidos anteriores sin hora por paso no inventan ese dato.

La comanda muestra apellido y nombre, dirección, indicaciones y teléfono, cada uno en un renglón con su ícono. «Ver completo» aparece solo si algo quedó cortado: se toca toda la tarjeta y cada dato pasa a tener hasta tres renglones. Los productos no se recortan. Mi cuenta es un menú con lo predeterminado a la vista. Desde ahí se administran varias direcciones y teléfonos, sus predeterminados y las indicaciones. Una dirección es Casa, Trabajo u Otra; el teléfono lleva un nombre libre. Al confirmar, dirección y teléfono ocupan un renglón cada uno y «Cambiar» abre la lista, que se cierra al elegir o al tocar afuera. «Guardar para la próxima» aparece únicamente con datos nuevos y dice cuáles son; desactivarlo los usa solo para ese pedido. Borrar una dirección pide confirmación. Las listas vacías y la falla al guardar tienen su propia vista. Eliminar la cuenta explica qué se borra y se bloquea con un pedido en curso o una devolución pendiente. Los datos del prototipo son simulados en la pestaña.

La notificación de Android muestra la escena, el estado, el número y la hora; se actualiza con la app cerrada y desaparece al terminar. El selector permite recorrer envío y retiro. No incluye datos personales. No se diseña una notificación viva para iOS. La implementación Android debe contemplar las versiones del sistema, el permiso y movimiento reducido.

En la carta, restar saca una unidad de la última línea de ese plato; en cero vuelve el «+». Sumar desde la carta, confirmar y esperar la carta tienen animación sin impedir los toques. Con movimiento reducido las escenas quedan quietas.
