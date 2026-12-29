// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.alexschmitz222.platequest.core.CrashReport
import io.github.alexschmitz222.platequest.core.EntryAction
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

/** The app's only screen. The launcher entry is the alias ".MainActivity" (see the manifest), so that icons placed before the rank icons existed keep working. */
class AppActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) {
        val localized = base.inAppLanguage()
        Locale.setDefault(localized.resources.configuration.locales[0])
        super.attachBaseContext(localized)
    }

    private val vm: AtlasViewModel by viewModels()

    /** The crash to show before the app starts; while it is set, [vm] is not touched. */
    private var crash by mutableStateOf<CrashReport?>(null)
    private var actionPending = false

    override fun onResume() {
        super.onResume()
        if (crash == null) vm.reload()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        actionPending = true
        doPendingAction()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(ACTION_PENDING, actionPending)
    }

    /** Does what the intent asks for, once, and not while the crash screen is shown. */
    private fun doPendingAction() {
        if (!actionPending || crash != null) return
        actionPending = false
        handle(intent)
    }

    /** Entry points for assistants and shortcuts: "Say a plate" and text shared to the app. */
    private fun handle(intent: Intent?) {
        when (intent?.action) {
            ACTION_SAY_PLATE -> vm.requestVoice()
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let { vm.shareText(it) }
        }
    }

    /** The user is sent to another app (speech input, a file, a link) and comes back here: this activity has to stay. */
    private var sentAway = false

    @Suppress("OVERRIDE_DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        sentAway = true
        @Suppress("DEPRECATION")
        super.startActivityForResult(intent, requestCode, options)
    }

    override fun onStart() {
        super.onStart()
        sentAway = false
        LauncherIcon.hold()
    }

    override fun onStop() {
        super.onStop()
        if (!sentAway && !isChangingConfigurations) LauncherIcon.release(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Before the view model, which wants the icon of the rank at once.
        LauncherIcon.hold()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ShareImage.appName = getString(R.string.app_name)
        ShareImage.locale = resources.configuration.locales[0]
        crash = CrashLog.files.unseen()
        CrashLog.mark("start")
        // A recreated activity (rotation, language, after a crash) still holds the intent it was started with.
        actionPending = EntryAction.isPending(
            savedInstanceState?.getBoolean(ACTION_PENDING), intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0,
        )
        doPendingAction()
        setContent {
            val report = crash
            if (report == null) PlateQuestTheme(vm.themeMode, vm.dynamicColors) { PlateQuestApp(vm) }
            else {
                val store = AtlasStore(this)
                PlateQuestTheme(ThemeMode.of(store.themeMode), store.dynamicColors) {
                    CrashScreen(report) {
                        // With a full storage it is shown once more at the next start.
                        runCatching { CrashLog.files.markSeen() }.onFailure { CrashLog.note("mark crash seen", it) }
                        crash = null
                        doPendingAction()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_SAY_PLATE = "io.github.alexschmitz222.platequest.action.SAY_PLATE"
        private const val ACTION_PENDING = "action_pending"
    }
}
