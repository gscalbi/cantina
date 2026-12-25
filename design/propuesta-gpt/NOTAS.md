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
| Cambiar categoría o abrir el editor | 200 ms | Entrada con Y de 6 dp a 0 y alfa de 0,25 a 1 |
| Servir un plato | 350 ms | `SharedTransitionLayout` con clave de producto y `sharedElement` entre carta y mesa |
| Mostrar opciones | 260 ms | Y de 10 dp a 0 y alfa de 0 a 1 |
| Cambiar guarnición | 210 ms | Sustituir solo su capa con Y desde −6 dp y alfa desde 0,2 |
| Recalcular precio | 180 ms | Y desde 4 dp y alfa desde 0,35 |
| Sumar o guardar | 300 ms | Mostrar la fila modificada con Y desde −16 dp y alfa desde 0,2 |
| Cambiar etapa en cocina | 260 ms | Entrada de comanda con X desde 12 dp y alfa desde 0,15 |
| Actualizar seguimiento | 220 ms | Escala del indicador desde 0,7 y alfa desde 0 |
| Abrir, cerrar o cambiar stock | 200 ms | Desplazar el interruptor 18 dp en X |

## Cómo probar

El selector externo permite alternar entre cantina y seguimiento. Los dos roles comparten el pedido en esta pestaña. También se puede simular el avance debajo del teléfono. Al recargar se reinicia la demostración. Google, Apple y Mercado Pago son simulados. Productos, importes, envío, nombres, domicilios y comandas son ejemplos.

Dirección *Framed sheet* (semilla 756491435). El mantel enmarca el contenido. Se conservan el título grande, el espacio exterior del teléfono centrado y los signos de suma sobre celeste para facilitar el reconocimiento.
