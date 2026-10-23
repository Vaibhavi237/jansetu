package com.jansetu.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jansetu.app.data.Api
import com.jansetu.app.data.Report
import com.jansetu.app.util.timeAgo
import kotlinx.coroutines.CancellationException

// ---------- Loading remote data ----------
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ok<T>(val value: T) : Load<T>
    data class Failed(val message: String) : Load<Nothing>
}

class Loader<T>(val state: Load<T>, val refreshing: Boolean, val reload: () -> Unit)

/** Runs [block] when the screen appears and again on [Loader.reload]; old data stays visible while reloading. */
@Composable
fun <T> rememberLoader(key: Any? = Unit, block: suspend () -> T): Loader<T> {
    var tick by remember { mutableIntStateOf(0) }
    var state by remember(key) { mutableStateOf<Load<T>>(Load.Loading) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(key, tick) {
        busy = true
        state = try {
            Load.Ok(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (state is Load.Ok) state else Load.Failed(e.userMessage())
        }
        busy = false
    }
    return Loader(state, busy) { tick++ }
}

fun Throwable.userMessage(): String = message?.takeIf { it.isNotBlank() } ?: "Something went wrong. Please try again."

@Composable
fun <T> LoadView(loader: Loader<T>, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    when (val s = loader.state) {
        is Load.Ok -> content(s.value)
        Load.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is Load.Failed -> Column(
            modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(s.message, color = Muted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = loader.reload) { Text("Try again") }
        }
    }
}

// ---------- Scaffolding ----------
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)?,
    snackbar: SnackbarHostState? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = actions,
            )
        },
        bottomBar = bottomBar,
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
        content = content,
    )
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, loading: Boolean = false, color: Color = Teal) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, disabledContainerColor = color.copy(alpha = 0.45f), disabledContentColor = Color.White),
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
        else Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onClick, modifier = modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
}

@Composable
fun Avatar(name: String, size: Dp = 40.dp) {
    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
    Box(Modifier.size(size).clip(CircleShape).background(Amber), contentAlignment = Alignment.Center) {
        Text(initials, color = TealDark, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(Tile), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Teal, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(text, color = Muted, textAlign = TextAlign.Center, fontSize = 14.sp)
    }
}

/** Text box with a send arrow, pinned to the bottom of chat-like screens. */
@Composable
fun Composer(value: String, onValueChange: (String) -> Unit, placeholder: String, sending: Boolean, onSend: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder) },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(24.dp),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        Spacer(Modifier.width(8.dp))
        val canSend = value.isNotBlank() && !sending
        Box(
            Modifier.padding(bottom = 4.dp).size(48.dp).clip(CircleShape).background(if (canSend) Teal else Teal.copy(alpha = 0.4f))
                .clickable(enabled = canSend, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) {
            if (sending) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            else Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = Color.White)
        }
    }
}

// ---------- Report vocabulary ----------
data class CategoryInfo(val key: String, val label: String, val icon: ImageVector)

/** Must match CATEGORIES in the backend's reports router. */
val CATEGORIES = listOf(
    CategoryInfo("garbage", "Garbage", Icons.Outlined.Delete),
    CategoryInfo("roads", "Roads", Icons.Outlined.Construction),
    CategoryInfo("streetlight", "Lighting", Icons.Outlined.Lightbulb),
    CategoryInfo("water", "Water", Icons.Outlined.WaterDrop),
    CategoryInfo("drainage", "Drainage", Icons.Outlined.Waves),
    CategoryInfo("sanitation", "Sanitation", Icons.Outlined.CleaningServices),
    CategoryInfo("electricity", "Electricity", Icons.Outlined.Bolt),
    CategoryInfo("other", "Other", Icons.Outlined.MoreHoriz),
)

fun categoryInfo(key: String) = CATEGORIES.firstOrNull { it.key == key } ?: CATEGORIES.last()

data class StatusInfo(val label: String, val background: Color, val text: Color, val timeline: String)

fun statusInfo(status: String) = when (status) {
    "submitted" -> StatusInfo("Pending", Color(0xFFFBEBD0), Color(0xFF8A5A0B), "Report received")
    "verified" -> StatusInfo("Verified", Color(0xFFE6E3F5), Color(0xFF4B3F9A), "Verified by the ward office")
    "assigned" -> StatusInfo("Assigned", Color(0xFFD9E8F5), Color(0xFF1F5C8C), "Assigned to an officer")
    "in_progress" -> StatusInfo("In progress", Color(0xFFD9E8F5), Color(0xFF1F5C8C), "Work in progress")
    "resolved" -> StatusInfo("Resolved", Color(0xFFDCEFE3), Success, "Resolved")
    "rejected" -> StatusInfo("Rejected", Color(0xFFF8DADA), Color(0xFFA12B2B), "Rejected")
    else -> StatusInfo(status.replace('_', ' ').replaceFirstChar { it.uppercase() }, Tile, Muted, status)
}

@Composable
fun StatusChip(status: String) {
    val s = statusInfo(status)
    Text(
        s.label,
        Modifier.clip(RoundedCornerShape(50)).background(s.background).padding(horizontal = 10.dp, vertical = 5.dp),
        color = s.text, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1,
    )
}

@Composable
fun ReportThumb(report: Report, size: Dp = 48.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(Color(0xFFDDE5E2)), contentAlignment = Alignment.Center) {
        Icon(categoryInfo(report.category).icon, null, tint = Teal, modifier = Modifier.size(size * 0.45f))
        if (report.photo != null) {
            AsyncImage(Api.mediaUrl(report.photo), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun ReportRow(report: Report, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReportThumb(report)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(report.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val where = report.address.ifBlank { categoryInfo(report.category).label }
            Text("${report.code} · $where · ${timeAgo(report.createdAt)}", color = Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        StatusChip(report.status)
    }
}
