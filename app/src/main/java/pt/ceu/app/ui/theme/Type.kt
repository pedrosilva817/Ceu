package pt.ceu.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Roboto (system font). All sizes in sp to follow the user's text scale; generous, to read without glasses.
private val AppFont = FontFamily.SansSerif

/** Large header temperature. */
val TemperatureHero = TextStyle(
    fontFamily = AppFont,
    fontWeight = FontWeight.Thin,
    fontSize = 96.sp,
    lineHeight = 100.sp,
    letterSpacing = (-0.02).em,
    color = TextColors.Primary,
)

/** Card mini title ("PREVISÃO HORÁRIA"). */
val CardCaption = TextStyle(
    fontFamily = AppFont,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 18.sp,
    letterSpacing = 0.04.em,
    color = TextColors.Secondary,
)

val Typography = Typography(
    displayLarge = TemperatureHero,
    headlineLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 34.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 26.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 19.sp, lineHeight = 25.sp),
    titleSmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 18.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    labelMedium = CardCaption,
    labelSmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 17.sp),
)
