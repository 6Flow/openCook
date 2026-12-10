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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.food.opencook.R
import com.food.opencook.data.local.entity.ShoppingItemEntity
import com.food.opencook.ui.theme.Spacing
import com.food.opencook.util.MoneyFormat
import com.food.opencook.util.Numbers
import com.food.opencook.util.ShoppingMath

// The shopping-calculator side of the list (ported from Shopping List Calculator), drawn in
// the app's warm Material 3 look: a terracotta→gold total card up top, white line cards with
// round checks, pill-shaped price / count / mode controls, and a collapsible trolley.

/** Fixed height for every control in a line's calculator row, so they line up as one strip. */
private val ControlHeight = 44.dp

// ---- Total card -------------------------------------------------------------------------

/** Total up front, a budget bar, subtotal · tax · left, and what's already in the trolley. */
@Composable
internal fun CalculatorSummary(
    totals: ShoppingMath.Totals,
    budget: Double,
    money: MoneyFormat,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val onCard = scheme.onPrimary
    val gradient = Brush.linearGradient(listOf(scheme.primary, scheme.tertiary))
    Box(
        modifier
            .padding(bottom = Spacing.sm)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(gradient),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.sm, top = Spacing.md, bottom = Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.calc_total),
                        style = MaterialTheme.typography.labelLarge,
                        color = onCard.copy(alpha = 0.85f),
                    )
                    RollingText(
                        text = money.format(totals.total),
                        style = MaterialTheme.typography.headlineLarge,
                        color = onCard,
                        bold = true,
                    )
                }
                IconButton(onClick = onSettings) {
                    Icon(Icons.Outlined.Tune, contentDescription = stringResource(R.string.calc_settings), tint = onCard)
                }
            }

            if (budget > 0) {
                val used by animateFloatAsState(
                    targetValue = (totals.total / budget).toFloat().coerceIn(0f, 1f),
                    label = "budgetUsed",
                )
                val over = (totals.remaining ?: 0.0) < 0
                LinearProgressIndicator(
                    progress = { used },
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm, end = Spacing.sm).height(8.dp),
                    color = if (over) scheme.errorContainer else onCard,
                    trackColor = onCard.copy(alpha = 0.25f),
                    strokeCap = StrokeCap.Round,
                )
            }

            Row(
                Modifier.fillMaxWidth().padding(top = Spacing.sm, end = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                SummaryPill(stringResource(R.string.calc_subtotal), money.format(totals.subtotal), Modifier.weight(1f))
                SummaryPill(stringResource(R.string.calc_tax), money.format(totals.tax), Modifier.weight(1f))
                val remaining = totals.remaining
                SummaryPill(
                    stringResource(R.string.calc_remaining),
                    remaining?.let { money.format(it) } ?: "--",
                    Modifier.weight(1f),
                    alert = remaining != null && remaining < 0,
                )
            }

            Row(Modifier.padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.ShoppingCart,
                    contentDescription = null,
                    tint = onCard,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    stringResource(R.string.calc_in_cart, money.format(totals.inCart), totals.inCartCount, totals.itemCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = onCard,
                    modifier = Modifier.padding(start = Spacing.xs),
                )
            }
            if (totals.unpricedCount > 0) {
                Text(
                    stringResource(R.string.calc_unpriced, totals.unpricedCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = onCard.copy(alpha = 0.75f),
                )
            }
        }
    }
}

@Composable
private fun SummaryPill(label: String, value: String, modifier: Modifier = Modifier, alert: Boolean = false) {
    val onCard = MaterialTheme.colorScheme.onPrimary
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (alert) MaterialTheme.colorScheme.errorContainer else onCard.copy(alpha = 0.16f),
        contentColor = if (alert) MaterialTheme.colorScheme.onErrorContainer else onCard,
    ) {
        Column(Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)) {
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Numbers roll up/down into place when they change — the total feels alive while you shop. */
@Composable
private fun RollingText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
        },
        label = "rollingText",
        modifier = modifier,
    ) { value ->
        Text(
            value,
            style = style,
            color = color,
            fontWeight = if (bold) FontWeight.Bold else null,
            maxLines = 1,
        )
    }
}

// ---- Trolley section header ---------------------------------------------------------------

/** "In trolley · 3 · R123,45" with a chevron; tap to fold the ticked lines away. */
@Composable
internal fun TrolleyHeader(
    count: Int,
    total: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = Spacing.md, bottom = Spacing.xs)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onToggle)
            .padding(vertical = Spacing.xs, horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(28.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.ShoppingCart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Text(
            stringResource(R.string.calc_in_cart_section),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(start = Spacing.sm),
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(start = Spacing.sm),
        ) {
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(total, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
        Icon(
            if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(start = Spacing.xs),
        )
    }
}

// ---- One line on the list -----------------------------------------------------------------

// Block-based dragAndDropSource is deprecated but is the only variant that triggers on a
// real long-press (the plain-drag overloads fight the LazyColumn scroll) — same reasoning
// as the meal planner's PlannedRow.
//
// No swipe on this list: a stray swipe while scrolling used to throw lines away.
// Remove / "already at home" live in the ⋮ menu (Remove keeps its Undo snackbar).
@Suppress("DEPRECATION")
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ShoppingRow(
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
    val scheme = MaterialTheme.colorScheme
    // Captured here because the drag-shadow lambda below runs in DrawScope (no theme access).
    val shadowColor = scheme.surfaceContainerHighest
    val line = ShoppingMath.lineTotal(item)
    val container by animateColorAsState(
        if (item.checked) scheme.surfaceContainer else scheme.surfaceContainerLowest,
        label = "rowContainer",
    )
    Card(
        modifier.fillMaxWidth().padding(vertical = Spacing.xs),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = container),
        border = if (item.checked) null else BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth()
                    // ONE detector for both gestures (a separate .clickable would swallow the
                    // long-press): tap toggles the check, long-press lifts the line as a drag
                    // source — dropping it on another aisle teaches the categorization.
                    .dragAndDropSource(
                        drawDragDecoration = {
                            drawRoundRect(color = shadowColor, cornerRadius = CornerRadius(20.dp.toPx()))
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
                    .padding(start = Spacing.md, top = Spacing.sm, bottom = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundCheck(checked = item.checked, onToggle = onToggle)
                Column(Modifier.weight(1f).padding(start = Spacing.md)) {
                    Text(
                        text = Numbers.displayIngredient(item.quantity, item.unit, item.text),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (item.checked) FontWeight.Normal else FontWeight.SemiBold,
                        textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                        color = if (item.checked) scheme.outline else scheme.onSurface,
                    )
                    if (item.checked && line != null) {
                        // Compact "in the trolley" summary, as in the calculator app.
                        Text(
                            text = lineDetails(item, calc.weightUnit, money),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    } else if (row.recipeNames.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.shopping_needed_for, row.recipeNames.joinToString(", ")),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (line != null && !item.checked) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.primaryContainer,
                        modifier = Modifier.padding(start = Spacing.xs),
                    ) {
                        RollingText(
                            text = money.format(line),
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onPrimaryContainer,
                            bold = true,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                ShoppingRowMenu(item.checked, onAlreadyHome, onMarkDone, onDelete)
            }
            if (!item.checked) {
                // Price · how many (stepper) or weight · mode switch — the calculator row.
                Row(
                    Modifier.fillMaxWidth().padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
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
                    ModeToggle(
                        byWeight = item.byWeight,
                        qtyLabel = stringResource(R.string.calc_qty),
                        weightLabel = calc.weightUnit,
                        onChange = onByWeight,
                    )
                }
            }
        }
    }
}

/** A round check: an empty ring when open, a filled herb-green disc with a tick when bought. */
@Composable
private fun RoundCheck(checked: Boolean, onToggle: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (checked) scheme.secondary else Color.Transparent, label = "checkFill")
    val ring by animateColorAsState(if (checked) scheme.secondary else scheme.outline, label = "checkRing")
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(fill)
            .border(2.dp, ring, CircleShape)
            .clickable { onToggle(!checked) },
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.onSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

/** Two-segment pill: "Qty" (per piece) or the weight unit (priced by weight). */
@Composable
private fun ModeToggle(byWeight: Boolean, qtyLabel: String, weightLabel: String, onChange: (Boolean) -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.height(ControlHeight),
    ) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            ModeSegment(qtyLabel, selected = !byWeight) { onChange(false) }
            ModeSegment(weightLabel, selected = byWeight) { onChange(true) }
        }
    }
}

@Composable
private fun ModeSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) scheme.primary else Color.Transparent, label = "segmentBg")
    val fg by animateColorAsState(if (selected) scheme.onPrimary else scheme.onSurfaceVariant, label = "segmentFg")
    Box(
        Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = !selected, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .widthIn(min = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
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
            Icon(
                Icons.Outlined.MoreVert,
                contentDescription = stringResource(R.string.shopping_actions),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
    val scheme = MaterialTheme.colorScheme
    val ring by animateColorAsState(if (focused) scheme.primary else Color.Transparent, label = "fieldRing")
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface, fontWeight = FontWeight.Medium)
    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainer,
        border = BorderStroke(1.5.dp, ring),
        modifier = modifier.height(ControlHeight),
    ) {
        Row(Modifier.padding(horizontal = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            if (prefix.isNotEmpty()) {
                Text(prefix, style = textStyle, color = scheme.onSurfaceVariant)
                Spacer(Modifier.width(2.dp))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) {
                    Text(
                        placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = { new -> text = new.filter { it.isDigit() || it == '.' || it == ',' } },
                    singleLine = true,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(scheme.primary),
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
                Text(suffix, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** ( − ) 2 ( + ) — the calculator's piece counter (never below one). */
@Composable
private fun QtyStepper(qty: Double, onChange: (Double) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = scheme.surfaceContainer, modifier = modifier.height(ControlHeight)) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            StepButton(
                icon = { Icon(Icons.Outlined.Remove, contentDescription = stringResource(R.string.calc_qty_less), modifier = Modifier.size(18.dp)) },
                enabled = qty > 1,
                onClick = { onChange(qty - 1) },
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                RollingText(
                    text = ShoppingMath.plain(qty),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    bold = true,
                )
            }
            StepButton(
                icon = { Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.calc_qty_more), modifier = Modifier.size(18.dp)) },
                enabled = true,
                onClick = { onChange(qty + 1) },
            )
        }
    }
}

@Composable
private fun StepButton(icon: @Composable () -> Unit, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (enabled) scheme.primaryContainer else Color.Transparent,
        contentColor = if (enabled) scheme.onPrimaryContainer else scheme.outline,
        modifier = Modifier.size(36.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) { icon() }
    }
}

// ---- Settings dialog ----------------------------------------------------------------------

@Composable
internal fun CalculatorSettingsDialog(
    current: ShoppingListViewModel.CalculatorSettings,
    onDismiss: () -> Unit,
    onSave: (budget: Double, taxRate: Double, symbol: String, weightUnit: String) -> Unit,
) {
    var budget by remember { mutableStateOf(if (current.budget > 0) ShoppingMath.plain(current.budget) else "") }
    var tax by remember { mutableStateOf(if (current.taxRate > 0) ShoppingMath.plain(current.taxRate, 3) else "") }
    var symbol by remember { mutableStateOf(current.symbol) }
    var unit by remember { mutableStateOf(current.weightUnit) }
    val decimal = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val fieldShape = MaterialTheme.shapes.medium
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
        title = { Text(stringResource(R.string.calc_settings)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = budget,
                    onValueChange = { budget = it },
                    label = { Text(stringResource(R.string.calc_budget)) },
                    singleLine = true,
                    shape = fieldShape,
                    keyboardOptions = decimal,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tax,
                    onValueChange = { tax = it },
                    label = { Text(stringResource(R.string.calc_tax_rate)) },
                    singleLine = true,
                    shape = fieldShape,
                    keyboardOptions = decimal,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(
                        value = symbol,
                        onValueChange = { symbol = it.take(4) },
                        label = { Text(stringResource(R.string.calc_currency)) },
                        placeholder = { Text(MoneyFormat("").symbol) },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it.take(6) },
                        label = { Text(stringResource(R.string.calc_weight_unit)) },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier.weight(1f),
                    )
                }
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
