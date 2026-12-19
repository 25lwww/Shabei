package io.mnemo.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightScheme = lightColorScheme(
    primary = LightPrimary, onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer, onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary, secondaryContainer = LightSecondaryContainer,
    tertiary = LightTertiary, tertiaryContainer = LightTertiaryContainer,
    background = LightBackground, onBackground = LightOnBackground,
    surface = LightSurface, onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant, onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
)

private val DarkScheme = darkColorScheme(
    primary = DarkPrimary, onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer, onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary, secondaryContainer = DarkSecondaryContainer,
    tertiary = DarkTertiary, tertiaryContainer = DarkTertiaryContainer,
    background = DarkBackground, onBackground = DarkOnBackground,
    surface = DarkSurface, onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant, onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
)

/** 主题色槽覆盖不到的语义色。 */
data class MnemoExtraColors(
    val coin: Color,
    val coinDim: Color,
    val streakFlame: Color,
)

private val LightExtras = MnemoExtraColors(coin = CoinGold, coinDim = CoinGoldDim, streakFlame = Color(0xFFD9662B))
private val DarkExtras = MnemoExtraColors(coin = CoinGold, coinDim = CoinGoldDim, streakFlame = Color(0xFFFFA07A))

val LocalMnemoExtras = staticCompositionLocalOf { LightExtras }

/** 当前是否深色，WebView 渲染页要跟着换配色。 */
val LocalMnemoDark = staticCompositionLocalOf { false }

@Composable
fun MnemoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // dynamicXxxColorScheme 会重算整套色调，不缓存就会在每次重组里重跑一遍
    val scheme = remember(darkTheme, dynamicColor, context) {
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            darkTheme -> DarkScheme
            else -> LightScheme
        }
    }
    CompositionLocalProvider(
        LocalMnemoExtras provides if (darkTheme) DarkExtras else LightExtras,
        LocalMnemoDark provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = MnemoTypography,
            shapes = MnemoShapes,
            content = content,
        )
    }
}
