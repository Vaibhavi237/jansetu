package com.jansetu.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jansetu.app.data.Api
import com.jansetu.app.data.Session
import com.jansetu.app.util.openUrl
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen() {
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Teal, TealDark))),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(72.dp).background(Amber, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
            Text("J", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 36.sp, color = TealDark)
        }
        Spacer(Modifier.height(20.dp))
        Text("JanSetu", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = Color.White)
        Spacer(Modifier.height(6.dp))
        Text("Bridging citizens and civic action", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
    }
}

@Composable
private fun AuthPage(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 40.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = Muted, fontSize = 16.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(36.dp))
        content()
    }
}

@Composable
private fun ErrorText(message: String?) {
    if (message != null) Text(message, Modifier.padding(top = 10.dp), color = Danger, fontSize = 14.sp)
}

@Composable
fun PhoneScreen(onCodeSent: (phone: String, devCode: String?) -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var digits by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun send() {
        if (digits.length != 10 || busy) return
        busy = true; error = null
        scope.launch {
            try {
                val phone = "+91$digits"
                onCodeSent(phone, Api.requestOtp(phone))
            } catch (e: Exception) {
                error = e.userMessage()
            }
            busy = false
        }
    }

    AuthPage("What's your number?", "We'll text you a one-time code — no password to remember.") {
        SectionLabel("Mobile number")
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = digits,
            onValueChange = { v -> digits = v.filter(Char::isDigit).take(10); error = null },
            prefix = { Text("+91  ", fontSize = 17.sp) },
            placeholder = { Text("98765 43210") },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { send() }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        ErrorText(error)
        Spacer(Modifier.height(18.dp))
        PrimaryButton("Send code", ::send, enabled = digits.length == 10, loading = busy)
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("By continuing you agree to our", color = Muted, fontSize = 13.sp)
            TextButton(onClick = { context.openUrl(Api.baseUrl + "/legal/privacy") }) { Text("Privacy Policy", fontSize = 13.sp) }
        }
    }
}

@Composable
fun OtpScreen(phone: String, initialDevCode: String?, onChangeNumber: () -> Unit) {
    val scope = rememberCoroutineScope()
    var code by rememberSaveable { mutableStateOf("") }
    var devCode by rememberSaveable { mutableStateOf(initialDevCode) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var resendIn by remember { mutableIntStateOf(30) }
    var resendRound by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(resendRound) {
        resendIn = 30
        while (resendIn > 0) { delay(1000); resendIn-- }
    }

    fun verify() {
        if (code.length != 6 || busy) return
        busy = true; error = null
        scope.launch {
            try {
                val (token, user) = Api.verifyOtp(phone, code)
                Session.signIn(token, user)  // the root composable switches to the signed-in app
            } catch (e: Exception) {
                error = e.userMessage()
                busy = false
            }
        }
    }

    AuthPage("Enter the code", "Sent to ${phone.take(3)} ${phone.drop(3).chunked(5).joinToString(" ")}. Valid for 5 minutes.") {
        BasicTextField(
            value = code,
            onValueChange = { v -> code = v.filter(Char::isDigit).take(6); error = null; if (code.length == 6) verify() },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { verify() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            decorationBox = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(6) { i ->
                        val filled = i < code.length
                        Box(
                            Modifier.weight(1f).height(56.dp)
                                .background(if (filled) Color.White else Color(0xFFFAFAFA), RoundedCornerShape(12.dp))
                                .border(1.dp, if (filled || i == code.length) Teal else Line, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (filled) code[i].toString() else "–",
                                fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                                color = if (filled) Teal else Muted,
                            )
                        }
                    }
                }
            },
        )
        ErrorText(error)
        if (devCode != null) {
            Text("Test mode — your code is $devCode", Modifier.padding(top = 10.dp), color = Muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton("Verify & continue", ::verify, enabled = code.length == 6, loading = busy)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("Didn't get it?", color = Muted, fontSize = 14.sp)
            TextButton(
                enabled = resendIn == 0,
                onClick = {
                    resendRound++
                    scope.launch {
                        try {
                            devCode = Api.requestOtp(phone)
                            code = ""; error = null
                        } catch (e: Exception) {
                            error = e.userMessage()
                        }
                    }
                },
            ) { Text(if (resendIn > 0) "Resend in 0:%02d".format(resendIn) else "Resend code", fontWeight = FontWeight.Bold) }
        }
        TextButton(onClick = onChangeNumber, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Use a different number") }
    }
}

/** Shown once after the first sign-in: the backend creates accounts with an empty name. */
@Composable
fun NameScreen() {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        if (name.trim().length < 2 || busy) return
        busy = true; error = null
        scope.launch {
            try {
                Session.update(Api.updateName(name.trim()))
            } catch (e: Exception) {
                error = e.userMessage()
                busy = false
            }
        }
    }

    AuthPage("What should we call you?", "Your name appears on your community posts and the leaderboard.") {
        SectionLabel("Your name")
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(60); error = null },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        ErrorText(error)
        Spacer(Modifier.height(18.dp))
        PrimaryButton("Continue", ::save, enabled = name.trim().length >= 2, loading = busy)
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { Session.clear() }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Sign out") }
    }
}
