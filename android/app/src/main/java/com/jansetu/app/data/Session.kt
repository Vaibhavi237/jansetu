package com.jansetu.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/** The signed-in user. Observed by the UI: when [user] becomes null the app shows the login flow. */
object Session {
    private lateinit var prefs: SharedPreferences

    var user by mutableStateOf<User?>(null)
        private set

    fun init(context: Context) {
        prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
        val token = prefs.getString("token", null)
        val saved = prefs.getString("user", null)?.let { runCatching { User.from(JSONObject(it)) }.getOrNull() }
        if (token != null && saved != null) {
            Api.token = token
            user = saved
        }
        Api.onUnauthorized = { clear() }
    }

    fun signIn(token: String, user: User) {
        Api.token = token
        prefs.edit().putString("token", token).putString("user", user.toJson()).apply()
        this.user = user
    }

    fun update(user: User) {
        if (Api.token == null) return  // signed out while the request was in flight
        prefs.edit().putString("user", user.toJson()).apply()
        this.user = user
    }

    fun clear() {
        Api.token = null
        prefs.edit().clear().apply()
        user = null
    }
}
