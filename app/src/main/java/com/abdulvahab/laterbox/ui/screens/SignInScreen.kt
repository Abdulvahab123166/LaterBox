package com.abdulvahab.laterbox.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.abdulvahab.laterbox.ui.components.LaterBoxIcons

private const val YOUTUBE_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fm.youtube.com%2Fplaylist%3Flist%3DWL"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SignInScreen(
    onCaptureCookies: (silentIfNotReady: Boolean) -> Unit,
    onClose: () -> Unit
) {
    var isLoading by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf("") }
    var autoTriggered by remember { mutableStateOf(false) }
    val onYouTube = currentUrl.contains("youtube.com") && !currentUrl.contains("accounts.google.com")

    BackHandler(onBack = onClose)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = LaterBoxIcons.Back,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Connect Gmail",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (onYouTube) "Signed in — syncing Watch Later…"
                    else "Auto-closes once you sign in",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { onCaptureCookies(false) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (onYouTube) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (onYouTube) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.padding(end = 6.dp)
            ) {
                Icon(
                    imageVector = LaterBoxIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(4.dp))
                Text("Sync", fontWeight = FontWeight.SemiBold)
            }
        }

        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary
            )
        }

        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { context ->
                WebView(context).apply {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean = false

                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            isLoading = true
                            currentUrl = url.orEmpty()
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                            val finished = url.orEmpty()
                            currentUrl = finished
                            CookieManager.getInstance().flush()
                            // Automatically capture session and close the WebView as soon as Google redirects back to YouTube
                            if (!autoTriggered &&
                                finished.contains("youtube.com") &&
                                !finished.contains("accounts.google.com")
                            ) {
                                val raw = CookieManager.getInstance().getCookie("https://www.youtube.com").orEmpty()
                                if (raw.contains("SAPISID=") || raw.contains("SID=")) {
                                    autoTriggered = true
                                    onCaptureCookies(true)
                                }
                            }
                        }
                    }
                    loadUrl(YOUTUBE_LOGIN_URL)
                }
            }
        )
    }
}
