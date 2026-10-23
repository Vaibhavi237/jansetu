package com.jansetu.app.data

import org.json.JSONObject

data class User(val id: Int, val phone: String, val name: String, val role: String, val points: Int) {
    val isStaff get() = role == "officer" || role == "admin"
    val isAdmin get() = role == "admin"

    fun toJson(): String = JSONObject().put("id", id).put("phone", phone).put("name", name)
        .put("role", role).put("points", points).toString()

    companion object {
        fun from(o: JSONObject) = User(o.getInt("id"), o.optString("phone"), o.optString("name"), o.optString("role", "citizen"), o.optInt("points"))
    }
}

data class TimelineEvent(val status: String, val note: String, val at: String)

data class Report(
    val id: Int,
    val title: String,
    val category: String,
    val status: String,
    val lat: Double?,
    val lng: Double?,
    val address: String,
    val assignedTo: Int?,
    val createdAt: String,
    val photo: String?,
    // only present on the detail endpoint
    val description: String = "",
    val photos: List<String> = emptyList(),
    val timeline: List<TimelineEvent> = emptyList(),
) {
    val code get() = "#JS-%04d".format(id)
    val isOpen get() = status != "resolved" && status != "rejected"

    companion object {
        fun from(o: JSONObject): Report {
            val photos = o.optJSONArray("photos")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
            val timeline = o.optJSONArray("timeline")?.let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }.map { TimelineEvent(it.optString("status"), it.optString("note"), it.optString("at")) }
            }.orEmpty()
            return Report(
                id = o.getInt("id"),
                title = o.optString("title"),
                category = o.optString("category"),
                status = o.optString("status"),
                lat = if (o.isNull("lat")) null else o.optDouble("lat"),
                lng = if (o.isNull("lng")) null else o.optDouble("lng"),
                address = o.optString("address"),
                assignedTo = if (o.isNull("assigned_to")) null else o.optInt("assigned_to"),
                createdAt = o.optString("created_at"),
                photo = if (o.isNull("photo")) photos.firstOrNull() else o.optString("photo"),
                description = o.optString("description"),
                photos = photos,
                timeline = timeline,
            )
        }
    }
}

data class Officer(val id: Int, val name: String, val phone: String, val role: String)
data class Analytics(val total: Int, val open: Int, val avgResolutionHours: Double?)

data class Notice(val id: Int, val title: String, val body: String, val kind: String, val refId: Int?, val read: Boolean, val createdAt: String)
data class Inbox(val unread: Int, val items: List<Notice>)

data class Group(val id: Int, val name: String, val description: String, val members: Int, val joined: Boolean)
data class Post(val id: Int, val author: String, val body: String, val createdAt: String, val comments: Int)
data class Comment(val id: Int, val author: String, val body: String, val createdAt: String)

data class Ranked(val rank: Int, val name: String, val points: Int)
data class Leaderboard(val top: List<Ranked>, val myRank: Int, val myPoints: Int)
data class Badge(val code: String, val title: String)
data class PointEvent(val points: Int, val reason: String, val at: String)
data class Gamification(val points: Int, val badges: List<Badge>, val recent: List<PointEvent>)

data class Contact(val id: Int, val name: String, val phone: String)
data class ChatLine(val fromUser: Boolean, val text: String)
