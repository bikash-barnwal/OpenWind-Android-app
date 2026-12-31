package com.openwind.app

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.openwind.app.core.navigation.OpenWindNavHost
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleAuthRedirectIntent(intent)
        setContent {
            OpenWindNavHost()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthRedirectIntent(intent)
    }

    private fun handleAuthRedirectIntent(intent: Intent?) {
        val uri = intent?.data
        if (uri != null) {
            val scheme = uri.scheme
            val host = uri.host
            val path = uri.path
            val isCustomScheme = scheme == "com.business.jmv.openwind"
            val isWebCallback = (scheme == "https" || scheme == "http") &&
                    (host == "openwind.rokkalabs.com" || host == "localhost" || host == "10.0.2.2") &&
                    path?.contains("auth/callback") == true

            if (isCustomScheme || isWebCallback) {
                Log.d(TAG, "Received OAuth redirect URI: $uri")
                _authRedirectFlow.tryEmit(intent)
            }
        }
    }

    companion object {
        private const val TAG = "MainActivity"
        private val _authRedirectFlow = MutableSharedFlow<Intent>(extraBufferCapacity = 1)
        val authRedirectFlow = _authRedirectFlow.asSharedFlow()
    }
}
