package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkLedgerColorScheme = darkColorScheme(
    primary = Amber400,
    onPrimary = Slate950,
    primaryContainer = Amber950,
    onPrimaryContainer = Amber400,
    secondary = Cyan400,
    onSecondary = Slate950,
    secondaryContainer = Slate850,
    onSecondaryContainer = Cyan400,
    tertiary = Emerald400,
    onTertiary = Slate950,
    tertiaryContainer = Emerald950,
    onTertiaryContainer = Emerald400,
    error = Rose400,
    onError = Slate950,
    errorContainer = Rose950,
    onErrorContainer = Rose400,
    background = Slate900,
    onBackground = Slate100,
    surface = Slate800,
    onSurface = Slate100,
    surfaceVariant = Slate850,
    onSurfaceVariant = Slate300,
    outline = Slate700,
    outlineVariant = Slate800
)

private val LightLedgerColorScheme = lightColorScheme(
    primary = Amber700,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Amber950,
    secondary = Cyan600,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF083344),
    tertiary = Emerald700,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Emerald950,
    error = Rose700,
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Rose950,
    background = CreamSurface,
    onBackground = Slate900,
    surface = CreamCard,
    onSurface = Slate900,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Slate700,
    outline = SlateBorderLight,
    outlineVariant = Color(0xFFCBD5E1)
)

@Composable
fun BofiaAlAmalTheme(
    // Default to the signature dark slate ledger theme matching the user's design
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme || isSystemInDarkTheme()) {
        DarkLedgerColorScheme
    } else {
        LightLedgerColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
