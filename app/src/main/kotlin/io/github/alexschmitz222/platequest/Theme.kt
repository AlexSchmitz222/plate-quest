// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

enum class ThemeMode(val key: String) {
    SYSTEM("system"), LIGHT("light"), DARK("dark");

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/** Palette derived from the logo colour #2190A4. */
private val LightColors = lightColorScheme(
    primary = Color(0xFF006780), onPrimary = Color.White,
    primaryContainer = Color(0xFFB8EAFF), onPrimaryContainer = Color(0xFF001F29),
    secondary = Color(0xFF4C616B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFE6F1), onSecondaryContainer = Color(0xFF081E27),
    tertiary = Color(0xFF5C5B7D), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE2DFFF), onTertiaryContainer = Color(0xFF191836),
    background = Color(0xFFF6FAFD), onBackground = Color(0xFF171C1F),
    surface = Color(0xFFF6FAFD), onSurface = Color(0xFF171C1F),
    surfaceVariant = Color(0xFFDCE4E9), onSurfaceVariant = Color(0xFF40484C),
    outline = Color(0xFF70787D), outlineVariant = Color(0xFFC0C8CD),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF0F4F8),
    surfaceContainer = Color(0xFFEAEEF2), surfaceContainerHigh = Color(0xFFE4E9EC),
    surfaceContainerHighest = Color(0xFFDFE3E7),
    inverseSurface = Color(0xFF2C3134), inverseOnSurface = Color(0xFFEDF1F5), inversePrimary = Color(0xFF5FD4FD),
    error = Color(0xFFBA1A1A), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5FD4FD), onPrimary = Color(0xFF003545),
    primaryContainer = Color(0xFF004D62), onPrimaryContainer = Color(0xFFB8EAFF),
    secondary = Color(0xFFB3CAD5), onSecondary = Color(0xFF1E333C),
    secondaryContainer = Color(0xFF344A53), onSecondaryContainer = Color(0xFFCFE6F1),
    tertiary = Color(0xFFC4C2EA), onTertiary = Color(0xFF2D2D4D),
    tertiaryContainer = Color(0xFF444364), onTertiaryContainer = Color(0xFFE2DFFF),
    background = Color(0xFF0F1417), onBackground = Color(0xFFDEE3E7),
    surface = Color(0xFF0F1417), onSurface = Color(0xFFDEE3E7),
    surfaceVariant = Color(0xFF40484C), onSurfaceVariant = Color(0xFFC0C8CD),
    outline = Color(0xFF8A9296), outlineVariant = Color(0xFF40484C),
    surfaceContainerLowest = Color(0xFF0A0F12), surfaceContainerLow = Color(0xFF171C1F),
    surfaceContainer = Color(0xFF1B2023), surfaceContainerHigh = Color(0xFF252B2E),
    surfaceContainerHighest = Color(0xFF303539),
    inverseSurface = Color(0xFFDEE3E7), inverseOnSurface = Color(0xFF2C3134), inversePrimary = Color(0xFF006780),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
)

private val RoundedShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Light, dark or system theme; with [dynamic] the wallpaper colours on Android 12 and newer. */
@Composable
fun PlateQuestTheme(mode: ThemeMode, dynamic: Boolean, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colors = when {
        dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    // enableEdgeToEdge() goes by the system's theme; the clock must be readable on the theme chosen in the app.
    val view = androidx.compose.ui.platform.LocalView.current
    val window = androidx.activity.compose.LocalActivity.current?.window
    if (window != null) androidx.compose.runtime.SideEffect {
        androidx.core.view.WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = colors, shapes = RoundedShapes, typography = HyphenatedTypography, content = content)
}

/**
 * Long German words (Baden-Württemberg, Fahranfängerin) must break at a syllable, not after any letter,
 * when the font is large; the system's hyphenation does that for the app's language.
 */
private val HyphenatedTypography = androidx.compose.material3.Typography().run {
    fun androidx.compose.ui.text.TextStyle.hyphenated() = copy(
        hyphens = androidx.compose.ui.text.style.Hyphens.Auto,
        lineBreak = androidx.compose.ui.text.style.LineBreak.Paragraph,
    )
    copy(
        displayLarge = displayLarge.hyphenated(), displayMedium = displayMedium.hyphenated(), displaySmall = displaySmall.hyphenated(),
        headlineLarge = headlineLarge.hyphenated(), headlineMedium = headlineMedium.hyphenated(), headlineSmall = headlineSmall.hyphenated(),
        titleLarge = titleLarge.hyphenated(), titleMedium = titleMedium.hyphenated(), titleSmall = titleSmall.hyphenated(),
        bodyLarge = bodyLarge.hyphenated(), bodyMedium = bodyMedium.hyphenated(), bodySmall = bodySmall.hyphenated(),
        labelLarge = labelLarge.hyphenated(), labelMedium = labelMedium.hyphenated(), labelSmall = labelSmall.hyphenated(),
    )
}

/** The few distances of the app: between items in a group, between groups, and the outer margin of a page. */
/** Window widths from which the layout switches to two panes (medium and expanded width classes). */
val WideWidth = 600.dp
val ExpandedWidth = 840.dp

/** The small map at the end of a list row, and the room the code badge on its left takes at most. */
/** The inside of a code badge: a little wider than high, like the letters stamped on a plate. */
object BadgeInset {
    val horizontal = 10.dp
    val vertical = 8.dp
    val verticalLarge = 14.dp
}

val ThumbSize = 56.dp
val BadgeRoom = 64.dp

/** The small symbol inside a button or chip (next to its text). */
val SmallIcon = 18.dp

/** The road of the rank page ([RankRoad]): the height of a stop and what is drawn there, measured from the top of its row. */
internal object RankSizes {
    val road = 64.dp
    /** A stop without the vehicle, the one it stands at, and the goal, where the road ends. */
    val stop = 72.dp
    val stage = 176.dp
    val goal = 116.dp
    val dotAt = 17.dp
    val vehicleAt = 67.dp
    val finishAt = 43.dp
    /** Radius of a stop that was reached (it can be tapped) and of one that was not. */
    val reached = 12.dp
    val open = 9.dp
    val line = 4.dp
    val band = 34.dp
    val stripe = 3.dp
    val stripes = 36.dp
    val fade = 40.dp
    val finishCell = 8.dp
}

/** The picture in the guide [HowTo]: a small app with a hand in it. */
internal object HowToSizes {
    val width = 400.dp
    val height = 400.dp
    /** How far the picture is made smaller to be seen whole; below that the page scrolls instead. */
    const val SMALLEST = 0.6f
    val border = 2.dp
    val hand = 56.dp
    /** How much larger the hand behind the hand is on each side, and the ring around a tap. */
    val outline = 3.dp
    val ring = 28.dp
}

/** A window lower than this (a phone held sideways) has no room for a header, dots and buttons below each other. */
internal val LowWindow = 480.dp

/** The dots of the steps: [now] is how wide the one of the current step is. */
internal object StepDotSizes {
    val dot = 8.dp
    val now = 24.dp
}

object Spacing {
    val tiny = 4.dp
    val small = 8.dp
    val medium = 16.dp
    val large = 24.dp
}
