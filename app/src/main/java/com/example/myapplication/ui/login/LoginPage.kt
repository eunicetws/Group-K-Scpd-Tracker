package com.example.myapplication.ui.login

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.foundation.text.input.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.tooling.preview.*
import androidx.compose.ui.unit.*
import com.example.myapplication.R
import com.example.myapplication.Role
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.login.authentication.LoginRules
import com.example.myapplication.ui.components.HeaderLogin
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.Roboto
import com.example.myapplication.ui.theme.LightGrey
import com.example.myapplication.ui.theme.DarkGrey
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.theme.Black
//Student
// Email: hfyal1@notts.edu.my
// Password: A1234567890.

//Admin
// Email: hfyew1@notts.edu.my
// Password: A1234567890.

/**
 * The login page: an email box, a password box and a Login button. It logs in as a student, a committee member
 * switches to Committee later from the Profile page. What was typed is checked with LoginRules, the login is done
 * by AuthManager, and a failed login shows its message under the button.
 *
 * @param modifier Layout changes from the caller.
 * @param onLoginSuccess Called with the role that was logged in as, once the login worked.
 */
@Composable
fun LoginPage(
    modifier: Modifier = Modifier,
    onLoginSuccess: (role: Role) -> Unit = {}
) {
    val emailState = rememberTextFieldState()
    val passwordState = rememberTextFieldState()
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var adminLogin by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HeaderLogin()

        Column( // Body
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 40.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.logo_scpd),
                contentDescription = "sCPD logo",
                modifier = Modifier
                    .width(230.dp)
                    .padding(vertical = 40.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Label("Email:")
                TextBox(
                    state = emailState,
                    keyboardType = KeyboardType.Email,
                    modifier = Modifier.width(250.dp),
                    imeAction = ImeAction.Next
                )

                Label("Password:")
                TextBox(
                    state = passwordState,
                    keyboardType = KeyboardType.Password,
                    modifier = Modifier.width(250.dp),
                    isPrivate = true,
                    imeAction = ImeAction.Done
                )

                Text("Sign in as", fontWeight = FontWeight.Bold, color = Navy)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !adminLogin,
                        onClick = { adminLogin = false }, enabled = !loading,
                        label = { Text("Student/Committee") })
                    FilterChip(selected = adminLogin,
                        onClick = { adminLogin = true }, enabled = !loading,
                        label = { Text("Admin") })
                }
                Button(
                    onClick = {
                        val email = emailState.text.toString()
                        val password = passwordState.text.toString()
                        val credentialsError = LoginRules.credentialsError(email, password)
                        if (credentialsError != null) {
                            message = credentialsError
                            return@Button
                        }
                        loading = true
                        message = ""
                        AuthManager.logIn(Role.STUDENT, email, password) { success, error ->
                            if (success) {
                                com.example.myapplication.events.AdminEventManager.isAdmin { allowed, failure ->
                                    loading = false
                                    if (failure != null || allowed != adminLogin) {
                                        AuthManager.logOut()
                                        message = failure ?: if (adminLogin) "This account is not an admin" else "Use Admin login for this account"
                                    } else {
                                        // Remembered so this phone knows to wait for the admin check
                                        com.example.myapplication.login.session.SecureSessionStore.saveAdminHint(
                                            if (allowed) AuthManager.currentUserId() else null
                                        )
                                        onLoginSuccess(Role.STUDENT)
                                    }
                                }
                            } else {
                                loading = false
                                message = LoginRules.failureMessage(error)
                            }
                        }
                    },
                    modifier = Modifier.size(width = 125.dp, height = 52.dp),
                    enabled = !loading,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LightBlue,
                        contentColor = Black,
                        disabledContainerColor = LightGrey.copy(alpha = 0.6f),
                        disabledContentColor = Black.copy(alpha = 0.5f)
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    border = BorderStroke(1.5.dp, DarkGrey)
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Black,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Login", fontFamily = Roboto, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Black)
                    }
                }

                if (message.isNotEmpty()) {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        fontFamily = Roboto,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * The bold label above a box.
 *
 * @param text The label, for example "Email:".
 */
@Composable
private fun Label(text: String) {
    Text(
        text = text,
        color = Black,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = Roboto
    )
}

/**
 * A rounded text box with a navy border. A private one hides what is typed and has an eye icon to show or hide it.
 *
 * @param state Holds the text that is typed.
 * @param keyboardType The keyboard to open, for example Email or Password.
 * @param modifier Layout changes from the caller.
 * @param isPrivate True for the password box.
 * @param imeAction What the keyboard's action key does, for example Next or Done.
 */
@Composable
private fun TextBox(
    state: TextFieldState,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    isPrivate: Boolean = false,
    imeAction: ImeAction = ImeAction.Default
) {
    val textStyle = TextStyle(
        color = Black,
        fontSize = 15.sp,
        fontFamily = Roboto,
        textAlign = TextAlign.Center
    )
    val keyboardOptions = KeyboardOptions(
        keyboardType = keyboardType,
        imeAction = imeAction
    )

    var showPassword by remember { mutableStateOf(false) }

    val textBoxUi = TextFieldDecorator { innerTextField ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .border(2.dp, Navy, RoundedCornerShape(50))
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isPrivate) {
                // Show and hide password
                Box(modifier = Modifier.padding(horizontal = 24.dp)) { innerTextField() }
                Icon(
                    painter = painterResource(
                        if (showPassword) R.drawable.icon_eye_open else R.drawable.icon_eye_close
                    ),
                    contentDescription = if (showPassword) "Hide password" else "Show password",
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(20.dp)
                        .clickable { showPassword = !showPassword },
                    tint = Color.Unspecified
                )
            } else {
                innerTextField()
            }
        }
    }

    if (isPrivate) {
        BasicSecureTextField(
            state = state,
            modifier = modifier,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            textObfuscationMode = if (showPassword) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
            decorator = textBoxUi
        )
    } else {
        BasicTextField(
            state = state,
            modifier = modifier,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            lineLimits = TextFieldLineLimits.SingleLine,
            decorator = textBoxUi
        )
    }
}

/** The login page in the preview pane. */
@Preview(showSystemUi = true)
@Composable
fun LoginPagePreview() {
    LoginPage()
}