// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.core.net.toUri
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat

/**
 * Voice input for the car: Android Auto shows messaging style notifications and lets the driver
 * answer them by voice. The answer is a plate ("Martha Anton Berta"), the reply to it says what
 * was found. Works on the phone alone too (reply in the notification shade).
 */
object CarVoice {
    private const val CHANNEL = "car_voice"
    internal const val NOTIFICATION_ID = 42
    private val CONNECTION_URI = "content://androidx.car.app.connection".toUri()
    private const val CONNECTION_PROJECTION = 2
    const val KEY_REPLY = "reply"
    const val ACTION_REPLY = "io.github.alexschmitz222.platequest.CAR_REPLY"
    const val ACTION_READ = "io.github.alexschmitz222.platequest.CAR_READ"

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Context with the app language, as the notification texts need it. */
    internal fun localized(context: Context): Context = context.inAppLanguage()

    /** True while Android Auto projects to a car, as Android Auto itself reports it (the query the car app library uses). */
    fun projectionActive(context: Context): Boolean = runCatching {
        context.contentResolver.query(CONNECTION_URI, arrayOf("CarConnectionState"), null, null, null)?.use { c ->
            c.moveToFirst() && c.getInt(c.getColumnIndexOrThrow("CarConnectionState")) == CONNECTION_PROJECTION
        }
    }.getOrNull() ?: false

    /** Shows the message by hand (switch, button, tile): it stays until the user turns it off. */
    fun enable(context: Context) { AtlasStore(context).carAutoShown = false; post(context, null) }

    fun disable(context: Context) {
        AtlasStore(context).carAutoShown = false
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    /** Shows the conversation; [message] is the answer to the last reply, or null for the prompt. */
    // Lint cannot see that canNotify() checks POST_NOTIFICATIONS first.
    @android.annotation.SuppressLint("MissingPermission")
    fun post(context: Context, message: String?) {
        if (!canNotify(context)) return
        val ctx = localized(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.car_channel), NotificationManager.IMPORTANCE_HIGH),
        )
        val me = Person.Builder().setName(ctx.getString(R.string.car_you)).build()
        val app = Person.Builder().setName(ctx.getString(R.string.app_name)).build()
        val style = NotificationCompat.MessagingStyle(me)
            .addMessage(message ?: ctx.getString(R.string.car_prompt), System.currentTimeMillis(), app)

        val remote = RemoteInput.Builder(KEY_REPLY).setLabel(ctx.getString(R.string.car_reply)).build()
        val reply = NotificationCompat.Action.Builder(
            R.drawable.ic_microphone, ctx.getString(R.string.car_reply),
            broadcast(ctx, ACTION_REPLY, mutable = true),
        ).addRemoteInput(remote)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false).build()
        val read = NotificationCompat.Action.Builder(
            R.drawable.ic_check, ctx.getString(R.string.car_read),
            broadcast(ctx, ACTION_READ, mutable = false),
        ).setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ)
            .setShowsUserInterface(false).build()

        val notification = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_microphone)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .addAction(reply).addAction(read)
            .setOnlyAlertOnce(false)
            .setAutoCancel(false)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    private fun broadcast(context: Context, action: String, mutable: Boolean): PendingIntent {
        val intent = Intent(action, null, context, CarReplyReceiver::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (mutable && Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE)
        return PendingIntent.getBroadcast(context, action.hashCode(), intent, flags)
    }

    /**
     * The car app was opened in Android Auto: post the message again, because Android Auto only offers messages that
     * arrive during the drive. This replaces waiting for Android Auto's connection broadcast, which Android does not
     * deliver to a receiver in the manifest ("Background execution not allowed", seen with the DHU on 2026-12-17).
     */
    fun carOpened(context: Context) {
        val store = AtlasStore(context)
        if (!store.carVoice) { logCar(store, CarEvent.OPENED_OFF); return }
        if (!canNotify(context)) { logCar(store, CarEvent.OPENED_BLOCKED); return }
        // Only mark it as automatic if it was not already there by hand.
        val shownByHand = !store.carAutoShown && NotificationManagerCompat.from(context).activeNotifications.any { it.id == NOTIFICATION_ID }
        post(context, null)
        if (!shownByHand) store.carAutoShown = true
        logCar(store, CarEvent.OPENED)
    }

    /** The car app ended (Android Auto left): take away what opening it put there, keep what the user turned on. */
    fun carClosed(context: Context) {
        val store = AtlasStore(context)
        if (!store.carAutoShown) return
        disable(context)
        logCar(store, CarEvent.CLOSED)
    }

    /** One line in the voice log about the car connection, so that a start that goes wrong half way shows where it stopped. */
    fun logConnection(context: Context, event: CarEvent) = logCar(AtlasStore(context), event)

    private fun logCar(store: AtlasStore, event: CarEvent) =
        store.logVoice(VoiceLogEntry(System.currentTimeMillis(), "connection", emptyList(), event.stored))

    /** Parses a spoken or typed plate for the start country, stores a find and says what happened. */
    fun answer(context: Context, text: String): String = PlateEntry.message(localized(context), PlateEntry.enter(context, text))
}

/** How far the connection to the car got. [stored] is what the log keeps (never change it, old logs hold it), [label] what is shown. */
enum class CarEvent(val stored: String, val label: Int) {
    SERVICE("car service started by Android Auto", R.string.car_event_service),
    HOST("car host is being checked", R.string.car_event_host),
    SESSION("car session requested", R.string.car_event_session),
    OPENED("car app opened, message shown", R.string.car_event_opened),
    OPENED_OFF("car app opened, car voice input is off", R.string.car_event_opened_off),
    OPENED_BLOCKED("car app opened, but notifications are not allowed", R.string.car_event_opened_blocked),
    CLOSED("car app closed, message removed", R.string.car_event_closed),
}

/** Receives the voice reply from the car (or the notification shade). */
class CarReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            CarVoice.ACTION_REPLY -> {
                val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(CarVoice.KEY_REPLY)?.toString().orEmpty()
                if (text.isNotBlank()) CarVoice.post(context, CarVoice.answer(context, text))
            }
            CarVoice.ACTION_READ -> Unit
        }
    }
}
