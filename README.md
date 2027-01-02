<img src="assets/escudo-cfbc.png" width="96" alt="Escudo del Conesa Foot Ball Club">

# Cantina CFBC

App para pedir comida a la cantina del [Conesa Foot Ball Club](https://www.cfbc.com.ar), con delivery y retiro en la sede.
Android e iOS desde un mismo código, con Kotlin Multiplatform y Compose Multiplatform.

**Estado:** el vecino pide con los datos guardados en su cuenta, paga en efectivo o con Mercado Pago y sigue su pedido
paso a paso; la cantina ve quién pide y a dónde va, y lo avanza o rechaza desde la misma app. Mientras espera se puede
jugar al [truco, al chinchón o al sudoku](docs/juegos.md), solo o con gente del club.

## Preparar una PC desde cero

Instalá Git, JDK 21, Python 3 y Android Studio con el SDK de Android, Platform Tools y un emulador x86_64 con API 28 o
superior. Para la prueba automática creá un dispositivo virtual API 28 con tamaño y letra predeterminados desde Device
Manager. Definí `JAVA_HOME` y `ANDROID_HOME` y agregá
`$ANDROID_HOME/platform-tools` al `PATH`. En Windows, el SDK suele estar en `%LOCALAPPDATA%\Android\Sdk`. El wrapper de
Gradle descarga la versión necesaria; no hace falta instalar Gradle ni PostgreSQL.

Cloná el repositorio, abrí una terminal en la carpeta y arrancá el emulador desde Android Studio. Elegí un emulador
dedicado a la prueba: se borran los datos y se desinstala la app de Cantina en ese dispositivo. `adb devices` muestra
su serie. En PowerShell, por ejemplo:

```powershell
git clone https://github.com/gscalbi/cantina.git
cd cantina
$env:JAVA_HOME = 'C:\ruta\al\jdk-21'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:PATH = "$env:ANDROID_HOME\platform-tools;$env:PATH"
adb devices
$env:ANDROID_SERIAL = 'emulator-5554'  # reemplazar por la serie del emulador dedicado
python scripts/e2e.py
```

El comando compila e instala la APK debug, levanta un servidor real con ingreso de desarrollo, Mercado Pago simulado y
una base de ejemplo aislada. Recorre pedidos en efectivo, uno pagado y entregado, y otro pagado, rechazado y devuelto.
También guarda los datos en el primer pedido, repite sin escribirlos, mira la comanda y la hora de cada paso, y al final
elimina la cuenta. En la Sala de juegos juega un truco entre las dos cuentas por la API y otro contra la máquina en la
pantalla, mientras un pedido queda listo. No necesita credenciales ni mueve dinero. Termina con `OK` o un error y
cierra sus recursos.
En macOS o Linux usá `export JAVA_HOME=... ANDROID_HOME=... ANDROID_SERIAL=...` y `python3 scripts/e2e.py`.
La primera ejecución descarga dependencias y puede tardar varios minutos.

Si Chrome muestra una página blanca en un emulador sin ventana, iniciá el emulador en frío con renderizado por software,
por ejemplo `emulator -avd Pixel_10a -read-only -no-window -memory 2048 -no-snapshot-load -gpu swiftshader`.

## Correrlo manualmente

Con el emulador iniciado, en dos terminales:

```sh
CANTINA_SAMPLE_MENU=true CANTINA_DEV_LOGIN=true ./gradlew :server:run # http://localhost:8080
./gradlew :androidApp:installDebug    # app en el emulador, que ve la PC en 10.0.2.2
```

En PowerShell, definí `$env:CANTINA_DEV_LOGIN='true'` y `$env:CANTINA_SAMPLE_MENU='true'` antes de
`./gradlew :server:run`. En Android 17, concedé acceso
a la red local: `adb -s <serie> shell pm grant ar.com.cfbc.cantina android.permission.ACCESS_LOCAL_NETWORK`.

```sh
./gradlew verifyAll                   # ktlint, detekt, lint, pruebas, código de iOS y APK debug: lo mismo que el CI de cada PR
```

El puerto se cambia con `CANTINA_PORT` (`CANTINA_PORT=9090 ./gradlew :server:run`). La carta está en `GET /menu`. La base
vive en `server/build/postgres`: borrarla vuelve a empezar desde cero. La URL del servidor y el ID de cliente web de Google están en `gradle.properties`. Son públicos; se pueden
cambiar con `-P` o en `~/.gradle/gradle.properties`.

### iPhone

En una Mac con Xcode y JDK 21, abrí `iosApp/iosApp.xcodeproj`: Xcode baja el SDK de Google con las versiones fijadas en
`Package.resolved` y compila el código compartido. Como Xcode no recibe `-P`, poné la URL del servidor en
`~/.gradle/gradle.properties`: `cantina.apiBaseUrl=http://localhost:8080` para el simulador, o la dirección HTTPS para un
iPhone. Para un iPhone completá además `TEAM_ID` en
[`Config.xcconfig`](iosApp/Configuration/Config.xcconfig) con tu equipo de Apple, sin subirlo al repo.

En ese mismo archivo está `GOOGLE_IOS_CLIENT_ID`, el ID de cliente de tipo iOS de Google Cloud para el bundle
`ar.com.cfbc.cantina`, sin `.apps.googleusercontent.com`. Es público y tiene que ser del mismo proyecto que el ID web,
que sigue siendo la audiencia que valida el servidor.

El framework, sus pruebas y la app en simulador se compilan en una Mac al integrar a `main`
([`ios.yml`](.github/workflows/ios.yml)).

Sin una Mac, la app se mira en las [capturas que saca GitHub](docs/capturas-ios.md) en un simulador.

## Configurar el servidor

El flujo [Imagen del servidor](.github/workflows/server-image.yml) construye y prueba la imagen con PostgreSQL aparte.
En `main` publica `ghcr.io/gscalbi/cantina` con el SHA completo del commit y la etiqueta `latest`.

Prepará una base PostgreSQL y un usuario con permisos para migrar su esquema. Pasá la configuración en un archivo de
entorno fuera del repo. Por ejemplo, en una red Docker compartida con PostgreSQL y el proxy HTTPS de confianza:

```sh
docker run --name cantina --network cantina --read-only --cap-drop=ALL \
  --security-opt=no-new-privileges --env-file /ruta/cantina.env \
  --mount type=bind,src=/ruta/password,dst=/run/secrets/db-password,readonly \
  ghcr.io/gscalbi/cantina:latest
```

El usuario `65532` de la imagen debe poder leer el archivo montado. Si usás el montaje del ejemplo, definí
`CANTINA_DATABASE_PASSWORD_FILE=/run/secrets/db-password` en el archivo de entorno. La imagen activa producción por
defecto. El servidor comprueba la base al arrancar y `GET /health` responde `200 ok` o `503 unavailable`.

Para volver a una versión anterior a las bochas (sin la migración `V14`), con el servidor detenido hacé un respaldo de la
base (`$DATABASE` es su URL) y sacá esas mesas: la anterior no sabe leerlas y no podría mostrar ninguna. Las partidas de
bochas en curso se pierden. Lo que agregó la migración queda y no molesta.

```sh
pg_dump --format=custom --file=cantina.dump "$DATABASE"
psql "$DATABASE" --command="DELETE FROM game_table WHERE game = 'bochas'"
```

Después arrancá la imagen con la etiqueta del commit anterior.

| Variable | Qué hace |
|---|---|
| `CANTINA_PORT` | Puerto HTTP. Por defecto, `8080`. |
| `CANTINA_PRODUCTION` | `true` exige PostgreSQL externo y el ID de Google. Rechaza el ingreso de desarrollo. |
| `CANTINA_DATABASE_URL` | URL JDBC de la base, por ejemplo `jdbc:postgresql://postgres:5432/cantina`. |
| `CANTINA_DATABASE_USER` | Usuario de la base. |
| `CANTINA_DATABASE_PASSWORD` | Contraseña de la base. |
| `CANTINA_EMBEDDED_POSTGRES_PORT` | Puerto de PostgreSQL local. Por defecto se elige un puerto libre. |
| `CANTINA_SAMPLE_MENU` | `true` carga la carta de ejemplo si la base no tiene categorías. Por defecto está desactivada. |
| `CANTINA_GOOGLE_CLIENT_ID` | Audiencia de los ID tokens. En desarrollo, `:server:run` usa `cantina.googleWebClientId` por defecto. |
| `CANTINA_STAFF_EMAILS` | Correos con rol cantina, separados por comas. Solo Gmail o Google Workspace del mismo dominio. |
| `CANTINA_ALLOWED_EMAILS` | Lista opcional de correos habilitados, separados por comas. Si se define, incluí también los de cantina. Google debe ser la autoridad de esos correos (Gmail o Workspace). |
| `CANTINA_DEV_LOGIN` | `true` habilita `POST /auth/dev` con `{"account":"customer"}` o `{"account":"staff"}`. |
| `CANTINA_MERCADOPAGO_ACCESS_TOKEN` | Access Token de Mercado Pago. Sin él y la clave de avisos, solo se ofrece efectivo. |
| `CANTINA_MERCADOPAGO_WEBHOOK_SECRET` | Clave secreta de los avisos, del panel de Mercado Pago. Va siempre junto con el Access Token. |
| `CANTINA_MERCADOPAGO_TEST_PAYER_EMAIL` | Solo para la compra de prueba. Correo `@testuser.com` que se informa como comprador: con credenciales de prueba Mercado Pago rechaza los demás. Sin definir, se informa el de la cuenta. |
| `CANTINA_MERCADOPAGO_SIMULATED_URL` | Solo desarrollo: usa un Mercado Pago simulado. Es la dirección con la que el teléfono ve al servidor, por ejemplo `http://10.0.2.2:8080`. |
| `CANTINA_FIREBASE_SERVICE_ACCOUNT` | JSON de la cuenta de servicio de Firebase. Sin él no se envían avisos. |
| `CANTINA_TRUSTED_PROXY` | IP exacta del proxy inmediato. Solo se toma `X-Real-IP` de ese proxy. |

La URL, el usuario y la contraseña de la base, el ID de Google, ambas listas de correo, la IP del proxy y los datos de
Mercado Pago y Firebase admiten el sufijo `_FILE`. Definí la variable directa o la que apunta al archivo.

En producción, configurá el proxy para **reemplazar** `X-Real-IP` con la IP del cliente y limitá el acceso al puerto HTTP
al proxy. Sin proxy configurado se usa la IP de la conexión. Los límites por minuto son 3000 solicitudes por IP, para
150 personas en el mismo Wi-Fi, y 120 por cuenta: lo que una cuenta pide de más no gasta el cupo de su IP.
En IPv6 cada red /64 cuenta como una sola IP. Se admiten 1024 conexiones a la vez y 64 por IP, salvo las del proxy. Una
conexión se cierra si pasa 15 segundos sin completar las cabeceras o la respuesta, o sin uso.
El ingreso admite 20 solicitudes por IP. Renovar la sesión cuenta aparte, con 300 por IP: una por persona y un reintento.
Entre ingresos y renovaciones, cada cuenta tiene 10. La Sala de juegos también cuenta aparte, con 6000 por IP y 120 por
cuenta. El cuerpo admite hasta 64 KiB y el procesamiento HTTP dispone de 10 segundos. La carta y el estado del servidor se pueden consultar sin sesión. Las rutas de ingreso
verifican los tokens o emiten el nonce. Los pedidos requieren sesión y pertenecen al cliente. Las rutas `/staff` exigen
rol cantina.

### Mi cuenta

Piden sesión y solo alcanzan los datos de esa cuenta: un `id` ajeno es `404`. Cada cambio devuelve la cuenta como quedó,
igual que `GET /me/account`.

| Ruta | Qué hace |
|---|---|
| `GET /me/account` | Nombre, correo, direcciones y teléfonos. El predeterminado va primero. |
| `PUT /me/name` | `firstName` y `lastName` opcional. Desde entonces, ingresar con Google no lo cambia. |
| `POST /me/addresses`, `PUT /me/addresses/{id}` | `label`, `street`, `instructions` opcional e `isDefault`. |
| `POST /me/phones`, `PUT /me/phones/{id}` | `label`, `number` e `isDefault`. |
| `DELETE /me/addresses/{id}`, `DELETE /me/phones/{id}` | Si era el predeterminado, pasa a serlo el siguiente. |
| `DELETE /me` | Elimina la cuenta y contesta `204`. |

El primero guardado es el predeterminado. Para cambiarlo se manda otro con `"isDefault":true`; `false` no lo saca. Se
guardan hasta 10 de cada uno. Los errores traen `problem`: `invalid_name`, `invalid_label`, `invalid_phone`,
`missing_address` o `invalid_delivery_instructions` con `400`, y `duplicate` (la misma calle con las mismas indicaciones, o
el mismo número, aunque estén escritos distinto) o `limit_reached` con `409`.

Eliminar borra nombre, correo, identificador de Google, direcciones, teléfonos, sesiones, teléfonos para avisos y los
tiempos y puntos del sudoku. Los pedidos quedan con sus productos, importes y referencias de pago, sin cuenta, nombre,
dirección, indicaciones, teléfono ni notas, y sin el motivo de los rechazados. Con un pedido sin terminar contesta `409`
con `order_in_progress` y con una devolución sin confirmar, `refund_pending`. Volver a ingresar crea una cuenta nueva;
el rol de cantina sigue saliendo del correo.

### Datos de la cantina

`GET /menu` trae además `phone`, `notice`, `dishOfTheDayId` y `shifts`; los tres primeros van en `null` si no hay. Cada
turno tiene `weekday` (1 es lunes), `opensAt` y `closesAt` (`HH:mm`, hora de Argentina). Si cierra antes de la hora en que
abre, termina al día siguiente. Los horarios informan: abrir y cerrar sigue siendo `isOpen`. Lo que sigue es solo para la
cantina y lleva la `version` que vio. Si otro cambió antes, contesta `409` con lo que hay.

| Ruta | Qué hace |
|---|---|
| `GET /staff/menu` | La carta con los productos retirados (`isRetired`). |
| `PUT /staff/shop` | Cambia los campos que vengan: `isOpen`, `deliveryFeeCents`, `phone`, `notice` (hasta 140), `dishOfTheDayId` y `shifts` (la semana completa, hasta dos por día). Un texto vacío borra. El plato del día vence a la medianoche. |
| `POST /staff/products` | Agrega un producto con `categoryId`, `name`, `description` y `priceCents`. Usa la `version` de la carta y devuelve la carta completa. |
| `PATCH /staff/products/{id}` | Cambia los campos que vengan, también `isRetired`. Un pedido con un producto retirado contesta `out_of_stock`. |

### Pedidos sin respuesta

`POST /orders` lleva una clave en `Idempotency-Key`: repetirla con el mismo pedido devuelve el ya creado. Si se perdió la
respuesta, `GET /orders/by-key/{clave}` dice si llegó. Espera a los que se están guardando y, si contesta `404`, esa clave
queda cerrada: un envío que llegue después contesta `422` con `idempotency_key_reused` y no crea nada.

### Horas, cancelación y mis pedidos

Las horas de la API son instantes (`2026-12-26T22:00:00Z`). Todos los cambios de un pedido lo devuelven como queda; con
`409` viene como está, sin cambios.

| Ruta | Qué hace |
|---|---|
| `GET /orders` | Los pedidos de la cuenta, del más nuevo al más viejo, de a 20. Los que siguen, con `?before=` y el `id` del último; una lista de menos de 20 es la última. |
| `POST /orders` | `requestedFor`, opcional, es para qué hora se pide: cada 15 minutos, desde 45 minutos después de ahora y dentro de un turno de hoy, con la hora de cierre incluida. Si no, o sin horarios cargados, `409` con `time_unavailable`. |
| `POST /orders/{id}/cancel` | El cliente cancela mientras esté en `received`, pagado o no. Repetirlo contesta lo mismo. `409` si la cantina ya lo aceptó o lo rechazó, o si `payment.status` es `verifying`: todavía no se sabe si pagó a tiempo. |
| `POST /staff/orders/{id}/status` | Con `in_kitchen` admite `delayMinutes` (15, 20, 30, 45, 60 o 90), que fija `estimatedAt`. Uno pedido para una hora queda prometido para esa. Sin ninguna de las dos, `estimatedAt` va en `null`. |
| `POST /staff/orders/{id}/postpone` | Suma 10 minutos a la hora prometida o, si ya pasó, a la de ahora. Lleva el `estimatedAt` que se está viendo: si ya es otro, `409` y no se suma dos veces. |

`GET /staff/orders` trae primero los que son para lo antes posible y después los que tienen `requestedFor`, por su hora.
Para distinguir un `cancelled` sin pagar: lo canceló el cliente si `statusTimes.cancelled` es anterior a
`payment.expiresAt`; si no, venció.

### Mercado Pago

En el panel de Mercado Pago, configurá la URL de avisos `https://<servidor>/payments/mercado-pago/notifications` con el
evento «Order (Mercado Pago)». Es la única ruta de pagos sin sesión: exige la firma `x-signature` y le pregunta el
estado a Mercado Pago. Si un aviso no llega, el servidor consulta los cobros abiertos cada pocos segundos.

| Ruta | Qué hace |
|---|---|
| `GET /menu` | `acceptsMercadoPago` dice si se puede ofrecer. |
| `POST /orders` | Con `"paymentMethod":"mercado_pago"` crea el cobro. `payment` trae `status`, `expiresAt` y `checkoutUrl`. |
| `POST /orders/{id}/checkout` | Devuelve una dirección para pagar. Si el pago fue rechazado, crea otro cobro. |
| `POST /orders/{id}/cash` | Cancela el cobro y pasa a efectivo, con `tenderCents` opcional. |
| `GET /staff/orders/refunds` | Para la cantina: pedidos con una devolución en curso o con problema y las últimas confirmadas. |

`409` devuelve el pedido como está, si ya no espera un pago o si, al pasar a efectivo, Mercado Pago todavía lo revisa. `503` es que Mercado Pago no contestó y se puede repetir. El
pedido sin pagar se cancela (`cancelled`) a los 30 minutos, cuando Mercado Pago confirma que no se pagó a tiempo.
Hasta entonces `payment.status` es `verifying` y no hay dirección para pagar. Decide la hora de acreditación: a tiempo
queda pagado y tarde queda para devolver. Si entró plata y Mercado Pago todavía no informa esa hora, el pedido sigue en
`verifying`, se vuelve a consultar y la cantina lo ve por si prefiere rechazarlo, con devolución.

Lo que no paga el pedido se devuelve solo y por el total: al rechazar o cancelar uno pagado, si el pago entra tarde o si es por otro
monto. Mientras Mercado Pago no contesta se reintenta, cada vez más espaciado hasta una hora. `refund` es `in_progress`,
`confirmed` o `failed`, y falta si no hay nada que devolver. Con `failed`, Mercado Pago la rechazó (por ejemplo, por falta de saldo) o
pasó cerca de un día sin confirmarla: devolvela desde el panel de Mercado Pago y el servidor la pasa a `confirmed`.

### Sala de juegos

Truco, chinchón y bochas [entre personas](docs/juegos.md#entre-personas). El servidor mezcla, reparte y valida cada jugada, y a
cada uno le manda solo lo que puede ver. Todas las rutas piden sesión y empiezan con `/games`: si el proxy tiene una lista de rutas, hay que sumar ese
prefijo. `GET /games/tables/{id}/updates` tarda hasta 5 segundos en contestar. La app corta a los 10: si se cambia esa
espera, primero se actualiza el servidor.

| Ruta | Qué hace |
|---|---|
| `GET /games/tables` | Mesas abiertas que esperan gente, sin la propia. |
| `POST /games/tables` | Abre una con `game` (`truco`, `chinchon` o `bochas`), `target` (15 o 30; 50 o 100; 6 o 12), `seats` (de 2 a 4 en el chinchón), `withFlor`, `withJokers` y `withCode`. |
| `POST /games/tables/{id}/seat` | Se sienta en una mesa abierta. Con la última silla empieza la partida. |
| `POST /games/seat` | Lo mismo con `{"code":"000000"}`. Admite 20 intentos por hora y por cuenta; después, `429`. |
| `POST /games/tables/{id}/start` | Quien la abrió empieza con los que estén, si son dos o más. |
| `DELETE /games/tables/{id}/seat` | Se levanta antes de empezar o al terminar, y contesta `204`. Si es quien la abrió y nadie empezó, la mesa se cierra. |
| `GET /games/table` | Mi mesa, o `404` si no estoy en ninguna. |
| `GET /games/tables/{id}/updates?version=N` | Mi mesa apenas deja de estar en la versión `N`; `204` si en 5 segundos no cambió. |
| `POST /games/tables/{id}/moves` | Juega: `version` y, tal como viene en `legalMoves`, `type` y `card`. En las bochas, `type` (`bochin`, `arrime` o `bochazo`), `aim` (de -1000 a 1000) y `power` (de 0 a 1000). |
| `POST /games/tables/{id}/next-hand` | Terminada una mano, con su `version`: ya la miré. |
| `POST /games/tables/{id}/withdraw` | Se retira de la partida. |

Las que cambian algo devuelven la mesa como queda. Trae en `truco`, `chinchon` o `bochas` lo que ve esa persona, y las sillas se
cuentan desde 0 en el orden en que se sentaron. Todos los pedidos llevan `?games=truco,chinchon,bochas`, los juegos que
la app sabe mostrar; sin eso son solo los de cartas. Una mesa de otro juego no está en la lista, no se puede ocupar
(`not_found`) ni abrir (`invalid_table`). Si es la propia, es como no tener ninguna, pero la silla sigue ocupada: abrir
o sentarse en otra contesta `seated_in_unknown_game`, sin `table`. `version` cambia con cada novedad. Una jugada pensada
para una mesa que ya cambió, también la misma repetida, no cambia nada y contesta `409` con `stale_version`. Los errores
traen `problem` y, si la persona está en una mesa, `table`:

| Código | `problem` |
|---|---|
| `400` | `invalid_table` |
| `403` | `not_opener` |
| `404` | `not_found`: no existe, no es la suya o el código no es de ninguna. |
| `409` | `already_seated`, `seated_in_unknown_game`, `table_full`, `not_enough_players`, `game_not_started`, `game_started`, `game_over`, `hand_over`, `stale_version`, `not_your_turn`, `illegal_move`, `limit_reached` |
| `503` | `room_full` |

Cada jugada tiene 60 segundos, y robar y tirar son dos. Al vencer juega la máquina en nivel fácil, que en el chinchón
completa el turno, y a la tercera seguida la persona queda afuera (`timed_out`). Una jugada que llega tarde contesta
`stale_version`. La mano siguiente se reparte cuando todos avisaron que la miraron o a los 60 segundos.

De cada persona se ve solo el nombre de pila. Si la cuenta tiene el nombre completo en un solo campo y no se puede
separar, o si el nombre o el apellido traen números o una arroba, `openerName` y `name` van en `null`.

Las partidas se guardan en la base: después de reiniciar siguen donde estaban y cada turno vuelve a tener 60 segundos.
Los avisos de cambios van por memoria, así que se usa un solo proceso del servidor. Hay lugar para 100 mesas a la vez y
cada cuenta puede jugar 50 por día. Las terminadas y las que nadie empezó se borran a las 24 horas. Al eliminar la cuenta,
la persona sale de su mesa y su nombre deja de verse.

#### Los mejores del sudoku

Dos tablas entre todos, sin premios: los tiempos de cada nivel y los puntos del mes. También piden sesión.

| Ruta | Qué hace |
|---|---|
| `POST /games/sudoku/games` | Empieza una partida con `level` (`easy`, `normal`, `hard` o `expert`). Devuelve `id` y `clues`: las 81 casillas, fila por fila, con 0 en las vacías. La solución, que es una sola, no viene. |
| `POST /games/sudoku/games/{id}/finish` | Manda la partida resuelta: `cells` (las 81 casillas), `seconds` (el tiempo jugado) y `usedHints`. Devuelve los `points` que sumó. |
| `GET /games/sudoku/times?level=easy` | Los 10 mejores tiempos de ese nivel, cada persona una sola vez. |
| `GET /games/sudoku/points?month=2026-12` | Los 10 que más sumaron ese mes; sin `month`, este. `months` son los meses que tienen puntos. |

Fácil suma 10, Normal 25, Difícil 50 y Experto 100. Con pistas la partida no cuenta para ninguna tabla. El mes es el de
Argentina y lo decide cuándo llega la partida resuelta, también si se jugó sin red. En un empate va primero quien llegó antes.

Todas las respuestas traen `mine`, lo de quien consulta aunque no esté entre los 10: `points` y `pointsRank` del mes, y en
`times` su mejor tiempo y su puesto en cada nivel. En las tablas, `isMine` marca su renglón y `name` es el nombre de pila con
la inicial del apellido. Si dos quedan iguales en la misma tabla, esos muestran el apellido completo. `name` es `null` si
no se puede separar el nombre de pila o si hay números o una arroba. De las demás personas no se manda nada más.

Cada partida se acepta una sola vez, y repetir el mismo envío contesta lo mismo sin sumar de nuevo. Lo que no se acepta no
cambia nada: `404` con `not_found` si no existe o es de otra persona, y `409` con `wrong_solution`, `already_finished` (ya
se aceptó con otro tiempo u otro `usedHints`) o `impossible_time`: más de lo que pasó desde que empezó, o menos de un
segundo por casilla vacía.
Cada cuenta puede empezar 50 partidas por día; después, `429`. Se guardan las últimas 20 sin terminar.

### Avisos

Se envían con Firebase Cloud Messaging (HTTP v1). Creá una cuenta de servicio con permiso para enviar mensajes y pasá su
archivo JSON en `CANTINA_FIREBASE_SERVICE_ACCOUNT_FILE`, fuera del repo y legible para el usuario `65532`. Sin ella no
se envían avisos y todo lo demás funciona igual.

| Ruta | Qué hace |
|---|---|
| `PUT /notifications/device` | Con `{"token":"…"}`, ese teléfono recibe los avisos de la sesión y deja de recibir los de otra. `session` es opcional: un texto de hasta 64 caracteres que la app elige en cada ingreso, y que indica que arma ella la notificación del pedido. |
| `DELETE /notifications/device` | Con el mismo cuerpo, deja de recibirlos. |
| `POST /auth/logout` | Cierra la sesión y da de baja su teléfono. |

Cada mensaje trae en `data` el `orderId` y `audience` (`staff` o `customer`). La app Android crea los canales
`new_orders`, con sonido, para la cantina, y `order_updates` y `refunds` para el cliente. Los avisos se guardan con el cambio del
pedido y se envían aparte: si Firebase falla se reintentan durante una hora. Los textos están en
[las notas del diseño](design/app/NOTAS.md#textos-de-los-avisos).

El pedido en curso tiene una sola notificación, que arma la app aunque esté cerrada. A los teléfonos con `session`, el
servidor les manda cada estado como datos, sin aviso hecho: además de lo anterior, `status` (`received`, `in_kitchen`,
`on_the_way`, `ready_for_pickup`, `delivered`, `rejected` o `expired`), `title`, `body` y `orderedAt` en milisegundos.
`session` vuelve en cada mensaje, y la app descarta los de otro ingreso. A los demás teléfonos les siguen llegando los
avisos de siempre. Un servidor anterior a `session` rechaza el registro de esta app: se actualiza primero el servidor.

El dibujo de cada estado es un WebP animado que sale de las escenas de la app. Si cambian las escenas, volvé a generarlos
con un teléfono o emulador con Android 11 o más nuevo en `ANDROID_SERIAL`:

```sh
python scripts/notification_frames.py
```

Después miralos en un teléfono, sin hacer un pedido. Los estados son los de `OrderNoticeStatus`:

```sh
adb shell am start -n ar.com.cfbc.cantina/.NotificationSampleActivity --es status ON_THE_WAY
```

La app recibe avisos solo en Android, y solo si al compilarla están estos datos de la app de Firebase en
`local.properties`, que git ignora. Salen de su `google-services.json`. Sin ellos compila y anda igual, sin hablar de
avisos.

```properties
cantina.firebase.appId=…      # mobilesdk_app_id
cantina.firebase.apiKey=…     # api_key.current_key
cantina.firebase.senderId=…   # project_number
cantina.firebase.projectId=…  # project_id
```

En desarrollo, el arranque usa PostgreSQL local cuando las tres variables de base externa están ausentes.
Una configuración parcial detiene el arranque. Si se interrumpe la JVM, el siguiente arranque recupera la base local.
`/auth/dev` y sus sesiones requieren la bandera de desarrollo.

La app debug ofrece además ingresar con las dos cuentas de desarrollo. Habilitalas con `CANTINA_DEV_LOGIN=true` al
ejecutar `./gradlew :server:run`. La sesión queda cifrada en el teléfono (Android Keystore, Keychain en iOS).

La app pide un nonce (`POST /auth/nonce`), lo pasa a Google y manda el ID token a `POST /auth/google`. Recibe un acceso de
15 minutos y una renovación de un solo uso para `POST /auth/refresh`: reutilizar una vieja cierra la sesión.

- [Brief de diseño](design/BRIEF.md) y las tres propuestas en [`design/`](design)
- [Cómo se programa en este proyecto](docs/convenciones.md)
- [Guía para agentes y reviewers](AGENTS.md)

El escudo y el nombre pertenecen al Conesa Foot Ball Club y se usan con su autorización.
