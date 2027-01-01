// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.core.net.toUri
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import io.github.alexschmitz222.platequest.core.CarObstacle
import io.github.alexschmitz222.platequest.core.CarSignals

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

    /** Within this time the same connection shows its message only once. */
    private const val SAME_CONNECTION_MILLIS = 120_000L
    private const val ANDROID_AUTO = "com.google.android.projection.gearhead"
    private const val CONNECTION_CHANGED = "androidx.car.app.connection.action.CAR_CONNECTION_UPDATED"
    const val KEY_REPLY = "reply"
    const val ACTION_REPLY = "io.github.alexschmitz222.platequest.CAR_REPLY"
    const val ACTION_READ = "io.github.alexschmitz222.platequest.CAR_READ"

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** The permissions the message in the car still needs (to be shown, and to appear by itself). */
    fun missingPermissions(context: Context): Array<String> = listOfNotNull(
        if (canNotify(context)) null else Manifest.permission.POST_NOTIFICATIONS,
        missingCarPermission(context),
    ).toTypedArray()

    /** What the app still needs to learn of a Bluetooth connection while it is closed (that is how it notices the car by itself), or null. */
    fun missingCarPermission(context: Context): String? = when {
        Build.VERSION.SDK_INT < 31 -> null // BLUETOOTH is granted with the installation there.
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED -> null
        else -> Manifest.permission.BLUETOOTH_CONNECT
    }

    /** What keeps the message from popping up in the car although the app may post it, or null. */
    fun obstacle(context: Context): CarObstacle? {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = manager.getNotificationChannel(CHANNEL)
        return CarObstacle.of(manager.areNotificationsEnabled(), channel?.importance, manager.currentInterruptionFilter, channel?.canBypassDnd() == true)
    }

    /** The system page where [obstacle] is put right: the message's own one, which can also let it through "Do not disturb". */
    fun settingsFor(context: Context, obstacle: CarObstacle): Intent {
        val quiet = context.getSystemService(NotificationManager::class.java).currentInterruptionFilter
        return if (obstacle == CarObstacle.DO_NOT_DISTURB && quiet != NotificationManager.INTERRUPTION_FILTER_PRIORITY) Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS)
        else Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL)
    }

    /** Android Auto's own settings ("Unknown sources" and its messages are switched there). */
    fun androidAutoSettings(): Intent = Intent(Intent.ACTION_APPLICATION_PREFERENCES).setPackage(ANDROID_AUTO)

    /** Context with the app language, as the notification texts need it. */
    internal fun localized(context: Context): Context = context.inAppLanguage()

    /** True while Android Auto projects to a car, as Android Auto itself reports it (the query the car app library uses). */
    fun projectionActive(context: Context): Boolean = runCatching {
        context.contentResolver.query(CONNECTION_URI, arrayOf("CarConnectionState"), null, null, null)?.use { c ->
            c.moveToFirst() && c.getInt(c.getColumnIndexOrThrow("CarConnectionState")) == CONNECTION_PROJECTION
        }
    }.getOrNull() ?: false

    /** Shows the message by hand (switch, button, tile): it stays until the user turns it off, or until the drive during which it was asked for ends. */
    fun enable(context: Context) {
        val store = AtlasStore(context)
        val inCar = projectionActive(context)
        store.carAutoShown = inCar
        post(context, null)
        logShown(context, store, if (inCar) CarEvent.BY_HAND else CarEvent.BY_HAND_NO_CAR)
    }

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
     * The car app was opened in Android Auto (only possible when it was installed from the Play Store): post the message
     * again, because Android Auto only offers messages that arrive during the drive.
     */
    fun carOpened(context: Context) {
        val store = AtlasStore(context)
        if (store.carVoice) showInCar(context, store, CarEvent.OPENED, CarEvent.OPENED_BLOCKED) else logCar(store, CarEvent.OPENED_OFF)
    }

    /** The phone is connected to Android Auto ([CarWatchJob]): the same without the car app. */
    fun carDetected(context: Context) {
        val store = AtlasStore(context)
        if (!store.carVoice) return
        // The car app may have shown it just now, or the connection was only gone for a moment.
        val posted = shownMessage(context)?.postTime
        if (store.carAutoShown && posted != null && System.currentTimeMillis() - posted < SAME_CONNECTION_MILLIS) return
        showInCar(context, store, CarEvent.DETECTED, CarEvent.DETECTED_BLOCKED)
    }

    private fun showInCar(context: Context, store: AtlasStore, shown: CarEvent, blocked: CarEvent) {
        if (!canNotify(context)) { logCar(store, blocked); return }
        // Only mark it as automatic if it was not already there by hand.
        val shownByHand = !store.carAutoShown && shownMessage(context) != null
        post(context, null)
        if (!shownByHand) store.carAutoShown = true
        logShown(context, store, shown)
    }

    private fun shownMessage(context: Context) = NotificationManagerCompat.from(context).activeNotifications.firstOrNull { it.id == NOTIFICATION_ID }

    /** The car app ended (Android Auto left): take away what opening it put there, keep what the user turned on. */
    fun carClosed(context: Context) = takeAway(context, CarEvent.CLOSED)

    /** The phone is no longer connected to Android Auto: the same without the car app. */
    fun carLeft(context: Context) = takeAway(context, CarEvent.LEFT)

    private fun takeAway(context: Context, event: CarEvent) {
        val store = AtlasStore(context)
        if (!store.carAutoShown) return
        disable(context)
        logCar(store, event)
    }

    /**
     * Learns of a connected car while the app is running, without any permission. Android does not deliver this broadcast to
     * a receiver in the manifest ("Background execution not allowed", seen with the DHU on 2026-12-17); while the app is
     * closed [CarConnectionReceiver] does the same through Bluetooth.
     */
    fun watchConnection(context: Context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (AtlasStore(context).carVoice) CarWatchJob.start(context, arriving = projectionActive(context))
            }
        }
        // Exported, because Android Auto is another app; all it can cause is a look at the real connection.
        ContextCompat.registerReceiver(context, receiver, IntentFilter(CONNECTION_CHANGED), ContextCompat.RECEIVER_EXPORTED)
    }

    /** One line in the voice log about the car connection, so that a start that goes wrong half way shows where it stopped. */
    fun logConnection(context: Context, event: CarEvent) = logCar(AtlasStore(context), event)

    /** Logs how the message came up and, as a line of its own, what keeps it from popping up in the car. */
    private fun logShown(context: Context, store: AtlasStore, event: CarEvent) {
        logCar(store, event)
        when (obstacle(context)) {
            CarObstacle.SILENT -> logCar(store, CarEvent.SILENT)
            CarObstacle.DO_NOT_DISTURB -> logCar(store, CarEvent.DO_NOT_DISTURB)
            null -> Unit
        }
    }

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
    DETECTED("car connected, message shown", R.string.car_event_detected),
    DETECTED_BLOCKED("car connected, but notifications are not allowed", R.string.car_event_detected_blocked),
    NO_ANDROID_AUTO("car found over Bluetooth, but no Android Auto", R.string.car_event_no_android_auto),
    LEFT("car disconnected, message removed", R.string.car_event_left),
    BY_HAND("message shown by hand, car connected", R.string.car_event_by_hand),
    BY_HAND_NO_CAR("message shown by hand, no car connected", R.string.car_event_by_hand_no_car),
    SILENT("message does not pop up, its notification is silent", R.string.car_event_silent),
    DO_NOT_DISTURB("message held back by do not disturb", R.string.car_event_do_not_disturb),
    READ("message read aloud or marked as read", R.string.car_event_read),
}

/** Receives the voice reply from the car (or the notification shade). */
class CarReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            CarVoice.ACTION_REPLY -> {
                val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(CarVoice.KEY_REPLY)?.toString().orEmpty()
                if (text.isNotBlank()) CarVoice.post(context, CarVoice.answer(context, text))
            }
            // Android Auto sends this after it has read the message aloud: the sign that it arrived in the car.
            CarVoice.ACTION_READ -> CarVoice.logConnection(context, CarEvent.READ)
        }
    }
}

/**
 * Hears of every Bluetooth connection, also while the app is closed (Android wakes an app for these, unlike for Android Auto's
 * own broadcast). A phone that uses Android Auto is connected to the car over Bluetooth too, with a cable and without.
 */
class CarConnectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val arriving = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> true
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> false
            else -> return
        }
        val store = AtlasStore(context)
        if (!store.carVoice || !arriving && !store.carAutoShown) return
        val deviceClass = deviceClass(intent)
        if (CarSignals.mayBeCar(deviceClass)) CarWatchJob.start(context, arriving, isCar = CarSignals.isCar(deviceClass))
    }

    // Android delivers the broadcast only with the permission; should it be missing anyway, the device just stays unknown.
    @android.annotation.SuppressLint("MissingPermission")
    private fun deviceClass(intent: Intent): Int? = runCatching {
        IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)?.bluetoothClass?.deviceClass
    }.getOrNull()
}
