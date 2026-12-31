package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = TealDeep,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = TealOnContainerLight,
    secondary = GoldWarm,
    onSecondary = Color.White,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = GoldOnContainerLight,
    tertiary = IncomeEmerald,
    onTertiary = Color.White,
    tertiaryContainer = IncomeEmeraldSoft,
    onTertiaryContainer = TealOnContainerLight,
    error = ExpenseCoral,
    onError = Color.White,
    errorContainer = ExpenseCoralSoft,
    onErrorContainer = Color(0xFF410E0B),
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = TealBright,
    onPrimary = Color(0xFF003732),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = TealOnContainerDark,
    secondary = GoldBright,
    onSecondary = Color(0xFF3E2900),
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = GoldOnContainerDark,
    tertiary = IncomeEmeraldDark,
    onTertiary = Color(0xFF003824),
    tertiaryContainer = Color(0xFF103F2E),
    onTertiaryContainer = IncomeEmeraldSoft,
    error = ExpenseCoralDark,
    onError = Color(0xFF561812),
    errorContainer = Color(0xFF4A1B16),
    onErrorContainer = ExpenseCoralSoft,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
)

data class LedgerColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val fee: Color,
    val feeContainer: Color,
    val transfer: Color,
    val transferContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroAccent: Color,
)

val LocalLedgerColors = staticCompositionLocalOf {
    LedgerColors(
        income = IncomeEmerald,
        incomeContainer = IncomeEmeraldSoft,
        expense = ExpenseCoral,
        expenseContainer = ExpenseCoralSoft,
        fee = FeeGold,
        feeContainer = FeeGoldSoft,
        transfer = TransferSlate,
        transferContainer = TransferSlateSoft,
        heroStart = TealDeep,
        heroEnd = TealDarkSurface,
        heroAccent = GoldAccent,
    )
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CediLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val ledgerColors = if (darkTheme) {
        LedgerColors(
            income = IncomeEmeraldDark,
            incomeContainer = Color(0xFF113729),
            expense = ExpenseCoralDark,
            expenseContainer = Color(0xFF3E1C18),
            fee = FeeGoldDark,
            feeContainer = Color(0xFF3B2E11),
            transfer = TransferSlateDark,
            transferContainer = Color(0xFF1F2F36),
            heroStart = Color(0xFF0E4944),
            heroEnd = Color(0xFF062522),
            heroAccent = GoldBright,
        )
    } else {
        LedgerColors(
            income = IncomeEmerald,
            incomeContainer = IncomeEmeraldSoft,
            expense = ExpenseCoral,
            expenseContainer = ExpenseCoralSoft,
            fee = FeeGold,
            feeContainer = FeeGoldSoft,
            transfer = TransferSlate,
            transferContainer = TransferSlateSoft,
            heroStart = TealDeep,
            heroEnd = TealDarkSurface,
            heroAccent = GoldAccent,
        )
    }

    CompositionLocalProvider(LocalLedgerColors provides ledgerColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
