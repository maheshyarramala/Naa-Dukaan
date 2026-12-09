package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.core.KiranaNotificationHelper
import com.example.ui.NaaKiranaApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingNotificationRoute = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractNotificationRoute(intent)
        val appContainer = (application as NaaKiranaApplication).container
        setContent {
            val targetRoute by pendingNotificationRoute.collectAsStateWithLifecycle()
            NaaKiranaApp(
                container = appContainer,
                pendingNotificationRoute = targetRoute,
                onConsumeNotificationRoute = { pendingNotificationRoute.value = null },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        val appContainer = (application as? NaaKiranaApplication)?.container ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                appContainer.subscriptionRepository.syncActivePurchasesSilently()
            } catch (_: Exception) {
                // Ignore if Play Store billing service is unavailable on this device
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationRoute(intent)
    }

    private fun extractNotificationRoute(intent: Intent?) {
        val route = intent?.getStringExtra(KiranaNotificationHelper.EXTRA_TARGET_ROUTE)
        if (!route.isNullOrBlank()) {
            pendingNotificationRoute.value = route
            intent.removeExtra(KiranaNotificationHelper.EXTRA_TARGET_ROUTE)
        }
    }
}
