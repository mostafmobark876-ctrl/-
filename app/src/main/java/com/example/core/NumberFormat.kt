package com.example.core

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

private val usSymbols = DecimalFormatSymbols(Locale.US)

private val fmtWhole = DecimalFormat("#,##0", usSymbols)
private val fmt2 = DecimalFormat("#,##0.00", usSymbols)
private val fmt4 = DecimalFormat("#,##0.0000", usSymbols)
private val fmt6 = DecimalFormat("#,##0.000000", usSymbols)
private val fmtPct = DecimalFormat("0.00", usSymbols)
private val fmtQty = DecimalFormat("#,##0.####", usSymbols)

/**
 * Formats a USD price with appropriate decimal precision wrapped in LTR isolate markers
 * so prices never scramble inside RTL Arabic layouts.
 */
fun formatPrice(value: Double): String {
    val absVal = abs(value)
    val core = when {
        absVal >= 1000.0 -> fmt2.format(value)
        absVal >= 1.0 -> fmt2.format(value)
        absVal >= 0.01 -> fmt4.format(value)
        else -> fmt6.format(value)
    }
    val sign = if (value < 0) "-" else ""
    return "\u2066$sign$${core.removePrefix("-")}\u2069"
}

fun formatUsd(value: Double): String {
    val sign = if (value < 0) "-" else ""
    return "\u2066$sign$${fmt2.format(abs(value))}\u2069"
}

fun formatSignedUsd(value: Double): String {
    val sign = when {
        value > 0 -> "+"
        value < 0 -> "-"
        else -> ""
    }
    return "\u2066$sign$${fmt2.format(abs(value))}\u2069"
}

fun formatSignedPct(value: Double): String {
    val sign = when {
        value > 0 -> "+"
        value < 0 -> "-"
        else -> ""
    }
    return "\u2066$sign${fmtPct.format(abs(value))}%\u2069"
}

fun formatPct(value: Double): String = "\u2066${fmtPct.format(value)}%\u2069"

fun formatQty(value: Double): String = "\u2066${fmtQty.format(value)}\u2069"

fun formatRatio(ratio: Double): String = "\u20661:${DecimalFormat("0.0", usSymbols).format(ratio)}\u2069"

fun formatCompactUsd(value: Double): String {
    val formatted = when {
        value >= 1_000_000_000_000.0 -> "${fmt2.format(value / 1_000_000_000_000.0)}T"
        value >= 1_000_000_000.0 -> "${fmt2.format(value / 1_000_000_000.0)}B"
        value >= 1_000_000.0 -> "${fmt2.format(value / 1_000_000.0)}M"
        value >= 1_000.0 -> fmtWhole.format(value)
        else -> fmt2.format(value)
    }
    return "\u2066$$formatted\u2069"
}
