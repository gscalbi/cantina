package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.OrderStrip
import ar.com.cfbc.cantina.core.designsystem.SudokuBoard
import ar.com.cfbc.cantina.core.designsystem.SudokuCell
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.GameSheet
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.KeepPlayingButton
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.SheetRow
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_help
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_full
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_notes_list
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_start_another
import ar.com.cfbc.cantina.feature.games.presentation.label
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private object SudokuScreenSpec {
    const val SOLVED_MILLIS = 350
}

@Composable
internal fun SudokuRoot(
    onBackToRoomClick: () -> Unit,
    onHelpClick: () -> Unit,
    onStartAnotherClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: SudokuViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SudokuScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackToRoomClick = onBackToRoomClick,
        onPlayAgainClick = onPlayAgainClick,
        orderStrip = orderStrip,
    )
    if (state.isMenuOpen) {
        val dismiss = { viewModel.onAction(SudokuAction.OnMenuDismiss) }
        GameSheet(title = stringResource(Res.string.games_sudoku), onDismiss = dismiss) {
            SheetRow(
                glyph = Glyph.Note,
                text = stringResource(Res.string.games_help),
                onClick = {
                    dismiss()
                    onHelpClick()
                },
            )
            SheetRow(
                glyph = Glyph.Plus,
                text = stringResource(Res.string.sudoku_start_another),
                onClick = {
                    dismiss()
                    onStartAnotherClick()
                },
            )
            KeepPlayingButton(onClick = dismiss)
        }
    }
}

@Composable
internal fun SudokuScreen(
    state: SudokuState,
    onAction: (SudokuAction) -> Unit,
    onBackToRoomClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    GamesScaffold(
        title = stringResource(Res.string.games_sudoku),
        onBackClick = onBackToRoomClick,
        orderStrip = orderStrip,
        onMenuClick = if (state.isSolved) null else ({ onAction(SudokuAction.OnMenuClick) }),
        footer = if (state.isSolved) ({ SolvedActions(onPlayAgainClick, onBackToRoomClick) }) else null,
    ) {
        if (state.cells.isNotEmpty()) {
            BoxWithConstraints {
                // Resuelto, el pie achica el lugar: el tablero sigue del tamaño con el que se jugó.
                var playingHeight by remember { mutableStateOf(maxHeight) }
                if (!state.isSolved) playingHeight = maxHeight
                val sizes = sudokuSizes(maxWidth - ScreenPadding * 2, playingHeight)
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = ScreenPadding)
                            .padding(top = 4.dp, bottom = 8.dp),
                ) {
                    Game(state, sizes, onAction)
                }
            }
        }
    }
}

/** El tablero es uno solo: al resolverlo sube al lugar del nivel y cambia lo que tiene debajo. */
@Composable
private fun ColumnScope.Game(
    state: SudokuState,
    sizes: SudokuSizes,
    onAction: (SudokuAction) -> Unit,
) {
    val millis = if (rememberReducedMotion()) 0 else SudokuScreenSpec.SOLVED_MILLIS
    AnimatedVisibility(
        visible = !state.isSolved,
        exit = shrinkVertically(cantinaTween(millis)) + fadeOut(cantinaTween(millis)),
    ) {
        LevelAndTime(state)
    }
    SudokuBoard(
        cells = state.cells,
        selectedCell = state.selectedCell.takeUnless { state.isSolved },
        onCellClick = if (state.isSolved) null else ({ onAction(SudokuAction.OnCellClick(it)) }),
        modifier = Modifier.width(sizes.board).align(Alignment.CenterHorizontally),
    )
    AnimatedContent(
        targetState = state.isSolved,
        // Primero se van las teclas y después aparece el cartel: nunca se ven encimados.
        transitionSpec = {
            fadeIn(tween(millis, delayMillis = millis)) togetherWith fadeOut(tween(millis)) using null
        },
    ) { isSolved ->
        Column { if (isSolved) SolvedNote(state) else Controls(state, sizes.key, onAction) }
    }
}

@Composable
private fun LevelAndTime(state: SudokuState) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val style = MaterialTheme.typography.bodyLarge
        Text(text = stringResource(state.level.label), style = style.copy(fontWeight = FontWeight.Bold))
        Text(text = state.formattedElapsed, color = MaterialTheme.colorScheme.onSurfaceVariant, style = style)
    }
}

@Composable
private fun Controls(
    state: SudokuState,
    keyHeight: Dp,
    onAction: (SudokuAction) -> Unit,
) {
    val notes = state.cells[state.selectedCell].notes
    if (state.isFull) {
        FullNote()
    } else if (LocalDensity.current.fontScale > LARGE_FONT_SCALE && notes.isNotEmpty()) {
        // En la casilla quedan chicas: acá se leen con la letra elegida.
        Text(
            text = stringResource(Res.string.sudoku_notes_list, notes.sorted().joinToString()),
            modifier = Modifier.padding(top = 6.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    SudokuKeys(
        isNotesOn = state.isNotesOn,
        canUndo = state.canUndo,
        keyHeight = keyHeight,
        onUndoClick = { onAction(SudokuAction.OnUndoClick) },
        onEraseClick = { onAction(SudokuAction.OnEraseClick) },
        onNotesToggle = { onAction(SudokuAction.OnNotesToggle) },
        onDigitClick = { onAction(SudokuAction.OnDigitClick(it)) },
        onHintClick = { onAction(SudokuAction.OnHintClick) },
        modifier = Modifier.padding(top = 16.dp),
    )
}

@Composable
private fun FullNote() {
    Text(
        text = stringResource(Res.string.sudoku_full),
        modifier =
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyLarge,
    )
}

private object SudokuPreviewData {
    const val CLUES = "530070000600195000098000060800060003400803001700020006060000280000419005000080079"
    const val SOLUTION = "534678912672195348198342567859761423426853791713924856961537284287419635345286179"
    const val CENTER = 40
}

private fun previewCells(digits: String) =
    digits.mapIndexed { index, digit ->
        SudokuCell(digit.digitToInt(), isClue = SudokuPreviewData.CLUES[index] != '0')
    }

@Composable
private fun SudokuPreview(state: SudokuState) {
    CantinaTheme {
        SudokuScreen(state, {}, {}, {}) {
            OrderStrip(status = "Ya está en cocina", detail = "Pedido 22", onClick = {})
        }
    }
}

private val PlayingState =
    SudokuState(
        level = SudokuLevel.HARD,
        formattedElapsed = "08:42",
        cells = previewCells(SudokuPreviewData.CLUES),
        selectedCell = SudokuPreviewData.CENTER,
        isNotesOn = true,
    )

@Preview
@Composable
private fun SudokuPlayingPreview() = SudokuPreview(PlayingState)

@Preview
@Composable
private fun SudokuFullPreview() =
    SudokuPreview(PlayingState.copy(cells = previewCells(SudokuPreviewData.SOLUTION), isFull = true, canUndo = true))

@Preview
@Composable
private fun SudokuSolvedPreview() =
    SudokuPreview(PlayingState.copy(cells = previewCells(SudokuPreviewData.SOLUTION), isSolved = true))
