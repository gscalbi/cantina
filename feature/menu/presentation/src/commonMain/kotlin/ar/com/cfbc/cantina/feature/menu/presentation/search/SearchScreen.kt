package ar.com.cfbc.cantina.feature.menu.presentation.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishTable
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.SearchField
import ar.com.cfbc.cantina.feature.menu.presentation.LoadFailed
import ar.com.cfbc.cantina.feature.menu.presentation.SaveFailedNote
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_loading
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_search
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.search_back
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.search_clear
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.search_help
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.search_nothing_text
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.search_nothing_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.search_results
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.search_see_all
import ar.com.cfbc.cantina.feature.menu.presentation.menu.MenuItemRow
import ar.com.cfbc.cantina.feature.menu.presentation.menu.ProductUi
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val ScreenPadding = 20.dp

@Composable
fun SearchRoot(
    onBackClick: () -> Unit,
    onProductClick: (productId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(SearchAction.OnResume) }
    SearchScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onProductClick = onProductClick,
        modifier = modifier,
    )
}

@Composable
fun SearchScreen(
    state: SearchState,
    onAction: (SearchAction) -> Unit,
    onBackClick: () -> Unit,
    onProductClick: (productId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        SearchHeader(
            query = state.query,
            onQueryChange = { onAction(SearchAction.OnQueryChange(it)) },
            onBackClick = onBackClick,
        )
        if (state.isSaveFailed) SaveFailedNote(Modifier.padding(horizontal = ScreenPadding, vertical = 8.dp))
        when {
            state.error != null -> {
                LoadFailed(
                    isOffline = state.isOffline,
                    message = state.error,
                    onRetryClick = { onAction(SearchAction.OnRetryClick) },
                )
            }

            state.query.isBlank() -> {
                SearchNote(stringResource(Res.string.search_help))
            }

            state.isLoading -> {
                SearchNote(stringResource(Res.string.menu_loading))
            }

            state.results.isEmpty() -> {
                NothingFound(query = state.query.trim(), onSeeAllClick = onBackClick)
            }

            else -> {
                SearchResults(state, onAction, onProductClick)
            }
        }
    }
}

@Composable
private fun SearchHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onBackClick: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    // El teclado se abre al entrar; al volver de un plato, los resultados se ven enteros.
    var wasFocused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!wasFocused) focusRequester.requestFocus()
        wasFocused = true
    }
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(start = 8.dp, end = ScreenPadding),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphButton(Glyph.Back, contentDescription = stringResource(Res.string.search_back), onClick = onBackClick)
        SearchField(
            value = query,
            onValueChange = onQueryChange,
            label = stringResource(Res.string.menu_search),
            clearDescription = stringResource(Res.string.search_clear),
            modifier = Modifier.weight(1f),
            focusRequester = focusRequester,
        )
    }
}

@Composable
private fun SearchNote(text: String) {
    Text(
        text = text,
        modifier =
            Modifier
                .padding(start = ScreenPadding, end = ScreenPadding, top = 14.dp, bottom = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun SearchResults(
    state: SearchState,
    onAction: (SearchAction) -> Unit,
    onProductClick: (productId: String) -> Unit,
) {
    val list = rememberLazyListState()
    // Otra búsqueda empieza por su primer resultado; al volver de un plato se sigue por donde se estaba.
    var shownQuery by rememberSaveable { mutableStateOf(state.query) }
    LaunchedEffect(state.query) {
        if (shownQuery != state.query) list.scrollToItem(0)
        shownQuery = state.query
    }
    LazyColumn(state = list) {
        item(key = "count") {
            SearchNote(pluralStringResource(Res.plurals.search_results, state.results.size, state.results.size))
        }
        items(state.results, key = { it.id }) { product ->
            MenuItemRow(
                product = product,
                quantity = state.orderQuantities[product.id] ?: 0,
                isFavorite = product.id in state.favoriteIds,
                onClick = { onProductClick(product.id) },
                onAddClick = {
                    // Con opciones, o cerrada, se pasa por el detalle.
                    if (product.hasOptions || !state.isOpen) {
                        onProductClick(product.id)
                    } else {
                        onAction(SearchAction.OnQuickAddClick(product.id))
                    }
                },
                onRemoveClick = { onAction(SearchAction.OnQuickRemoveClick(product.id)) },
                onFavoriteClick = { onAction(SearchAction.OnFavoriteClick(product.id)) },
                modifier = Modifier.padding(horizontal = ScreenPadding),
            )
        }
    }
}

@Composable
private fun NothingFound(
    query: String,
    onSeeAllClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 38.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DishTable(dish = null, modifier = Modifier.height(210.dp))
        Column(
            modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(Res.string.search_nothing_title, query),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(Res.string.search_nothing_text),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            PrimaryButton(
                text = stringResource(Res.string.search_see_all),
                onClick = onSeeAllClick,
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
            )
        }
    }
}

private val PreviewResults =
    listOf(
        ProductUi(
            id = "pizza-muzzarella",
            name = "Pizza de muzzarella",
            description = "Salsa de tomate, muzzarella y aceitunas.",
            formattedPrice = "$ 9.800",
            inStock = true,
            dish = DishArt.Muzzarella,
            garnish = null,
        ),
    )

@Composable
private fun SearchPreview(state: SearchState) {
    CantinaTheme { SearchScreen(state = state, onAction = {}, onBackClick = {}, onProductClick = {}) }
}

@Preview
@Composable
private fun SearchEmptyPreview() = SearchPreview(SearchState(isLoading = false))

@Preview
@Composable
private fun SearchResultsPreview() =
    SearchPreview(SearchState(query = "muza", results = PreviewResults, isLoading = false))

@Preview
@Composable
private fun SearchNothingPreview() = SearchPreview(SearchState(query = "sushi", isLoading = false))
