package com.ngstudio.brainlogic.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ngstudio.brainlogic.ui.Nav
import com.ngstudio.brainlogic.ui.components.Ico
import com.ngstudio.brainlogic.ui.components.RoundButton
import com.ngstudio.brainlogic.ui.components.Title
import com.ngstudio.brainlogic.ui.theme.T

/** Terms of Use / Privacy Policy: game-themed HTML pages shipped in assets/legal (offline). */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LegalScreen(page: String) {
    val c = T.c
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom))).statusBarsPadding().displayCutoutPadding().navigationBarsPadding()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Ico.BACK, { Nav.pop() })
            Spacer(Modifier.width(14.dp))
            Title(if (page == "terms") "TERMS OF USE" else "PRIVACY POLICY", 24)
        }
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(c.bgTop.toArgb())
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean = true
                    }
                    loadUrl("file:///android_asset/legal/$page.html")
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
