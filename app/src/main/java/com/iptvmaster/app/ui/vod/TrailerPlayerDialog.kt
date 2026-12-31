package com.iptvmaster.app.ui.vod

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.iptvmaster.app.R
import com.iptvmaster.app.data.repository.TmdbRepository
import com.iptvmaster.app.ui.theme.IptvOnSurface
import com.iptvmaster.app.ui.theme.IptvOutline
import com.iptvmaster.app.ui.theme.IptvPrimary
import com.iptvmaster.app.ui.theme.IptvSurface

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TrailerPlayerDialog(
    movieTitle: String,
    youtubeKey: String,
    onDismiss: () -> Unit,
) {
    if (!TmdbRepository.isValidYoutubeKey(youtubeKey)) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE || config.screenWidthDp >= 600
    val headerHeightDp = 56.dp
    val maxWidthDp = (config.screenWidthDp * if (isLandscape) 0.70f else 0.90f).dp
    val maxHeightDp = (config.screenHeightDp * 0.70f).dp
    val maxVideoHeightDp = (maxHeightDp - headerHeightDp).coerceAtLeast(140.dp)
    // Keep exact 16:9 ratio while respecting BOTH 70% width and 70% height bounds.
    val videoWidthDp = minOf(maxWidthDp, maxVideoHeightDp * (16f / 9f))
    val closeFocusRequester = remember { FocusRequester() }

    val baseUrl = remember(context.packageName) { "https://${context.packageName}/" }
    val embedHtml = remember(youtubeKey) {
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <meta name="referrer" content="strict-origin-when-cross-origin" />
          <style>
            html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
            iframe { border: 0; width: 100%; height: 100%; }
          </style>
        </head>
        <body>
          <iframe
            src="https://www.youtube-nocookie.com/embed/$youtubeKey?autoplay=1&rel=0&playsinline=1&modestbranding=1"
            allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
            referrerpolicy="strict-origin-when-cross-origin"
            allowfullscreen>
          </iframe>
        </body>
        </html>
        """.trimIndent()
    }
    val watchUrl = remember(youtubeKey) {
        "https://www.youtube.com/watch?v=$youtubeKey"
    }

    LaunchedEffect(Unit) {
        runCatching { closeFocusRequester.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.76f)),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.width(videoWidthDp),
                shape = RoundedCornerShape(16.dp),
                color = IptvSurface,
                border = BorderStroke(1.dp, IptvOutline.copy(alpha = 0.65f)),
                tonalElevation = 8.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.vod_trailer_dialog_title, movieTitle),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = IptvOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val openYoutubeAction = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(watchUrl)))
                                }
                                onDismiss()
                            }
                            if (videoWidthDp < 440.dp) {
                                IconButton(onClick = openYoutubeAction) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = stringResource(R.string.vod_trailer_open_youtube),
                                        tint = IptvPrimary,
                                    )
                                }
                            } else {
                                TextButton(onClick = openYoutubeAction) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = IptvPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.vod_trailer_open_youtube),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = IptvPrimary,
                                        modifier = Modifier.padding(start = 4.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.focusRequester(closeFocusRequester),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = IptvOnSurface,
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black),
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                    setBackgroundColor(AndroidColor.BLACK)
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.allowFileAccess = false
                                    settings.allowContentAccess = false
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    webChromeClient = WebChromeClient()
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                        ): Boolean = !isAllowedTrailerUrl(request?.url)
                                    }
                                }
                            },
                            update = { view ->
                                val loadKey = "$baseUrl|$youtubeKey"
                                if (view.tag != loadKey) {
                                    view.tag = loadKey
                                    // Explicit HTTPS baseUrl supplies a valid Referer header to avoid YouTube Error 153.
                                    view.loadDataWithBaseURL(baseUrl, embedHtml, "text/html", "utf-8", null)
                                }
                            },
                            onRelease = { view ->
                                runCatching {
                                    view.stopLoading()
                                    view.loadUrl("about:blank")
                                    view.onPause()
                                    view.removeAllViews()
                                    view.destroy()
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

private val ALLOWED_TRAILER_HOSTS = setOf(
    "youtube.com",
    "youtube-nocookie.com",
    "googlevideo.com",
    "ytimg.com",
)

internal fun isAllowedTrailerUrl(uri: Uri?): Boolean {
    if (uri == null) return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase() ?: return false
    return ALLOWED_TRAILER_HOSTS.any { allowed ->
        host == allowed || host.endsWith(".$allowed")
    }
}
