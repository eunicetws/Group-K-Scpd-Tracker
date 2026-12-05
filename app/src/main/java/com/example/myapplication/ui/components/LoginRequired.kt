package com.example.myapplication.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.ui.AppTab
import com.example.myapplication.ui.NavigationBar
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.SmallStyle
import com.example.myapplication.ui.theme.PillButtonStyle

@Composable
fun LoginRequired(
    modifier: Modifier = Modifier,
    onGoToLogin: () -> Unit = {},
    onScanAttendance: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White)
    ) {
        Header()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.icon_lock),
                contentDescription = null,
                modifier = Modifier.size(110.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text("Please Login to Continue", style = PageTitleStyle, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                "You will not be able to browse, but you can still scan your attendance",
                style = SmallStyle,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            ArrowButton(text = "Go To Login", onClick = onGoToLogin)
            Spacer(Modifier.height(16.dp))
            ArrowButton(text = "Scan Attendance", onClick = onScanAttendance)
        }
    }
}

// internal - can be used by any file in this app only
@Composable
internal fun ArrowButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .height(52.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = LightBlue,
            contentColor = Black
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.5.dp, Navy),
        contentPadding = PaddingValues(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text, style = PillButtonStyle)
            Icon(
                painter = painterResource(R.drawable.icon_arrowdown),
                contentDescription = null,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(-90f),
                tint = Black
            )
        }
    }
}

@Preview(name = "Login required", showBackground = true, heightDp = 800)
@Composable
fun LoginRequiredPreview() {
    MyApplicationTheme {
        Column(Modifier.fillMaxSize()) {
            LoginRequired(modifier = Modifier.weight(1f))
            NavigationBar(selected = AppTab.Discover, onSelect = {})
        }
    }
}
