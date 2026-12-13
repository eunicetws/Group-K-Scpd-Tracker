package com.example.myapplication.ui.theme

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Main Colour -----
val Navy = Color(0xFF14294A)
val LightBlue = Color(0xFFB4C4D9)

val White = Color(0xFFFFFFFF)
val Black = Color(0xFF000000)
// ------------------
val DarkGrey = Color(0xFF555555)
val Grey = Color(0xFF888888)
val LightGrey = Color(0xFFCCCCCC)
val Red = Color(0xFFB3261E)
val Pink = Color(0xFFEFB8C8)
val DarkYellow = Color(0xFF8A7A00)
val Green = Color(0xFF2E7D32)
val Orange = Color(0xFFD96A29)

// Scan page background, a soft grey sheen
val ScanGreyDark = Color(0xFFA6A6A6)
val ScanGrey = Color(0xFFBDBDBD)
val ScanGreyLight = Color(0xFFD9D9D9)

// Calendar
val CalendarCellBlue = Color(0xFFC8D9EE)
val CalendarCardBlue = Color(0xFFE9F1FB)

// Calendar event strips, one colour per club so one club's events always look alike
val CalendarEventColors = listOf(
    Color(0xFFCDA4FF), // purple
    Color(0xFF9EEBD9), // green
    Color(0xFFFFD08A), // orange
    Color(0xFFA9C7FF)  // blue
)

// Statistics pie chart, used again from the start if there are more types than colours
val PieChartColors = listOf(
    Color(0xFFD9694A),
    Color(0xFFE8A065),
    Color(0xFF3D7F86),
    Color(0xFF1F4E5F),
    Color(0xFF9DB7CE),
    Color(0xFF7A5C8E)
)


@Composable
fun boxColors(): TextFieldColors {
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Navy,
        unfocusedBorderColor = Grey,
        focusedTextColor = Black,
        unfocusedTextColor = Black,
        focusedLabelColor = Navy,
        unfocusedLabelColor = Grey,
        focusedPlaceholderColor = Grey,
        unfocusedPlaceholderColor = Grey,
        cursorColor = Navy,
        errorBorderColor = Red,
        errorLabelColor = Red,
        errorCursorColor = Red
    )
}
