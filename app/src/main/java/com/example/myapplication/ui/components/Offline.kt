package com.example.myapplication.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.ui.AppTab
import com.example.myapplication.ui.NavigationBar
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.SmallStyle
import com.example.myapplication.ui.theme.White

@Composable
fun Offline(
    modifier: Modifier = Modifier,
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
                painter = painterResource(R.drawable.icon_no_wifi),
                contentDescription = null,
                modifier = Modifier.size(130.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text("You are currently\nOFFLINE", style = PageTitleStyle, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                "You will not be able to browse, but you can still scan your attendance",
                style = SmallStyle,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            ArrowButton(text = "Scan Attendance", onClick = onScanAttendance)
        }
    }
}

@Preview(name = "Offline", showBackground = true, heightDp = 800)
@Composable
fun OfflinePreview() {
    MyApplicationTheme {
        Column(Modifier.fillMaxSize()) {
            Offline(modifier = Modifier.weight(1f))
            NavigationBar(selected = AppTab.Discover, onSelect = {})
        }
    }
}
