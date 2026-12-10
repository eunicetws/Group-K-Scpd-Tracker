package com.example.myapplication.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Red
import com.example.myapplication.ui.theme.SmallStyle
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.theme.Navy

/**
 * Params: message, isError (shows the red Error title), onClose
 *
 * A card just below the header for an event reminder or an error. Tapping anywhere closes it.
 */
@Composable
fun MessagePopup(message: String, isError: Boolean, onClose: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClose() }
            .statusBarsPadding()
    ) {
        // Leave the header showing, it is this much of the height under the status bar
        Spacer(Modifier.fillMaxHeight(HEADER_HEIGHT_FRACTION))

        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .fillMaxWidth()
                .shadow(6.dp, RoundedCornerShape(12.dp))
                .background(White, RoundedCornerShape(12.dp))
                .border(
                    1.dp,
                    if (isError) Red else Navy,
                    RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Title, with a red warning for errors
            if (isError) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Red, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Error",
                        style = SmallTitleStyle,
                        color = Red
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(message, style = SmallStyle, textAlign = TextAlign.Center)
            } else {
                Text(message, style = SmallTitleStyle, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(6.dp))
            Text("Tap anywhere to close", style = SmallStyle.copy(color = HintStyle.color))
        }
    }
}

// The headers in Header.kt are this part of the height, so the pop-up starts under them
private const val HEADER_HEIGHT_FRACTION = 0.08f

@Preview(name = "Event pop-up", showBackground = true, heightDp = 300)
@Composable
fun MessagePopupPreview() {
    MyApplicationTheme {
        MessagePopup(message = "Music Festival starts now", isError = false, onClose = {})
    }
}

@Preview(name = "Error pop-up", showBackground = true, heightDp = 300)
@Composable
fun ErrorPopupPreview() {
    MyApplicationTheme {
        MessagePopup(message = "Unable to join Music Festival: This event is full", isError = true, onClose = {})
    }
}
