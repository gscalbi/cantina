@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaSheet
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.OrderStrip
import ar.com.cfbc.cantina.core.designsystem.SudokuBoard
import ar.com.cfbc.cantina.core.designsystem.SudokuCell
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.feature.games.domain.SudokuHint
import ar.com.cfbc.cantina.feature.games.domain.SudokuHouse
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.GamesFooter
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.KeepPlayingButton
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.SheetRow
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_help
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_start_another
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.tally_signed_out
import ar.com.cfbc.cantina.feature.games.presentation.label
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private object SudokuScreenSpec {
    const val SOLVED_MILLIS = 350
    const val NOTE_MILLIS = 200
}

@Composable
internal fun SudokuRoot(
    onBackToRoomClick: () -> Unit,
    onHelpClick: () -> Unit,
    onStartAnotherClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    onBestClick: (SudokuLevel) -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: SudokuViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SudokuScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackToRoomClick = onBackToRoomClick,
        onPlayAgainClick = onPlayAgainClick,
        onBestClick = { onBestClick(state.level) },
        orderStrip = orderStrip,
    )
    if (state.isMenuOpen) {
        val dismiss = { viewModel.onAction(SudokuAction.OnMenuDismiss) }
        CantinaSheet(title = stringResource(Res.string.games_sudoku), onDismiss = dismiss) {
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
    onBestClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    BoxWithConstraints {
        val sizes = sudokuSizes(maxWidth, maxHeight)
        GamesScaffold(
            title = stringResource(Res.string.games_sudoku),
            onBackClick = onBackToRoomClick,
            orderStrip = orderStrip,
            headerHeight = sizes.header,
            onMenuClick = if (state.isSolved) null else ({ onAction(SudokuAction.OnMenuClick) }),
        ) {
            if (state.cells.isNotEmpty()) {
                // Si en una pantalla baja no entra todo, por la franja, se esconde el tiempo, nunca el tablero.
                val scroll = rememberScrollState(initial = if (sizes.isCompact) Int.MAX_VALUE else 0)
                val solvedActions: @Composable ColumnScope.() -> Unit = {
                    SolvedActions(onPlayAgainClick, onBestClick, onBackToRoomClick)
                }
                BoxWithConstraints {
                    val note = if (state.isSolved) solvedNoteHeight(state, maxWidth, sizes.isCompact) else 0.dp
                    val areActionsFixed = sizes.areSolvedActionsFixed(maxHeight, note)
                    Column {
                        BoxWithConstraints(modifier = Modifier.weight(1f)) {
                            val boardSize = if (state.isSolved) sizes.solvedBoard(maxHeight, note) else sizes.board
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(scroll)
                                        .padding(bottom = sizes.bottom),
                            ) {
                                Game(
                                    state = state,
                                    sizes = sizes,
                                    boardSize = boardSize,
                                    scroll = scroll,
                                    onAction = onAction,
                                    solvedActions = solvedActions.takeUnless { areActionsFixed },
                                )
                            }
                        }
                        if (state.isSolved && areActionsFixed) GamesFooter(content = solvedActions)
                    }
                }
            }
        }
    }
}

/** El tablero es uno solo: al resolverlo sube al lugar del tiempo y cambia lo que tiene debajo. */
@Composable
private fun ColumnScope.Game(
    state: SudokuState,
    sizes: SudokuSizes,
    boardSize: Dp,
    scroll: ScrollState,
    onAction: (SudokuAction) -> Unit,
    solvedActions: (@Composable ColumnScope.() -> Unit)?,
) {
    val millis = if (rememberReducedMotion()) 0 else SudokuScreenSpec.SOLVED_MILLIS
    val scope = rememberCoroutineScope()
    val hint by rememberUpdatedState(state.hint)
    var boardTop by remember { mutableFloatStateOf(0f) }

    /** Le hace lugar a la explicación escondiendo, como mucho, lo de arriba del tablero: el tablero queda entero. */
    fun showHint() {
        scope.launch {
            delay(SudokuScreenSpec.NOTE_MILLIS.toLong())
            if (hint != null) scroll.animateScrollTo(boardTop.toInt())
        }
    }
    if (state.isSolved) {
        // A la par del tiempo que se va: la primera fila queda a la vista aunque se haya bajado hasta las teclas.
        LaunchedEffect(scroll) { scroll.animateScrollTo(0, cantinaTween(millis)) }
    } else if (sizes.isCompact) {
        // Al abrir, y si la franja llega después, la pantalla sube lo que haga falta pero nunca pasa del tablero.
        LaunchedEffect(scroll) {
            snapshotFlow { scroll.viewportSize }.filter { it > 0 }.collect { scroll.scrollTo(boardTop.toInt()) }
        }
    }
    val board by animateDpAsState(boardSize, cantinaTween(millis))
    AnimatedVisibility(
        visible = !state.isSolved,
        exit = shrinkVertically(cantinaTween(millis)) + fadeOut(cantinaTween(millis)),
    ) {
        SudokuStats(
            level = stringResource(state.level.label),
            formattedElapsed = state.formattedElapsed,
            tally = state.tally,
            modifier =
                Modifier.padding(horizontal = ScreenPadding).padding(top = sizes.gap / 3, bottom = sizes.gap),
        )
    }
    SudokuBoard(
        cells = state.cells,
        selectedCell = state.selectedCell.takeUnless { state.isSolved },
        onCellClick = if (state.isSolved) null else ({ onAction(SudokuAction.OnCellClick(it)) }),
        modifier =
            Modifier
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = BoardMargin)
                .widthIn(max = board)
                .onPlaced { boardTop = it.positionInParent().y },
        hintMark = state.hint?.toMark(),
    )
    AnimatedContent(
        targetState = state.isSolved,
        // Primero se van las teclas y después aparece el cartel: nunca se ven encimados.
        transitionSpec = {
            fadeIn(tween(millis, delayMillis = millis)) togetherWith fadeOut(tween(millis)) using null
        },
    ) { isSolved ->
        Column(modifier = Modifier.padding(horizontal = ScreenPadding)) {
            if (isSolved) {
                SolvedNote(state, sizes.isCompact, solvedActions)
            } else {
                Controls(
                    state = state,
                    sizes = sizes,
                    onHintClick = {
                        onAction(SudokuAction.OnHintClick)
                        showHint()
                    },
                    onAction = onAction,
                )
            }
        }
    }
}

@Composable
private fun Controls(
    state: SudokuState,
    sizes: SudokuSizes,
    onHintClick: () -> Unit,
    onAction: (SudokuAction) -> Unit,
) {
    val millis = if (rememberReducedMotion()) 0 else SudokuScreenSpec.NOTE_MILLIS
    Column(modifier = Modifier.animateContentSize(cantinaTween(millis)).fillMaxWidth()) {
        SudokuNote(state, sizes.gap)
    }
    SudokuKeys(
        isNotesOn = state.isNotesOn,
        canUndo = state.canUndo,
        completeDigits = state.completeDigits,
        sizes = sizes,
        onUndoClick = { onAction(SudokuAction.OnUndoClick) },
        onEraseClick = { onAction(SudokuAction.OnEraseClick) },
        onNotesToggle = { onAction(SudokuAction.OnNotesToggle) },
        onDigitClick = { onAction(SudokuAction.OnDigitClick(it)) },
        onHintClick = onHintClick,
        modifier = Modifier.padding(top = sizes.gap),
    )
}

private object SudokuPreviewData {
    const val CLUES = "530070000600195000098000060800060003400803001700020006060000280000419005000080079"
    const val SOLUTION = "534678912672195348198342567859761423426853791713924856961537284287419635345286179"
    const val CENTER = 40
    val CompleteDigits = setOf(5)
    val Box = setOf(0, 1, 2, 9, 10, 11, 18, 19, 20)
    val Hint = SudokuHint.Placement(cell = 18, digit = 1, SudokuHouse.BOX, SudokuLevel.EASY, area = Box)
}

private fun previewCells(digits: String) =
    digits.mapIndexed { index, digit ->
        SudokuCell(digit.digitToInt(), isClue = SudokuPreviewData.CLUES[index] != '0')
    }

@Composable
private fun SudokuPreview(state: SudokuState) {
    CantinaTheme {
        SudokuScreen(state, {}, {}, {}, {}) {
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
        tally = SudokuTally.Counting(formattedBest = "07:15", monthPoints = 185),
    )

@Preview
@Composable
private fun SudokuPlayingPreview() = SudokuPreview(PlayingState)

@Preview
@Composable
private fun SudokuHintPreview() {
    val hint = SudokuPreviewData.Hint
    val cells = PlayingState.cells.toMutableList().also { it[hint.cell] = SudokuCell(hint.digit) }
    SudokuPreview(
        PlayingState.copy(
            cells = cells,
            selectedCell = hint.cell,
            completeDigits = SudokuPreviewData.CompleteDigits,
            hint = hint,
            isTallyLost = true,
        ),
    )
}

@Preview
@Composable
private fun SudokuFullPreview() =
    SudokuPreview(PlayingState.copy(cells = previewCells(SudokuPreviewData.SOLUTION), isFull = true, canUndo = true))

@Preview
@Composable
private fun SudokuSolvedPreview() =
    SudokuPreview(
        PlayingState.copy(
            cells = previewCells(SudokuPreviewData.SOLUTION),
            isSolved = true,
            tally = SudokuTally.Counted(points = 50, monthPoints = 235, isRecord = true),
        ),
    )

@Preview
@Composable
private fun SudokuNotCountingPreview() =
    SudokuPreview(PlayingState.copy(tally = SudokuTally.NotCounting(Res.string.tally_signed_out)))

@Preview
@Composable
private fun SudokuWaitingPreview() =
    SudokuPreview(
        PlayingState.copy(
            cells = previewCells(SudokuPreviewData.SOLUTION),
            isSolved = true,
            tally = SudokuTally.Sending(isWaiting = true),
        ),
    )
