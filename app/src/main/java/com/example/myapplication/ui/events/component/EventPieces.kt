package com.example.myapplication.ui.events.component

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.myapplication.R
import com.example.myapplication.events.EventField
import com.example.myapplication.events.EventForm
import com.example.myapplication.events.EventFormInput
import com.example.myapplication.events.EventMedia
import com.example.myapplication.events.EventOptions
import com.example.myapplication.events.EventSession
import com.example.myapplication.events.FileKind
import com.example.myapplication.events.FileUpload
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.events.component.CreateEventUiState
import com.example.myapplication.ui.events.component.CreateEventViewModel
import com.example.myapplication.ui.events.component.PosterCarousel
import com.example.myapplication.ui.events.component.PosterFullScreen
import com.example.myapplication.ui.events.component.samplePoster
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.Grey
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.LightGrey
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.Red
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.theme.boxColors
import com.example.myapplication.ui.theme.DialogTitleStyle
import com.example.myapplication.ui.theme.DialogDateStyle
import com.example.myapplication.ui.theme.ButtonTextStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.LabelStyle
import com.example.myapplication.ui.theme.LabelWhiteStyle
import com.example.myapplication.ui.theme.PillButtonStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.BodyStyle
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val LABEL_WIDTH = 120.dp

internal const val LOWER_LABEL_WEIGHT = 1.2f

@Composable
internal fun SectionDivider(color: Color = LightBlue) {
    HorizontalDivider(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        thickness = 3.dp,
        color = color
    )
}

@Composable
internal fun ErrorText(error: String?) {
    if (error != null) {
        Text(
            error,
            style = ErrorStyle,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
internal fun DetailRow(
    label: String,
    error: String?,
    required: Boolean = false,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row {
            Text(
                labelText(label, required),
                style = LabelStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .width(LABEL_WIDTH)
                    .alignByBaseline()
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .alignByBaseline()
            ) {
                content()
            }
        }
        Row {
            Spacer(Modifier.width(LABEL_WIDTH))
            ErrorText(error)
        }
    }
}

@Composable
internal fun ClubViewRow(
    label: String,
    error: String?,
    required: Boolean = false,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                labelText(label, required),
                style = BodyStyle,
                modifier = Modifier.weight(LOWER_LABEL_WEIGHT)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            ) {
                content()
            }
        }
        Row {
            Spacer(Modifier.weight(LOWER_LABEL_WEIGHT))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            ) {
                ErrorText(error)
            }
        }
    }
}

@Composable
internal fun ClubRow(clubName: String) {
    var name = clubName.trim()
    if (name.isEmpty()) {
        name = "Your club"
    }
    var initials = ""
    for (word in name.split(" ")) {
        if (word.isNotEmpty() && initials.length < 2) {
            initials += word.first().uppercase()
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Navy),
            contentAlignment = Alignment.Center
        ) {
            Text(initials, style = LabelWhiteStyle)
        }
        Spacer(Modifier.width(14.dp))
        Text(name, style = SectionTitleStyle)
    }
}

@Composable
internal fun CrossButton(description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.icon_cross),
            contentDescription = description,
            modifier = Modifier.size(14.dp),
            tint = Black
        )
    }
}

@Composable
internal fun RemoveButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.5.dp, Red),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = White,
            contentColor = Red
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.icon_cross),
            contentDescription = null,
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = ButtonTextStyle)
    }
}

internal fun labelText(label: String, required: Boolean): AnnotatedString {
    return buildAnnotatedString {
        append("$label:")
        if (required) {
            withStyle(SpanStyle(color = Red)) {
                append(" *")
            }
        }
    }
}

@Composable
internal fun PillButton(text: String, onClick: () -> Unit, icon: Int? = null, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = LightBlue,
            contentColor = Black
        ),
        elevation = null,
        border = BorderStroke(1.5.dp, Navy),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = PillButtonStyle)
    }
}
