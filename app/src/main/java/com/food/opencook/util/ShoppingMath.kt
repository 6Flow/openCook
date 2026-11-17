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

package com.food.opencook.util

import com.food.opencook.data.local.entity.ShoppingItemEntity
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * The shopping-calculator arithmetic (ported from Shopping List Calculator): every line is
 * price × how many (or price per kg × weight), the trip total adds sales tax on top, and the
 * budget shows what is left.
 */
object ShoppingMath {

    /** Pieces bought, or the weight in weight mode. A weight is 0 until it is entered. */
    fun effectiveQty(item: ShoppingItemEntity): Double =
        item.buyQty ?: if (item.byWeight) 0.0 else 1.0

    /** Null when the line has no price yet (it then doesn't count towards the totals). */
    fun lineTotal(item: ShoppingItemEntity): Double? =
        item.price?.let { it * effectiveQty(item) }

    data class Totals(
        val subtotal: Double = 0.0,
        val tax: Double = 0.0,
        val total: Double = 0.0,
        /** What is already ticked off (in the trolley), tax included. */
        val inCart: Double = 0.0,
        /** Budget − total; null when no budget is set. */
        val remaining: Double? = null,
        val itemCount: Int = 0,
        val inCartCount: Int = 0,
        val unpricedCount: Int = 0,
    )

    fun totals(items: List<ShoppingItemEntity>, taxRate: Double, budget: Double): Totals {
        var subtotal = 0.0
        var cart = 0.0
        var unpriced = 0
        for (item in items) {
            val line = lineTotal(item)
            if (line == null) { unpriced++; continue }
            subtotal += line
            if (item.checked) cart += line
        }
        val factor = 1.0 + taxRate / 100.0
        val total = subtotal * factor
        return Totals(
            subtotal = subtotal,
            tax = total - subtotal,
            total = total,
            inCart = cart * factor,
            remaining = if (budget > 0) budget - total else null,
            itemCount = items.size,
            inCartCount = items.count { it.checked },
            unpricedCount = unpriced,
        )
    }

    /** "1,5" and "1.5" both mean one and a half; "1.234,56" / "1,234.56" both work too. */
    fun parseAmount(raw: String): Double? {
        var s = raw.filter { it.isDigit() || it == '.' || it == ',' }
        if (s.isEmpty()) return null
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        s = when {
            lastDot >= 0 && lastComma >= 0 ->
                if (lastComma > lastDot) s.replace(".", "").replace(',', '.') else s.replace(",", "")
            lastComma >= 0 -> s.replace(',', '.')
            else -> s
        }
        // More than one dot left ("1.2.3") is a typo — keep the first as the decimal point.
        val first = s.indexOf('.')
        if (first >= 0) s = s.substring(0, first + 1) + s.substring(first + 1).replace(".", "")
        return s.toDoubleOrNull()
    }

    /** Plain number for an input field: no symbol, no grouping, at most [maxDecimals] places. */
    fun plain(value: Double, maxDecimals: Int = 2): String {
        val df = DecimalFormat("0." + "#".repeat(maxDecimals), DecimalFormatSymbols.getInstance(Locale.ROOT))
        return df.format(value)
    }
}

/** Formats money with the user's chosen symbol, or the device locale's currency when none. */
class MoneyFormat(symbol: String) {
    private val locale = Locale.getDefault()
    private val custom = symbol.trim()
    private val number = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    private val localeSymbol: String = runCatching { Currency.getInstance(locale).getSymbol(locale) }
        .getOrNull().orEmpty()

    val symbol: String get() = custom.ifEmpty { localeSymbol }

    fun format(amount: Double): String {
        val sign = if (amount < 0) "-" else ""
        return sign + symbol + number.format(kotlin.math.abs(amount))
    }
}
