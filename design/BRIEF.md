# Brief de diseño · Cantina CFBC

App móvil (Android e iOS, Kotlin Multiplatform con Compose) para pedir comida a la cantina de la sede del
**Conesa Foot Ball Club**, de Conesa, partido de San Nicolás, Buenos Aires.

## El lugar

- Pueblo de 2.337 habitantes (censo 2022), junto a la Ruta 188. Club fundado el 15 de enero de 1922.
- Colores: **celeste y blanco**. El escudo está en `assets/escudo-cfbc.png` (celeste `#00C8FF`, blanco y negro, con
  banda diagonal). El club autorizó su uso. No lo redibujes, deformes ni recolorees.
- La web del club (cfbc.com.ar) usa celeste `#00BDEB`, celeste oscuro `#00718D`, casi negro `#0A0C0E`, Barlow y Barlow
  Condensed. Es una referencia, no una obligación.
- Frases propias del club: "El club del pueblo", "Toda la vida", "Celeste y blanco".
- El buffet está en la sede social. La sede tiene cancha de bochas, básquet, sala de naipes y pool, y un escenario.
- La usan vecinos de todas las edades: tiene que entenderla alguien de 70 años sin ayuda.

## Decisiones tomadas

- El menú se mira **sin registrarse**. Para **confirmar** un pedido hay que ingresar con **Google o Apple**.
- Entrega: **delivery** en Conesa o **retiro en la sede**.
- Pago: **Mercado Pago** o **efectivo** (el cliente puede indicar con cuánto paga, para el vuelto). Nada más.
- La cantina usa **la misma app con otro rol**: recibe pedidos y edita el menú.
- Menú y precios son **de ejemplo**. Va un aviso discreto fuera del teléfono: "Prototipo · menú y precios de ejemplo".
- No inventes reseñas, puntajes, tiempos récord, cantidad de pedidos ni datos del club que no estén acá.

## Pantallas

Cada una se abre directo por hash en la URL y todas están conectadas entre sí.

| Hash | Pantalla | Tiene que resolver |
|---|---|---|
| `#inicio` | Menú | Abierto o cerrado, delivery o retiro, categorías, productos con precio, acceso al pedido |
| `#producto` | Detalle | Descripción, opciones (guarnición, tamaño), aclaración, cantidad, precio que se actualiza |
| `#pedido` | Pedido | Editar cantidades, quitar, subtotal, envío, total. También el estado vacío |
| `#ingreso` | Ingreso | Google o Apple; aparece recién al confirmar y no se pierde el pedido |
| `#confirmar` | Confirmación | Dirección o retiro, Mercado Pago o efectivo con vuelto, total, confirmar |
| `#seguimiento` | Seguimiento | Recibido, en cocina, en camino o listo para retirar, entregado |
| `#cantina` | Pedidos (rol cantina) | Nuevos, en cocina, listos; aceptar, avanzar, ver si está pago; abrir o cerrar la cantina |
| `#cantina-menu` | Menú (rol cantina) | Marcar sin stock, cambiar precio, agregar, editar o sacar un producto |
| `#buscar` | Buscar | Encontrar un plato por nombre o ingrediente, sin importar tildes |
| `#mis-pedidos` | Mis pedidos | Los anteriores, con su estado, y volver a pedir uno |
| `#cuenta` | Cuenta | Mis pedidos, datos guardados, avisos y cerrar sesión |
| `#cantina-datos` | Datos (rol cantina) | Aviso en la carta, horarios, teléfono y costo de envío |

Abajo hay una barra con **Carta · Pedido · Juegos · Cuenta** y, para la cantina, **Cantina**. Se ve solo en las pantallas
raíz. Pedir comida es lo primero: nada nuevo alarga ese camino.

El recorrido completo tiene que funcionar de verdad: elegir, sumar, cambiar cantidades, ingresar, confirmar y seguir.

## Calidad

- **Moderno, con criterio propio.** Una idea visual clara y reconocible, que no sirva igual para cualquier app de delivery.
  Evitá los recursos genéricos: degradados violetas, tarjetas idénticas con sombra, vidrio esmerilado en todo, emojis
  como íconos, textos de relleno. El único vidrio que se admite es el que dibuja el sistema, en iPhone y solo en lo que
  flota: la barra de abajo, los botones del encabezado, la acción principal, las alertas y los menús. Nunca en tarjetas,
  filas ni fondos. En la app no se imita: el prototipo lo dibuja solo como referencia.
- **Cada teléfono, a su manera.** Una sola organización y una sola marca, con las piezas y los gestos de cada sistema:
  Material 3 en Android y las de iOS en iPhone.
- **Animaciones limpias y delicadas.** Que expliquen qué cambió: de la tarjeta al detalle, sumar al pedido, cambio de
  estado, cambio de categoría. Entre 150 y 450 ms, sin rebotes exagerados ni nada en bucle que distraiga. Animá
  `transform` y `opacity`, porque se tienen que poder rehacer en Compose con `graphicsLayer` y transiciones compartidas.
  Respetá `prefers-reduced-motion`.
- **Accesible.** Contraste AA (texto blanco sobre `#00C8FF` no alcanza), toques de 48 px o más, cuerpo de 16 px, foco visible,
  botones reales con nombre accesible.
- **Comida con foto ilustrativa:** una por producto, distinta de las demás y con licencia libre. Es una foto real del plato entero en
  su mesa, sin mantel dibujado, montajes ni IA. En las listas va en un rectángulo redondeado; en el detalle, a todo el
  ancho. El detalle avisa que es ilustrativa y nombra a su autor. Un producto sin foto usa el dibujo propio o el plato
  vacío.
- Español rioplatense, voseo, frases cortas. Precios como `$ 9.800`.

## Entrega

En tu carpeta, y en ningún otro lado:

1. `index.html`: un solo archivo de menos de 500 KB, sin dependencias ni build. CSS y JS adentro. El escudo va embebido
   como `data:` (reducilo si hace falta). Google Fonts permitido, con fuentes de respaldo.
   - El teléfono mide 390 × 844 px y va centrado. Con menos de 480 px de ancho se quita el marco y ocupa el ancho.
   - **No uses `vh`, `dvh` ni `height: 100%` en `html` o `body`:** se muestra dentro de un marco que se ajusta al contenido.
   - `html` y `body` sin color de fondo. Lo que esté fuera del teléfono tiene que leerse sobre fondo claro y oscuro.
   - Fuera del teléfono, un selector chico para saltar a cada pantalla.
2. `NOTAS.md`: una carilla con la idea, los tokens (color, tipografía, espacios, radios), y cada animación con duración, curva
   y cómo se hace en Compose.

Antes de entregar, abrilo en un navegador real y recorré todas las pantallas a 390 px: sin errores en consola, sin textos cortados
ni superpuestos, sin desborde horizontal.
