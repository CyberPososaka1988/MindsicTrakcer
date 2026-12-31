package com.mindsictrakcer.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mindsictrakcer.app.ui.MindsicApp
import com.mindsictrakcer.app.ui.theme.MindsicTheme

private data class SharedImportRequest(val uri: Uri, val requestId: Long)

class MainActivity : ComponentActivity() {
    private var sharedImport by mutableStateOf<SharedImportRequest?>(null)
    private var requestCounter = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        acceptShareIntent(intent)
        setContent {
            val request = sharedImport
            MindsicTheme {
                MindsicApp(
                    initialSharedUri = request?.uri,
                    importRequestId = request?.requestId ?: 0L
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptShareIntent(intent)
    }

    @Suppress("DEPRECATION")
    private fun acceptShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val uri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: return
        sharedImport = SharedImportRequest(uri, ++requestCounter)
    }
}
