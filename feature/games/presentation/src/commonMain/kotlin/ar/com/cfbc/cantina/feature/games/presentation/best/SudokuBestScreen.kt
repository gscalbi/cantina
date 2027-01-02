@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.games.presentation.best

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaSheet
import ar.com.cfbc.cantina.core.designsystem.CantinaTabs
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.Podium
import ar.com.cfbc.cantina.core.designsystem.PodiumPlace
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.ScreenPadding
import ar.com.cfbc.cantina.core.designsystem.SegmentOption
import ar.com.cfbc.cantina.core.designsystem.SegmentedSelector
import ar.com.cfbc.cantina.core.designsystem.SideInset
import ar.com.cfbc.cantina.core.designsystem.SoftButton
import ar.com.cfbc.cantina.core.designsystem.Trophy
import ar.com.cfbc.cantina.core.designsystem.TrophyArt
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.designsystem.enterOnChange
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.SheetRow
import ar.com.cfbc.cantina.feature.games.presentation.formatElapsed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_empty_month
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_empty_points
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_empty_times
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_failed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_loading
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_minutes
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_month
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_months
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_no_name
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_other_months
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_place
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_points
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_points_value
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_retry
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_seconds
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_sign_in
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_signed_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_time_value
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_times
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_you
import ar.com.cfbc.cantina.feature.games.presentation.label
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private object SudokuBestSpec {
    const val PODIUM = 3
    const val SECONDS_PER_MINUTE = 60
    const val ENTER_MILLIS = 200
    const val ENTER_ALPHA = 0.25f
}

@Composable
internal fun SudokuBestRoot(
    level: SudokuLevel,
    onBackClick: () -> Unit,
    onSignInClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: SudokuBestViewModel = koinViewModel(parameters = { parametersOf(level) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SudokuBestScreen(state, viewModel::onAction, onBackClick, onSignInClick, orderStrip)
    if (state.isMonthsOpen) {
        CantinaSheet(
            title = stringResource(Res.string.best_other_months),
            onDismiss = { viewModel.onAction(SudokuBestAction.OnMonthsDismiss) },
        ) {
            state.otherMonths.forEach { month ->
                SheetRow(
                    glyph = Glyph.Star,
                    text = monthName(month),
                    onClick = { viewModel.onAction(SudokuBestAction.OnMonthSelect(month)) },
                )
            }
        }
    }
}

@Composable
internal fun SudokuBestScreen(
    state: SudokuBestState,
    onAction: (SudokuBestAction) -> Unit,
    onBackClick: () -> Unit,
    onSignInClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val hasMonths = state.isPoints && state.status != SudokuBestStatus.SIGNED_OUT && state.otherMonths.isNotEmpty()
    GamesScaffold(
        title = stringResource(Res.string.best_title),
        onBackClick = onBackClick,
        orderStrip = orderStrip,
        footer =
            if (hasMonths) {
                {
                    LinkButton(
                        text = stringResource(Res.string.best_other_months),
                        onClick = { onAction(SudokuBestAction.OnMonthsClick) },
                        trailingGlyph = Glyph.Next,
                    )
                }
            } else {
                null
            },
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Filters(
                state = state,
                onTableSelect = { onAction(SudokuBestAction.OnTableSelect(it)) },
                onLevelSelect = { onAction(SudokuBestAction.OnLevelSelect(it)) },
                modifier = Modifier.padding(horizontal = ScreenPadding).padding(top = 4.dp, bottom = 8.dp),
            )
            val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
            // Con letra grande los nombres no entran en el podio: van todos en la lista.
            val podium = state.places.take(if (isLargeText) 0 else SudokuBestSpec.PODIUM)
            if (isLargeText) TrophyBanner() else Podium(podium.map { it.toPodiumPlace(state.isPoints) })
            // Cada tabla es otra lista: entra desde el primer cuadro y no se ve entera antes.
            key(state.isPoints, state.level, state.month, state.status) {
                PlaceList(
                    state = state,
                    skipped = podium.size,
                    onRetryClick = { onAction(SudokuBestAction.OnRetryClick) },
                    onSignInClick = onSignInClick,
                    modifier =
                        Modifier.enterOnChange(
                            key = Unit,
                            fromY = 6.dp,
                            fromAlpha = SudokuBestSpec.ENTER_ALPHA,
                            millis = SudokuBestSpec.ENTER_MILLIS,
                            animateFirst = true,
                        ),
                )
            }
        }
    }
}

/** Los puestos después de los [skipped] que ya están en el podio. Si no hay nadie, por qué. */
@Composable
private fun PlaceList(
    state: SudokuBestState,
    skipped: Int,
    onRetryClick: () -> Unit,
    onSignInClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(horizontal = 12.dp + SideInset, vertical = 6.dp)) {
        state.places.drop(skipped).forEach { PlaceRow(it, it.description(state.isPoints)) }
        if (state.places.isEmpty()) {
            BestMessage(
                text = stringResource(state.message()),
                onRetryClick = onRetryClick.takeIf { state.status == SudokuBestStatus.FAILED },
                onSignInClick = onSignInClick.takeIf { state.status == SudokuBestStatus.SIGNED_OUT },
            )
        }
    }
}

@Composable
private fun Filters(
    state: SudokuBestState,
    onTableSelect: (isPoints: Boolean) -> Unit,
    onLevelSelect: (SudokuLevel) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        SegmentedSelector(
            first = SegmentOption(stringResource(Res.string.best_times)),
            second = SegmentOption(stringResource(Res.string.best_points)),
            secondSelected = state.isPoints,
            onSelect = onTableSelect,
        )
        if (!state.isPoints) {
            CantinaTabs(
                titles = SudokuLevel.entries.map { stringResource(it.label) },
                selectedIndex = state.level.ordinal,
                onSelect = { onLevelSelect(SudokuLevel.entries[it]) },
            )
        } else if (state.month != null) {
            Text(
                text = monthName(state.month),
                modifier = Modifier.padding(top = 14.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
        }
    }
}

@Composable
private fun TrophyBanner() {
    Box(modifier = Modifier.fillMaxWidth().cloth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        TrophyArt(Trophy.Gold, Modifier.width(64.dp))
    }
}

@Composable
private fun PlaceRow(
    place: SudokuPlaceUi,
    description: String,
) {
    val colors = MaterialTheme.colorScheme
    val value = MaterialTheme.typography.titleMedium
    val text = if (place.isMine) value else value.copy(fontWeight = FontWeight.Normal)
    val mark = if (place.isMine) Modifier.background(colors.primaryContainer, RoundedCornerShape(10.dp)) else Modifier
    Column(modifier = Modifier.clearAndSetSemantics { contentDescription = description }) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(mark)
                    .heightIn(min = 46.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = place.rank.toString(),
                modifier = Modifier.widthIn(min = 24.dp),
                color = if (place.isMine) colors.onSurface else colors.onSurfaceVariant,
                style = text,
            )
            Text(
                text = place.shownName(),
                modifier = Modifier.weight(1f),
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
                style = text,
            )
            Text(text = place.formattedValue, style = value)
        }
        if (!place.isMine) HorizontalDivider(color = colors.outlineVariant)
    }
}

/** Lo que se lee cuando no hay nadie en la tabla, y qué se puede hacer. */
@Composable
private fun BestMessage(
    text: String,
    onRetryClick: (() -> Unit)?,
    onSignInClick: (() -> Unit)?,
) {
    Column(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = text,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyLarge,
        )
        onRetryClick?.let { SoftButton(stringResource(Res.string.best_retry), it, Modifier.fillMaxWidth()) }
        onSignInClick?.let { PrimaryButton(stringResource(Res.string.best_sign_in), it, Modifier.fillMaxWidth()) }
    }
}

private fun SudokuBestState.message() =
    when {
        status == SudokuBestStatus.LOADING -> Res.string.best_loading
        status == SudokuBestStatus.FAILED -> Res.string.best_failed
        status == SudokuBestStatus.SIGNED_OUT -> Res.string.best_signed_out
        !isPoints -> Res.string.best_empty_times
        month == null -> Res.string.best_empty_points
        else -> Res.string.best_empty_month
    }

@Composable
private fun SudokuPlaceUi.shownName(): String =
    if (isMine) stringResource(Res.string.best_you) else name ?: stringResource(Res.string.best_no_name)

@Composable
private fun SudokuPlaceUi.toPodiumPlace(isPoints: Boolean) =
    PodiumPlace(shownName(), formattedValue, description(isPoints), isMine)

/** Para el lector de pantalla: `06:40` se leería como una hora. */
@Composable
private fun SudokuPlaceUi.description(isPoints: Boolean): String {
    val spoken =
        if (isPoints) {
            pluralStringResource(Res.plurals.best_points_value, value, value)
        } else {
            val minutes = value / SudokuBestSpec.SECONDS_PER_MINUTE
            val seconds = value % SudokuBestSpec.SECONDS_PER_MINUTE
            stringResource(
                Res.string.best_time_value,
                pluralStringResource(Res.plurals.best_minutes, minutes, minutes),
                pluralStringResource(Res.plurals.best_seconds, seconds, seconds),
            )
        }
    return stringResource(Res.string.best_place, rank, shownName(), spoken)
}

/** `2026-12` como «Diciembre de 2026». */
@Composable
private fun monthName(month: String): String {
    val (year, number) = month.split("-")
    val names = stringArrayResource(Res.array.best_months)
    // Los textos llegan un momento después de la primera composición.
    return stringResource(Res.string.best_month, names.getOrElse(number.toInt() - 1) { "" }, year)
}

private object BestPreviewData {
    const val MINE = 5
    val Seconds = listOf(348, 362, 391, 400, 418, 435, 469, 500, 545, 577)
    val Names = listOf("Elsa P.", "Marta S.", "Beto F.", "Rubén A.", "Ana Godoy", null, "Tito M.", "Nilda B.")
}

private fun previewPlaces(count: Int) =
    BestPreviewData.Seconds.take(count).mapIndexed { index, seconds ->
        val name = BestPreviewData.Names.getOrNull(index)
        SudokuPlaceUi(index + 1, name, seconds, seconds.formatElapsed(), isMine = index == BestPreviewData.MINE)
    }

@Composable
private fun BestPreview(state: SudokuBestState) {
    CantinaTheme { SudokuBestScreen(state, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun BestFullPreview() =
    BestPreview(
        SudokuBestState(
            level = SudokuLevel.HARD,
            status = SudokuBestStatus.READY,
            places = previewPlaces(BestPreviewData.Seconds.size),
        ),
    )

@Preview
@Composable
private fun BestOnePreview() =
    BestPreview(SudokuBestState(status = SudokuBestStatus.READY, places = previewPlaces(count = 1)))

@Preview
@Composable
private fun BestEmptyPreview() =
    BestPreview(SudokuBestState(isPoints = true, status = SudokuBestStatus.READY, otherMonths = listOf("2026-11")))

@Preview
@Composable
private fun BestFailedPreview() = BestPreview(SudokuBestState(status = SudokuBestStatus.FAILED))

@Preview
@Composable
private fun BestSignedOutPreview() = BestPreview(SudokuBestState(status = SudokuBestStatus.SIGNED_OUT))
