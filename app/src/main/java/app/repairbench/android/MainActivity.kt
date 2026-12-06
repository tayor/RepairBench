package app.repairbench.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.fragment.app.FragmentActivity
import app.repairbench.android.ui.AppContainer
import app.repairbench.android.ui.MainViewModel
import app.repairbench.android.ui.RepairBenchApp

class MainActivity : FragmentActivity() {

    private val appContainer by lazy { AppContainer(applicationContext) }
    private val mainViewModel: MainViewModel by viewModels { MainViewModel.Factory(appContainer) }
    private val pendingDeepLink = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureDeepLink(intent)

        setContent {
            RepairBenchApp(
                viewModel = mainViewModel,
                incomingDeepLink = pendingDeepLink.value,
                onConsumeDeepLink = { pendingDeepLink.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        captureDeepLink(intent)
    }

    override fun onResume() {
        super.onResume()
        mainViewModel.onAppResumed()
    }

    override fun onPause() {
        super.onPause()
        mainViewModel.onAppPaused()
    }

    private fun captureDeepLink(intent: Intent?) {
        val data = intent?.dataString
        if (!data.isNullOrBlank() && data.startsWith("repairbench://", ignoreCase = true)) {
            pendingDeepLink.value = data
        }
    }
}
