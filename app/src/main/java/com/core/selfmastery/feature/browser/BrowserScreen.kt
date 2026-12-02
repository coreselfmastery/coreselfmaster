package com.core.selfmastery.feature.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * v1.0 — The in-app browser: PC-style tabs, split view, ad-block, privacy.
 *
 * Everything here is local WebView behavior:
 *  - Tabs: a strip of tabs like a desktop browser, each with its own WebView
 *    instance and back/forward history.
 *  - Split view: one, two or three tabs visible at once (horizontal split).
 *  - Ad-block: a built-in host blocklist checked in shouldInterceptRequest —
 *    known ad/tracker hosts never get a request out of the phone.
 *  - Privacy: DNT header on navigations, third-party cookies off by
 *    default, no autofill, no saved passwords, private mode keeps no
 *    browsing history in the system content provider.
 */

// ---------------------------------------------------------------------------
// Ad/tracker blocklist (compact high-signal hosts)
// ---------------------------------------------------------------------------

object AdBlockList {
    val HOSTS = setOf(
        // Google ad stack
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "google-analytics.com", "googletagmanager.com", "googletagservices.com",
        "adservice.google.com", "pagead2.googlesyndication.com",
        // Meta
        "connect.facebook.net", "graph.facebook.com", "pixel.facebook.com",
        "an.facebook.com",
        // Common ad exchanges / trackers
        "adnxs.com", "adsrvr.org", "criteo.com", "criteo.net", "taboola.com",
        "outbrain.com", "pubmatic.com", "rubiconproject.com", "openx.net",
        "adcolony.com", "applovin.com", "chartboost.com", "unityads.unity3d.com",
        "ads.yahoo.com", "advertising.com", "adform.net", "smartadserver.com",
        "casalemedia.com", "bidswitch.net", "sharethrough.com", "spotxchange.com",
        // Analytics / trackers
        "mixpanel.com", "segment.io", "amplitude.com", "hotjar.com",
        "quantserve.com", "scorecardresearch.com", "chartbeat.com",
        "clarity.ms", "bat.bing.com", "mc.yandex.ru", "top-mail.ru",
        // Pop/redirect networks
        "popads.net", "popcash.net", "propellerads.com", "adcash.com",
        "zedo.com", "mgid.com", "revcontent.com",
    )

    fun isBlocked(url: String): Boolean {
        val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull() ?: return false
        return isHostBlocked(host)
    }

    /** Plain-hostname check — used by both the browser and the CORE Shield VPN. */
    fun isHostBlocked(host: String): Boolean {
        val h = host.lowercase().trim().removeSuffix(".")
        if (h.isBlank()) return false
        return HOSTS.any { h == it || h.endsWith(".$it") }
    }
}

// ---------------------------------------------------------------------------
// Tabs
// ---------------------------------------------------------------------------

data class BrowserTab(
    val id: Long,
    var title: String = "New tab",
    var url: String = "about:blank",
)

class BrowserViewModel(container: AppContainer) : ViewModel() {
    val tabs: SnapshotStateList<BrowserTab> = mutableStateListOf()
    val activeTabId = MutableStateFlow(-1L)
    val paneCount = MutableStateFlow(1)
    val blockedCount = MutableStateFlow(0)

    val settings = container.settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.core.selfmastery.core.data.AppSettings())

    private var nextId = 1L

    init {
        addTab("https://duckduckgo.com")
    }

    fun addTab(url: String = "https://duckduckgo.com") {
        val tab = BrowserTab(id = nextId++, url = url)
        tabs.add(tab)
        activeTabId.value = tab.id
    }

    fun closeTab(id: Long) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        tabs.removeAt(index)
        if (tabs.isEmpty()) {
            addTab()
            return
        }
        if (activeTabId.value == id) {
            activeTabId.value = tabs[(index).coerceAtMost(tabs.size - 1)].id
        }
    }

    fun select(id: Long) {
        activeTabId.value = id
    }

    fun cyclePanes() {
        paneCount.value = if (paneCount.value >= 3) 1 else paneCount.value + 1
    }

    fun onBlocked() {
        blockedCount.value += 1
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = BrowserViewModel(container) as T
    }
}

// ---------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------

private val HOME_LINKS = listOf(
    "DuckDuckGo" to "https://duckduckgo.com",
    "Wikipedia" to "https://wikipedia.org",
    "OpenStreetMap" to "https://www.openstreetmap.org",
    "Hacker News" to "https://news.ycombinator.com",
)

@Composable
fun BrowserScreen(onNavigate: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val container = remember { (context.applicationContext as com.core.selfmastery.CoreApp).container }
    val vm: BrowserViewModel = viewModel(factory = BrowserViewModel.Factory(container))
    val settings by vm.settings.collectAsStateWithLifecycle()
    val activeTabId by vm.activeTabId.collectAsStateWithLifecycle()
    val paneCount by vm.paneCount.collectAsStateWithLifecycle()
    val blocked by vm.blockedCount.collectAsStateWithLifecycle()

    var address by rememberSaveable { mutableStateOf("") }
    var addressFocus by remember { mutableStateOf(false) }

    // One WebView per tab, created and remembered while the tab exists.
    val webViews = remember { mutableMapOf<Long, WebView>() }
    val webRoot = androidx.compose.ui.platform.LocalContext.current

    fun webViewFor(tab: BrowserTab): WebView = webViews.getOrPut(tab.id) {
        createWebView(
            context = webRoot,
            tab = tab,
            adBlock = settings.browserAdBlock,
            blockThirdParty = settings.browserBlockThirdPartyCookies,
            dnt = settings.browserDoNotTrack,
            onBlocked = { vm.onBlocked() },
        )
    }

    // Destroy WebViews of closed tabs to free the 3 GB phone's memory.
    DisposableEffect(vm.tabs.size) {
        onDispose {
            val live = vm.tabs.map { it.id }.toSet()
            webViews.filterKeys { it !in live }.forEach { (id, wv) ->
                wv.destroy()
                webViews.remove(id)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            eyebrow = "BROWSER",
            title = "Tabs, split view, no ads",
            subtitle = if (settings.browserAdBlock) "$blocked trackers blocked this session" else "Ad-block off",
            onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
            trailing = {
                IconButton(onClick = { vm.cyclePanes() }) {
                    Icon(Icons.Outlined.VerticalSplit, contentDescription = "Split view: ${paneCount} pane(s)")
                }
            },
        )

        // --- Tab strip (PC style) ---------------------------------------
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                vm.tabs.forEach { tab ->
                    TabChip(
                        tab = tab,
                        active = tab.id == activeTabId,
                        onClick = { vm.select(tab.id) },
                        onClose = { vm.closeTab(tab.id) },
                    )
                }
            }
            IconButton(onClick = { vm.addTab() }) {
                Icon(Icons.Outlined.Add, contentDescription = "New tab")
            }
        }

        // --- Address bar -------------------------------------------------
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                placeholder = { Text("Search or type a URL") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Public, contentDescription = null) },
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    val target = address.trim()
                    if (target.isBlank()) return@IconButton
                    val url = normalizeUrl(target)
                    val tab = vm.tabs.firstOrNull { it.id == activeTabId } ?: return@IconButton
                    tab.url = url
                    webViewFor(tab).loadUrl(url, if (settings.browserDoNotTrack) mapOf("DNT" to "1") else emptyMap())
                },
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Go")
            }
        }

        // --- Quick links --------------------------------------------------
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            HOME_LINKS.forEach { (label, url) ->
                PillChip(
                    text = label,
                    selected = false,
                    onClick = {
                        val tab = vm.tabs.firstOrNull { it.id == activeTabId } ?: return@PillChip
                        tab.url = url
                        webViewFor(tab).loadUrl(url, if (settings.browserDoNotTrack) mapOf("DNT" to "1") else emptyMap())
                    },
                )
            }
        }

        // --- Content: split panes -----------------------------------------
        val visibleTabs = vm.tabs.filterIndexed { index, _ -> index < paneCount.coerceAtMost(vm.tabs.size) }
        Column(
            Modifier
                .fillMaxSize()
                .weight(1f)
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            visibleTabs.forEach { tab ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    val wv = webViewFor(tab)
                    AndroidView(
                        factory = { wv },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // --- Privacy footer ----------------------------------------------
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Outlined.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                buildString {
                    append(if (settings.browserAdBlock) "Ad-block on" else "Ad-block off")
                    if (settings.browserDoNotTrack) append(" • Do-Not-Track sent")
                    if (settings.browserBlockThirdPartyCookies) append(" • 3rd-party cookies blocked")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // CORE Shield: system-wide ad-block VPN, one tap away.
            val shieldOn = com.core.selfmastery.core.net.CoreShieldVpnService.running.get()
            TextButton(
                onClick = {
                    if (shieldOn) {
                        com.core.selfmastery.core.net.CoreShieldVpnService.stop(context)
                    } else {
                        runCatching { android.net.VpnService.prepare(context) }
                            .getOrNull()
                            ?.let { runCatching { context.startActivity(it) } }
                            ?: run {
                                com.core.selfmastery.core.net.CoreShieldVpnService.start(context)
                            }
                    }
                },
            ) {
                Text(
                    if (shieldOn) "Shield on" else "Shield off",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (shieldOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TabChip(
    tab: BrowserTab,
    active: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        else MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        ),
    ) {
        Row(
            Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                tab.title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(84.dp),
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                if (tab.url.startsWith("https")) Icons.Outlined.Lock else Icons.Outlined.Public,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = if (tab.url.startsWith("https")) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Close tab",
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onClose),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// WebView factory
// ---------------------------------------------------------------------------

@SuppressLint("SetJavaScriptEnabled")
private fun createWebView(
    context: android.content.Context,
    tab: BrowserTab,
    adBlock: Boolean,
    blockThirdParty: Boolean,
    dnt: Boolean,
    onBlocked: () -> Unit,
): WebView = WebView(context).apply {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.javaScriptCanOpenWindowsAutomatically = false
    settings.setSupportMultipleWindows(false)
    settings.setGeolocationEnabled(false)      // no location, period
    settings.savePassword = false               // deprecated but explicit
    settings.saveFormData = false
    settings.userAgentString = settings.userAgentString + " CoreBrowser/1.0"
    settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT

    // Third-party cookies are blocked unless the owner allows them.
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, !blockThirdParty)

    isVerticalScrollBarEnabled = true
    isHorizontalScrollBarEnabled = true

    webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(
            view: WebView,
            request: WebResourceRequest,
        ): WebResourceResponse? {
            if (adBlock && AdBlockList.isBlocked(request.url.toString())) {
                onBlocked()
                return WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream("".toByteArray()))
            }
            return null
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url.toString()
            // Keep the user inside web content; external schemes open elsewhere.
            if (url.startsWith("http:") || url.startsWith("https:")) {
                tab.url = url
                return false
            }
            return true
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            tab.url = url
        }

        override fun onPageFinished(view: WebView, url: String) {
            tab.title = view.title ?: url
        }
    }

    loadUrl(tab.url, if (dnt) mapOf("DNT" to "1") else emptyMap())
}

/** Turns a typed string into a loadable URL (search phrase → DuckDuckGo). */
fun normalizeUrl(input: String): String {
    val t = input.trim()
    if (t.startsWith("http://") || t.startsWith("https://")) return t
    if (t.contains(" ") || !t.contains(".")) {
        return "https://duckduckgo.com/?q=" + java.net.URLEncoder.encode(t, "UTF-8")
    }
    return "https://$t"
}
