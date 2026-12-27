package ar.com.cfbc.cantina

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.AddButton
import ar.com.cfbc.cantina.core.designsystem.CantinaSwitch
import ar.com.cfbc.cantina.core.designsystem.CantinaTabs
import ar.com.cfbc.cantina.core.designsystem.CantinaTextField
import ar.com.cfbc.cantina.core.designsystem.ClothRibbon
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishIllustration
import ar.com.cfbc.cantina.core.designsystem.DishTable
import ar.com.cfbc.cantina.core.designsystem.Garnish
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.OrderScene
import ar.com.cfbc.cantina.core.designsystem.OrderSceneIllustration
import ar.com.cfbc.cantina.core.designsystem.OrderTicket
import ar.com.cfbc.cantina.core.designsystem.OutlineButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.QuantityStepper
import ar.com.cfbc.cantina.core.designsystem.SegmentOption
import ar.com.cfbc.cantina.core.designsystem.SegmentedSelector
import ar.com.cfbc.cantina.core.designsystem.SoftButton
import ar.com.cfbc.cantina.core.designsystem.cloth

/** Solo en debug: todo el sistema visual en una pantalla, para compararlo con design/app/index.html. */
@Composable
fun DesignSampleScreen() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Text(stringResource(R.string.design_sample_title), style = MaterialTheme.typography.headlineLarge)
        ScenesSection()
        ColorsSection()
        TypographySection()
        IconsSection()
        ClothSection()
        ButtonsSection()
        ControlsSection()
        TicketSection()
        DishesSection()
        TableSection()
    }
}

@Composable
private fun Section(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        content()
    }
}

@Composable
private fun ScenesSection() {
    val dishes =
        listOf(
            R.string.design_sample_dish_mila to DishArt.Milanesa,
            R.string.design_sample_dish_ravioli to DishArt.Ravioles,
            R.string.design_sample_dish_cola to DishArt.GaseosaCola,
        )
    val scenes =
        listOf(
            R.string.design_sample_scene_received to OrderScene.Received,
            R.string.design_sample_scene_cooking to OrderScene.Cooking,
            R.string.design_sample_scene_on_the_way to OrderScene.OnTheWay,
            R.string.design_sample_scene_ready to OrderScene.ReadyForPickup,
            R.string.design_sample_scene_delivered to OrderScene.Delivered,
        )
    var selected by rememberSaveable { mutableIntStateOf(0) }
    Section(stringResource(R.string.design_sample_scenes)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            dishes.forEachIndexed { index, (name, _) ->
                SoftButton(text = stringResource(name), onClick = { selected = index }, modifier = Modifier.weight(1f))
            }
        }
        scenes.forEach { (name, scene) ->
            Labeled(stringResource(name)) {
                OrderSceneIllustration(scene, dishes[selected].second, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ColorsSection() {
    val scheme = MaterialTheme.colorScheme
    val swatches =
        listOf(
            R.string.design_sample_ink to scheme.onSurface,
            R.string.design_sample_muted to scheme.onSurfaceVariant,
            R.string.design_sample_line to scheme.outlineVariant,
            R.string.design_sample_sky to scheme.secondary,
            R.string.design_sample_pale to scheme.primaryContainer,
            R.string.design_sample_teal to scheme.primary,
            R.string.design_sample_good to scheme.tertiary,
            R.string.design_sample_bad to scheme.error,
        )
    Section(stringResource(R.string.design_sample_colors)) {
        swatches.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (name, color) -> Swatch(stringResource(name), color, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Swatch(
    name: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(color, MaterialTheme.shapes.small)
                    .padding(1.dp),
        )
        Text(name, style = MaterialTheme.typography.bodySmall)
        Text(
            text = "#%06X".format(color.toArgb() and 0xFFFFFF),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun TypographySection() {
    val typography = MaterialTheme.typography
    Section(stringResource(R.string.design_sample_typography)) {
        Text(stringResource(R.string.design_sample_headline), style = typography.headlineLarge)
        Text(stringResource(R.string.design_sample_dish_title), style = typography.headlineSmall)
        Text(stringResource(R.string.design_sample_dish_title), style = typography.titleLarge)
        Text(stringResource(R.string.design_sample_body), style = typography.bodyLarge)
        Text(stringResource(R.string.design_sample_price), style = typography.titleMedium)
    }
}

@Composable
private fun IconsSection() {
    Section(stringResource(R.string.design_sample_icons)) {
        Glyph.entries.chunked(7).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { GlyphIcon(glyph = it, contentDescription = null) }
            }
        }
    }
}

@Composable
private fun ClothSection() {
    Section(stringResource(R.string.design_sample_cloth)) {
        Box(modifier = Modifier.fillMaxWidth().height(96.dp).cloth())
        ClothRibbon()
    }
}

@Composable
private fun ButtonsSection() {
    Section(stringResource(R.string.design_sample_buttons)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(
                text = stringResource(R.string.design_sample_primary),
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
                trailingGlyph = Glyph.Arrow,
            )
            PrimaryButton(
                text = stringResource(R.string.design_sample_primary_disabled),
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
                enabled = false,
            )
            OutlineButton(
                text = stringResource(R.string.design_sample_outline),
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
            )
            SoftButton(
                text = stringResource(R.string.design_sample_soft),
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
                leadingGlyph = Glyph.Plus,
            )
            LinkButton(
                text = stringResource(R.string.design_sample_link),
                onClick = {},
                leadingGlyph = Glyph.Edit,
            )
        }
    }
}

@Composable
private fun ControlsSection() {
    var pickup by rememberSaveable { mutableStateOf(false) }
    var quantity by rememberSaveable { mutableIntStateOf(1) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var phone by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf(true) }
    Section(stringResource(R.string.design_sample_selector)) {
        SegmentedSelector(
            first = SegmentOption(stringResource(R.string.design_sample_delivery), Glyph.Bike),
            second = SegmentOption(stringResource(R.string.design_sample_pickup), Glyph.Store),
            secondSelected = pickup,
            onSelect = { pickup = it },
        )
    }
    Section(stringResource(R.string.design_sample_quantity)) {
        QuantityStepper(
            quantity = quantity,
            onDecrease = { quantity -= 1 },
            onIncrease = { quantity += 1 },
            decreaseDescription = stringResource(R.string.design_sample_less),
            increaseDescription = stringResource(R.string.design_sample_more),
        )
    }
    Section(stringResource(R.string.design_sample_tabs)) {
        CantinaTabs(
            titles =
                listOf(
                    stringResource(R.string.design_sample_tab_dishes),
                    stringResource(R.string.design_sample_tab_pizzas),
                    stringResource(R.string.design_sample_tab_snacks),
                    stringResource(R.string.design_sample_tab_drinks),
                ),
            selectedIndex = tab,
            onSelect = { tab = it },
        )
    }
    Section(stringResource(R.string.design_sample_field)) {
        CantinaTextField(
            value = phone,
            onValueChange = { phone = it },
            label = stringResource(R.string.design_sample_phone_label),
            placeholder = stringResource(R.string.design_sample_phone_placeholder),
        )
        CantinaTextField(
            value = "",
            onValueChange = {},
            label = stringResource(R.string.design_sample_phone_label),
            errorText = stringResource(R.string.design_sample_phone_error),
        )
    }
    Section(stringResource(R.string.design_sample_switch)) {
        CantinaSwitch(
            checked = open,
            onCheckedChange = { open = it },
            label = stringResource(if (open) R.string.design_sample_open else R.string.design_sample_closed),
        )
    }
}

@Composable
private fun TicketSection() {
    Section(stringResource(R.string.design_sample_ticket)) {
        OrderTicket {
            Column {
                Text(
                    stringResource(R.string.design_sample_ticket_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = stringResource(R.string.design_sample_ticket_detail),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                LinkButton(
                    text = stringResource(R.string.design_sample_ticket_call),
                    onClick = {},
                    leadingGlyph = Glyph.Phone,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.design_sample_ticket_total), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.design_sample_ticket_total_value),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Column {
                PrimaryButton(
                    text = stringResource(R.string.design_sample_ticket_advance),
                    onClick = {},
                    modifier = Modifier.fillMaxWidth(),
                    trailingGlyph = Glyph.Arrow,
                )
                LinkButton(
                    text = stringResource(R.string.design_sample_ticket_reject),
                    onClick = {},
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@Composable
private fun DishesSection() {
    val dishes =
        listOf(
            Triple(R.string.design_sample_dish_mila, DishArt.Milanesa, Garnish.Fries),
            Triple(R.string.design_sample_dish_ravioli, DishArt.Ravioles, null),
            Triple(R.string.design_sample_dish_pollo, DishArt.Pollo, Garnish.Fries),
            Triple(R.string.design_sample_dish_bife, DishArt.BifeACaballo, Garnish.Fries),
            Triple(R.string.design_sample_dish_pizza, DishArt.Muzzarella, null),
            Triple(R.string.design_sample_dish_nape, DishArt.Napolitana, null),
            Triple(R.string.design_sample_dish_emp, DishArt.Empanadas, null),
            Triple(R.string.design_sample_dish_fritas, DishArt.PapasFritas, null),
            Triple(R.string.design_sample_dish_cola, DishArt.GaseosaCola, null),
            Triple(R.string.design_sample_dish_agua, DishArt.Agua, null),
        )
    Section(stringResource(R.string.design_sample_dishes)) {
        dishes.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (name, dish, garnish) ->
                    Labeled(stringResource(name), Modifier.weight(1f)) {
                        DishIllustration(dish = dish, garnish = garnish, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
    Section(stringResource(R.string.design_sample_garnishes)) {
        val garnishes =
            listOf(
                R.string.design_sample_garnish_fries to Garnish.Fries,
                R.string.design_sample_garnish_salad to Garnish.Salad,
                R.string.design_sample_garnish_mash to Garnish.Mash,
            )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            garnishes.forEach { (name, garnish) ->
                Labeled(stringResource(name), Modifier.weight(1f)) {
                    DishIllustration(DishArt.Milanesa, Modifier.fillMaxWidth(), garnish)
                }
            }
            Labeled(stringResource(R.string.design_sample_empty_plate), Modifier.weight(1f)) {
                DishIllustration(dish = null, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Labeled(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        content()
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun TableSection() {
    var garnish by rememberSaveable { mutableIntStateOf(0) }
    Section(stringResource(R.string.design_sample_table)) {
        DishTable(dish = DishArt.Milanesa, garnish = Garnish.entries[garnish])
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Garnish.entries.forEachIndexed { index, _ ->
                SoftButton(
                    text = stringResource(GARNISH_NAMES[index]),
                    onClick = { garnish = index },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.design_sample_dish_title), style = MaterialTheme.typography.titleLarge)
                Text(
                    text = stringResource(R.string.design_sample_body),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(stringResource(R.string.design_sample_price), style = MaterialTheme.typography.titleMedium)
            }
            AddButton(onClick = {}, contentDescription = stringResource(R.string.design_sample_add))
        }
        DishTable(dish = null, showCrest = true)
    }
}

private val GARNISH_NAMES =
    listOf(
        R.string.design_sample_garnish_fries,
        R.string.design_sample_garnish_salad,
        R.string.design_sample_garnish_mash,
    )
