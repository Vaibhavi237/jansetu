package com.jansetu.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jansetu.app.BuildConfig
import com.jansetu.app.data.Api
import com.jansetu.app.data.ChatLine
import com.jansetu.app.data.Session
import com.jansetu.app.data.User
import com.jansetu.app.util.LOCATION_PERMISSIONS
import com.jansetu.app.util.composeSms
import com.jansetu.app.util.currentLocation
import com.jansetu.app.util.dial
import com.jansetu.app.util.hasLocationPermission
import com.jansetu.app.util.openUrl
import com.jansetu.app.util.timeAgo
import kotlinx.coroutines.launch

// ---------------- Jal Saathi ----------------
private val CHAT_STARTERS = listOf("How do I report an issue?", "How do I track my complaint?", "How do points work?", "Which schemes can help me?")

@Composable
fun ChatScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val lines = remember { mutableStateListOf<ChatLine>() }
    val listState = rememberLazyListState()
    var draft by rememberSaveable { mutableStateOf("") }
    var waiting by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { Api.chatHistory() }.onSuccess { lines.addAll(it) }
        loaded = true
    }
    LaunchedEffect(lines.size, waiting) {
        val last = lines.size + (if (waiting) 1 else 0)
        if (last > 0) listState.animateScrollToItem(last)
    }

    fun send(text: String) {
        val message = text.trim()
        if (message.isEmpty() || waiting) return
        lines.add(ChatLine(true, message)); draft = ""; waiting = true
        scope.launch {
            val reply = try {
                Api.chat(message)
            } catch (e: Exception) {
                "Sorry, I couldn't answer just now. ${e.userMessage()}"
            }
            lines.add(ChatLine(false, reply))
            waiting = false
        }
    }

    Screen(
        "Jal Saathi", onBack,
        bottomBar = {
            Column {
                HorizontalDivider(color = Line)
                Composer(draft, { draft = it.take(1000) }, "Ask Jal Saathi…", waiting) { send(draft) }
            }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Bubble(ChatLine(false, "Namaste! I'm Jal Saathi, your JanSetu assistant. Ask me about reporting issues, tracking complaints, points, SOS or government schemes."))
                Text(
                    "Answers are generated automatically and can be wrong. Confirm scheme details on the official portal. In an emergency call 112.",
                    Modifier.padding(top = 8.dp), color = Muted, fontSize = 12.sp, lineHeight = 16.sp,
                )
                if (loaded && lines.isEmpty()) {
                    Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CHAT_STARTERS.forEach { q -> AssistChip(onClick = { send(q) }, label = { Text(q) }) }
                    }
                }
            }
            items(lines) { Bubble(it) }
            if (waiting) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Jal Saathi is typing…", color = Muted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun Bubble(line: ChatLine) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (line.fromUser) Arrangement.End else Arrangement.Start) {
        Text(
            line.text,
            Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(16.dp)).background(if (line.fromUser) Teal else Tile).padding(horizontal = 14.dp, vertical = 10.dp),
            color = if (line.fromUser) Color.White else Ink, fontSize = 15.sp, lineHeight = 21.sp,
        )
    }
}

// ---------------- Emergency SOS ----------------
private val HELPLINES = listOf("112" to "Emergency (all services)", "100" to "Police", "108" to "Ambulance", "101" to "Fire", "1091" to "Women's helpline")

@Composable
fun SosScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val loader = rememberLoader { Api.contacts() }
    val contacts = (loader.state as? Load.Ok)?.value.orEmpty()
    var confirming by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    val name = Session.user?.name.orEmpty()

    fun sendAlert() {
        if (sending) return
        sending = true
        scope.launch {
            val fix = context.currentLocation()
            val where = if (fix != null) "My location: https://maps.google.com/?q=${fix.latitude},${fix.longitude}" else "My location is unavailable."
            // Staff are alerted through the server; contacts are texted from this phone so it works without an SMS gateway.
            val staffAlerted = runCatching { Api.sendSos(fix?.latitude, fix?.longitude, "") }.isSuccess
            sending = false
            if (contacts.isNotEmpty()) context.composeSms(contacts.map { it.phone }, "EMERGENCY: $name needs help. $where (sent via JanSetu)")
            snackbar.showSnackbar(
                when {
                    staffAlerted && contacts.isNotEmpty() -> "Authority staff alerted. Press send in your messaging app to text your contacts."
                    staffAlerted -> "Authority staff alerted. Add emergency contacts so they can be texted too."
                    else -> "Couldn't reach the server. Call 112 now."
                },
            )
        }
    }

    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { sendAlert() }

    Screen("Emergency SOS", onBack, snackbar) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(
                "In immediate danger, call 112 first. The SOS alert tells the authority's staff and your emergency contacts where you are — it does not call the police.",
                color = Muted, fontSize = 14.sp, lineHeight = 20.sp,
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Call 112", { context.dial("112") }, color = Danger)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { confirming = true }, enabled = !sending, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
                if (sending) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else {
                    Icon(Icons.Outlined.Warning, null, tint = Danger, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Send SOS alert with my location", color = Danger, fontWeight = FontWeight.Bold)
                }
            }

            SectionLabel("Helplines", Modifier.padding(top = 24.dp, bottom = 4.dp))
            HELPLINES.forEach { (number, label) ->
                Row(Modifier.fillMaxWidth().clickable { context.dial(number) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Phone, null, tint = Teal)
                    Spacer(Modifier.width(14.dp))
                    Text(label, Modifier.weight(1f), fontSize = 15.sp)
                    Text(number, fontWeight = FontWeight.Bold, color = Teal, fontSize = 16.sp)
                }
                HorizontalDivider(color = Line)
            }

            Row(Modifier.fillMaxWidth().padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Emergency contacts", Modifier.weight(1f))
                if (contacts.size < 5) TextButton(onClick = { adding = true }) { Text("Add", fontWeight = FontWeight.Bold) }
            }
            if (loader.state is Load.Ok && contacts.isEmpty()) {
                Text("Add up to 5 people to text when you send an SOS.", color = Muted, fontSize = 14.sp)
            }
            (loader.state as? Load.Failed)?.let { Text(it.message, color = Danger, fontSize = 14.sp) }
            contacts.forEach { c ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(c.name, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(c.phone, color = Muted, fontSize = 13.sp)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            try {
                                Api.deleteContact(c.id); loader.reload()
                            } catch (e: Exception) {
                                snackbar.showSnackbar(e.userMessage())
                            }
                        }
                    }) { Icon(Icons.Outlined.Delete, "Remove ${c.name}", tint = Muted) }
                }
            }
        }
    }

    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("Send SOS alert?") },
        text = { Text("Your name and current location will be sent to the authority's staff, and a text message to your emergency contacts will be prepared for you to send.") },
        confirmButton = {
            TextButton(onClick = {
                confirming = false
                if (context.hasLocationPermission()) sendAlert() else askLocation.launch(LOCATION_PERMISSIONS)
            }) { Text("Send alert", color = Danger, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } },
    )

    if (adding) AddContactDialog(onDismiss = { adding = false }, onAdded = { adding = false; loader.reload() })
}

@Composable
private fun AddContactDialog(onDismiss: () -> Unit, onAdded: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add emergency contact") },
        text = {
            Column {
                OutlinedTextField(name, { name = it.take(60) }, label = { Text("Name") }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    phone, { v -> phone = v.filter(Char::isDigit).take(10); error = null }, label = { Text("Mobile number") },
                    prefix = { Text("+91 ") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                )
                error?.let { Text(it, Modifier.padding(top = 8.dp), color = Danger, fontSize = 14.sp) }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && phone.length == 10 && !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        Api.addContact(name.trim(), "+91$phone"); onAdded()
                    } catch (e: Exception) {
                        error = e.userMessage(); busy = false
                    }
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------- Notifications ----------------
@Composable
fun NotificationsScreen(onBack: () -> Unit, onOpenReport: (Int) -> Unit) {
    val loader = rememberLoader {
        val inbox = Api.notifications()
        if (inbox.unread > 0) runCatching { Api.markAllRead() }
        inbox
    }
    val staff = Session.user?.isStaff == true
    Screen("Notifications", onBack) { padding ->
        LoadView(loader, Modifier.padding(padding)) { inbox ->
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                if (inbox.items.isEmpty()) item {
                    EmptyState(Icons.Outlined.Notifications, "You're all caught up", "Updates about your reports, badges and alerts will appear here.")
                }
                items(inbox.items, key = { it.id }) { n ->
                    // citizens can open their own reports; staff can open any report they are notified about
                    val reportId = n.refId.takeIf { n.kind == "report_status" || (n.kind == "assignment" && staff) }
                    Row(
                        Modifier.fillMaxWidth().background(if (n.read) Color.White else Color(0xFFF3F8F6))
                            .clickable(enabled = reportId != null) { reportId?.let(onOpenReport) }.padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(if (n.kind == "sos") Danger else if (n.read) Line else Teal))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (n.kind == "sos") Danger else Ink)
                            if (n.body.isNotBlank()) Text(n.body, color = Muted, fontSize = 14.sp)
                            Text(timeAgo(n.createdAt), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    HorizontalDivider(color = Line)
                }
            }
        }
    }
}

// ---------------- Profile ----------------
@Composable
fun ProfileTab(user: User, actions: AppActions) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(user.name, 76.dp)
            Spacer(Modifier.height(12.dp))
            Text(user.name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(user.phone, color = Muted, fontSize = 14.sp)
            Text(
                "${user.points} civic points" + if (user.isStaff) " · ${user.role.replaceFirstChar { it.uppercase() }}" else "",
                Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).background(Tile).padding(horizontal = 12.dp, vertical = 5.dp),
                color = Teal, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            )
        }
        HorizontalDivider(color = Line)
        ProfileRow(Icons.Outlined.Edit, "Edit name") { editing = true }
        ProfileRow(Icons.Outlined.EmojiEvents, "Points, badges & leaderboard", onClick = actions.leaderboard)
        ProfileRow(Icons.Outlined.Notifications, "Notifications", onClick = actions.notifications)
        ProfileRow(Icons.Outlined.SupportAgent, "Ask Jal Saathi", onClick = actions.chat)
        ProfileRow(Icons.Outlined.Warning, "Emergency SOS & contacts", onClick = actions.sos)
        if (user.isStaff) ProfileRow(Icons.Outlined.AdminPanelSettings, "Staff report queue", onClick = actions.staffQueue)
        ProfileRow(Icons.Outlined.Shield, "Privacy policy") { context.openUrl(Api.baseUrl + "/legal/privacy") }
        ProfileRow(Icons.AutoMirrored.Outlined.Logout, "Sign out") { Session.clear() }
        ProfileRow(Icons.Outlined.DeleteForever, "Delete account", tint = Danger) { confirmDelete = true }
        error?.let { Text(it, Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = Danger, fontSize = 14.sp) }
        Text("JanSetu ${BuildConfig.VERSION_NAME}", Modifier.fillMaxWidth().padding(24.dp), color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
    }

    if (editing) EditNameDialog(user.name) { editing = false }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { if (!deleting) confirmDelete = false },
        title = { Text("Delete your account?") },
        text = { Text("This permanently deletes your profile, reports and photos, posts, comments, emergency contacts, chat history and points. It cannot be undone.") },
        confirmButton = {
            TextButton(enabled = !deleting, onClick = {
                deleting = true; error = null
                scope.launch {
                    try {
                        Api.deleteAccount()
                        Session.clear()
                    } catch (e: Exception) {
                        error = e.userMessage(); deleting = false; confirmDelete = false
                    }
                }
            }) { Text(if (deleting) "Deleting…" else "Delete forever", color = Danger, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(enabled = !deleting, onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}

@Composable
private fun ProfileRow(icon: ImageVector, label: String, tint: Color = Ink, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (tint == Ink) Teal else tint)
        Spacer(Modifier.width(16.dp))
        Text(label, Modifier.weight(1f), color = tint, fontSize = 16.sp)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Muted)
    }
    HorizontalDivider(color = Line)
}

@Composable
private fun EditNameDialog(current: String, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(current) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Your name") },
        text = {
            Column {
                OutlinedTextField(name, { name = it.take(60); error = null }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                error?.let { Text(it, Modifier.padding(top = 8.dp), color = Danger, fontSize = 14.sp) }
            }
        },
        confirmButton = {
            TextButton(enabled = name.trim().length >= 2 && !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        Session.update(Api.updateName(name.trim())); onDone()
                    } catch (e: Exception) {
                        error = e.userMessage(); busy = false
                    }
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } },
    )
}

// ---------------- Staff queue ----------------
private val QUEUE_FILTERS = listOf(null to "All", "submitted" to "Pending", "verified" to "Verified", "assigned" to "Assigned", "in_progress" to "In progress", "resolved" to "Resolved")

@Composable
fun StaffQueueScreen(onBack: () -> Unit, onOpenReport: (Int) -> Unit) {
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val loader = rememberLoader(filter) { Api.staffReports(filter) }
    val stats = rememberLoader { Api.analytics() }

    Screen("Report queue", onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            (stats.state as? Load.Ok)?.value?.let { a ->
                val avg = a.avgResolutionHours?.let { if (it < 48) "%.1f h".format(it) else "%.1f d".format(it / 24) } ?: "–"
                Text(
                    "${a.total} ${if (a.total == 1) "report" else "reports"} · ${a.open} open · avg. resolution $avg",
                    Modifier.padding(horizontal = 20.dp, vertical = 4.dp), color = Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                )
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QUEUE_FILTERS.forEach { (key, label) ->
                    val selected = filter == key
                    Text(
                        label,
                        Modifier.clip(RoundedCornerShape(50)).background(if (selected) Teal else Tile).clickable { filter = key }.padding(horizontal = 14.dp, vertical = 8.dp),
                        color = if (selected) Color.White else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    )
                }
            }
            HorizontalDivider(color = Line)
            LoadView(loader) { reports ->
                LazyColumn(Modifier.fillMaxSize()) {
                    if (reports.isEmpty()) item {
                        EmptyState(Icons.Outlined.AdminPanelSettings, "Nothing here", "No reports match this filter.")
                    }
                    items(reports, key = { it.id }) { r ->
                        ReportRow(r) { onOpenReport(r.id) }
                        HorizontalDivider(color = Line)
                    }
                }
            }
        }
    }
}
