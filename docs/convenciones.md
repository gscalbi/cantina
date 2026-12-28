# Cómo se programa en este proyecto

Seguimos el estilo de Philipp Lackner para Kotlin Multiplatform. Cada regla tiene un código para citarla en las revisiones:
"rompe `MVI-4`" alcanza.

**De dónde sale.** De su código y no de resúmenes: las guías `kmp-*`, el `AGENTS.md`, los revisores y las reglas de detekt de
[cardigan-mobile](https://github.com/philipplackner/cardigan-mobile/tree/6fc1ac9694e90c09d9e433e06f290086834aa0bd)
(18/12/2026), su app KMP más reciente. Leído el 24/12/2026. Esos repos no tienen licencia abierta: estas reglas están escritas
con nuestras palabras. **No copies archivos de ahí a este repo.**

Las reglas marcadas con **(CFBC)** son decisiones nuestras y no de Lackner. Si algo de acá choca con otra guía, gana este archivo.

## Módulos

```
:androidApp                    cáscara Android: Activity, Application, manifest
iosApp/                        cáscara SwiftUI: muestra la app e inicia Koin
:composeApp                    App(), NavHost e initKoin. El único módulo que conoce todas las features
:build-logic                   convention plugins
:core:domain                   Result, Error, DataError, modelos compartidos
:core:data                     HttpClient, llamadas seguras, sesión
:core:presentation             UiText, ObserveAsEvents, errores a texto
:core:designsystem             tema, tipografía, íconos, componentes compartidos
:feature:<x>:domain            modelos, interfaces, errores propios
:feature:<x>:data              data sources, DTOs, mappers
:feature:<x>:presentation      ViewModel, Root, Screen, rutas, grafo
```

| Código | Regla |
|---|---|
| `MOD-1` | Se separa por feature y después por capa. `presentation → domain ← data`. |
| `MOD-2` | `domain` es Kotlin puro: sin Android, Compose, Ktor ni `java.*`. Solo depende de `:core:domain`. |
| `MOD-3` | `presentation` nunca depende de `data`. |
| `MOD-4` | Una feature nunca depende de otra. Si dos necesitan lo mismo, pasa a `core`. |
| `MOD-5` | Todo va en `commonMain`. Lo que depende de la plataforma queda detrás de una interfaz o `expect`/`actual`, con versión Android **e** iOS. |
| `MOD-6` | Configuración de Gradle en convention plugins y versiones en `libs.versions.toml`. Nada de versiones escritas en un `build.gradle.kts`. |
| `MOD-7` | `:composeApp` es una biblioteca KMP y `:androidApp` una app Android aparte. AGP 9 no deja unirlas. |
| `MOD-8` | Un módulo o dependencia nueva se justifica en el PR. Para una sola clase no se crea un módulo. |
| `MOD-9` | **(CFBC)** Excepción: `:feature:games:domain` usa `cantina.kmp.jvm.library` y también compila para la JVM, porque el servidor reparte y valida con las mismas reglas que la app. Escritas dos veces, una jugada podría valer en el teléfono y no en el servidor. `:server` depende solo de ese `domain`, que sigue siendo Kotlin puro. `:core:domain` también compila para la JVM, porque de ahí sale nuestro `Result`. |

## Pantallas (MVI)

Cada pantalla tiene `State`, `Action`, `ViewModel` y, solo si hace falta, `Event`.

```kotlin
data class CartState(
    val items: List<CartItemUi> = emptyList(),
    val formattedTotal: String = "",
    val isSubmitting: Boolean = false,
    val error: UiText? = null,
)

sealed interface CartAction {
    data class OnQuantityChange(val itemId: String, val quantity: Int) : CartAction
    data object OnConfirmClick : CartAction
}

@Composable
fun CartRoot(
    onNavigateToTracking: (String) -> Unit,
    viewModel: CartViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is CartEvent.OrderPlaced -> onNavigateToTracking(event.orderId)
        }
    }

    CartScreen(state = state, onAction = viewModel::onAction)
}

@Composable
fun CartScreen(state: CartState, onAction: (CartAction) -> Unit) { /* solo dibuja */ }
```

| Código | Regla |
|---|---|
| `MVI-1` | Un solo `State` por pantalla, expuesto como `StateFlow`. Se cambia con `_state.update { it.copy(...) }`. |
| `MVI-2` | Las acciones cuentan lo que hizo el usuario (`OnConfirmClick`), no lo que hay que hacer (`SubmitOrder`). |
| `MVI-3` | `Root` recibe el ViewModel y la navegación. `Screen` recibe solo `state`, `onAction` y callbacks. Los dos van en el mismo archivo. |
| `MVI-4` | `Event` existe solo para algo de una vez que únicamente el ViewModel sabe, como "el pedido se creó". Si nada lo necesita, no hay `Event` ni `Channel`. |
| `MVI-5` | Navegar por un toque simple va directo por el callback del `onClick`, sin pasar por acción y evento. |
| `MVI-6` | Los eventos salen de un `Channel` con `receiveAsFlow()` y se leen con `ObserveAsEvents`. |
| `MVI-7` | Un diálogo u hoja se muestra según el `State`, no con un evento. |
| `MVI-8` | Lo que se formatea para mostrar (precio, fecha) va en un modelo `XxxUi`, creado con `toXxxUi()`. |
| `MVI-9` | Texto que sale de un recurso: `UiText`. Texto siempre dinámico, como un nombre: `String`. |
| `MVI-10` | Lo que el usuario cargó y no puede perder va en `SavedStateHandle`. En iOS no sobrevive al cierre de la app: si importa, se persiste. |

## Datos y errores

| Código | Regla |
|---|---|
| `DAT-1` | Una sola fuente es un `DataSource`. `Repository` se usa solo si combina varias. |
| `DAT-2` | La interfaz va en `domain` y la implementación en `data`. |
| `DAT-3` | La implementación se nombra por lo que la distingue (`KtorMenuDataSource`, `OfflineFirstMenuRepository`). Nunca `Impl`. |
| `DAT-4` | DTO, entidad y modelo de dominio son clases distintas. Los mappers son extensiones en `data` (`MenuItemDto.toMenuItem()`). |
| `DAT-5` | El `HttpClient` se configura una sola vez y recibe el motor desde afuera, para poder probarlo con `MockEngine`. |
| `DAT-6` | Con caché local, la base es la fuente de verdad: red → base → `Flow` → pantalla. |
| `ERR-1` | Lo que puede fallar devuelve nuestro `Result<T, E>` con un error tipado. No se usa `kotlin.Result` ni se lanzan excepciones para fallas esperables. |
| `ERR-2` | Errores comunes: `DataError.Network` y `DataError.Local`. Los de negocio, un `enum` propio que implementa `Error`. |
| `ERR-3` | La excepción se atrapa en la capa que la origina. Las de red cambian entre Android e iOS, así que se atrapan en cada una. |
| `ERR-4` | `CancellationException` siempre se vuelve a lanzar. |
| `ERR-5` | Todo error visible tiene su `toUiText()`: en la feature si es propio, en `:core:presentation` si es compartido. |
| `ERR-6` | Los resultados se encadenan con `onSuccess`, `onFailure` y `map`. `onFailure` no cambia lo que se devuelve: para usar un dato de respaldo hay que devolverlo explícitamente. |

## Koin y navegación

| Código | Regla |
|---|---|
| `DI-1` | Un módulo de Koin por capa de feature (`menuDataModule`), y solo si provee algo. Se juntan en `initKoin`, en `:composeApp`. |
| `DI-2` | Se prefiere `singleOf`, `viewModelOf` y `factoryOf`. La versión con lambda, cuando el constructor no alcanza. |
| `DI-3` | `koinViewModel()` se usa únicamente en `Root`. Un ViewModel no se pasa hacia abajo. |
| `DI-4` | Koin se inicia una sola vez por plataforma. |
| `NAV-1` | Rutas tipadas con `@Serializable` (`MenuRoute`, `ProductRoute(id)`). Se pasan ids, no objetos. |
| `NAV-2` | Un grafo por feature (`menuGraph(...)`), armado en `:composeApp`. |
| `NAV-3` | De una feature a otra se va por callbacks. No se importa la ruta ajena. |
| `NAV-4` | Toda pantalla que no es raíz tiene botón de volver visible: iOS no tiene uno del sistema. |

## Compose

| Código | Regla |
|---|---|
| `UI-1` | La UI no decide: dibuja el estado y avisa acciones. `remember` queda para lo propio de Compose, como scroll, foco o animación. |
| `UI-2` | Un componente recibe solo lo que usa y lambdas con nombre (`onAddClick`). Nunca el `State` completo ni `onAction`. |
| `UI-3` | `modifier: Modifier = Modifier` siempre, después de los parámetros obligatorios. |
| `UI-4` | Colores y tipografía salen del tema. Ningún `Color(0x…)` fuera de `:core:designsystem`. |
| `UI-5` | Antes de crear un componente, buscá en `:core:designsystem`. Los nuevos parten del equivalente de Material 3. |
| `UI-6` | Un ícono tocable va en `IconButton`, con 48 dp de área y `contentDescription` desde recursos. Los decorativos, `null`. |
| `UI-7` | Ningún texto visible escrito en el código: `stringResource(Res.string.…)`. |
| `UI-8` | Los valores animados se leen dentro de `graphicsLayer { }` u `offset { }`, para no recomponer en cada cuadro. |
| `UI-9` | `key` en las listas cuando hay un id claro. |
| `UI-10` | Un `@Preview` por cada estado que se ve distinto, dentro del tema, claro y oscuro, con datos realistas. |
| `UI-11` | `@Stable` solo si el estado tiene campos inestables, como `List`. Nada de `CompositionLocal` propios. |
| `UI-12` | `LaunchedEffect` es el último recurso: primero preguntate si es trabajo del ViewModel. |
| `UI-13` | Visibilidad mínima: `private`, después `internal`; `public` si vive en el design system. |

## Pruebas

| Código | Regla |
|---|---|
| `TST-1` | `kotlin.test`, AssertK, Turbine y `kotlinx-coroutines-test`, en `commonTest`. |
| `TST-2` | Fakes, nunca mocks. |
| `TST-3` | Primero se escribe cómo se podría romper y después una prueba por cada forma distinta. El camino feliz es una más. |
| `TST-4` | Integración: todo real dentro del teléfono y falso en el borde (`MockEngine`, reloj, base en memoria). |
| `TST-5` | Pruebas de pantalla con `runComposeUiTest`, en dispositivo o simulador. Se llaman `*UiTest` y sus métodos no llevan espacios. |
| `TST-6` | El `Clock` se inyecta. Un `CoroutineDispatcher`, solo si la clase usa uno distinto de Main y se prueba directamente. |

## Nombres y estilo

| Qué | Cómo | Ejemplo |
|---|---|---|
| Pantalla | `<X>State`, `<X>Action`, `<X>Event`, `<X>ViewModel`, `<X>Root`, `<X>Screen` | `CartScreen` |
| Ruta y grafo | `<X>Route`, `<feature>Graph` | `CartRoute`, `menuGraph` |
| Datos | `<Modelo>Dto`, `<Modelo>Entity`, `<Modelo>Ui` | `MenuItemDto` |
| Fuente | `<Entidad>RemoteDataSource`, `<Entidad>LocalDataSource` | `MenuRemoteDataSource` |

- `STY-1` ktlint con `ktlint_official`, 120 columnas, coma final y sin imports con `*`. detekt se encarga del resto. Un reviewer no comenta lo que ya controla una herramienta.
- `STY-2` **(CFBC)** Código e identificadores en inglés. Textos de la app, documentación e issues en español.
- `STY-3` Commits convencionales, en imperativo y con un solo cambio: `feat(cart): add change amount for cash`.

## Dinero, pagos y permisos (CFBC)

| Código | Regla |
|---|---|
| `PAY-1` | La plata se guarda en centavos con `Long`, dentro de un tipo `Money`. Nunca `Double` ni `Float`. |
| `PAY-2` | El servidor calcula precios, envío y total. La app manda productos y cantidades. |
| `PAY-3` | El Access Token de Mercado Pago vive solo en el servidor. Nunca en la app, el repo ni los logs. |
| `PAY-4` | Un pedido queda pago cuando el servidor lo confirma con Mercado Pago. Volver a la app desde el pago no prueba nada. |
| `PAY-5` | Crear un pedido y procesar un aviso de pago son idempotentes: repetirlos no duplica ni cobra dos veces. |
| `PAY-6` | El rol de cantina lo valida el servidor en cada operación. Ocultar un botón no es un permiso. |
| `PAY-7` | No se registran en logs direcciones, teléfonos ni tokens. |

## Simplicidad

- `SIM-1` Una interfaz se justifica si cruza una capa o tiene dos implementaciones reales. Un fake no alcanza como motivo.
- `SIM-2` Sin parámetros, opciones ni capas para algo que todavía nadie pidió.
- `SIM-3` Sin cachés ni optimizaciones sin una necesidad medida u obvia.

## Qué tomamos distinto de cardigan-mobile

- No usamos sus DTOs generados, OpenSpec, mutation testing ni reglas propias de detekt. Se suman si aparece la necesidad.
- Sus guías instaladas en versión `android-*` son anteriores. Para KMP cambian: `:composeApp` en vez de `:app`, `UiText.Resource`
  en vez de `R.string`, `kotlin.test` en vez de JUnit 5, y eventos opcionales.
- Referencia inicial de versiones: su [`libs.versions.toml`](https://github.com/philipplackner/cardigan-mobile/blob/6fc1ac9694e90c09d9e433e06f290086834aa0bd/gradle/libs.versions.toml). Se comprueban al crear el proyecto.
