// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import io.github.alexschmitz222.platequest.core.Atlas
import io.github.alexschmitz222.platequest.core.ParseResult
import io.github.alexschmitz222.platequest.core.PlateParser
import java.util.Locale

/**
 * Voice input for the car: Android Auto shows messaging style notifications and lets the driver
 * answer them by voice. The answer is a plate ("Martha Anton Berta"), the reply to it says what
 * was found. Works on the phone alone too (reply in the notification shade).
 */
object CarVoice {
    private const val CHANNEL = "car_voice"
    private const val NOTIFICATION_ID = 42
    const val KEY_REPLY = "reply"
    const val ACTION_REPLY = "io.github.alexschmitz222.platequest.CAR_REPLY"
    const val ACTION_READ = "io.github.alexschmitz222.platequest.CAR_READ"

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Context with the language the user chose in the app, as the notification texts need it. */
    private fun localized(context: Context): Context {
        val chosen = AtlasStore(context).language ?: return context
        val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(chosen)) }
        return context.createConfigurationContext(config)
    }

    fun enable(context: Context) = post(context, null)

    fun disable(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)

    /** Shows the conversation; [message] is the answer to the last reply, or null for the prompt. */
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

    /** Parses a spoken or typed plate for the start country, stores a find and says what happened. */
    fun answer(context: Context, text: String): String {
        val ctx = localized(context)
        val store = AtlasStore(context)
        val language = store.language ?: systemLocale().language
        val packs = store.loadPacks()
        val pack = packs.firstOrNull { it.code == store.defaultCountry } ?: packs.firstOrNull()
            ?: return ctx.getString(R.string.no_packs)
        val texts = store.loadTexts()
        val country = pack.toCountry(language, texts)
        if (!country.hasRegions) {
            store.save(store.load().markCountry(country, System.currentTimeMillis()))
            return ctx.getString(R.string.car_country, country.name)
        }
        return when (val r = PlateParser(pack.searchRegions(language, texts)).parse(text)) {
            is ParseResult.Match -> {
                val region = country.regions.first { it.code == r.region.code }
                val atlas: Atlas = store.load()
                val repeat = atlas.isFound(country.code, region.code)
                store.save(atlas.mark(country, region, System.currentTimeMillis()))
                val details = listOfNotNull(region.stateLabel, region.origin).joinToString(" · ")
                val line = "${region.code}: ${region.name}" + if (details.isEmpty()) "" else " ($details)"
                if (repeat) ctx.getString(R.string.car_again, line) else ctx.getString(R.string.car_added, line)
            }
            is ParseResult.Ambiguous -> ctx.getString(R.string.car_choose, r.candidates.take(4).joinToString(", ") { it.code })
            is ParseResult.NotFound -> ctx.getString(R.string.car_missing, text)
        }
    }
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
