/*
 * Buttons shared by the Committee and Members page and the Sign Ups and Participants page.
 */
package com.example.myapplication.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.White

/**
 * A small rounded button with a navy border, for the actions above a table.
 *
 * @param text The button's text.
 * @param onClick Called when tapped.
 */
@Composable
fun SmallPillButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = LightBlue, contentColor = Black),
        elevation = null,
        border = BorderStroke(1.dp, Navy),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = Modifier.height(36.dp)
    ) {
        Text(text, style = SmallTitleStyle)
    }
}

/**
 * One side of the two-way switch at the bottom of a page, for example Committee or Members.
 *
 * @param text The side's name.
 * @param isSelected True if this side is shown.
 * @param onClick Called when tapped.
 * @param modifier Modifier for the side, used to give both sides the same width.
 */
@Composable
fun SwitchOption(text: String, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    var background = White
    if (isSelected) {
        background = LightBlue
    }
    Box(
        modifier = modifier
            .background(background)
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = SmallTitleStyle)
    }
}
