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

import android.content.ClipDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import kotlinx.coroutines.launch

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
                budget = calc.budget,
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
            var trolleyOpen by rememberSaveable { mutableStateOf(true) }
            // Both sections draw the same calculator line; only the data differs.
            val rowContent: @Composable LazyItemScope.(ShoppingRowUi) -> Unit = { row ->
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
                    items(list, key = { it.item.id }) { rowContent(it) }
                }
                if (cartRows.isNotEmpty()) {
                    item(key = "h_in_cart") {
                        TrolleyHeader(
                            count = cartRows.size,
                            total = money.format(totals.inCart),
                            expanded = trolleyOpen,
                            onToggle = { trolleyOpen = !trolleyOpen },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (trolleyOpen) {
                        items(cartRows, key = { it.item.id }) { rowContent(it) }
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
