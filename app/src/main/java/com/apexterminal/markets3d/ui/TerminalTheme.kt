package com.apexterminal.markets3d.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs

object TerminalColors {
    val Background = Color(0xFF05070B)
    val Surface = Color(0xFF0D1119)
    val SurfaceElevated = Color(0xFF131A26)
    val SurfaceGlass = Color(0xFF101827)
    val Border = Color(0xFF1E2D45)
    val BorderBright = Color(0xFF2B4163)

    val Amber = Color(0xFFFF9F0A)
    val AmberDim = Color(0x33FF9F0A)
    val Cyan = Color(0xFF00E5FF)
    val CyanDim = Color(0x2800E5FF)
    val Emerald = Color(0xFF00E676)
    val EmeraldDim = Color(0x2400E676)
    val Crimson = Color(0xFFFF3B5C)
    val CrimsonDim = Color(0x24FF3B5C)
    val Violet = Color(0xFFA855F7)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val ApexDarkScheme = darkColorScheme(
    primary = TerminalColors.Amber,
    onPrimary = Color.Black,
    secondary = TerminalColors.Cyan,
    onSecondary = Color.Black,
    tertiary = TerminalColors.Emerald,
    background = TerminalColors.Background,
    onBackground = TerminalColors.TextPrimary,
    surface = TerminalColors.Surface,
    onSurface = TerminalColors.TextPrimary,
    surfaceVariant = TerminalColors.SurfaceElevated,
    onSurfaceVariant = TerminalColors.TextSecondary,
    outline = TerminalColors.Border
)

val MonoTabular = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum"
)

@Composable
fun ApexTerminalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ApexDarkScheme,
        typography = Typography(
            titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, color = TerminalColors.TextPrimary),
            titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = TerminalColors.TextPrimary),
            bodyMedium = TextStyle(fontSize = 14.sp, color = TerminalColors.TextPrimary),
            bodySmall = TextStyle(fontSize = 12.sp, color = TerminalColors.TextSecondary),
            labelSmall = TextStyle(fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = TerminalColors.TextSecondary)
        ),
        content = content
    )
}

object Formatters {
    fun price(v: Double, isYield: Boolean = false, currency: String = ""): String {
        if (v.isNaN() || !v.isFinite()) return "--"
        if (isYield) return String.format(Locale.US, "%.3f%%", v)
        val a = abs(v)
        val formatted = when {
            a >= 10000.0 -> String.format(Locale.US, "%,.2f", v)
            a >= 100.0 -> String.format(Locale.US, "%,.2f", v)
            a >= 1.0 -> String.format(Locale.US, "%.2f", v)
            a >= 0.01 -> String.format(Locale.US, "%.4f", v)
            else -> String.format(Locale.US, "%.6f", v)
        }
        val prefix = when (currency.uppercase()) {
            "USD" -> "$"
            "EUR" -> "€"
            "GBP" -> "£"
            "JPY", "CNY" -> "¥"
            "KRW" -> "₩"
            "INR" -> "₹"
            else -> ""
        }
        return "$prefix$formatted"
    }

    fun rawPrice(v: Double, isYield: Boolean = false): String {
        if (v.isNaN() || !v.isFinite()) return "--"
        if (isYield) return String.format(Locale.US, "%.3f%%", v)
        val a = abs(v)
        return when {
            a >= 100.0 -> String.format(Locale.US, "%,.2f", v)
            a >= 1.0 -> String.format(Locale.US, "%.2f", v)
            else -> String.format(Locale.US, "%.4f", v)
        }
    }

    fun signedPct(v: Double): String {
        if (v.isNaN() || !v.isFinite()) return "--"
        return String.format(Locale.US, "%+.2f%%", v)
    }

    fun signedChange(v: Double): String {
        if (v.isNaN() || !v.isFinite()) return "--"
        val a = abs(v)
        return if (a >= 1.0) String.format(Locale.US, "%+,.2f", v) else String.format(Locale.US, "%+.4f", v)
    }

    fun compactVolume(v: Long): String {
        if (v <= 0L) return "--"
        return when {
            v >= 1_000_000_000L -> String.format(Locale.US, "%.2fB", v / 1e9)
            v >= 1_000_000L -> String.format(Locale.US, "%.2fM", v / 1e6)
            v >= 1_000L -> String.format(Locale.US, "%.1fK", v / 1e3)
            else -> v.toString()
        }
    }

    fun openExternalUrl(context: Context, url: String) {
        if (url.isBlank()) return
        try {
            val darkParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(0xFF0D1119.toInt())
                .build()
            val intent = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(darkParams)
                .setShowTitle(true)
                .build()
            intent.launchUrl(context, Uri.parse(url))
        } catch (_: Exception) {
            try {
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            } catch (_: Exception) {
            }
        }
    }
}
