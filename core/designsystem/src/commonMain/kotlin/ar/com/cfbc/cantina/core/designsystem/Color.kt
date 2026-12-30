package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.ui.graphics.Color

// Colores de design/app/NOTAS.md y del prototipo (design/app/index.html).
internal val Ink = Color(0xFF102D42)
internal val Muted = Color(0xFF485E6B)
internal val Line = Color(0xFFD7E2E7)
internal val Sky = Color(0xFF00C8FF)
internal val Pale = Color(0xFFE1F6FD)
internal val Teal = Color(0xFF006780)
internal val Good = Color(0xFF146442)
internal val Bad = Color(0xFF9B2C21)
internal val BadPale = Color(0xFFFBEAE7)
internal val Dish = Color(0xFFFFFFFF)

// Fondo de los avisos y de la comanda que espera el pago.
internal val Notice = Color(0xFFEEF6F8)

// Detalles de los componentes.
internal val Control = Color(0xFFEDF4F7)
internal val Disabled = Color(0xFFE6EDF0)
internal val OnDisabled = Color(0xFF485862)
internal val FieldBorder = Color(0xFF8198A4)
internal val OutlineBorder = Color(0xFF829BA7)
internal val SegmentBorder = Color(0xFF9DBDC9)
internal val Placeholder = Color(0xFF526874)
internal val TabUnderline = Color(0xFF0085AA)
internal val SwitchOff = Color(0xFF667B86)
internal val TouchMark = OutlineBorder
internal val OnPrimaryIcon = Color(0xFF72E1FF)

// Paso del seguimiento que todavía no llegó.
internal val StepPendingBorder = Color(0xFFC3D2D9)
internal val StepPendingIcon = Color(0xFF8AA0AC)

// Mantel: base celeste muy claro con franjas de 18 dp.
internal val ClothBase = Color(0xFFF4FCFF)
internal val ClothStripe = Color(0xFF00BDEA).copy(alpha = 0.18f)

// Escenas del pedido (design/app/esc.js). El resto de sus colores está en los vectores `scene_*`.
internal val SceneInk = Color(0xFF192F3B)
internal val SceneSky = Color(0xFF35C8F0)
internal val SceneBell = Color(0xFF2C5570)
internal val ScenePale = Color(0xFFD7F4FD)
internal val SceneGold = Color(0xFFFFBD49)
internal val SceneText = Color(0xFF8AA7B5)
internal val SceneLight = Color(0xFF7FF0A8)
internal val SceneSteam = Color(0xFF9CC3D2)
internal val SceneWind = Color(0xFF7CCBE3)
internal val SceneExhaust = Color(0xFF9CB6C2)

// Naipes y fósforos (design/app/naipes.js). El contorno es SceneInk.
internal val CardPaper = Color(0xFFFFFFFF)
internal val SignPaper = Color(0xFFFFF7E8)
internal val CardFrame = Color(0xFF0785B8)
internal val CardGold = Color(0xFFFFC233)
internal val CardGoldLight = Color(0xFFFFDC7A)
internal val CardGoldDark = Color(0xFFE8920C)
internal val CardRed = Color(0xFFE4573D)
internal val CardBlue = Color(0xFF1AA7DC)
internal val CardBlade = Color(0xFF5FD4FB)
internal val CardGreen = Color(0xFF4FAE5E)
internal val CardGreenLight = Color(0xFFB7E2A1)
internal val CardSkin = Color(0xFFF6C9A0)
internal val CardHair = Color(0xFF8A5630)
internal val CardHorse = Color(0xFFC98A52)
internal val CardMane = Color(0xFF6B4226)
internal val CardSky = Color(0xFF00BDEA)
internal val CardBackBase = Color(0xFFE6F8FE)
internal val CardBackStripe = CardSky.copy(alpha = 0.42f)
internal val MatchWood = Color(0xFFF3D9A4)
internal val ClockTrack = Color(0xFFDCE7EC)

// Sudoku (design/app/juegos.css). Las líneas finas son SegmentBorder y las casillas de al lado, CardBackBase.
internal val CellSelected = Color(0xFF6FD2F1)
internal val CellSameDigit = Color(0xFFA9E5F8)
internal val CellHint = Color(0xFFFFD97A)
internal val CellRepeated = Color(0xFFFBE1DC)
internal val CellSelectedRepeated = Color(0xFFF3B9AE)
internal val HintPale = Color(0xFFFFF4D6)
internal val DigitDone = Color(0xFFDCEFE4)
internal val ThumbnailCenter = Color(0xFF8FDCF5)
internal val ThumbnailBand = Color(0xFFD9F4FD)

// Copas del podio (design/app/juegos.js). El contorno es SceneInk.
internal val TrophyGold = Color(0xFFFFCF4D)
internal val TrophySilver = Color(0xFFD5DFE4)
internal val TrophyBronze = Color(0xFFE09A5F)
internal val TrophyWood = Color(0xFF7A4B22)
