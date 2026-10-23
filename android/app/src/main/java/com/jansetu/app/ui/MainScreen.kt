package com.jansetu.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jansetu.app.data.Api
import com.jansetu.app.data.Report
import com.jansetu.app.data.Session
import com.jansetu.app.data.User
import java.util.Calendar

/** Where the tabs can send the user. Implemented by the nav graph in MainActivity. */
class AppActions(
    val newReport: () -> Unit,
    val openReport: (Int) -> Unit,
    val openGroup: (id: Int, name: String) -> Unit,
    val leaderboard: () -> Unit,
    val chat: () -> Unit,
    val sos: () -> Unit,
    val notifications: () -> Unit,
    val staffQueue: () -> Unit,
)

private data class Tab(val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("Home", Icons.Outlined.Home),
    Tab("My reports", Icons.AutoMirrored.Outlined.ListAlt),
    Tab("Community", Icons.Outlined.Groups),
    Tab("Profile", Icons.Outlined.Person),
)

@Composable
fun MainScreen(user: User, actions: AppActions) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        bottomBar = {
            Column {
                HorizontalDivider(color = Line)
                NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                    TABS.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(t.icon, null) },
                            label = { Text(t.label, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Teal, selectedTextColor = Teal, indicatorColor = Color(0xFFDCEFE9),
                                unselectedIconColor = Muted, unselectedTextColor = Muted,
                            ),
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (tab < 2) FloatingActionButton(onClick = actions.newReport, containerColor = Amber, contentColor = TealDark, shape = CircleShape) {
                Icon(Icons.Filled.Add, "New report", Modifier.size(30.dp))
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> HomeTab(user, actions, onSeeAll = { tab = 1 }, onProfile = { tab = 3 })
                1 -> MyReportsTab(actions)
                2 -> CommunityTab(actions)
                else -> ProfileTab(user, actions)
            }
        }
    }
}

private class HomeData(val reports: List<Report>, val unread: Int)

@Composable
private fun HomeTab(user: User, actions: AppActions, onSeeAll: () -> Unit, onProfile: () -> Unit) {
    val loader = rememberLoader {
        runCatching { Session.update(Api.me()) }  // picks up points earned and role changes
        HomeData(Api.myReports(), runCatching { Api.notifications().unread }.getOrDefault(0))
    }
    val data = (loader.state as? Load.Ok)?.value

    PullToRefreshBox(isRefreshing = loader.refreshing && data != null, onRefresh = loader.reload, modifier = Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(greeting(), color = Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(user.name, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                    }
                    IconButton(onClick = actions.notifications) {
                        BadgedBox(badge = { if ((data?.unread ?: 0) > 0) Badge { Text("${data?.unread}") } }) {
                            Icon(Icons.Outlined.Notifications, "Notifications", tint = Ink)
                        }
                    }
                    Box(Modifier.padding(end = 12.dp).clip(CircleShape).clickable(onClick = onProfile)) { Avatar(user.name) }
                }
                HorizontalDivider(color = Line)
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("${user.points}", "Civic points", Modifier.weight(1f).clickable(onClick = actions.leaderboard))
                    StatTile(data?.reports?.count { it.isOpen }?.toString() ?: "–", "Open reports", Modifier.weight(1f).clickable(onClick = onSeeAll))
                    StatTile(data?.reports?.count { it.status == "resolved" }?.toString() ?: "–", "Resolved", Modifier.weight(1f).clickable(onClick = onSeeAll))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction("SOS", Icons.Outlined.Warning, Danger, Modifier.weight(1f), actions.sos)
                    QuickAction("Jal Saathi", Icons.Outlined.SupportAgent, Teal, Modifier.weight(1f), actions.chat)
                    QuickAction("Leaderboard", Icons.Outlined.EmojiEvents, Teal, Modifier.weight(1f), actions.leaderboard)
                    if (user.isStaff) QuickAction("Staff queue", Icons.Outlined.AdminPanelSettings, Teal, Modifier.weight(1f), actions.staffQueue)
                }
                SectionLabel("Your recent reports", Modifier.padding(start = 20.dp, top = 24.dp, bottom = 4.dp))
            }
            when (val s = loader.state) {
                is Load.Ok -> if (s.value.reports.isEmpty()) {
                    item { EmptyState(Icons.AutoMirrored.Outlined.ListAlt, "No reports yet", "Spotted a pothole, a leak or a broken streetlight? Tap + to report it.") }
                } else {
                    items(s.value.reports.take(5), key = { it.id }) { r ->
                        ReportRow(r) { actions.openReport(r.id) }
                        HorizontalDivider(color = Line)
                    }
                }
                else -> item { LoadView(loader, Modifier.height(220.dp)) {} }
            }
            item { Spacer(Modifier.height(88.dp)) }  // room for the + button
        }
    }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(Modifier.clip(RoundedCornerShape(14.dp)).then(modifier).background(Tile).padding(14.dp)) {
        Text(value, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, maxLines = 1)
        Text(label, color = Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun QuickAction(label: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).background(tint.copy(alpha = 0.08f)).padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = tint, fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun MyReportsTab(actions: AppActions) {
    val loader = rememberLoader { Api.myReports() }
    Column(Modifier.fillMaxSize()) {
        Text("My reports", Modifier.padding(start = 20.dp, top = 22.dp, bottom = 16.dp), style = MaterialTheme.typography.headlineSmall)
        HorizontalDivider(color = Line)
        LoadView(loader) { reports ->
            PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.reload, modifier = Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize()) {
                    if (reports.isEmpty()) item {
                        EmptyState(Icons.AutoMirrored.Outlined.ListAlt, "Nothing reported yet", "Reports you submit appear here so you can follow them until they're fixed.")
                    }
                    items(reports, key = { it.id }) { r ->
                        ReportRow(r) { actions.openReport(r.id) }
                        HorizontalDivider(color = Line)
                    }
                    item { Spacer(Modifier.height(88.dp)) }
                }
            }
        }
    }
}
