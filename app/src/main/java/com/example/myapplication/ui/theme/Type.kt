package com.example.myapplication.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.myapplication.R

val Roboto = FontFamily.SansSerif
val Righteous = FontFamily(Font(R.font.righteous))

// Sizes go large to small. Righteous for headlines and tags, Roboto for everything else.
val Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = Righteous,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = Righteous,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp
    ),
    // Material popup titles
    headlineSmall = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        letterSpacing = 0.sp
    ),

    titleLarge = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    titleSmall = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.5.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    // text inside Material popups
    bodyMedium = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodySmall = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.5.sp
    ),
    labelLarge = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = Righteous,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.sp
    )
)

val PageTitleStyle = Typography.headlineLarge.copy(color = Black)
val SectionTitleStyle = Typography.headlineMedium.copy(color = Black)
val SmallTitleStyle = Typography.titleSmall.copy(color = Black)

val LabelStyle = Typography.titleMedium.copy(color = Black)
val LabelWhiteStyle = Typography.titleMedium.copy(color = White)

val BodyStyle = Typography.bodyLarge.copy(color = Black)
val BodyWhiteStyle = Typography.bodyLarge.copy(color = White)
val HintStyle = Typography.bodyLarge.copy(color = Grey)
val ErrorStyle = Typography.titleSmall.copy(color = Red)

val SmallStyle = Typography.labelMedium.copy(color = Black)
val SmallWhiteStyle = Typography.labelMedium.copy(color = White)
val TagStyle = Typography.labelSmall.copy(color = Black)
val BigTagStyle = Typography.labelSmall.copy(color = Black, fontSize = 19.sp, lineHeight = 24.sp)
val MediumTagStyle = Typography.labelSmall.copy(color = Black, fontSize = 15.sp, lineHeight = 19.sp)

val ButtonTextStyle = Typography.bodyLarge
val PillButtonStyle = Typography.headlineMedium

val DialogTitleStyle = Typography.titleLarge.copy(color = Black)
val DialogDateStyle = Typography.displaySmall.copy(color = Black)
