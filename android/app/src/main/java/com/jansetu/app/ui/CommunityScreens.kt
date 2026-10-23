package com.jansetu.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jansetu.app.data.Api
import com.jansetu.app.data.Post
import com.jansetu.app.util.timeAgo
import kotlinx.coroutines.launch

@Composable
fun CommunityTab(actions: AppActions) {
    val scope = rememberCoroutineScope()
    val loader = rememberLoader { Api.groups() }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Community", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = actions.leaderboard) {
                Icon(Icons.Outlined.EmojiEvents, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Leaderboard", fontWeight = FontWeight.Bold)
            }
        }
        HorizontalDivider(color = Line)
        LoadView(loader) { groups ->
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Join a group to discuss local issues and organise clean-up drives.", Modifier.weight(1f), color = Muted, fontSize = 14.sp)
                        Spacer(Modifier.width(12.dp))
                        OutlinedButton(onClick = { creating = true }) { Text("New group") }
                    }
                    error?.let { Text(it, Modifier.padding(horizontal = 20.dp), color = Danger, fontSize = 14.sp) }
                }
                if (groups.isEmpty()) item {
                    EmptyState(Icons.Outlined.Groups, "No groups yet", "Start the first one for your ward or neighbourhood.")
                }
                items(groups, key = { it.id }) { g ->
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = g.joined) { actions.openGroup(g.id, g.name) }.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Tile), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Groups, null, tint = Teal)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val members = if (g.members == 1) "1 member" else "${g.members} members"
                            Text(listOf(members, g.description).filter { it.isNotBlank() }.joinToString(" · "), color = Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(10.dp))
                        if (g.joined) {
                            OutlinedButton(onClick = { actions.openGroup(g.id, g.name) }) { Text("Open") }
                        } else {
                            Button(onClick = {
                                scope.launch {
                                    try {
                                        Api.joinGroup(g.id); error = null
                                        actions.openGroup(g.id, g.name)
                                    } catch (e: Exception) {
                                        error = e.userMessage()
                                    }
                                }
                            }) { Text("Join") }
                        }
                    }
                    HorizontalDivider(color = Line)
                }
            }
        }
    }

    if (creating) CreateGroupDialog(onDismiss = { creating = false }, onCreated = { creating = false; loader.reload() })
}

@Composable
private fun CreateGroupDialog(onDismiss: () -> Unit, onCreated: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New group") },
        text = {
            Column {
                OutlinedTextField(
                    name, { name = it.take(80); error = null }, label = { Text("Group name") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    description, { description = it.take(250) }, label = { Text("What is it for? (optional)") }, maxLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                error?.let { Text(it, Modifier.padding(top = 8.dp), color = Danger, fontSize = 14.sp) }
            }
        },
        confirmButton = {
            TextButton(enabled = name.trim().length >= 3 && !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        Api.createGroup(name.trim(), description.trim())
                        onCreated()
                    } catch (e: Exception) {
                        error = e.userMessage(); busy = false
                    }
                }
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun GroupScreen(groupId: Int, name: String, onBack: () -> Unit, onOpenPost: (Post) -> Unit) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val loader = rememberLoader(groupId) { Api.posts(groupId) }
    var draft by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf<Post?>(null) }

    Screen(
        name.ifBlank { "Group" }, onBack, snackbar,
        actions = {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(text = { Text("Leave group") }, onClick = {
                    menu = false
                    scope.launch {
                        try {
                            Api.leaveGroup(groupId); onBack()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(e.userMessage())
                        }
                    }
                })
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = Line)
                Composer(draft, { draft = it.take(2000) }, "Write a post…", sending) {
                    sending = true
                    scope.launch {
                        try {
                            Api.createPost(groupId, draft.trim()); draft = ""; loader.reload()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(e.userMessage())
                        }
                        sending = false
                    }
                }
            }
        },
    ) { padding ->
        LoadView(loader, Modifier.padding(padding)) { posts ->
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                if (posts.isEmpty()) item {
                    EmptyState(Icons.Outlined.ChatBubbleOutline, "No posts yet", "Say hello, or suggest something the group could fix together.")
                }
                items(posts, key = { it.id }) { p ->
                    PostCard(p, onOpen = { onOpenPost(p) }, onReport = { reporting = p })
                    HorizontalDivider(color = Line)
                }
            }
        }
    }

    reporting?.let { p ->
        AlertDialog(
            onDismissRequest = { reporting = null },
            title = { Text("Report this post?") },
            text = { Text("It will be hidden for you and sent to the moderators for review.") },
            confirmButton = {
                TextButton(onClick = {
                    reporting = null
                    scope.launch {
                        val message = try {
                            Api.reportPost(p.id, "Reported from the app"); loader.reload(); "Thanks — the post was reported."
                        } catch (e: Exception) {
                            e.userMessage()
                        }
                        snackbar.showSnackbar(message)
                    }
                }) { Text("Report", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { reporting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PostCard(post: Post, onOpen: (() -> Unit)?, onReport: (() -> Unit)?) {
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable(enabled = onOpen != null) { onOpen?.invoke() }.padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(post.author, 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(post.author, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(timeAgo(post.createdAt), color = Muted, fontSize = 12.sp)
            }
            if (onReport != null) Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Post options", tint = Muted) }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Report post") }, onClick = { menu = false; onReport() })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(post.body, Modifier.padding(end = 12.dp), fontSize = 15.sp, lineHeight = 21.sp)
        if (onOpen != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ChatBubbleOutline, null, tint = Muted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (post.comments == 1) "1 comment" else "${post.comments} comments", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PostScreen(post: Post, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val loader = rememberLoader(post.id) { Api.comments(post.id) }
    var draft by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    Screen(
        "Post", onBack, snackbar,
        bottomBar = {
            Column {
                HorizontalDivider(color = Line)
                Composer(draft, { draft = it.take(2000) }, "Add a comment…", sending) {
                    sending = true
                    scope.launch {
                        try {
                            Api.addComment(post.id, draft.trim()); draft = ""; loader.reload()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(e.userMessage())
                        }
                        sending = false
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item {
                PostCard(post, onOpen = null, onReport = null)
                HorizontalDivider(color = Line)
                SectionLabel("Comments", Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
            }
            when (val s = loader.state) {
                is Load.Ok -> {
                    if (s.value.isEmpty()) item { Text("No comments yet.", Modifier.padding(20.dp), color = Muted) }
                    items(s.value, key = { it.id }) { c ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                            Avatar(c.author, 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(c.author, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("  ·  ${timeAgo(c.createdAt)}", color = Muted, fontSize = 12.sp)
                                }
                                Text(c.body, fontSize = 15.sp, lineHeight = 21.sp)
                            }
                        }
                    }
                }
                else -> item { LoadView(loader, Modifier.height(160.dp)) {} }
            }
        }
    }
}

private val POINT_REASONS = mapOf(
    "report_submitted" to "Report submitted",
    "report_verified" to "Report verified",
    "report_resolved" to "Report resolved",
    "post_created" to "Community post",
)

@Composable
fun LeaderboardScreen(onBack: () -> Unit) {
    val loader = rememberLoader { Api.leaderboard() to Api.gamification() }
    Screen("Leaderboard", onBack) { padding ->
        LoadView(loader, Modifier.padding(padding)) { (board, mine) ->
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(20.dp).clip(RoundedCornerShape(16.dp)).background(Teal).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Your civic points", color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("${mine.points}", color = androidx.compose.ui.graphics.Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 34.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Rank", color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("#${board.myRank}", color = Amber, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 34.sp)
                        }
                    }
                    SectionLabel("Your badges", Modifier.padding(start = 20.dp, bottom = 8.dp))
                    if (mine.badges.isEmpty()) {
                        Text("Submit your first report to earn a badge.", Modifier.padding(horizontal = 20.dp), color = Muted, fontSize = 14.sp)
                    }
                    mine.badges.forEach { b ->
                        Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.EmojiEvents, null, tint = Amber, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(b.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                    SectionLabel("Top citizens", Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp))
                }
                items(board.top, key = { it.rank }) { r ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${r.rank}", Modifier.width(32.dp), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = if (r.rank <= 3) Teal else Muted)
                        Avatar(r.name, 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(r.name, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${r.points} pts", color = Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    HorizontalDivider(color = Line)
                }
                if (mine.recent.isNotEmpty()) {
                    item { SectionLabel("How you earned points", Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp)) }
                    items(mine.recent) { e ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(POINT_REASONS[e.reason] ?: e.reason.replace('_', ' '), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(timeAgo(e.at), color = Muted, fontSize = 12.sp)
                            }
                            Text("+${e.points}", color = Success, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}
