package com.ameshjayaweera.creditor.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.ameshjayaweera.creditor.domain.LoanStatus

private val Light = lightColorScheme(
    primary = Color(0xFF2F4C8C), onPrimary = Color.White,
    primaryContainer = Color(0xFFDAE3FA), onPrimaryContainer = Color(0xFF0B2154),
    secondary = Color(0xFF1D6F56), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE6F7), onSecondaryContainer = Color(0xFF17294F),
    tertiary = Color(0xFF7A5200), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE3B8), onTertiaryContainer = Color(0xFF452C00),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFFCDEDB), onErrorContainer = Color(0xFF6B100B),
    background = Color(0xFFF7F9FC), onBackground = Color(0xFF191C21),
    surface = Color(0xFFF7F9FC), onSurface = Color(0xFF191C21),
    surfaceVariant = Color(0xFFE2E6EE), onSurfaceVariant = Color(0xFF454A54),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEDF1F7), surfaceContainerHigh = Color(0xFFE7EBF3),
    surfaceContainerHighest = Color(0xFFE0E5EE),
    outline = Color(0xFF757B87), outlineVariant = Color(0xFFCDD2DC),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFB2C5FF), onPrimary = Color(0xFF13306E),
    primaryContainer = Color(0xFF2F4786), onPrimaryContainer = Color(0xFFDAE3FA),
    secondary = Color(0xFF8AD6B8), onSecondary = Color(0xFF00382A),
    secondaryContainer = Color(0xFF33425F), onSecondaryContainer = Color(0xFFDDE6F7),
    tertiary = Color(0xFFF5BE6A), onTertiary = Color(0xFF412A00),
    tertiaryContainer = Color(0xFF5D3F00), onTertiaryContainer = Color(0xFFFFE3B8),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF7A1A14), onErrorContainer = Color(0xFFFCDEDB),
    background = Color(0xFF11141A), onBackground = Color(0xFFE2E5EC),
    surface = Color(0xFF11141A), onSurface = Color(0xFFE2E5EC),
    surfaceVariant = Color(0xFF434853), onSurfaceVariant = Color(0xFFC4C9D4),
    surfaceContainerLowest = Color(0xFF0C0F14), surfaceContainerLow = Color(0xFF1A1E25),
    surfaceContainer = Color(0xFF1E222A), surfaceContainerHigh = Color(0xFF282D36),
    surfaceContainerHighest = Color(0xFF333842),
    outline = Color(0xFF8E94A0), outlineVariant = Color(0xFF434853),
)

@Immutable
data class Tone(val container: Color, val content: Color)

@Immutable
data class StatusColors(val good: Tone, val due: Tone, val late: Tone, val done: Tone) {
    fun of(status: LoanStatus): Tone = when (status) {
        LoanStatus.ON_TRACK -> good
        LoanStatus.DUE_TODAY -> due
        LoanStatus.OVERDUE, LoanStatus.PERIOD_OVER -> late
        LoanStatus.COMPLETED -> done
    }
}

val LocalStatusColors = staticCompositionLocalOf<StatusColors> { error("CreditorTheme is missing") }

@Composable
fun CreditorTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val scheme = if (dark) Dark else Light
    val status = StatusColors(
        good = if (dark) Tone(Color(0xFF12402F), Color(0xFFA6E8CC)) else Tone(Color(0xFFD6F2E5), Color(0xFF0C4632)),
        due = Tone(scheme.tertiaryContainer, scheme.onTertiaryContainer),
        late = Tone(scheme.errorContainer, scheme.onErrorContainer),
        done = Tone(scheme.surfaceContainerHighest, scheme.onSurfaceVariant),
    )
    CompositionLocalProvider(LocalStatusColors provides status) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
