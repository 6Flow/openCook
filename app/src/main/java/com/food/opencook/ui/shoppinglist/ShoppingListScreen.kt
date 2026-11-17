/*
 *  openCook
 *  Copyright (C) 2026 olie.xdev <olie.xdeveloper@googlemail.com>
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.food.opencook.ui.shoppinglist

import android.content.ClipData
import android.content.ClipDescription
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.food.opencook.util.MoneyFormat
import com.food.opencook.util.ShoppingMath
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.food.opencook.R
import com.food.opencook.data.local.entity.ShoppingItemEntity
import com.food.opencook.ui.components.CategoryHeader
import com.food.opencook.ui.components.ConfettiOverlay
import com.food.opencook.ui.components.KeepScreenOn
import com.food.opencook.ui.theme.Spacing
import com.food.opencook.util.GroceryCategories
import com.food.opencook.util.GroceryCategory
import com.food.opencook.util.Numbers

/**
 * The shopping-list view, hosted as one segment of the "Einkauf" tab (see ShoppingHubScreen).
 * Content only — the top bar, sync indicator and bulk-action overflow live in the hub.
 */
@Composable
fun ShoppingListBody(
    viewModel: ShoppingListViewModel,
    snackbar: SnackbarHostState,
    searchQuery: String? = null,
    modifier: Modifier = Modifier,
) {
    // Keep the screen awake while the shopping list is open — you're using it on the move.
    // (Portrait-locking on phones is handled once at the hub level, covering both segments.)
    KeepScreenOn()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val skipped by viewModel.skippedItems.collectAsStateWithLifecycle()
    val allChecked by viewModel.allChecked.collectAsStateWithLifecycle()
    // Shopping calculator (price × qty, tax, budget) — see ShoppingMath.
    val totals by viewModel.totals.collectAsStateWithLifecycle()
    val calc by viewModel.calculatorSettings.collectAsStateWithLifecycle()
    val money = remember(calc.symbol) { calc.money }
    var showCalcSettings by remember { mutableStateOf(false) }
    if (showCalcSettings) {
        CalculatorSettingsDialog(
            current = calc,
            onDismiss = { showCalcSettings = false },
            onSave = { budget, tax, symbol, unit ->
                viewModel.saveCalculatorSettings(budget, tax, symbol, unit)
                showCalcSettings = false
            },
        )
    }

    // Confetti only on a genuine finish: arm once there are open items, fire when they all
    // become checked. Re-opening an already-complete list never arms (no open items were
    // ever seen), so it stays quiet; checking-out empties the list and disarms.
    val hasOpenItems by remember { derivedStateOf { items.any { !it.item.checked } } }
    var armed by remember { mutableStateOf(false) }
    var showConfetti by remember { mutableStateOf(false) }
    LaunchedEffect(hasOpenItems, allChecked) {
        if (hasOpenItems) armed = true
        if (allChecked && armed) { showConfetti = true; armed = false }
    }
    val scope = rememberCoroutineScope()
    // Scrolling the list dismisses the keyboard (e.g. while searching), so it doesn't cover results.
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) keyboard?.hide()
    }
    val deletedMsg = stringResource(R.string.deleted)
    val undoMsg = stringResource(R.string.undo)
    val deleteWithUndo: (ShoppingItemEntity) -> Unit = { item ->
        viewModel.delete(item.id)
        scope.launch {
            if (snackbar.showSnackbar(deletedMsg, undoMsg, withDismissAction = true, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) viewModel.restore(item)
        }
    }
    val movedToPantryMsg = stringResource(R.string.shopping_moved_to_pantry)
    val alreadyHomeWithHint: (ShoppingItemEntity) -> Unit = { item ->
        viewModel.markAlreadyAtHome(item)
        scope.launch { snackbar.showSnackbar(movedToPantryMsg) }
    }
    val adaptedMsg = stringResource(R.string.shopping_adapted)
    val adaptWithUndo: (ShoppingItemEntity) -> Unit = { item ->
        viewModel.setChecked(item.id, true)
        scope.launch {
            if (snackbar.showSnackbar(adaptedMsg, undoMsg, withDismissAction = true, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                viewModel.setChecked(item.id, false)
            }
        }
    }

    // Cap the content width on tablets/landscape and centre it, so the item name and
    // its action menu stay close together — a full-width row pushed the menu to the far
    // edge and made it easy to delete the wrong line. On phones this is a no-op.
    Box(modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = Spacing.screen),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val overrides by viewModel.overrides.collectAsStateWithLifecycle()
        val visible = remember(items, searchQuery) {
            if (searchQuery.isNullOrBlank()) items
            else items.filter { it.item.text.contains(searchQuery, ignoreCase = true) }
        }

        // The calculator header: total, subtotal, tax, remaining budget, what's in the trolley.
        if (items.isNotEmpty() && searchQuery == null) {
            CalculatorSummary(
                totals = totals,
                money = money,
                onSettings = { showCalcSettings = true },
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            )
        }

        when {
            items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.shopping_empty), style = MaterialTheme.typography.bodyMedium)
            }
            visible.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.search_no_results), style = MaterialTheme.typography.bodyMedium)
            }
            else -> {
            // Everything bought → a clear "done" banner whose action moves the bought
            // items into the pantry and clears the list (the "in" half of the cycle).
            if (searchQuery == null && allChecked) {
                AllBoughtBanner(
                    onCheckout = { viewModel.clearChecked() },
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                )
            }
            // One flat list, grouped by store aisle. Checked items stay in place,
            // struck through — never auto-removed (use the bulk action to clear).
            // Household-taught overrides beat the keyword heuristic.
            // Remembered: sorting an item into an aisle scans it against every keyword of
            // every language, so re-deriving this for the whole list on each tick, keystroke
            // or drag frame is the difference between a smooth list and a sticky one.
            // While an item is dragged every aisle is shown, so an empty one can be a target (#41).
            val dragging = remember { mutableStateOf(false) }
            // Like the calculator app, ticked lines move out of the way into an "In trolley"
            // section at the bottom (compact, tap to untick) instead of staying in their aisle.
            val openRows = remember(visible) { visible.filterNot { it.item.checked } }
            val cartRows = remember(visible) { visible.filter { it.item.checked } }
            val grouped = remember(openRows, overrides, dragging.value) {
                GroceryCategories.sections(
                    openRows.groupBy { GroceryCategories.categorize(it.item.text, overrides) },
                    includeEmpty = dragging.value,
                )
            }
            // Every list key (headers + rows) → its section's category, for drop hit-testing.
            val keyCategory = remember(grouped) {
                buildMap {
                    grouped.forEach { (category, list) ->
                        put("h_${category.name}", category)
                        list.forEach { put(it.item.id, category) }
                    }
                }
            }

            // Drag-to-recategorize: dropping a dish on another aisle group teaches the
            // household "this name belongs there" (GroceryOverrideRepository) — the item
            // itself never changes; the list re-groups reactively. Same single-target +
            // edge-auto-scroll mechanics as the meal planner's drag-to-reschedule.
            val listBounds = remember { mutableStateOf(Rect.Zero) }
            val hoveredCategory = remember { mutableStateOf<GroceryCategory?>(null) }
            val scrollSpeed = remember { mutableFloatStateOf(0f) }
            val edgeZonePx = with(LocalDensity.current) { 72.dp.toPx() }
            val maxStepPx = with(LocalDensity.current) { 18.dp.toPx() }
            LaunchedEffect(Unit) {
                while (true) {
                    withFrameNanos { }
                    val v = scrollSpeed.floatValue
                    if (v != 0f) listState.scrollBy(v)
                }
            }
            val learnedTemplate = stringResource(R.string.shopping_category_learned)
            val categoryLabels = GroceryCategory.entries.associateWith { stringResource(it.labelRes) }
            // Read through updated state, not as remember keys: the aisles change the moment a
            // drag starts, and a new target object would cut the running drag session.
            val currentKeyCategory by rememberUpdatedState(keyCategory)
            val currentOverrides by rememberUpdatedState(overrides)
            val dropTarget = remember(listState) {
                fun categoryAtY(y: Float): GroceryCategory? {
                    val localY = y - listBounds.value.top
                    val items = listState.layoutInfo.visibleItemsInfo
                    if (items.isEmpty()) return null
                    val hit = items.firstOrNull { localY >= it.offset && localY < it.offset + it.size }
                        ?: items.minByOrNull { kotlin.math.abs((it.offset + it.size / 2f) - localY) }
                    return hit?.key?.let { currentKeyCategory[it] }
                }
                object : DragAndDropTarget {
                    override fun onStarted(event: DragAndDropEvent) {
                        dragging.value = true
                    }
                    override fun onMoved(event: DragAndDropEvent) {
                        val e = event.toAndroidDragEvent()
                        val b = listBounds.value
                        scrollSpeed.floatValue = when {
                            e.y < b.top + edgeZonePx ->
                                -maxStepPx * ((b.top + edgeZonePx - e.y) / edgeZonePx).coerceIn(0f, 1f)
                            e.y > b.bottom - edgeZonePx ->
                                maxStepPx * ((e.y - (b.bottom - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f)
                            else -> 0f
                        }
                        hoveredCategory.value = categoryAtY(e.y)
                    }
                    override fun onDrop(event: DragAndDropEvent): Boolean {
                        scrollSpeed.floatValue = 0f
                        hoveredCategory.value = null
                        val e = event.toAndroidDragEvent()
                        val name = e.clipData?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)?.text?.toString() ?: return false
                        val target = categoryAtY(e.y) ?: return false
                        if (target == GroceryCategories.categorize(name, currentOverrides)) return false
                        viewModel.recategorize(name, target)
                        scope.launch {
                            snackbar.showSnackbar(learnedTemplate.format(name, categoryLabels[target] ?: ""))
                        }
                        return true
                    }
                    override fun onExited(event: DragAndDropEvent) {
                        scrollSpeed.floatValue = 0f; hoveredCategory.value = null
                    }
                    override fun onEnded(event: DragAndDropEvent) {
                        scrollSpeed.floatValue = 0f; hoveredCategory.value = null; dragging.value = false
                    }
                }
            }

            // Recipe items the pantry (apparently) covered, hidden from the list but shown
            // here so a wrong skip is visible and recoverable. Staples are never listed.
            if (searchQuery == null && skipped.isNotEmpty()) {
                SkippedChip(
                    skipped = skipped,
                    onKeep = { viewModel.keepAnyway(it) },
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.widthIn(max = 640.dp).fillMaxSize()
                    .onGloballyPositioned { listBounds.value = it.boundsInRoot() }
                    .dragAndDropTarget(
                        shouldStartDragAndDrop = { it.mimeTypes().contains(ClipDescription.MIMETYPE_TEXT_PLAIN) },
                        target = dropTarget,
                    ),
            ) {
                grouped.forEach { (category, list) ->
                    item(key = "h_${category.name}") {
                        CategoryHeader(
                            category,
                            empty = list.isEmpty(),
                            modifier = Modifier.fillMaxWidth().background(
                                if (hoveredCategory.value == category) {
                                    // Transient drag feedback: the app pointing at a target,
                                    // not a state of the food. Green is reserved for the latter.
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.background.copy(alpha = 0f)
                                },
                                RoundedCornerShape(8.dp),
                            ),
                        )
                    }
                    items(list, key = { it.item.id }) { row ->
                        val item = row.item
                        ShoppingRow(
                            row = row,
                            calc = calc,
                            money = money,
                            onToggle = { viewModel.setChecked(item.id, it) },
                            onAlreadyHome = { alreadyHomeWithHint(item) },
                            onMarkDone = { adaptWithUndo(item) },
                            onDelete = { deleteWithUndo(item) },
                            onPrice = { viewModel.setPrice(item.id, it) },
                            onQty = { viewModel.setBuyQty(item.id, it) },
                            onByWeight = { viewModel.setByWeight(item.id, it) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
                if (cartRows.isNotEmpty()) {
                    item(key = "h_in_cart") {
                        Row(
                            Modifier.fillMaxWidth().padding(top = Spacing.md, bottom = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.ShoppingCart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                stringResource(R.string.calc_in_cart_section) + " · " + money.format(totals.inCart),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = Spacing.sm),
                            )
                        }
                    }
                    items(cartRows, key = { it.item.id }) { row ->
                        val item = row.item
                        ShoppingRow(
                            row = row,
                            calc = calc,
                            money = money,
                            onToggle = { viewModel.setChecked(item.id, it) },
                            onAlreadyHome = { alreadyHomeWithHint(item) },
                            onMarkDone = { adaptWithUndo(item) },
                            onDelete = { deleteWithUndo(item) },
                            onPrice = { viewModel.setPrice(item.id, it) },
                            onQty = { viewModel.setBuyQty(item.id, it) },
                            onByWeight = { viewModel.setByWeight(item.id, it) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
            }
        }
    }
        // Drawn above the list (and not intercepting taps) so the burst rains over the whole
        // screen the moment the last item is checked off.
        ConfettiOverlay(visible = showConfetti, onFinished = { showConfetti = false })
    }

}

@Composable
private fun AllBoughtBanner(onCheckout: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier.padding(bottom = Spacing.sm),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Column(Modifier.fillMaxWidth().padding(Spacing.md)) {
            Text(
                stringResource(R.string.shopping_all_bought_title),
                style = MaterialTheme.typography.titleMedium,
            )
            // Full-width CTA: the long German label ("In den Vorrat übernehmen") wrapped to two
            // lines inside a wrap-content button on narrow phones; stretching it edge-to-edge
            // gives the text room to stay on one line and reads as the clear primary action.
            // A second line is still allowed — at large text sizes it no longer fits on one.
            Button(
                onClick = onCheckout,
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
            ) {
                Icon(Icons.Outlined.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    stringResource(R.string.shopping_all_bought_action),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Collapsible "N im Vorrat übersprungen" chip: recipe items the pantry covered and thus hid
 * from the list. Tapping "brauch ich doch" teaches the household that this item and the
 * covering pantry stock are different products, so the item returns to the list.
 */
@Composable
private fun SkippedChip(
    skipped: List<SkippedItemUi>,
    onKeep: (SkippedItemUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier.padding(vertical = Spacing.xs),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded }
                    .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                )
                Text(
                    stringResource(R.string.shopping_skipped_chip, skipped.size),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = Spacing.sm),
                )
            }
            if (expanded) {
                skipped.forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(s.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onKeep(s) }) {
                            Text(stringResource(R.string.shopping_need_anyway))
                        }
                    }
                }
            }
        }
    }
}

// Block-based dragAndDropSource is deprecated but is the only variant that triggers on a
// real long-press (the plain-drag overloads fight the LazyColumn scroll) — same reasoning
// as the meal planner's PlannedRow.
//
// No swipe on this list any more: a stray swipe while scrolling used to throw lines away.
// Remove / "already at home" live in the ⋮ menu (Remove keeps its Undo snackbar).
@Suppress("DEPRECATION")
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShoppingRow(
    row: ShoppingRowUi,
    calc: ShoppingListViewModel.CalculatorSettings,
    money: MoneyFormat,
    onToggle: (Boolean) -> Unit,
    onAlreadyHome: () -> Unit,
    onMarkDone: () -> Unit,
    onDelete: () -> Unit,
    onPrice: (Double?) -> Unit,
    onQty: (Double) -> Unit,
    onByWeight: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = row.item
    // Captured here because the drag-shadow lambda below runs in DrawScope (no theme access).
    val shadowColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val line = ShoppingMath.lineTotal(item)
    // Each line is its own card so it reads as one bounded tap target — important on
    // wide screens where name and actions would otherwise sit far apart.
    Card(
        modifier.fillMaxWidth().padding(vertical = Spacing.xs),
        colors = CardDefaults.cardColors(
            containerColor = if (item.checked) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth()
                    // ONE detector for both gestures (a separate .clickable would swallow the
                    // long-press): tap toggles the checkmark, long-press lifts the line as a
                    // drag source — dropping it on another aisle teaches the categorization.
                    .dragAndDropSource(
                        drawDragDecoration = {
                            drawRoundRect(color = shadowColor, cornerRadius = CornerRadius(12.dp.toPx()))
                        },
                        block = {
                            detectTapGestures(
                                onTap = { onToggle(!item.checked) },
                                onLongPress = {
                                    startTransfer(
                                        DragAndDropTransferData(ClipData.newPlainText("grocery", item.text)),
                                    )
                                },
                            )
                        },
                    )
                    .padding(vertical = 2.dp, horizontal = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = item.checked, onCheckedChange = onToggle)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = Numbers.displayIngredient(item.quantity, item.unit, item.text),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (item.checked) FontWeight.Normal else FontWeight.Medium,
                        textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                        color = if (item.checked) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                    )
                    if (item.checked && line != null) {
                        // Compact "in the trolley" summary, as in the calculator app.
                        Text(
                            text = lineDetails(item, calc.weightUnit, money),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (row.recipeNames.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.shopping_needed_for, row.recipeNames.joinToString(", ")),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (line != null && !item.checked) {
                    Text(
                        money.format(line),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = Spacing.xs),
                    )
                }
                ShoppingRowMenu(item.checked, onAlreadyHome, onMarkDone, onDelete)
            }
            if (!item.checked) {
                // Price · how many (stepper) or weight · mode switch — the calculator row.
                Row(
                    Modifier.fillMaxWidth()
                        .padding(start = Spacing.sm, end = Spacing.sm, bottom = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AmountField(
                        value = item.price,
                        placeholder = if (item.byWeight) {
                            stringResource(R.string.calc_price_per, calc.weightUnit)
                        } else {
                            stringResource(R.string.calc_price)
                        },
                        prefix = money.symbol,
                        suffix = "",
                        onCommit = onPrice,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    if (item.byWeight) {
                        AmountField(
                            value = item.buyQty,
                            placeholder = stringResource(R.string.calc_weight),
                            prefix = "",
                            suffix = calc.weightUnit,
                            maxDecimals = 3,
                            onCommit = { onQty(it ?: 0.0) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        QtyStepper(
                            qty = ShoppingMath.effectiveQty(item),
                            onChange = onQty,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.width(Spacing.sm))
                    FilledTonalButton(
                        onClick = { onByWeight(!item.byWeight) },
                        contentPadding = PaddingValues(horizontal = Spacing.sm),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(44.dp).widthIn(min = 52.dp),
                    ) {
                        Text(
                            if (item.byWeight) calc.weightUnit else stringResource(R.string.calc_qty),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

/** "2 × R15,00 = R30,00" or "1,25 kg × R80,00/kg = R100,00". */
private fun lineDetails(item: ShoppingItemEntity, weightUnit: String, money: MoneyFormat): String {
    val qty = ShoppingMath.effectiveQty(item)
    val price = item.price ?: 0.0
    val total = money.format(price * qty)
    return if (item.byWeight) {
        "${ShoppingMath.plain(qty, 3)} $weightUnit × ${money.format(price)}/$weightUnit = $total"
    } else {
        "${ShoppingMath.plain(qty)} × ${money.format(price)} = $total"
    }
}

@Composable
private fun ShoppingRowMenu(
    checked: Boolean,
    onAlreadyHome: () -> Unit,
    onMarkDone: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuOpen = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.shopping_actions))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (!checked) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.shopping_already_home)) },
                    leadingIcon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                    onClick = { menuOpen = false; onAlreadyHome() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.shopping_nf_adapt)) },
                    leadingIcon = { Icon(Icons.Outlined.Check, contentDescription = null) },
                    onClick = { menuOpen = false; onMarkDone() },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shopping_delete)) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                onClick = { menuOpen = false; onDelete() },
            )
        }
    }
}

/**
 * Compact number input for price / weight. Edits stay local while typing and are written
 * once — when the field loses focus, on the keyboard's Done, or when the row goes away
 * (e.g. the line was ticked) — so typing "12,50" is one change, not five synced edits.
 */
@Composable
private fun AmountField(
    value: Double?,
    placeholder: String,
    prefix: String,
    suffix: String,
    onCommit: (Double?) -> Unit,
    modifier: Modifier = Modifier,
    maxDecimals: Int = 2,
) {
    fun show(v: Double?) = v?.let { ShoppingMath.plain(it, maxDecimals) } ?: ""
    var text by remember { mutableStateOf(show(value)) }
    var focused by remember { mutableStateOf(false) }
    // Follow changes from elsewhere (sync, undo) unless the user is typing here.
    LaunchedEffect(value) { if (!focused) text = show(value) }
    val focusManager = LocalFocusManager.current
    val latestText by rememberUpdatedState(text)
    val latestFocused by rememberUpdatedState(focused)
    val latestCommit by rememberUpdatedState(onCommit)
    DisposableEffect(Unit) {
        onDispose { if (latestFocused) latestCommit(ShoppingMath.parseAmount(latestText)) }
    }
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.height(44.dp),
    ) {
        Row(Modifier.padding(horizontal = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            if (prefix.isNotEmpty()) {
                Text(prefix, style = textStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(2.dp))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) {
                    Text(
                        placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = { new -> text = new.filter { it.isDigit() || it == '.' || it == ',' } },
                    singleLine = true,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { state ->
                        if (focused && !state.isFocused) onCommit(ShoppingMath.parseAmount(text))
                        focused = state.isFocused
                    },
                )
            }
            if (suffix.isNotEmpty()) {
                Spacer(Modifier.width(2.dp))
                Text(suffix, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** − Qty n + — the calculator's piece counter (never below one). */
@Composable
private fun QtyStepper(qty: Double, onChange: (Double) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.height(44.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange(qty - 1) }, enabled = qty > 1, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Remove, contentDescription = stringResource(R.string.calc_qty_less))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.calc_qty),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(ShoppingMath.plain(qty), style = MaterialTheme.typography.titleSmall)
            }
            IconButton(onClick = { onChange(qty + 1) }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.calc_qty_more))
            }
        }
    }
}

/** Total up top, then subtotal · tax · remaining budget, then what's already in the trolley. */
@Composable
private fun CalculatorSummary(
    totals: ShoppingMath.Totals,
    money: MoneyFormat,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.padding(bottom = Spacing.sm),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(start = Spacing.md, end = Spacing.xs, top = Spacing.sm, bottom = Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.calc_total), style = MaterialTheme.typography.labelSmall)
                    Text(
                        money.format(totals.total),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = onSettings) {
                    Icon(Icons.Outlined.Tune, contentDescription = stringResource(R.string.calc_settings))
                }
            }
            Row(Modifier.fillMaxWidth().padding(end = Spacing.sm, top = Spacing.xs)) {
                SummaryMetric(stringResource(R.string.calc_subtotal), money.format(totals.subtotal), Modifier.weight(1f))
                SummaryMetric(stringResource(R.string.calc_tax), money.format(totals.tax), Modifier.weight(1f))
                val remaining = totals.remaining
                SummaryMetric(
                    stringResource(R.string.calc_remaining),
                    remaining?.let { money.format(it) } ?: "--",
                    Modifier.weight(1f),
                    valueColor = if (remaining != null && remaining < 0) MaterialTheme.colorScheme.error else null,
                )
            }
            Text(
                stringResource(R.string.calc_in_cart, money.format(totals.inCart), totals.inCartCount, totals.itemCount),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = Spacing.xs),
            )
            if (totals.unpricedCount > 0) {
                Text(
                    stringResource(R.string.calc_unpriced, totals.unpricedCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color? = null,
) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            color = valueColor ?: MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CalculatorSettingsDialog(
    current: ShoppingListViewModel.CalculatorSettings,
    onDismiss: () -> Unit,
    onSave: (budget: Double, taxRate: Double, symbol: String, weightUnit: String) -> Unit,
) {
    var budget by remember { mutableStateOf(if (current.budget > 0) ShoppingMath.plain(current.budget) else "") }
    var tax by remember { mutableStateOf(if (current.taxRate > 0) ShoppingMath.plain(current.taxRate, 3) else "") }
    var symbol by remember { mutableStateOf(current.symbol) }
    var unit by remember { mutableStateOf(current.weightUnit) }
    val decimal = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.calc_settings)) },
        text = {
            Column {
                OutlinedTextField(
                    value = budget,
                    onValueChange = { budget = it },
                    label = { Text(stringResource(R.string.calc_budget)) },
                    singleLine = true,
                    keyboardOptions = decimal,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tax,
                    onValueChange = { tax = it },
                    label = { Text(stringResource(R.string.calc_tax_rate)) },
                    singleLine = true,
                    keyboardOptions = decimal,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it.take(4) },
                    label = { Text(stringResource(R.string.calc_currency)) },
                    placeholder = { Text(MoneyFormat("").symbol) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it.take(6) },
                    label = { Text(stringResource(R.string.calc_weight_unit)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    ShoppingMath.parseAmount(budget) ?: 0.0,
                    ShoppingMath.parseAmount(tax) ?: 0.0,
                    symbol,
                    unit,
                )
            }) { Text(stringResource(R.string.calc_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.calc_cancel)) }
        },
    )
}
