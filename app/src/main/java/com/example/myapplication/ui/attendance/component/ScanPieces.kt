/*
 * The parts of the Scan page: the Pending Attendance button, the frame,
 * the code boxes, the QR and Code switch and the result card.
 */
package com.example.myapplication.ui.attendance.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.myapplication.attendance.properties.AttendanceToken
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.CalendarCellBlue
import com.example.myapplication.ui.theme.Green
import com.example.myapplication.ui.theme.Grey
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.Orange
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.White

/** Where the Scan page is in recording one scan. */
/**
 * Where the Scan page is in recording one scan.
 */
sealed class ScanStep {
    /** The camera or the code boxes. */
    data object Ready : ScanStep()

    /** Waiting for the server. */
    data object Busy : ScanStep()

    /** The fingerprint is being asked for. */
    data class Confirm(val title: String) : ScanStep()

    /** Recorded, or saved to be recorded. */
    data class Passed(val detail: String) : ScanStep()

    /** This event was signed in or out before, so nothing new is recorded. */
    data class Already(val message: String) : ScanStep()

    /** Nothing was recorded. */
    data class Failed(val reason: String) : ScanStep()
}

/**
 * The rounded "Pending Attendance" at the top, which opens the history.
 *
 * @param count Events with a scan still to be sent.
 * @param onClick Called when tapped.
 */
@Composable
fun PendingButton(count: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(
        "Pending Attendance: $count",
        style = SectionTitleStyle,
        modifier = Modifier
            .clip(shape)
            .background(White)
            .border(2.dp, Navy, shape)
            .clickable { onClick() }
            .padding(horizontal = 24.dp, vertical = 12.dp)
    )
}

/**
 * Four white corners showing where to point the QR code.
 */
@Composable
fun CornerFrame() {
    Column(Modifier.fillMaxWidth(0.92f)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Corner(top = true, start = true)
            Corner(top = true, start = false)
        }
        // With the two rows of corners the frame is about square
        Spacer(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.4f)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Corner(top = false, start = true)
            Corner(top = false, start = false)
        }
    }
}

// One corner of the frame: a flat bar and an upright one
@Composable
private fun Corner(top: Boolean, start: Boolean) {
    val flat: @Composable () -> Unit = { Spacer(Modifier.size(width = 56.dp, height = 10.dp).background(White)) }
    val upright: @Composable () -> Unit = { Spacer(Modifier.size(width = 10.dp, height = 46.dp).background(White)) }
    Column(horizontalAlignment = if (start) Alignment.Start else Alignment.End) {
        if (top) {
            flat()
            upright()
        } else {
            upright()
            flat()
        }
    }
}

/**
 * "Enter Code:", one box for each character, and Continue.
 *
 * @param code What has been typed.
 * @param onCodeChange Called as it is typed.
 * @param onContinue Called when Continue is tapped.
 */
@Composable
fun CodeEntry(code: String, onCodeChange: (String) -> Unit, onContinue: () -> Unit) {
    Text("Enter Code:", style = SectionTitleStyle)
    Spacer(Modifier.height(20.dp))
    BasicTextField(
        value = code,
        onValueChange = { text ->
            val typed = text.uppercase().filter { it in AttendanceToken.ALPHABET }
            onCodeChange(typed.take(AttendanceToken.TYPED_LENGTH))
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii
        ),
        decorationBox = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (index in 0 until AttendanceToken.TYPED_LENGTH) {
                    val shape = RoundedCornerShape(10.dp)
                    Column(
                        modifier = Modifier
                            .size(width = 40.dp, height = 50.dp)
                            .clip(shape)
                            .background(CalendarCellBlue)
                            .border(2.dp, Navy, shape),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(code.getOrNull(index)?.toString() ?: "", style = SectionTitleStyle)
                    }
                }
            }
        }
    )
    Spacer(Modifier.height(40.dp))
    Button(
        onClick = onContinue,
        enabled = code.length == AttendanceToken.TYPED_LENGTH,
        colors = ButtonDefaults.buttonColors(containerColor = LightBlue, contentColor = Black),
        border = BorderStroke(1.dp, Navy)
    ) { Text("Continue") }
}

/**
 * The QR and Code switch at the bottom, the chosen half is white.
 *
 * @param typing True while Code is chosen.
 * @param onChange Called with the choice.
 */
@Composable
fun ModeSwitch(typing: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Grey)
            .border(1.dp, Navy, shape)
    ) {
        for ((label, value) in listOf("QR" to false, "Code" to true)) {
            Text(
                label,
                style = SectionTitleStyle,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (typing == value) White else Grey)
                    .clickable { onChange(value) }
                    .padding(vertical = 18.dp)
            )
        }
    }
}

/**
 * The white card for loading, the fingerprint and the result.
 *
 * @param step Which of those to show.
 * @param onClick Called when tapped.
 */
@Composable
fun ResultCard(step: ScanStep, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth(0.88f)
            .heightIn(min = 280.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(White)
            .clickable { onClick() }
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        when (step) {
            is ScanStep.Confirm -> {
                CardText("Attendance for:")
                Spacer(Modifier.height(16.dp))
                CardText(step.title)
                Spacer(Modifier.height(16.dp))
                CardText("Please verify with your thumbprint to proceed")
            }
            is ScanStep.Passed -> {
                Mark("✓", Green)
                Spacer(Modifier.height(16.dp))
                CardText("Bio metrics verify")
                Spacer(Modifier.height(16.dp))
                CardText("Scpd points will be updated")
                Spacer(Modifier.height(12.dp))
                Text(step.detail, style = HintStyle, textAlign = TextAlign.Center)
            }
            is ScanStep.Already -> {
                Mark("✓", Green)
                Spacer(Modifier.height(16.dp))
                CardText(step.message)
            }
            is ScanStep.Failed -> {
                Mark("✕", Orange)
                Spacer(Modifier.height(16.dp))
                CardText("Failed")
                CardText(step.reason)
                Spacer(Modifier.height(16.dp))
                CardText("Please try again")
            }
            else -> CircularProgressIndicator(color = Black, strokeWidth = 14.dp, modifier = Modifier.size(130.dp))
        }
    }
}

@Composable
private fun CardText(text: String) {
    Text(text, style = SectionTitleStyle, textAlign = TextAlign.Center)
}

// The round green tick or orange cross
@Composable
private fun Mark(symbol: String, colour: Color) {
    Column(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(colour),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(symbol, style = PageTitleStyle, color = White)
    }
}
