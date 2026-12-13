// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.ScreenManager
import androidx.car.app.Session
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import io.github.alexschmitz222.platequest.core.Atlas
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.byState
import java.util.Locale

/** Read-only screens for the car: progress per country, states, what is still missing and the latest finds. */
class PlateQuestCarService : CarAppService() {
    // Only Android Auto (and the Desktop Head Unit) may bind, so no other app can read the collection.
    override fun createHostValidator(): HostValidator =
        HostValidator.Builder(applicationContext).addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()

    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen = HomeScreen(carContext)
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
        cache.getOrPut(language) { store.loadPacks().map { it.toCountry(language) } }
    }
    val locale: Locale = Locale.forLanguageTag(language)
    fun country(code: String): Country? = countries.firstOrNull { it.code == code }

    fun limit(context: CarContext): Int =
        context.getCarService(ConstraintManager::class.java).getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST).coerceAtMost(30)
}

private abstract class RefreshingScreen(context: CarContext) : Screen(context) {
    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) = invalidate()
        })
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
        val limit = d.limit(carContext)
        items.addItem(row(d.ctx.getString(R.string.car_recent_title)) { push(RecentScreen(carContext)) })
        for (country in d.countries.take(limit - 1)) {
            val p = d.atlas.progress(country)
            items.addItem(row(country.name, d.ctx.getString(R.string.progress_format, p.found, p.total)) {
                push(CountryScreen(carContext, country.code))
            })
        }
        return ListTemplate.Builder().setSingleList(items.build())
            .setTitle(d.ctx.getString(R.string.app_name)).setHeaderAction(Action.APP_ICON).build()
    }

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
            }.take(limit)
            if (recent.isEmpty()) addItem(row(d.ctx.getString(R.string.car_nothing)))
            for ((country, region, _) in recent) {
                if (region == null) addItem(row(country.name))
                else addItem(row("${region.code}  ${region.name}", listOfNotNull(region.state, country.name).joinToString(" · ")))
            }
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
                addItem(row(country.name, d.ctx.getString(if (d.atlas.isFound(code, null)) R.string.car_collected else R.string.car_not_yet)))
                return@list
            }
            // States with something left come first, so the useful ones fit while driving.
            val groups = d.atlas.byState(country, d.locale).filter { g -> g.entries.any { !it.region.bonus } }
                .sortedBy { g -> g.progress.found == g.progress.total }
            for (g in groups.take(limit)) {
                val p = g.progress
                val name = g.state ?: country.name
                val text = d.ctx.getString(R.string.progress_format, p.found, p.total)
                if (p.found < p.total) addItem(row(name, text) {
                    carContext.getCarService(ScreenManager::class.java).push(MissingScreen(carContext, code, g.state))
                }) else addItem(row(name, text))
            }
        }
    }
}

private class MissingScreen(context: CarContext, private val code: String, private val state: String?) : RefreshingScreen(context) {
    override fun onGetTemplate(): Template {
        val d = CarData(carContext)
        val country = d.country(code)
            ?: return list(d, R.string.car_nothing) { addItem(row(d.ctx.getString(R.string.car_nothing))) }
        return list(d, R.string.car_missing_title) { limit ->
            val missing = d.atlas.missing(country).filter { it.state == state }
            if (missing.isEmpty()) addItem(row(d.ctx.getString(R.string.car_all_found)))
            for (r in missing.take(limit)) addItem(row("${r.code}  ${r.name}", r.origin))
        }
    }
}
