package pt.ceu.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Roboto (fonte do sistema). Todos os tamanhos em sp para respeitar a escala de texto do utilizador.
private val AppFont = FontFamily.SansSerif

/** Temperatura gigante do cabeçalho. */
val TemperatureHero = TextStyle(
    fontFamily = AppFont,
    fontWeight = FontWeight.Thin,
    fontSize = 96.sp,
    lineHeight = 100.sp,
    letterSpacing = (-0.02).em,
    color = TextColors.Primary,
)

/** Mini-título dos cartões ("PREVISÃO HORÁRIA"). */
val CardCaption = TextStyle(
    fontFamily = AppFont,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.04.em,
    color = TextColors.Secondary,
)

val Typography = Typography(
    displayLarge = TemperatureHero,
    headlineLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 34.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 34.sp),
    titleLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = CardCaption,
    labelSmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)
