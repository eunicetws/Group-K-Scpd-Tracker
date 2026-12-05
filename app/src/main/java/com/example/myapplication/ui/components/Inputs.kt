package com.example.myapplication.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.Navy

/**
 * Params: query, onQueryChange, hint (grey text when empty), modifier, background, borderColor (none if null), height, textStyle, hintStyle
 *
 * A rounded search box with a search icon, shared by the clubs list and the events lists.
 */
@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    background: Color = LightBlue,
    borderColor: Color? = null,
    height: Dp = 40.dp,
    textStyle: TextStyle = BodyStyle,
    hintStyle: TextStyle = HintStyle
) {
    var box = modifier
        .height(height)
        .clip(RoundedCornerShape(50))
        .background(background)
    if (borderColor != null) {
        box = box.border(1.dp, borderColor, RoundedCornerShape(50))
    }

    Row(
        modifier = box.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = "Search",
            tint = Black,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = textStyle,
            cursorBrush = SolidColor(Navy),
            modifier = Modifier.weight(1f),
            decorationBox = { innerField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(hint, style = hintStyle)
                    }
                    innerField()
                }
            }
        )
    }
}

/**
 * Params: selected (text shown), options, onSelect, modifier, background, borderColor
 *
 * A rounded box showing the chosen option. Tapping it opens a list of the options under it.
 */
@Composable
fun Dropdown(
    selected: String,
    options: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    background: Color = LightBlue,
    borderColor: Color = Navy
) {
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    var dropdownWidth by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current

    Box(modifier = modifier) {
        // The box showing the chosen option
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .onSizeChanged { size -> dropdownWidth = with(density) { size.width.toDp() } }
                .clip(shape)
                .background(background)
                .border(1.5.dp, borderColor, shape)
                .clickable { expanded = true }
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selected,
                style = BodyStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(R.drawable.icon_arrowdown),
                contentDescription = "Open",
                modifier = Modifier.size(16.dp),
                tint = Black
            )
        }

        // The list of options
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .width(dropdownWidth)
                .heightIn(max = 200.dp),
            containerColor = LightBlue
        ) {
            for (index in options.indices) {
                DropdownMenuItem(
                    text = { Text(options[index], style = BodyStyle) },
                    onClick = {
                        onSelect(index)
                        expanded = false
                    }
                )
            }
        }
    }
}
