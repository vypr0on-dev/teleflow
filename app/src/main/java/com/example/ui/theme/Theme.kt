package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class TeleFlowExtendedColors(
    val outgoingBubble: Color,
    val onOutgoingBubble: Color,
    val incomingBubble: Color,
    val onIncomingBubble: Color,
    val onlineDot: Color,
    val mutedBadge: Color,
    val verifiedBadge: Color,
    val readCheck: Color,
    val chatDatePill: Color,
    val chatWallpaperOverlay: Color,
    val isDark: Boolean,
)

private val LightExtendedColors = TeleFlowExtendedColors(
    outgoingBubble = LightOutgoingBubble,
    onOutgoingBubble = LightOnOutgoingBubble,
    incomingBubble = LightIncomingBubble,
    onIncomingBubble = LightOnIncomingBubble,
    onlineDot = OnlineGreen,
    mutedBadge = UnreadMutedGray,
    verifiedBadge = VerifiedBlue,
    readCheck = Cerulean500,
    chatDatePill = Color(0x991E364E),
    chatWallpaperOverlay = Color(0xE8EAF2F9),
    isDark = false,
)

private val DarkExtendedColors = TeleFlowExtendedColors(
    outgoingBubble = DarkOutgoingBubble,
    onOutgoingBubble = DarkOnOutgoingBubble,
    incomingBubble = DarkIncomingBubble,
    onIncomingBubble = DarkOnIncomingBubble,
    onlineDot = OnlineGreen,
    mutedBadge = Color(0xFF475C70),
    verifiedBadge = Cerulean300,
    readCheck = Cerulean300,
    chatDatePill = Color(0x9917212B),
    chatWallpaperOverlay = Color(0xA60E1621),
    isDark = true,
)

val LocalTeleFlowColors = staticCompositionLocalOf { LightExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = Cerulean300,
    onPrimary = Color(0xFF06253F),
    primaryContainer = Cerulean900,
    onPrimaryContainer = Cerulean200,
    secondary = Color(0xFF8AB4D8),
    onSecondary = Color(0xFF0C2236),
    secondaryContainer = DarkSurfaceContainerHigh,
    onSecondaryContainer = DarkOnSurface,
    tertiary = OnlineGreen,
    onTertiary = Color(0xFF042912),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0B121B),
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF2D3C4B),
    outline = DarkOutline,
    outlineVariant = Color(0xFF1F2D3B),
    error = DangerRedDark,
    onError = Color(0xFF3E0A0D),
)

private val LightColorScheme = lightColorScheme(
    primary = Cerulean500,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EEFF),
    onPrimaryContainer = Cerulean900,
    secondary = Color(0xFF4C6E8A),
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceContainerHigh,
    onSecondaryContainer = LightOnSurface,
    tertiary = Color(0xFF18B85B),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = Color(0xFFEDF3F8),
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFFD4E2EE),
    outline = LightOutline,
    outlineVariant = Color(0xFFE1E9F1),
    error = DangerRed,
    onError = Color.White,
)

private val TeleFlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TeleFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalTeleFlowColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TeleFlowTypography,
            shapes = TeleFlowShapes,
            content = content,
        )
    }
}
