// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

/** The app's only screen. The launcher entry is the alias ".MainActivity" (see the manifest), so that icons placed before the rank icons existed keep working. */
class AppActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) {
        val chosen = AtlasStore(base).language
        if (chosen == null) { Locale.setDefault(systemLocale()); super.attachBaseContext(base); return }
        val locale = Locale.forLanguageTag(chosen)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    private val vm: AtlasViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        vm.reload()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Entry points for assistants and shortcuts: "Say a plate" and text shared to the app. */
    private fun handle(intent: Intent?) {
        when (intent?.action) {
            ACTION_SAY_PLATE -> vm.requestVoice()
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let { vm.shareText(it) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ShareImage.appName = getString(R.string.app_name)
        // Only a new start: a recreated activity (rotation, language) still holds the intent it was started with.
        if (savedInstanceState == null) handle(intent)
        setContent {
            PlateQuestTheme(vm.themeMode, vm.dynamicColors) { PlateQuestApp(vm) }
        }
    }

    companion object {
        const val ACTION_SAY_PLATE = "io.github.alexschmitz222.platequest.action.SAY_PLATE"
    }
}
