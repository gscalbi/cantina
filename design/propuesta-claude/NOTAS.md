# La banda · notas de diseño

**Idea.** La banda blanca del escudo lleva tu pedido. En el seguimiento, el plato viaja por ella y va dejando blanco lo
recorrido: cuando llega, la banda está entera, como en el escudo. En el ingreso, sale del escudo y cruza toda la pantalla.

**Reglas**

1. **Un solo ángulo: 22,5°**, medido sobre el escudo. Vale para la banda, los cortes, las sombras y el movimiento.
2. **Lo único cálido es la comida.** La interfaz usa los tres colores del escudo. Excepciones: errores, la aclaración en la comanda y el logo de Google.
3. **Cada dibujo se arma como el escudo:** borde negro, aro blanco y color adentro. Son 20, en SVG propio.
4. **La acción en negro, la plata en celeste.** El botón principal siempre dice qué hace y cuánto suma, separados por la banda.
5. **El texto va siempre horizontal y en negro** sobre celeste o blanco: puede cruzar la banda sin perder contraste.

## Tokens

| Color | Valor | Uso (contraste) |
|---|---|---|
| Celeste | `#00C8FF` | Campos, selección, precio en botones. Con negro: 10,7 |
| Blanco / Negro | `#FFFFFF` / `#000000` | Fondo y banda / texto, bordes, acción, encabezado de la cantina |
| Bruma | `#E2F7FF` | Opciones sin elegir, fondo del tablero |
| Celeste claro | `#A4E9FF` | Tramo de la banda que falta recorrer |
| Gris texto | `#3B474D` | Descripciones. Sobre blanco: 9,6 |
| Línea / Alerta / Nota | `#B9D6E0` / `#B3261E` / `#FFE27A` | Separadores / errores (6,5) / aclaración en la comanda |

**Tipografía:** Archivo variable, de Omnibus-Type (Buenos Aires, licencia OFL), embebida. Títulos 800 y ancho 108–112 %:
38, 36, 32, 28, 24. Nombres 18–19 en 700. Cuerpo 17–18. Mínimo 16. Precios con cifras tabulares.
**Espacios:** 4, 8, 12, 16, 20 (margen lateral), 26 (entre grupos). **Radios:** 14 controles, 22 hoja, 24 volver; los campos celestes, 0.
**Toques:** 48 mínimo, 56 opciones, 60 botón principal.

## Movimiento

Lo que corre de costado sigue la recta de la banda: `y = -x · 0,4142`. Curvas: **entrar** `(.16,.84,.3,1)`, **salir** `(.4,0,1,1)`, **mover** `(.4,0,.2,1)`.

| Animación | ms | Curva | En Compose |
|---|---|---|---|
| Tarjeta ↔ detalle: viaja el dibujo | 360 / 320 | mover | `SharedTransitionLayout` + `sharedElement`, `tween(360, easing)` |
| La banda entra corriendo | 340–380 | entrar | `graphicsLayer { rotationZ = -22.5f }` y `translationX` del hijo |
| Cambio de pantalla | 300 (sale en 150) | entrar | `slideIn { IntOffset(64.dp, -26.5.dp) } + fadeIn` en `NavHost` |
| Sumar: el dibujo va al contador | 400 | mover | Capa superior con `Animatable`, `translation` y `scale` |
| Números: sale el viejo, entra el nuevo | 200 | mover | `AnimatedContent` con `slideInVertically` según suba o baje |
| Marca de selector, categorías y solapas | 260 | mover | `animateFloatAsState` → `translationX`; corte con `GenericShape` |
| Cambio de categoría | 260, 30 entre filas | entrar | `translationX/Y` y `alpha`, con demora por índice |
| Opción elegida | 220 | mover | Fondo inclinado con `translationX`, recortado por la forma |
| Confirmar y cambio de rol: telón | 225 + 225 | salir, entrar | `Box` rotado que cubre; se cambia la pantalla y sigue |
| Avance del pedido | 420 | mover | `updateTransition(estado)`: plato y banda blanca juntos |
| Quitar, avanzar comanda | 200–240, cierre 240–260 | salir, mover | `animateItem()` en `LazyColumn` con salida diagonal |
| Hoja de edición, barra, aviso | 240–300 | entrar | `translationY` y `alpha` |

Nada queda en bucle. Con movimiento reducido, los desplazamientos se reemplazan por fundidos de hasta 120 ms o cambios directos;
en Compose, leer la escala de animación del sistema en Android y `isReduceMotionEnabled` en iOS.

## Decisiones

- Seis categorías a la vista, sin deslizar de costado, y al final de cada una un botón lleva a la siguiente.
- "Volver" dice adónde vuelve. Quitar un producto se puede deshacer.
- El ingreso aparece entre el pedido y la confirmación, y repite cuánto hay guardado.
- La cantina usa los mismos componentes sobre negro, para no confundir los roles.

**Del prototipo:** el pedido avanza solo cada 6,5 s, o con "Avanzar el pedido", o desde la cantina. Google, Apple y Mercado Pago
están simulados. Nombres, direcciones, envío, menú y precios son de ejemplo. No guarda nada al recargar.

**Falta definir con el club:** qué pasa si la cantina rechaza un pedido, zona y costo de envío, y quién tiene el rol cantina
(hoy se entra con un enlace al pie del menú).
