package com.jansetu.app.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.CancellationSignal
import android.os.SystemClock
import android.text.format.DateUtils
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.location.LocationManagerCompat
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Locale
import kotlin.coroutines.resume

// ---------- Location ----------
val LOCATION_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

fun Context.hasLocationPermission(): Boolean = LOCATION_PERMISSIONS.any {
    ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
}

/** One-shot position fix. Returns null if location is off, not permitted, or no fix arrives in time. */
@SuppressLint("MissingPermission")
suspend fun Context.currentLocation(): Location? {
    if (!hasLocationPermission()) return null
    val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
    if (!LocationManagerCompat.isLocationEnabled(lm)) return null
    val providers = listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        .filter { p -> runCatching { lm.isProviderEnabled(p) }.getOrDefault(false) }

    // a fix from the last two minutes is good enough and instant
    val recent = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        .filter { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < 120_000_000_000L }
        .minByOrNull { it.accuracy }
    if (recent != null) return recent

    for (provider in providers) {
        val fix = withTimeoutOrNull(12_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                LocationManagerCompat.getCurrentLocation(lm, provider, signal, ContextCompat.getMainExecutor(this@currentLocation)) {
                    if (cont.isActive) cont.resume(it)
                }
            }
        }
        if (fix != null) return fix
    }
    return providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
}

/** Human-readable place name for a position, or the raw coordinates when geocoding is unavailable. */
suspend fun Context.describeLocation(lat: Double, lng: Double): String = withContext(Dispatchers.IO) {
    val fallback = String.format(Locale.US, "%.5f, %.5f", lat, lng)
    if (!Geocoder.isPresent()) return@withContext fallback
    runCatching {
        @Suppress("DEPRECATION")
        val a = Geocoder(this@describeLocation, Locale.getDefault()).getFromLocation(lat, lng, 1)?.firstOrNull()
        listOfNotNull(a?.thoroughfare ?: a?.featureName, a?.subLocality, a?.locality).distinct().joinToString(", ").takeIf { it.isNotBlank() }
    }.getOrNull() ?: fallback
}

// ---------- Photos ----------
/** A fresh content:// URI in our private cache for the camera app to write into. */
fun Context.newPhotoUri(): Uri {
    val dir = File(cacheDir, "photos").apply { mkdirs() }
    dir.listFiles()?.forEach { if (System.currentTimeMillis() - it.lastModified() > DateUtils.DAY_IN_MILLIS) it.delete() }
    return FileProvider.getUriForFile(this, "$packageName.files", File(dir, "report_${System.currentTimeMillis()}.jpg"))
}

/** Downscales to at most [maxSide] px, fixes camera rotation and re-encodes as JPEG for upload. */
suspend fun Context.loadJpegForUpload(uri: Uri, maxSide: Int = 1600): ByteArray = withContext(Dispatchers.IO) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    val decoded = contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: error("Couldn't read that photo")

    val rotation = runCatching {
        contentResolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
    }.getOrDefault(0)
    val scale = minOf(1f, maxSide.toFloat() / maxOf(decoded.width, decoded.height))
    val bitmap = if (rotation != 0 || scale < 1f) {
        val m = Matrix().apply { postScale(scale, scale); postRotate(rotation.toFloat()) }
        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
    } else decoded

    ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        out.toByteArray()
    }
}

// ---------- Intents ----------
private fun Context.launch(intent: Intent, failure: String) {
    try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(this, failure, Toast.LENGTH_LONG).show()
    }
}

/** Opens the dialler with the number filled in. Needs no permission; the user presses call. */
fun Context.dial(number: String) = launch(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")), "No phone app found. Dial $number.")

fun Context.composeSms(numbers: List<String>, text: String) = launch(
    Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + numbers.joinToString(";"))).putExtra("sms_body", text),
    "No messaging app found.",
)

fun Context.openUrl(url: String) = launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "No browser found.")

fun Context.openMap(lat: Double, lng: Double, label: String) =
    launch(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")), "No maps app found.")

// ---------- Time ----------
/** Parses server timestamps, which come with an offset (Postgres) or without one, meaning UTC (SQLite). */
private fun parseMillis(iso: String): Long? = runCatching { OffsetDateTime.parse(iso).toInstant().toEpochMilli() }
    .recoverCatching { LocalDateTime.parse(iso).toInstant(ZoneOffset.UTC).toEpochMilli() }
    .getOrNull()

/** "2 hours ago", "Yesterday", "3 days ago"... */
fun timeAgo(iso: String): String {
    val t = parseMillis(iso) ?: return ""
    val now = System.currentTimeMillis()
    if (now - t < DateUtils.MINUTE_IN_MILLIS) return "Just now"
    return DateUtils.getRelativeTimeSpanString(t, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
}

/** "Today, 11:20 AM" / "12 Oct, 4:05 PM" */
fun Context.dateTime(iso: String): String {
    val t = parseMillis(iso) ?: return ""
    val time = DateUtils.formatDateTime(this, t, DateUtils.FORMAT_SHOW_TIME)
    val day = if (DateUtils.isToday(t)) "Today" else DateUtils.formatDateTime(this, t, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR)
    return "$day, $time"
}
