package com.jansetu.app

import android.app.Application
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jansetu.app.data.Api
import com.jansetu.app.data.Post
import com.jansetu.app.data.Session
import com.jansetu.app.data.User
import com.jansetu.app.ui.AppActions
import com.jansetu.app.ui.ChatScreen
import com.jansetu.app.ui.GroupScreen
import com.jansetu.app.ui.JanSetuTheme
import com.jansetu.app.ui.LeaderboardScreen
import com.jansetu.app.ui.MainScreen
import com.jansetu.app.ui.NameScreen
import com.jansetu.app.ui.NewReportScreen
import com.jansetu.app.ui.NotificationsScreen
import com.jansetu.app.ui.OtpScreen
import com.jansetu.app.ui.PhoneScreen
import com.jansetu.app.ui.PostScreen
import com.jansetu.app.ui.ReportDetailScreen
import com.jansetu.app.ui.ReportSuccessScreen
import com.jansetu.app.ui.SosScreen
import com.jansetu.app.ui.SplashScreen
import com.jansetu.app.ui.StaffQueueScreen
import kotlinx.coroutines.delay

class JanSetuApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
        Api.warmUp()  // start waking the free-tier server while the splash screen shows
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The app is always light-themed, so keep dark system-bar icons even when the phone is in dark mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent { JanSetuTheme { Root() } }
    }
}

@Composable
private fun Root() {
    var splash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(900); splash = false }

    val user = Session.user
    when {
        splash -> SplashScreen()
        user == null -> AuthFlow()
        user.name.isBlank() -> NameScreen()
        else -> AppNav(user)
    }
}

@Composable
private fun AuthFlow() {
    // (phone, development code or null) once a code has been requested
    var sent by rememberSaveable { mutableStateOf<Pair<String, String?>?>(null) }
    val current = sent
    if (current == null) {
        PhoneScreen(onCodeSent = { phone, devCode -> sent = phone to devCode })
    } else {
        BackHandler { sent = null }
        OtpScreen(current.first, current.second, onChangeNumber = { sent = null })
    }
}

@Composable
private fun AppNav(user: User) {
    val nav = rememberNavController()
    // Group names and posts are handed to the next screen in memory; ids travel in the route.
    val groupNames = remember { mutableMapOf<Int, String>() }
    var openPost by remember { mutableStateOf<Post?>(null) }

    val actions = remember(nav) {
        AppActions(
            newReport = { nav.navigate("new") },
            openReport = { nav.navigate("report/$it") },
            openGroup = { id, name -> groupNames[id] = name; nav.navigate("group/$id") },
            leaderboard = { nav.navigate("leaderboard") },
            chat = { nav.navigate("chat") },
            sos = { nav.navigate("sos") },
            notifications = { nav.navigate("notifications") },
            staffQueue = { nav.navigate("staff") },
        )
    }
    val back: () -> Unit = { nav.popBackStack() }
    val id = listOf(navArgument("id") { type = NavType.IntType })

    NavHost(nav, startDestination = "main") {
        composable("main") { MainScreen(user, actions) }
        composable("new") {
            NewReportScreen(back) { reportId, photoFailed ->
                nav.navigate("success/$reportId?photoFailed=$photoFailed") { popUpTo("main") }
            }
        }
        composable(
            "success/{id}?photoFailed={photoFailed}",
            id + navArgument("photoFailed") { type = NavType.BoolType; defaultValue = false },
        ) { entry ->
            val reportId = entry.arguments?.getInt("id") ?: 0
            ReportSuccessScreen(
                reportId, entry.arguments?.getBoolean("photoFailed") == true,
                onTrack = { nav.navigate("report/$reportId") { popUpTo("main") } },
                onHome = { nav.popBackStack("main", inclusive = false) },
            )
        }
        composable("report/{id}", id) { ReportDetailScreen(it.arguments?.getInt("id") ?: 0, back) }
        composable("group/{id}", id) { entry ->
            val groupId = entry.arguments?.getInt("id") ?: 0
            GroupScreen(groupId, groupNames[groupId].orEmpty(), back) { post -> openPost = post; nav.navigate("post") }
        }
        composable("post") {
            val post = openPost
            if (post == null) LaunchedEffect(Unit) { nav.popBackStack() } else PostScreen(post, back)
        }
        composable("leaderboard") { LeaderboardScreen(back) }
        composable("chat") { ChatScreen(back) }
        composable("sos") { SosScreen(back) }
        composable("notifications") { NotificationsScreen(back) { nav.navigate("report/$it") } }
        composable("staff") { StaffQueueScreen(back) { nav.navigate("report/$it") } }
    }
}
