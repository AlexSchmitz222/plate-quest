// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

class MainActivity : ComponentActivity() {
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ShareImage.appName = getString(R.string.app_name)
        setContent {
            PlateQuestTheme(vm.themeMode, vm.dynamicColors) { PlateQuestApp(vm) }
        }
    }
}
