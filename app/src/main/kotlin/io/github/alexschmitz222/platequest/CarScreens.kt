// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Intent
import android.content.res.Configuration
import androidx.activity.OnBackPressedCallback
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.ScreenManager
import androidx.car.app.Session
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import io.github.alexschmitz222.platequest.core.Atlas
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.Entry
import io.github.alexschmitz222.platequest.core.byState
import java.text.Collator
import java.util.Locale

/** Read-only screens for the car: progress per country, states, what is still missing and the latest finds. */
class PlateQuestCarService : CarAppService() {
    // The log lines say how far Android Auto got: asked for the service, the host was checked, a session was made,
    // the first screen was built. A missing line is where it stopped.
    override fun onCreate() {
        super.onCreate()
        CarVoice.logConnection(applicationContext, "car service started by Android Auto")
    }

    // Only Android Auto (and the Desktop Head Unit) may bind, so no other app can read the collection.
    override fun createHostValidator(): HostValidator {
        CarVoice.logConnection(applicationContext, "car host is being checked")
        return HostValidator.Builder(applicationContext).addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()
    }

    override fun onCreateSession(): Session {
        CarVoice.logConnection(applicationContext, "car session requested")
        return PlateQuestSession()
    }

    private inner class PlateQuestSession : Session() {
        init {
            // The session lives while the app is open in the car and ends when Android Auto leaves.
            lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) = CarVoice.carClosed(applicationContext)
            })
        }

        override fun onCreateScreen(intent: Intent): Screen {
            CarVoice.carOpened(applicationContext)
            return HomeScreen(carContext)
        }
    }
}

private val cache = HashMap<String, List<Country>>()

/** What the screens show, read fresh from disk so finds made by voice show up at once. */
private class CarData(context: CarContext) {
    val ctx = run {
        val store = AtlasStore(context)
        val chosen = store.language
        if (chosen == null) context else context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(chosen)) },
        )
    }
    private val store = AtlasStore(context)
    val language = store.language ?: Locale.getDefault().language
    val atlas: Atlas = store.load()
    // The packs are big and never change while the app runs: parse them once per language.
    val countries: List<Country> = synchronized(cache) {
        cache.getOrPut(language) { val texts = store.loadTexts(); store.loadAllPacks().map { it.toCountry(language, texts) } }
    }.let { all -> store.loadPacks().map { it.code }.toSet().let { on -> all.filter { it.code in on } } }
    val locale: Locale = Locale.forLanguageTag(language)
    val homeCode: String? = store.defaultCountry
    fun country(code: String): Country? = countries.firstOrNull { it.code == code }

    fun limit(context: CarContext): Int =
        context.getCarService(ConstraintManager::class.java).getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST).coerceAtMost(30)
}

/** The latest finds the car lists, over all pages. */
private const val RECENT_MAX = 100

private abstract class RefreshingScreen(context: CarContext) : Screen(context) {
    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() { page-- }
    }

    /** The page of a long list that is shown, counted from 0; Back goes one page back first. */
    protected var page = 0
        set(value) {
            field = value
            back.isEnabled = value > 0
            invalidate()
        }

    init {
        carContext.onBackPressedDispatcher.addCallback(this, back)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) = invalidate()
        })
    }

    /**
     * The car shows only a few rows per list ([CarData.limit]): when there are more, the last row
     * of a full page shows the next page. Pages stay in the same screen, because the car allows
     * only a few screens on top of each other; Back goes to the previous page first.
     */
    protected fun ItemList.Builder.addPaged(d: CarData, rows: List<Row>, limit: Int) {
        // At least one row per page, even if the host allows only one.
        val size = if (rows.size <= limit) limit else (limit - 1).coerceAtLeast(1)
        val from = (page * size).coerceAtMost(rows.size)
        rows.subList(from, (from + size).coerceAtMost(rows.size)).forEach { addItem(it) }
        val left = rows.size - (from + size)
        if (left > 0) {
            addItem(row(d.ctx.getString(R.string.car_more, left)) {
                page++
            })
        }
    }

    protected fun list(data: CarData, title: Int, build: ItemList.Builder.(limit: Int) -> Unit): Template =
        list(data, data.ctx.getString(title), build)

    protected fun list(data: CarData, title: String, build: ItemList.Builder.(limit: Int) -> Unit): Template {
        val items = ItemList.Builder().apply { build(data.limit(carContext)) }.build()
        // The host rejects an empty list, so say why it is empty.
        val shown = if (items.items.isEmpty()) ItemList.Builder().setNoItemsMessage(data.ctx.getString(R.string.car_nothing)).build() else items
        return ListTemplate.Builder().setSingleList(shown).setTitle(title).setHeaderAction(Action.BACK).build()
    }
}

private fun row(title: String, text: String? = null, onClick: (() -> Unit)? = null): Row =
    Row.Builder().setTitle(title).apply {
        if (text != null) addText(text)
        if (onClick != null) { setBrowsable(true); setOnClickListener(onClick) }
    }.build()

private class HomeScreen(context: CarContext) : RefreshingScreen(context) {
    override fun onGetTemplate(): Template {
        val d = CarData(carContext)
        val items = ItemList.Builder()
        val byName = Collator.getInstance(d.locale)
        val sorted = d.countries.filter { it.partOf == null }.sortedWith(compareBy<Country> { it.code != d.homeCode }.thenComparator { a, b -> byName.compare(a.name, b.name) })
        val rows = listOf(row(d.ctx.getString(R.string.car_recent_title)) { push(RecentScreen(carContext)) }) + sorted.map { country ->
            val p = d.atlas.progress(country)
            row(country.name, d.ctx.getString(R.string.progress_format, p.found, p.total)) { push(CountryScreen(carContext, country.code)) }
        }
        items.addPaged(d, rows, d.limit(carContext))
        return ListTemplate.Builder().setSingleList(items.build())
            .setTitle(d.ctx.getString(R.string.app_name)).setHeaderAction(Action.APP_ICON)
            .apply { if (AtlasStore(carContext).carVoice) setActionStrip(ActionStrip.Builder().addAction(sayPlate(d)).build()) }
            .build()
    }

    /** Puts the voice message up again (Android Auto shows a new message, which the driver can answer). */
    private fun sayPlate(d: CarData): Action = Action.Builder()
        .setTitle(d.ctx.getString(R.string.car_reply))
        .setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_microphone)).build())
        .setOnClickListener {
            if (CarVoice.canNotify(carContext)) CarVoice.post(carContext, null)
            else CarToast.makeText(carContext, d.ctx.getString(R.string.car_notifications_off), CarToast.LENGTH_LONG).show()
        }.build()

    private fun push(screen: Screen) = carContext.getCarService(ScreenManager::class.java).push(screen)
}

private class RecentScreen(context: CarContext) : RefreshingScreen(context) {
    override fun onGetTemplate(): Template {
        val d = CarData(carContext)
        return list(d, R.string.car_recent_title) { limit ->
            val recent = d.atlas.all.sortedByDescending { it.lastSeenMillis }.mapNotNull { s ->
                val country = d.countries.firstOrNull { it.code == s.countryCode } ?: return@mapNotNull null
                val region = country.regions.firstOrNull { it.code == s.regionCode }
                if (s.regionCode != null && region == null) null else Triple(country, region, s)
            }.take(RECENT_MAX)
            if (recent.isEmpty()) addItem(row(d.ctx.getString(R.string.car_nothing)))
            val rows = recent.map { (country, region, _) ->
                if (region == null) row(country.name)
                else row("${region.code}  ${region.title}", listOfNotNull(region.stateLabel, country.name).joinToString(" · "))
            }
            addPaged(d, rows, limit)
        }
    }
}

private class CountryScreen(context: CarContext, private val code: String) : RefreshingScreen(context) {
    override fun onGetTemplate(): Template {
        val d = CarData(carContext)
        val country = d.country(code)
            ?: return list(d, R.string.car_nothing) { addItem(row(d.ctx.getString(R.string.car_nothing))) }
        return list(d, country.name) { limit ->
            if (!country.hasRegions) {
                // The country and its extras (Åland with Finland), each seen or not.
                (listOf(country) + d.countries.filter { it.partOf == code }).forEach { c ->
                    addItem(row(c.name, d.ctx.getString(if (d.atlas.isFound(c.code, null)) R.string.car_collected else R.string.car_not_yet)))
                }
                return@list
            }
            // A to Z like the rest of the app; the group that only holds bonus codes ("Bundesweit") comes last.
            val groups = d.atlas.byState(country, d.locale)
            val rows = groups.map { g ->
                val p = g.progress
                val bonusTotal = g.entries.count { it.region.bonus }
                val name = g.state ?: country.name
                val text = if (p.total == 0) d.ctx.getString(R.string.car_bonus_progress, p.bonus, bonusTotal)
                else d.ctx.getString(R.string.progress_format, p.found, p.total)
                if (p.found < p.total || bonusTotal > 0) row(name, text) {
                    carContext.getCarService(ScreenManager::class.java).push(StateScreen(carContext, code, g.state))
                } else row(name, text)
            }
            addPaged(d, rows, limit)
        }
    }
}

/** One state: the codes still missing first, then its bonus codes (special plates, retired codes). */
private class StateScreen(
    context: CarContext, private val code: String, private val state: String?,
) : RefreshingScreen(context) {
    override fun onGetTemplate(): Template {
        val d = CarData(carContext)
        val country = d.country(code)
            ?: return list(d, R.string.car_nothing) { addItem(row(d.ctx.getString(R.string.car_nothing))) }
        return list(d, state ?: country.name) { limit ->
            val entries = d.atlas.byState(country, d.locale).firstOrNull { it.state == state }?.entries.orEmpty()
            val collator = Collator.getInstance(d.locale)
            // "BD 4" before "BD 16": compare digit runs as numbers, everything else with the collator.
            val byCode = Comparator<String> { a, b ->
                val pa = Regex("\\d+|\\D+").findAll(a).map { it.value }.toList()
                val pb = Regex("\\d+|\\D+").findAll(b).map { it.value }.toList()
                for ((x, y) in pa.zip(pb)) {
                    val c = if (x[0].isDigit() && y[0].isDigit()) x.toBigInteger().compareTo(y.toBigInteger()) else collator.compare(x, y)
                    if (c != 0) return@Comparator c
                }
                pa.size - pb.size
            }
            val missing = entries.filter { !it.region.bonus && !it.found }.sortedWith { a, b -> byCode.compare(a.region.code, b.region.code) }
            val bonus = entries.filter { it.region.bonus }.sortedWith { a, b -> byCode.compare(a.region.code, b.region.code) }
            if (missing.isEmpty() && bonus.isEmpty()) addItem(row(d.ctx.getString(R.string.car_all_found)))
            // "Diplomaten: USA" in the group "Diplomaten" is just "USA".
            fun title(e: Entry) = "${e.region.code}  ${e.region.title}"
            val rows = missing.map { row(title(it), it.region.origin) } + bonus.map { e ->
                val kind = d.ctx.getString(if (e.region.special) R.string.car_special else R.string.car_retired)
                val text = listOfNotNull(kind, e.region.origin, if (e.found) d.ctx.getString(R.string.car_collected) else null).joinToString(" · ")
                row(title(e), text)
            }
            addPaged(d, rows, limit)
        }
    }
}
