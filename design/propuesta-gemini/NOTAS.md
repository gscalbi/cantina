# Notas de diseño · Cantina CFBC — "El día de partido"

## La idea

La propuesta traslada la energía cotidiana de una fecha en el **Conesa Foot Ball Club** —el tablero, la camiseta celeste y blanca con banda diagonal, los dorsales de la formación y el ritmo del partido— a una interfaz diurna, clara y con aire.

- **Tablero superior (`#inicio`, `#cantina`):** concentra la identidad del club (escudo oficial sin alterar), el estado en vivo (`Abierto` / `Cerrado`) y la elección directa entre **Envío en Conesa** y **Retiro en la sede**.
- **La formación (menú sin fotos):** en lugar de depender de fotos o dibujos pobres, cada plato lleva su **dorsal (`01`–`11`)** con cuello celeste, descripción corta y precio tabular grande. Facilita la lectura a cualquier edad y acompaña el habla real del club.
- **Claridad para vecinos de 70 años:** cuerpo de `16 px`, áreas táctiles de `48 px` o más en todos los botones e interruptores, contraste WCAG AA estricto (nunca texto blanco sobre `#00C8FF`), lenguaje rioplatense directo y cero distracciones.
- **Un solo sistema para los dos roles:** el personal de la cantina comparte tipografía, dorsales y contrastes, con comandas que destacan pago vs. cobro en efectivo con vuelto y edición inmediata de stock y precios.

---

## Tokens de diseño

### Color (todos los pares verificados ≥ 4,5:1 AA)

| Token | Hex | Uso |
|---|---|---|
| `--bg-canvas` | `#F4F7F9` | Fondo general claro de pantallas |
| `--bg-surface` | `#FFFFFF` | Tarjetas, controles y hojas modales |
| `--bg-subtle` | `#E9F0F4` | Pozos suaves, steppers y divisores |
| `--bg-board` / `--bg-board-elev` | `#0D151B` / `#17242E` | Tablero de cabecera, hero de plato y tarjeta de seguimiento |
| `--ink-primary` | `#0D151B` | Títulos, precios y texto principal (18,4:1 sobre blanco) |
| `--ink-secondary` / `--ink-muted` | `#3E4E5B` / `#536472` | Descripciones y metadatos (≥ 5,6:1 sobre blanco) |
| `--celeste` / `--celeste-club` | `#00C8FF` / `#00BDEB` | Banda diagonal, filetes y acentos sobre `#0D151B` (11,1:1) |
| `--celeste-deep` / `hover` | `#00647E` / `#004E63` | Botones primarios y textos acento sobre claro (6,4:1 con blanco) |
| `--celeste-tint` / `strong` | `#E5F7FC` / `#CBEFFA` | Fondo de dorsales, selecciones activas y cajas informativas |
| `--open-bg` / `--open-ink` | `#E1F5EA` / `#0E5833` | Estado abierto, pagado y vuelto listo |
| `--warn-bg` / `--warn-ink` | `#FFF3D6` / `#734200` | Aviso de cantina cerrada y cobro en efectivo |
| `--danger-bg` / `--danger-ink` | `#FDEAEA` / `#9E1C1C` | Sin stock, quitar ítems y errores de formulario |
| `--border-subtle` / `--border-strong` | `#D8E2E9` / `#B0C1CE` | Contornos de tarjetas y campos |

### Tipografía

- **Display / Números:** `Barlow Condensed` (600, 700, 800), respaldo `'Arial Narrow', sans-serif`. Siempre `font-variant-numeric: tabular-nums` en precios, dorsales y contadores.
  - Título tablero: `24 px` / 800 · Número de pedido: `44 px` / 800 · Precio destacado: `26–28 px` / 800 · Precio fila: `21 px` / 800 · Dorsal: `20 px` / 800.
- **Cuerpo / UI:** `Barlow` (400, 500, 600, 700), respaldo `system-ui, sans-serif`.
  - Cuerpo e inputs: `16 px` · Botones primarios: `16,5 px` / 700 · Descripciones: `14,5–15 px` · Metadatos mínimos: `13 px`.

### Espacios y radios

- **Escala espacial (base 4 px):** `4`, `8`, `10`, `12`, `14`, `16` (margen lateral de pantalla), `18`, `24`.
- **Área táctil mínima:** `48 × 48 px` en íconos, steppers, switches y chips; `52–54 px` de alto en CTAs principales.
- **Radios:** `--r-xs: 6 px` (tags), `--r-sm: 10 px` (inputs, dorsales, botones chicos), `--r-md: 14 px` (tarjetas de plato, botones primarios), `--r-lg: 18 px` (tablero, comandas), `--r-pill: 999 px` (chips y switches).

---

## Animaciones y traducción a Jetpack Compose

Todas animan únicamente `transform` y `opacity` y se desactivan bajo `prefers-reduced-motion: reduce`.

| Animación | Propiedades | Duración y curva | Equivalente en Compose (KMP) |
|---|---|---|---|
| **Cambio de pantalla** | `opacity` (`0→1`), `translateY` (`12px→0`) | `260 ms` · `cubic-bezier(0.22, 1, 0.36, 1)` | `AnimatedContent` con `fadeIn(tween(260, easing = FastOutSlowInEasing)) + slideInVertically { 12.dp.roundToPx() }` |
| **Entrada a `#producto`** | `opacity` (`0→1`), `translateX` (`18px→0`) | `260 ms` · `cubic-bezier(0.22, 1, 0.36, 1)` | `NavHost` / `AnimatedContent` con `slideInHorizontally { 18.dp.roundToPx() } + fadeIn(tween(260))` (o `SharedTransitionLayout` sobre el dorsal) |
| **Cambio de categoría / lista** | `opacity` (`0→1`), `translateY` (`8px→0`) | `200 ms` · `cubic-bezier(0.2, 0, 0, 1)` | `AnimatedContent(targetState = activeCategory)` con `graphicsLayer { alpha; translationY }` |
| **Barra inferior del pedido y badge** | `translateY` (`20px→0`) + `scale` (`1→1.16→1`) | `240 ms` barra · `180 ms` badge · `cubic-bezier(0.2, 0, 0, 1)` | `AnimatedVisibility(enter = slideInVertically + fadeIn)` y `animateFloatAsState` aplicado a `Modifier.graphicsLayer { scaleX = s; scaleY = s }` |
| **Progreso de `#seguimiento`** | `scaleY` en línea vertical + `scale` (`1→1.06`) en nodo activo | `340 ms` · `cubic-bezier(0.22, 1, 0.36, 1)` | `animateFloatAsState(progress, tween(340))` con `Modifier.graphicsLayer { scaleY = p; transformOrigin = TransformOrigin(0.5f, 0f) }` |
| **Interruptores (abierto / stock)** | `translateX` (`0→26px`) | `200 ms` · `cubic-bezier(0.2, 0, 0, 1)` | `animateFloatAsState` en `Modifier.graphicsLayer { translationX = offsetPx }` |
| **Hoja modal de edición (`#cantina-menu`)** | Scrim `opacity` (`180 ms`), hoja `translateY` (`36px→0`) | `280 ms` · `cubic-bezier(0.22, 1, 0.36, 1)` | `ModalBottomSheet` (Material 3) o `AnimatedVisibility` con `slideInVertically(tween(280))` |
