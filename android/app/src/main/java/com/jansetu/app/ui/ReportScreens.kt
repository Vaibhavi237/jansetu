package com.jansetu.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jansetu.app.data.Api
import com.jansetu.app.data.Officer
import com.jansetu.app.data.Report
import com.jansetu.app.data.Session
import com.jansetu.app.util.LOCATION_PERMISSIONS
import com.jansetu.app.util.currentLocation
import com.jansetu.app.util.dateTime
import com.jansetu.app.util.describeLocation
import com.jansetu.app.util.hasLocationPermission
import com.jansetu.app.util.loadJpegForUpload
import com.jansetu.app.util.newPhotoUri
import com.jansetu.app.util.openMap
import com.jansetu.app.util.timeAgo
import kotlinx.coroutines.launch

@Composable
fun NewReportScreen(onBack: () -> Unit, onSubmitted: (reportId: Int, photoFailed: Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("garbage") }
    var address by rememberSaveable { mutableStateOf("") }
    var lat by rememberSaveable { mutableStateOf<Double?>(null) }
    var lng by rememberSaveable { mutableStateOf<Double?>(null) }
    // saved as strings so they survive the app being killed while the camera is open
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraTarget by rememberSaveable { mutableStateOf<String?>(null) }

    var locating by remember { mutableStateOf(false) }
    var locationNote by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun locate() {
        if (locating) return
        locating = true; locationNote = null
        scope.launch {
            val fix = context.currentLocation()
            if (fix != null) {
                lat = fix.latitude; lng = fix.longitude
                val place = context.describeLocation(fix.latitude, fix.longitude)
                if (address.isBlank()) address = place
            } else {
                locationNote = "Couldn't get your location. Check that location is turned on, or type the address below."
            }
            locating = false
        }
    }

    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) locate()
        else locationNote = "Location permission is off. You can type the address below instead."
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved) photo = cameraTarget
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photo = uri.toString()
    }

    LaunchedEffect(Unit) { if (lat == null && context.hasLocationPermission()) locate() }

    fun submit() {
        if (busy) return
        busy = true; error = null
        scope.launch {
            try {
                val report = Api.createReport(title.trim(), description.trim(), category, lat, lng, address.trim())
                // The report exists from here on; a failed photo upload must not lose it.
                val photoFailed = photo?.let { uri ->
                    runCatching { Api.uploadPhoto(report.id, context.loadJpegForUpload(Uri.parse(uri))) }.isFailure
                } ?: false
                onSubmitted(report.id, photoFailed)
            } catch (e: Exception) {
                error = e.userMessage()
                busy = false
            }
        }
    }

    Screen("New report", onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("Add a photo, tell us what's wrong, and we'll route it to the right ward.", color = Muted, fontSize = 15.sp)
            Spacer(Modifier.height(16.dp))

            // Photo
            Box(
                Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp)).background(Tile).border(1.dp, Line, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val shown = photo
                if (shown != null) {
                    AsyncImage(Uri.parse(shown), "Report photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(8.dp).size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).clickable { photo = null },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.Close, "Remove photo", tint = Color.White, modifier = Modifier.size(20.dp)) }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Add a photo of the problem", color = Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = {
                                runCatching {
                                    val target = context.newPhotoUri()
                                    cameraTarget = target.toString()
                                    takePhoto.launch(target)
                                }.onFailure { error = "No camera app found. Choose a photo from the gallery instead." }
                            }) {
                                Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Camera")
                            }
                            OutlinedButton(onClick = {
                                runCatching { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                            }) {
                                Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Gallery")
                            }
                        }
                    }
                }
            }

            // Category
            SectionLabel("Category", Modifier.padding(top = 20.dp, bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CATEGORIES.forEach { c ->
                    FilterChip(
                        selected = category == c.key,
                        onClick = { category = c.key },
                        label = { Text(c.label, fontWeight = FontWeight.Bold) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Teal, selectedLabelColor = Color.White),
                    )
                }
            }

            SectionLabel("What's the issue?", Modifier.padding(top = 16.dp, bottom = 6.dp))
            OutlinedTextField(
                value = title, onValueChange = { title = it.take(120); error = null },
                placeholder = { Text("e.g. Overflowing garbage bin") },
                singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = description, onValueChange = { description = it.take(1000) },
                placeholder = { Text("Details that help the officer find and fix it (optional)") },
                minLines = 3, maxLines = 6, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )

            // Location
            SectionLabel("Where is it?", Modifier.padding(top = 16.dp, bottom = 6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    locating -> {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Finding your location…", color = Muted, fontSize = 14.sp)
                    }
                    lat != null -> {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Success))
                        Spacer(Modifier.width(8.dp))
                        Text("Location captured", color = Success, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { lat = null; lng = null }) { Text("Remove") }
                    }
                    else -> OutlinedButton(onClick = {
                        if (context.hasLocationPermission()) locate() else askLocation.launch(LOCATION_PERMISSIONS)
                    }) {
                        Icon(Icons.Outlined.LocationOn, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Use my current location")
                    }
                }
            }
            locationNote?.let { Text(it, Modifier.padding(top = 6.dp), color = Muted, fontSize = 13.sp) }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = address, onValueChange = { address = it.take(250) },
                placeholder = { Text("Street, landmark or ward") },
                singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )

            error?.let { Text(it, Modifier.padding(top = 12.dp), color = Danger, fontSize = 14.sp) }
            Spacer(Modifier.height(20.dp))
            PrimaryButton("Submit report", ::submit, enabled = title.trim().length >= 3, loading = busy)
        }
    }
}

@Composable
fun ReportSuccessScreen(reportId: Int, photoFailed: Boolean, onTrack: () -> Unit, onHome: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color.White).safeDrawingPadding().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(Color(0xFFDCEFE3)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, tint = Success, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text("Report submitted", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "It's been sent to your ward office. You'll get a notification the moment its status changes.",
            color = Muted, textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 21.sp,
        )
        if (photoFailed) {
            Spacer(Modifier.height(10.dp))
            Text("The photo couldn't be uploaded, so the report was filed without it.", color = Danger, textAlign = TextAlign.Center, fontSize = 14.sp)
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "REPORT #JS-%04d".format(reportId),
            Modifier.clip(RoundedCornerShape(50)).background(Tile).padding(horizontal = 14.dp, vertical = 6.dp),
            color = Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp,
        )
        Spacer(Modifier.height(32.dp))
        PrimaryButton("Track this report", onTrack)
        Spacer(Modifier.height(12.dp))
        SecondaryButton("Back to home", onHome)
    }
}

@Composable
fun ReportDetailScreen(reportId: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val loader = rememberLoader(reportId) { Api.report(reportId) }
    val snackbar = remember { SnackbarHostState() }
    val user = Session.user

    Screen("Report #JS-%04d".format(reportId), onBack, snackbar) { padding ->
        LoadView(loader, Modifier.padding(padding)) { r ->
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
                r.photos.firstOrNull()?.let { path ->
                    AsyncImage(
                        Api.mediaUrl(path), "Report photo",
                        Modifier.fillMaxWidth().height(220.dp).background(Color(0xFFDDE5E2)), contentScale = ContentScale.Crop,
                    )
                }
                Column(Modifier.padding(20.dp)) {
                    StatusChip(r.status)
                    Spacer(Modifier.height(10.dp))
                    Text(r.title, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(4.dp))
                    Text("${r.code} · ${categoryInfo(r.category).label} · Submitted ${timeAgo(r.createdAt)}", color = Muted, fontSize = 14.sp)
                    if (r.description.isNotBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Text(r.description, fontSize = 16.sp, lineHeight = 23.sp)
                    }
                    if (r.address.isNotBlank() || r.lat != null) {
                        Spacer(Modifier.height(14.dp))
                        val canOpen = r.lat != null && r.lng != null
                        Row(
                            Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = canOpen) { context.openMap(r.lat!!, r.lng!!, r.title) }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.LocationOn, null, tint = Teal, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                r.address.ifBlank { "Pinned location" } + if (canOpen) " · Open in maps" else "",
                                color = if (canOpen) Teal else Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    SectionLabel("Status timeline", Modifier.padding(top = 24.dp, bottom = 12.dp))
                    r.timeline.forEach { e ->
                        TimelineRow(statusInfo(e.status).timeline, listOf(e.note, context.dateTime(e.at)).filter { it.isNotBlank() }.joinToString(" · "), done = true, failed = e.status == "rejected")
                    }
                    if (r.isOpen) TimelineRow("Awaiting resolution", "You'll be notified when this changes", done = false)

                    if (user != null && user.isStaff) {
                        StaffControls(r, isAdmin = user.isAdmin, snackbar = snackbar, onChanged = loader.reload)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineRow(title: String, detail: String, done: Boolean, failed: Boolean = false) {
    Row(Modifier.padding(bottom = 16.dp)) {
        Box(Modifier.padding(top = 5.dp).size(10.dp).clip(CircleShape).background(if (failed) Danger else if (done) Success else Line))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (done) Ink else Muted)
            if (detail.isNotBlank()) Text(detail, color = Muted, fontSize = 13.sp)
        }
    }
}

/** Officer / admin actions on a report: assign it and move it through the workflow. */
@Composable
private fun StaffControls(report: Report, isAdmin: Boolean, snackbar: SnackbarHostState, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var status by remember(report.status) { mutableStateOf(report.status) }
    var note by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var officers by remember { mutableStateOf<List<Officer>?>(null) }

    fun act(done: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val message = try {
                block(); onChanged(); done
            } catch (e: Exception) {
                e.userMessage()
            }
            busy = false
            snackbar.showSnackbar(message)
        }
    }

    Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Tile).padding(16.dp)) {
        Text("Staff controls", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(if (report.assignedTo == null) "Not assigned yet" else "Assigned to officer #${report.assignedTo}", color = Muted, fontSize = 13.sp)
        if (isAdmin) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(enabled = !busy, onClick = {
                scope.launch {
                    try {
                        officers = Api.officers()
                    } catch (e: Exception) {
                        snackbar.showSnackbar(e.userMessage())
                    }
                }
            }) { Text(if (report.assignedTo == null) "Assign to an officer" else "Reassign") }
        }
        SectionLabel("Set status", Modifier.padding(top = 14.dp, bottom = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("verified", "in_progress", "resolved", "rejected").forEach { s ->
                FilterChip(
                    selected = status == s, onClick = { status = s },
                    label = { Text(statusInfo(s).label, fontWeight = FontWeight.Bold) }, shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Teal, selectedLabelColor = Color.White),
                )
            }
        }
        OutlinedTextField(
            value = note, onValueChange = { note = it.take(400) },
            placeholder = { Text("Note for the citizen (optional)") },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp), shape = RoundedCornerShape(12.dp), maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Update status", { act("Status updated") { Api.setStatus(report.id, status, note.trim()); note = "" } }, enabled = status != report.status, loading = busy)
    }

    officers?.let { list ->
        AlertDialog(
            onDismissRequest = { officers = null },
            title = { Text("Assign to") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    list.forEach { o ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                                officers = null
                                act("Assigned to ${o.name.ifBlank { o.phone }}") { Api.assign(report.id, o.id) }
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(o.name.ifBlank { "?" }, 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(o.name.ifBlank { o.phone }, fontWeight = FontWeight.Bold)
                                Text(o.role.replaceFirstChar { it.uppercase() }, color = Muted, fontSize = 13.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { officers = null }) { Text("Cancel") } },
        )
    }
}
