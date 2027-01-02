package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun BottomBarFrame(
    items: List<BottomBarItem>,
    selectedIndex: Int,
    onSelect: (index: Int) -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) = MaterialBottomBarFrame(items, selectedIndex, onSelect, modifier, content)
