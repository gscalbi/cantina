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

Desde el selector, **Pedidos de cantina** simula el rol que suma «Cantina» a la barra. **Seguimiento** vuelve a la vista del cliente. Para probar cambios, armá un pedido, editá precio o stock en **Editar menú** y volvé a **Confirmar**. El total anterior y el nuevo se comparan antes de enviar. Los errores se pueden abrir desde el selector y reintentar sin perder el pedido.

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

## Sala de juegos

Las reglas están en [`docs/juegos.md`](../../docs/juegos.md) y mandan sobre cualquier ejemplo de acá. El mazo propio está en `naipes.js` y las pantallas en `juegos.js` y `juegos.css`. Nombres, puntos, manos y códigos son de ejemplo. En el selector, los estados están en el grupo «Sala de juegos»; «Letra al 200 %» (o `?letra=200` antes del `#`) agranda cualquiera, y debajo del teléfono se simula lo que hace el rival o la red.

**Entrada.** «Juegos» está en la barra de abajo, con el ícono de naipes. Si hay mesas esperando gente, un número en la esquina del ícono dice cuántas; sin haber ingresado no se ve.

**La sala.** Dos pestañas sobre el mantel. «Solo» tiene los cuatro juegos contra la máquina y, abajo, la partida para seguir si quedó una. «Con gente» lleva el número de mesas que esperan y las muestra, con «Abrir una mesa» y «Tengo un código» abajo. Una partida guardada no tapa a quien espera. En una pantalla baja, como al girar el teléfono, o con letra grande, las pestañas y el pie se desplazan con el resto.

**Fondo de la mesa.** El mantel a cuadros celeste y blanco, el mismo de la carta. Se define en un solo lugar: la variable CSS `--mesa`, al principio de `juegos.css`. La usan la mesa, los encabezados y las esperas. En Compose, un solo componente de fondo. Sobre el mantel van solo las cartas, los nombres y el papel blanco con los fósforos.

**La mano de truco.** Los cantos cambian lo que sigue: el truco querido sube lo que vale la mano y solo quien tiene el quiero puede subirlo; el envido se canta una vez y suma en el momento. Irse al mazo y no querer anotan los puntos del rival. Una partida nueva empieza 0 a 0; los enlaces de abajo abren una de ejemplo, 12 a 9. La mesa se arma sin flor, salvo que se active. El nivel elegido se lee debajo de «La máquina» y arriba del sudoku. La mesa de chinchón es siempre el mismo ejemplo: cuatro jugadores, a 100.

**Las bochas.** Contra la máquina, a 6 o a 12, con el mismo armado que el truco: «Armar el partido» en vez de «Armar la mesa», porque se juega en la cancha. El dibujo es una bocha de cada jugador, celeste la propia y roja la del rival, y el bochín amarillo. En la ayuda, el mismo dibujo muestra una mano de 2 tantos. Faltan el partido y, en la ayuda, cómo se tira: `#bochas` tiene solo el encabezado, y la app no muestra la tarjeta hasta que estén.

**Los mejores del sudoku.** Dos tablas: los tiempos de cada nivel y los puntos del mes, con los tres primeros en el podio sobre el mantel. Se abren al elegir sudoku y al terminar uno. La fila propia va marcada; quien no está entre los diez se ve abajo, con su puesto. El lugar del podio que falta queda con su número y sin copa: la pantalla mide lo mismo con uno, con tres o mientras carga. «Campeones de otros meses» abre la lista de meses y cada uno se ve con el mismo podio. Mientras se juega, arriba del tablero van el tiempo, el mejor propio en ese nivel y los puntos del mes; si la partida no suma, el mismo lugar dice por qué. La primera pista avisa que ya no suma.

### Pantallas

| Hash | Qué resuelve |
| --- | --- |
| `#juegos`, `#juegos-retomar` | «Solo». Abajo, seguir la partida empezada; si no hay, no va nada |
| `#armar-truco`, `#armar-chinchon`, `#armar-sudoku`, `#armar-gente`, `#armar-gente-chinchon`, `#armar-gente-sin-nadie`, `#armar-guardada`, `#armar-bochas`, `#armar-bochas-guardada` | Nivel y reglas. Con gente, el nivel deja lugar a mesa abierta o con código, y si alguien ya espera para ese juego, abajo se ofrece sentarse ahí o abrir otra mesa. Con una partida de ese juego contra la máquina sin terminar, abajo se ofrece seguirla o empezar otra; en una pantalla baja, eso se desplaza con las opciones |
| `#mesas`, `#mesas-vacias`, `#mesa-completa`, `#mesas-sin-conexion`, `#mesas-sin-sesion`, `#mesas-propia`, `#mesas-abrir` | «Con gente»: las mesas que esperan, nadie esperando, la que se completó, sin conexión, sin ingresar, la propia y elegir de qué juego abrir una |
| `#mesa-codigo`, `#mesa-codigo-error`, `#esperar-rival`, `#esperar-codigo`, `#juegos-ingreso` | Entrar con código, esperar y jugar sin sesión. La espera, abierta o con código, es del juego que se armó, con su límite y sus lugares; los enlaces abren una de truco y una de chinchón |
| `#truco`, `#truco-pedido`, `#truco-persona` | La mesa. Se juega tocando las cartas. Con pedido en curso, la franja lo abre, también si el pago se está confirmando, y al volver la mano sigue igual |
| `#truco-envido`, `#truco-real-envido`, `#truco-falta-envido`, `#truco-tantos`, `#truco-canto`, `#truco-retruco`, `#truco-vale-cuatro`, `#truco-mi-canto` | Cantos, sus respuestas y la espera |
| `#truco-mi-flor`, `#truco-flor`, `#truco-flor-rival`, `#truco-achico`, `#truco-contraflor`, `#truco-contraflor-resto` | Flor, solo si la mesa se armó con flor |
| `#truco-tiempo`, `#truco-maquina`, `#truco-maquina-rival`, `#truco-sin-conexion`, `#truco-reconectando` | Tiempo y red. En chinchón va lo mismo en el mismo lugar |
| `#truco-fin-mano`, `#truco-ganado`, `#truco-perdido`, `#truco-rival-retirado`, `#truco-perdido-tiempo`, `#truco-retirado` | Finales. En el de mano, borde verde y tilde en la carta que ganó |
| `#chinchon`, `#chinchon-robar`, `#chinchon-descarte`, `#chinchon-pozo`, `#chinchon-cortar`, `#chinchon-fin-mano`, `#chinchon-ganado`, `#chinchon-perdido` | El turno completo. La carta que se tomó del pozo queda apagada: no se puede tirar |
| `#sudoku`, `#sudoku-repetido`, `#sudoku-completo`, `#sudoku-numero-completo`, `#sudoku-pista`, `#sudoku-resuelto`, `#sudoku-menu` | El tablero. Lo repetido va en rojo y subrayado. Al tocar un número se resaltan los iguales, y la tecla de uno ya puesto nueve veces queda con tilde y no se toca. La casilla de la pista va en amarillo y la explicación, debajo del tablero |
| `#sudoku-sin-sumar`, `#sudoku-resuelto-pista`, `#sudoku-resuelto-espera` | La partida que no suma y el resultado que se manda solo cuando vuelve la conexión |
| `#mejores-tiempos`, `#mejores-puntos`, `#mejores-lejos`, `#mejores-pocos`, `#mejores-sin-nadie`, `#mejores-otro-mes`, `#mejores-meses`, `#mejores-sin-conexion`, `#mejores-sin-sesion` | Las dos tablas, con mucha gente, con uno solo y sin nadie, y los otros meses |
| `#juego-menu`, `#juego-retirarse`, `#ayuda-truco`, `#ayuda-chinchon`, `#ayuda-sudoku`, `#ayuda-bochas` | Menú «⋮», retirarse y reglas en palabras simples |
| `#cuenta-cerrar-sesion` | Cerrar sesión en plena partida con otras personas: pregunta antes, con la misma hoja que «Retirarme». Sin partida en curso, cierra directo |

### Medidas

- **Truco.** Carta de la mano: el menor entre 112 dp, 30 % del ancho y 20 % del alto de la mesa. Las jugadas miden 0,6 de esa. La zona de botones mide 202 dp como mínimo, para que las cartas no cambien de lugar entre un canto y otro.
- **Chinchón, desde 380 dp.** Las siete en una fila, con carta de hasta 82 dp y 48 dp visibles de cada una. La octava, recién robada, queda aparte arriba a la derecha hasta tirar. Una raya verde une cada juego.
- **Chinchón, menos de 380 dp o letra grande.** Dos filas de hasta cuatro. La de atrás muestra 0,64 del ancho de la carta, lo justo para el número y el palo, y la elegida no se levanta para no taparla. La raya del juego va arriba de la carta.
- **Letra grande.** Los nombres y puntos pasan a una franja arriba de la mesa. Se van los fósforos y los dorsos, que son adorno. Los botones que no entran bajan de renglón. En una pantalla baja la mesa conserva 260 dp y se desplaza con los botones, para que la mano se vea entera.
- **Sudoku.** El tablero deja 2 dp a cada lado: la casilla mide 43 dp en 390 y 35 dp en 320, porque nueve columnas de 48 dp no entran en un teléfono. Todo lo demás mide 48 dp o más. Mientras se juega, el tablero no se achica nunca. Resuelto se ve entero desde la primera fila, con el cartel debajo: solo si en una pantalla baja no entran los dos se achica lo justo. Si ni así entran con los botones, como con letra grande, los botones van debajo del cartel y se desplazan con él. En una pantalla baja se ajusta lo de alrededor: teclas y herramientas de 48 dp, estas sin ícono, y menos aire. La explicación de una pista ocupa un renglón desde 320 dp de ancho con letra normal y empuja las teclas; si no entran, la pantalla sube y esconde el renglón del nivel, nunca el tablero. Los números van en DM Sans fina de 31 dp, los dados en tinta y los puestos en verde azulado. Con letra grande, las notas de la casilla elegida se leen debajo del tablero.
- **Podio.** Copas de 56, 44 y 40 dp de ancho, separadas 8 dp. Los nombres ocupan hasta tres renglones y los tres escalones reservan el alto del más largo, así el primero siempre queda arriba. Las filas miden 46 dp o más. Con letra grande el podio deja lugar a una copa y todos van en la lista.
- **Lector de pantalla.** Cada carta dice número y palo, y si está en un juego o recién robada. La casilla dice fila, columna, número y si está repetido. Cada puesto se lee entero, con el tiempo en minutos y segundos. Los dorsos y adornos no se leen.

### Movimiento de las cartas

Misma curva que el resto, `CubicBezierEasing(.2f, 0f, 0f, 1f)`, con `translation` y `scale` de `graphicsLayer`. Con movimiento reducido las cartas aparecen en su lugar.

| Gesto | Duración | Implementación |
| --- | ---: | --- |
| Repartir | 240 ms por carta, una cada 70 ms | Sale boca abajo del borde de arriba, a 56 dp de ancho, y crece hasta su lugar. Se da vuelta 200 ms después de salir |
| Jugar, robar y tirar | 260 ms | De donde estaba a donde queda, con posición y escala. La del rival viaja boca abajo y se da vuelta al llegar |
| Acomodar la mano | 260 ms | A la vez que la jugada, las cartas que quedan van a su lugar nuevo, con su giro |
| Dar vuelta | 220 ms | El dorso achica `scaleX` de 1 a 0 en 110 ms (`EaseIn`) y la cara crece de 0 a 1 en 110 ms (`EaseOut`), desde el centro |
| Juntar | 300 ms por carta, una cada 30 ms y no más de 240 ms en total | Vuelven al borde de arriba y el alfa baja a 0 en el último 30 % |
| Elegir una carta | 200 ms | Sube 16 dp, con borde celeste. La que estaba elegida baja |
| Abrir el menú | 300 ms | La misma hoja de los datos guardados, con el fondo en 220 ms |

El rival contesta 600 ms después de tu carta. Entre una baza y la siguiente hay 700 ms, y 900 ms antes de mostrar el fin de la mano.

## MVP 4

Se suma a lo aprobado. Las piezas compartidas están en `pedidos.css`; lo propio de iPhone, en `iphone.css`. Debajo del teléfono, «Ver como iPhone» y «Letra al 200 %» cambian el aspecto sin salir de la pantalla. También sirven `?aspecto=iphone` y `?letra=200` antes del `#`. La lista de pantallas está en [FALTANTES.md](FALTANTES.md#mvp-4-pedir-de-nuevo-horarios-y-los-dos-aspectos).

Horarios, teléfono, aviso, plato del día y pedidos anteriores son ejemplos. Las fotos se leen de `core/designsystem`; si no están, se ve el dibujo.

### Navegación

Carta · Pedido · Juegos · Cuenta y, con rol cantina, Cantina. La barra está solo en las pantallas raíz. Cada destino recuerda dónde estaba; tocar el actual vuelve a su raíz y arriba de todo. Al cerrar sesión se borra lo que recordaban. «Pedido» cuenta productos, no renglones.

El encabezado de la carta queda con el nombre, el estado y la lupa. «Ver mi pedido» va arriba de la barra y solo si hay productos.

### Decisiones

| Tema | Qué se decidió |
| --- | --- |
| Carta | Orden: aviso, plato del día, «Lo de siempre» y categorías. Abre en la primera categoría aunque haya favoritos |
| Plato del día | Se marca al editar el producto. Sin stock o fuera de la carta no se muestra, porque no se puede pedir |
| Estado | Cerrada muestra solo la próxima apertura. El lector de pantalla dice también «Cerrada». Sin horarios, «Abierta» o «Cerrada» a secas |
| Volver a pedir | Lo que falta se nombra con su motivo y el resto se suma. Si no queda nada, no se toca el pedido armado |
| Para una hora | Lo que queda del turno en curso y del que sigue hoy, con la hora de cierre incluida. El segundo turno se ofrece desde que abre |
| Demora | Queda marcada la última usada: se acepta con un toque más. En delivery incluye el viaje. En un pedido para una hora no se pregunta |
| Sumar 10 min | Se suma a la hora prometida; si ya pasó, desde ahora. El cliente ve la hora nueva sin aviso sonoro |
| Hora pasada | El cliente lee «Está demorado unos minutos». La cantina lee «Se pasó de las 21:15» |
| Cancelar | En «Recibido» o esperando el pago. Mientras se confirma el pago no se ofrece: todavía no se sabe si hay que devolver |
| Pedidos para una hora | Después de los inmediatos, ordenados por hora |
| Horarios | Hasta dos turnos, cada 15 minutos. «Usar también en» copia el día a otros. Dos turnos que se pisan no se guardan |
| Productos | Sacar de la carta no borra: queda abajo, en «Fuera de la carta», para volver a ponerlo |
| Precio por tamaño | El grupo que fija el precio muestra el precio completo de cada opción. Los extras siguen con «+» |

### Android

`NavigationBar` de Material 3 con fondo blanco y la pastilla del destino actual en `#E1F6FD`. Con letra grande los nombres de la barra llegan a 14 sp y crece el ícono: cinco nombres no entran al 200 %. Las hojas suben desde abajo, como las que ya había. Las horas y las demoras son una grilla de botones de 48 dp o más.

### iPhone

El prototipo imita el vidrio solo para ver dónde va. En la app no se copia ese CSS: se usa la pieza del sistema.

| En el prototipo | En la app |
| --- | --- |
| `.barra` | `UITabBar`. Abajo queda flotando y la lista pasa por debajo |
| Volver, lupa, corazón y «⋮» en círculos | Botones de la barra de navegación, 44 pt |
| Título grande que se achica al desplazar | Título grande del sistema, en San Francisco. «La cantina» conserva la tipografía de la marca |
| `.alerta` | `UIAlertController`. Cancelar el pedido, repetir y los avisos cortos |
| Rueda de horas | `UIPickerView`, con las horas que manda el servidor |
| Delivery o retiro, e interruptores | `UISegmentedControl` y `UISwitch` |
| `#inicio-contextual` | Menú contextual al mantener apretado un plato. Repite lo que ya está a la vista |
| `.tecladoSistema` | Teclado numérico con una barra y «Listo» |

- **Dónde va el vidrio.** Barra, botones del encabezado, acción principal, alertas y menús. Tarjetas, filas y fondos son blancos o `#EEF3F6`, sin transparencia.
- **Márgenes.** Una sola regla: el alto del encabezado y el de lo que flota abajo se suman al principio y al final de la lista (`--arriba` y `--abajo`). Lo que en Android queda fijo arriba de la lista, acá se desplaza con ella.
- **Listas agrupadas.** En Cuenta, Confirmar, Datos y formularios. El separador arranca donde arranca el texto.
- **Letra.** San Francisco para textos, botones y números; también para los títulos grandes de las pantallas. Fraunces queda para los títulos propios: La cantina, los platos y los mensajes como «Ya está en cocina». En Windows el prototipo muestra otra letra parecida.
- **Tocar.** La fila o el botón se atenúa a 0,5 en 150 ms, sin onda. Vibración suave al sumar, confirmar y cambiar un interruptor.
- **Volver.** Deslizando desde el borde, con la pantalla acompañando al dedo. En el prototipo no se puede probar; rebote y vibración tampoco.
- **Accesibilidad.** Sobre el vidrio, los textos van en tinta: 8,4:1 aunque debajo haya negro. Con Reducir transparencia el vidrio pasa a blanco. Con Reducir movimiento, el estado final directo.
- **Juegos.** Las partidas y la mesa no cambian: solo la barra de estado y los márgenes del teléfono.

### Textos de los avisos nuevos

| Aviso | Título | Cuerpo |
| --- | --- | --- |
| En cocina, con hora | Ya está en cocina | Te llega a eso de las 21:30. Pedido N. En retiro: Listo a eso de las 21:30. Pedido N. |
| Cantina, pedido para una hora | Pedido nuevo · N | Para las 22:00 · Delivery o Retiro en sede · X productos · $ total |
| Cantina, cancelado | Pedido cancelado · N | Lo canceló quien lo pidió. No lo prepares. |
