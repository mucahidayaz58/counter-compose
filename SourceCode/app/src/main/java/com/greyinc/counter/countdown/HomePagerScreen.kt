// file: com/greyinc/counter/ui/home/HomePagerScreen.kt
package com.greyinc.counter.ui.home

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.greyinc.counter.BuildConfig
import com.greyinc.counter.service.CountdownService
import com.greyinc.counter.service.CountdownService.Companion.ACTION_APP_BACKGROUND
import com.greyinc.counter.service.CountdownService.Companion.ACTION_APP_FOREGROUND
import com.greyinc.counter.service.CountdownService.Companion.ACTION_SNAPSHOT
import com.greyinc.counter.service.CountdownService.Companion.ACTION_SNAPSHOT_REQUEST
import com.greyinc.counter.service.CountdownService.Companion.EXTRA_REMAINING_MS
import com.greyinc.counter.service.CountdownService.Companion.EXTRA_RUNNING
import com.greyinc.counter.service.CountdownService.Companion.EXTRA_TOTAL_MS
import com.greyinc.counter.components.CountdownUiSync
import com.greyinc.counter.ui.countdown.CountdownUiState
import com.greyinc.counter.ui.stopwatch.StopwatchScreen
import com.greyinc.counter.ui.stopwatch.StopwatchUiState
import com.greyinc.counter.util.formatTime
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/* ------------------ EKRAN & STİL ENUM’LARI ------------------ */
enum class HomeScreen { MAIN, THEME_PICKER }
enum class CountdownStyle {
    VORTEX, AURORA_GLASS, MINIMAL_NEON, AURORA_GLASS_NEBULA, AURORA_GLASS_NEBULA_ORIGINAL
}

/* ------------------ Responsive yardımcılar ------------------ */
@DelicateCoroutinesApi
@Stable
private data class WindowInfo(
    val widthDp: Int,
    val heightDp: Int,
    val scale: Float,
    val isLandscape: Boolean,
    val sizeClass: SizeClass
)
private enum class SizeClass { Compact, Medium, Expanded }

@OptIn(DelicateCoroutinesApi::class)
@Composable private fun rememberWindowInfo(): WindowInfo {
    val cfg = LocalConfiguration.current
    val w = cfg.screenWidthDp
    val h = cfg.screenHeightDp
    val isLand = w > h
    val sizeClass = when {
        w >= 840 -> SizeClass.Expanded
        w >= 600 -> SizeClass.Medium
        else -> SizeClass.Compact
    }
    val scale = (w / 360f).coerceIn(0.80f, 1.80f)
    return remember(w, h, isLand, sizeClass) { WindowInfo(w, h, scale, isLand, sizeClass) }
}
@OptIn(DelicateCoroutinesApi::class)
@Composable private fun sdp(base: Dp): Dp { val win = rememberWindowInfo(); return (base.value * win.scale).dp }
@Composable private fun sdpPx(base: Dp): Float = with(LocalDensity.current) { sdp(base).toPx() }
@OptIn(DelicateCoroutinesApi::class)
@Composable private fun sdpText(spBase: TextUnit): TextUnit {
    val win = rememberWindowInfo()
    return (spBase.value * (0.9f + 0.1f * win.scale.coerceAtMost(1.4f))).sp
}
@OptIn(DelicateCoroutinesApi::class)
@Composable private fun suggestStageSize(): Dp {
    val win = rememberWindowInfo()
    val short = min(win.widthDp, win.heightDp).dp
    val pct = when (win.sizeClass) {
        SizeClass.Expanded -> if (win.isLandscape) 0.62f else 0.66f
        SizeClass.Medium   -> if (win.isLandscape) 0.64f else 0.70f
        SizeClass.Compact  -> if (win.isLandscape) 0.66f else 0.74f
    }
    return short * pct
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun HomePagerScreen(
    countdownState: CountdownUiState,
    onToggleCountdown: () -> Unit,
    onResetCountdown: () -> Unit,
    onOpenPicker: (Boolean) -> Unit,
    onApplyDuration: (h: Int, m: Int, s: Int) -> Unit,
    stopwatchState: StopwatchUiState,
    onStartStopwatch: () -> Unit,
    onLapStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0) { 2 }

    var countdownStyle by rememberSaveable { mutableStateOf(CountdownStyle.VORTEX) }
    var screen by rememberSaveable { mutableStateOf(HomeScreen.MAIN) }

    val context = LocalContext.current

    // ⬇️ BU SATIR: countdownRunning değerini composable kapsamda tut
    val countdownRunningRef = rememberUpdatedState(countdownState.isRunning)

    // Reklam SDK init + interstitial yükle
    LaunchedEffect(Unit) {
        MobileAds.initialize(context) {}
        Ads.loadInterstitial(context)
    }

    // App ön plana geldiğinde servisle köprü kur + snapshot iste (Sadece Countdown)
    LaunchedEffect(Unit) {
        context.startService(Intent(context, CountdownService::class.java).setAction(ACTION_APP_FOREGROUND))
        context.startService(Intent(context, CountdownService::class.java).setAction(ACTION_SNAPSHOT_REQUEST))
    }

    // === SNAPSHOT alıcısı — Tek satırda, her API seviyesinde güvenli kayıt ===
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != ACTION_SNAPSHOT) return
                val remaining = intent.getLongExtra(EXTRA_REMAINING_MS, -1L)
                val total = intent.getLongExtra(EXTRA_TOTAL_MS, -1L)
                val running = intent.getBooleanExtra(EXTRA_RUNNING, false)
                CountdownUiSync.deliver(remaining, total, running)
                Log.d("Snapshot", "remaining=$remaining total=$total running=$running")
            }
        }
        val filter = IntentFilter(ACTION_SNAPSHOT)

        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val lifecycle = ProcessLifecycleOwner.get().lifecycle
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> {
                    context.startService(
                        Intent(context, CountdownService::class.java).setAction(ACTION_APP_FOREGROUND)
                    )
                    context.startService(
                        Intent(context, CountdownService::class.java).setAction(ACTION_SNAPSHOT_REQUEST)
                    )
                }
                Lifecycle.Event.ON_STOP -> {
                    // ⬇️ Burada composable API çağrısı yok; sadece .value okunuyor
                    if (countdownRunningRef.value) {
                        ContextCompat.startForegroundService(
                            context,
                            Intent(context, CountdownService::class.java).setAction(ACTION_APP_BACKGROUND)
                        )
                    }
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            lifecycle.removeObserver(obs)
        }
    }

    // === Geri sayım bitişinde ses + interstitial ===
    var playedForThisCompletion by remember { mutableStateOf(false) }
    var lastRemaining by remember { mutableStateOf(countdownState.remainingMs) }
    val currentAlarm = remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(countdownState.remainingMs, countdownState.isRunning) {
        if (countdownState.remainingMs > 0 && lastRemaining <= 0) {
            playedForThisCompletion = false
            stopLoopingAlarm(currentAlarm)
        }
        lastRemaining = countdownState.remainingMs
    }
    DisposableEffect(Unit) { onDispose { stopLoopingAlarm(currentAlarm) } }

    LaunchedEffect(countdownState.remainingMs) {
        if (countdownState.remainingMs <= 0 && !playedForThisCompletion) {
            startLoopingAlarm(context, currentAlarm)
            vibrateOnce(context)
            playedForThisCompletion = true
            Ads.maybeShowInterstitial(context, coolDownMs = 45_000)
        }
    }

    when (screen) {
        HomeScreen.THEME_PICKER -> {
            ThemeSelectionScreen(
                selected = countdownStyle,
                onBack = { screen = HomeScreen.MAIN },
                onSelect = { style -> countdownStyle = style; screen = HomeScreen.MAIN }
            )
        }
        HomeScreen.MAIN -> {
            val outerPad = sdp(12.dp)
            val between = sdp(8.dp)

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color.Transparent)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    com.greyinc.counter.ui.components.LivelyAuroraBackground()

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(outerPad)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val title = if (pagerState.currentPage == 0) "Zamanlayıcı" else "Kronometre"
                            Text(
                                text = title,
                                color = Color(0xFFEDE7FF),
                                fontSize = sdpText(22.sp),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0x22000000))
                                        ),
                                        shape = RoundedCornerShape(sdp(6.dp))
                                    )
                                    .padding(horizontal = sdp(10.dp), vertical = sdp(4.dp))
                            )
                            TextButton(onClick = { screen = HomeScreen.THEME_PICKER }) {
                                Text("Tema Seç", fontSize = sdpText(14.sp))
                            }
                        }

                        Spacer(Modifier.height(between))

                        TabRow(
                            selectedTabIndex = pagerState.currentPage,
                            containerColor = Color(0x11000000),
                            contentColor = Color(0xFFEDE7FF),
                            divider = {},
                            indicator = { positions ->
                                TabRowDefaults.Indicator(
                                    modifier = Modifier
                                        .tabIndicatorOffset(positions[pagerState.currentPage]),
                                    color = Color(0xFFB388FF),
                                    height = sdp(3.dp)
                                )
                            }
                        ) {
                            Tab(
                                selected = pagerState.currentPage == 0,
                                onClick = {
                                    Ads.maybeShowInterstitial(context, 90_000)
                                    scope.launch { pagerState.animateScrollToPage(0) }
                                },
                                text = { Text("Zamanlayıcı", fontSize = sdpText(14.sp)) }
                            )
                            Tab(
                                selected = pagerState.currentPage == 1,
                                onClick = {
                                    Ads.maybeShowInterstitial(context, 90_000)
                                    scope.launch { pagerState.animateScrollToPage(1) }
                                },
                                text = { Text("Kronometre", fontSize = sdpText(14.sp)) }
                            )
                        }

                        Spacer(Modifier.height(between))

                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = true,
                            flingBehavior = PagerDefaults.flingBehavior(state = pagerState),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) { page ->
                            when (page) {
                                0 -> {
                                    when (countdownStyle) {
                                        CountdownStyle.VORTEX -> VortexHoloScreen(
                                            state = countdownState,
                                            onToggle = {
                                                onToggleCountdown()
                                                Ads.maybeShowInterstitial(context, 75_000)
                                            },
                                            onReset = {
                                                stopLoopingAlarm(currentAlarm)
                                                playedForThisCompletion = false
                                                onResetCountdown()
                                            },
                                            onApplyDuration = { h, m, s ->
                                                stopLoopingAlarm(currentAlarm)
                                                playedForThisCompletion = false
                                                onApplyDuration(h, m, s)
                                            },
                                            showTitle = false,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        CountdownStyle.AURORA_GLASS -> AuroraGlassScreen(
                                            state = countdownState,
                                            onToggle = {
                                                onToggleCountdown()
                                                Ads.maybeShowInterstitial(context, 75_000)
                                            },
                                            onReset = {
                                                stopLoopingAlarm(currentAlarm)
                                                playedForThisCompletion = false
                                                onResetCountdown()
                                            },
                                            onApplyDuration = { h, m, s ->
                                                stopLoopingAlarm(currentAlarm)
                                                playedForThisCompletion = false
                                                onApplyDuration(h, m, s)
                                            },
                                            showTitle = false,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        CountdownStyle.MINIMAL_NEON -> MinimalNeonScreen(
                                            state = countdownState,
                                            onToggle = {
                                                onToggleCountdown()
                                                Ads.maybeShowInterstitial(context, 75_000)
                                            },
                                            onReset = {
                                                stopLoopingAlarm(currentAlarm)
                                                playedForThisCompletion = false
                                                onResetCountdown()
                                            },
                                            onApplyDuration = { h, m, s ->
                                                stopLoopingAlarm(currentAlarm)
                                                playedForThisCompletion = false
                                                onApplyDuration(h, m, s)
                                            },
                                            showTitle = false,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        CountdownStyle.AURORA_GLASS_NEBULA -> AuroraGlassNebulaScreen(
                                            state = countdownState,
                                            onToggle = {
                                                onToggleCountdown()
                                                Ads.maybeShowInterstitial(context, 75_000)
                                            },
                                            onReset = {
                                                stopLoopingAlarm(currentAlarm)
                                                playedForThisCompletion = false
                                                onResetCountdown()
                                            },
                                            onApplyDuration = { h, m, s ->
                                                stopLoopingAlarm(currentAlarm)
                                                playedForThisCompletion = false
                                                onApplyDuration(h, m, s)
                                            },
                                            showTitle = false,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        CountdownStyle.AURORA_GLASS_NEBULA_ORIGINAL -> {
                                            com.greyinc.counter.countdown.CountdownScreen(
                                                state = countdownState,
                                                onToggle = {
                                                    onToggleCountdown()
                                                    Ads.maybeShowInterstitial(context, 75_000)
                                                },
                                                onReset = {
                                                    stopLoopingAlarm(currentAlarm)
                                                    playedForThisCompletion = false
                                                    onResetCountdown()
                                                },
                                                onOpenPicker = onOpenPicker,
                                                onApplyDuration = { h, m, s ->
                                                    stopLoopingAlarm(currentAlarm)
                                                    playedForThisCompletion = false
                                                    onApplyDuration(h, m, s)
                                                },
                                                showTitle = true,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                                1 -> StopwatchScreen(
                                    state = stopwatchState,
                                    onStartStop = {
                                        onStartStopwatch()
                                        Ads.maybeShowInterstitial(context, 75_000)
                                    },
                                    onLap = { onLapStopwatch() },
                                    onReset = { onResetStopwatch() },
                                    showTitle = false,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = sdp(8.dp))
                                )
                            }
                        }
                    }
                }

                // Alt Banner — adaptif
                Spacer(Modifier.height(sdp(4.dp)))
                BannerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = sdp(6.dp))
                )
            }
        }
    }
}


/* ------------------ Banner ------------------ */
@Composable
private fun BannerBox(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = sdp(6.dp))
            .clip(RoundedCornerShape(sdp(12.dp)))
            .background(Color(0x11000000))
            .border(1.dp, Color.White.copy(0.08f), RoundedCornerShape(sdp(12.dp))),
        factory = { ctx ->
            com.google.android.gms.ads.AdView(ctx).apply {
                adUnitId = Ads.BANNER_ID

                val activity = ctx as? Activity
                val density = ctx.resources.displayMetrics.density
                val widthDp = ((ctx.resources.displayMetrics.widthPixels) / density).toInt()
                val adSize = if (activity != null)
                    AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, widthDp)
                else AdSize.BANNER
                setAdSize(adSize)

                adListener = object : AdListener() {
                    override fun onAdLoaded() { Log.d("Ads", "Banner loaded") }
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        Log.e("Ads", "Banner failed: ${error.code} / ${error.message}")
                    }
                }
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}

/* ------------------ Tema Seçimi ------------------ */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSelectionScreen(
    selected: CountdownStyle,
    onBack: () -> Unit,
    onSelect: (CountdownStyle) -> Unit
) {
    val pad = sdp(16.dp)
    val cardRadius = sdp(18.dp)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tema Seç", fontSize = sdpText(18.sp)) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Geri", fontSize = sdpText(14.sp)) }
                }
            )
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = pad, vertical = sdp(8.dp)),
            verticalArrangement = Arrangement.spacedBy(sdp(16.dp)),
            contentPadding = PaddingValues(bottom = sdp(24.dp))
        ) {
            item {
                ThemeCard(
                    title = "Vortex (Neon Holographic) — Yeni",
                    subtitle = "Spiral akış, holografik şeritler, orbit parçacıklar",
                    selected = selected == CountdownStyle.VORTEX,
                    preview = { ThemePreviewVortex() },
                    onClick = { onSelect(CountdownStyle.VORTEX) },
                    radius = cardRadius
                )
            }
            item {
                ThemeCard(
                    title = "Aurora + Glass",
                    subtitle = "Aurora degrade, cam efektli progress",
                    selected = selected == CountdownStyle.AURORA_GLASS,
                    preview = { ThemePreviewAurora() },
                    onClick = { onSelect(CountdownStyle.AURORA_GLASS) },
                    radius = cardRadius
                )
            }
            item {
                ThemeCard(
                    title = "Minimal Neon",
                    subtitle = "Sade, kontrastlı, neon vurgulu",
                    selected = selected == CountdownStyle.MINIMAL_NEON,
                    preview = { ThemePreviewMinimal() },
                    onClick = { onSelect(CountdownStyle.MINIMAL_NEON) },
                    radius = cardRadius
                )
            }
            item {
                ThemeCard(
                    title = "Aurora + Glass (Nebula)",
                    subtitle = "Parçacıklar, tick’ler ve glow başı",
                    selected = selected == CountdownStyle.AURORA_GLASS_NEBULA,
                    preview = { ThemePreviewAurora() },
                    onClick = { onSelect(CountdownStyle.AURORA_GLASS_NEBULA) },
                    radius = cardRadius
                )
            }
        }
    }
}

@Composable
private fun ThemeCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    preview: @Composable () -> Unit,
    onClick: () -> Unit,
    radius: Dp
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(Color(0x1518181E))
            .border(1.dp, Color.White.copy(0.08f), RoundedCornerShape(radius))
            .clickable { onClick() }
            .padding(sdp(12.dp))
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = sdpText(18.sp), fontWeight = FontWeight.SemiBold)
                Text(subtitle, fontSize = sdpText(13.sp), color = Color(0xFFB7B7C2))
            }
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF76EFFF))
            }
        }
        Spacer(Modifier.height(sdp(12.dp)))
        Box(
            Modifier
                .fillMaxWidth()
                .height(sdp(120.dp))
                .clip(RoundedCornerShape(sdp(14.dp)))
                .background(Color(0xFF0A0A14))
                .border(1.dp, Color.White.copy(0.06f), RoundedCornerShape(sdp(14.dp))),
            contentAlignment = Alignment.Center
        ) { preview() }
    }
}

/* ------------------ Kontroller ------------------ */
@Composable
private fun CountdownControls(
    running: Boolean,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onOpenPicker: () -> Unit,
    onQuickPick: (secondsTotal: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(sdp(22.dp)))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(sdp(22.dp)))
            .padding(sdp(14.dp))
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            QuickChip("1 dk") { onQuickPick(60) }
            QuickChip("5 dk") { onQuickPick(5 * 60) }
            QuickChip("10 dk") { onQuickPick(10 * 60) }
            OutlinedButton(
                onClick = onOpenPicker,
                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE0D9FF)),
                border = BorderStroke(1.dp, Color(0x55FFFFFF))
            ) { Text("Özel", fontSize = sdpText(13.sp)) }
        }

        Spacer(Modifier.height(sdp(12.dp)))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onReset,
                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE0D9FF)),
                border = BorderStroke(1.dp, Color(0x66FFFFFF))
            ) {
                Icon(Icons.Filled.Replay, contentDescription = null, tint = Color(0xFFE0D9FF))
                Spacer(Modifier.width(sdp(6.dp)))
                Text("Sıfırla", fontSize = sdpText(13.sp))
            }

            val big = sdp(74.dp)
            Box(
                modifier = Modifier
                    .size(big)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF6DE4FF), Color(0xFF7C4DFF)))
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = onToggle, modifier = Modifier.size(big)) {
                    Icon(
                        imageVector = if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (running) "Duraklat" else "Başlat",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable private fun QuickChip(text: String, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(text, color = Color(0xFFEDE7FF), fontSize = sdpText(12.sp)) },
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        colors = AssistChipDefaults.assistChipColors(containerColor = Color.White.copy(alpha = 0.07f)),
        modifier = Modifier.height(sdp(36.dp))
    )
}

/* ------------------ Süre Seçimi (alt sayfa) ------------------ */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun DurationBottomSheet(
    initialH: Int,
    initialM: Int,
    initialS: Int,
    onDismiss: () -> Unit,
    onConfirm: (h: Int, m: Int, s: Int) -> Unit
) {
    var h by rememberSaveable { mutableStateOf(initialH.coerceIn(0, 99)) }
    var m by rememberSaveable { mutableStateOf(initialM.coerceIn(0, 59)) }
    var s by rememberSaveable { mutableStateOf(initialS.coerceIn(0, 59)) }

    val sheetState: SheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = false)

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = {},
        containerColor = Color(0xFF10111B),
        contentColor = Color(0xFFEDE7FF)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = sdp(18.dp), vertical = sdp(8.dp)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Süre Ayarla", fontSize = sdpText(18.sp), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(sdp(8.dp)))

            Box(
                Modifier
                    .clip(RoundedCornerShape(sdp(14.dp)))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(sdp(14.dp)))
                    .padding(horizontal = sdp(14.dp), vertical = sdp(8.dp))
            ) { Text("${two(h)}:${two(m)}:${two(s)}", fontSize = sdpText(22.sp), fontWeight = FontWeight.Bold) }

            Spacer(Modifier.height(sdp(12.dp)))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimeWheel("Saat", 0..99, h) { h = it }
                TimeWheel("Dakika", 0..59, m) { m = it }
                TimeWheel("Saniye", 0..59, s) { s = it }
            }

            Spacer(Modifier.height(sdp(14.dp)))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(sdp(10.dp))
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE0D9FF)),
                    border = BorderStroke(1.dp, Color(0x55FFFFFF))
                ) { Text("İptal") }

                Button(
                    onClick = { onConfirm(h, m, s) },
                    enabled = (h + m + s) > 0,
                    modifier = Modifier.weight(1f)
                ) { Text("Uygula") }
            }

            Spacer(Modifier.height(sdp(14.dp)))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimeWheel(
    label: String,
    range: IntRange,
    value: Int,
    onValueChange: (Int) -> Unit
) {
    val itemHeight = sdp(40.dp)
    val viewportItems = 5
    val wheelHeight = itemHeight * viewportItems

    val items = remember(range) { range.toList() }
    val initialIndex = items.indexOf(value).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val fling = rememberSnapFlingBehavior(listState)

    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress) {
            val idx = listState.firstVisibleItemIndex
            items.getOrNull(idx)?.let { onValueChange(it) }
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .height(wheelHeight)
                .width(sdp(90.dp))
                .clip(RoundedCornerShape(sdp(14.dp)))
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(sdp(14.dp)))
        ) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .height(itemHeight)
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.06f))
            )

            LazyColumn(
                state = listState,
                flingBehavior = fling,
                contentPadding = PaddingValues(vertical = itemHeight * ((viewportItems - 1) / 2)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                itemsIndexed(items) { _, v ->
                    Box(
                        Modifier
                            .height(itemHeight)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            two(v),
                            fontSize = sdpText(20.sp),
                            fontWeight = if (v == value) FontWeight.Bold else FontWeight.Medium,
                            color = if (v == value) Color(0xFFF3F5FF) else Color(0xFFADB1C7)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(sdp(6.dp)))
        Text(label, fontSize = sdpText(12.sp), color = Color(0xFFB7B7C2))
    }
}

private fun two(v: Int) = v.coerceIn(0, 99).toString().padStart(2, '0')
private fun msToHMS(ms: Long): Triple<Int, Int, Int> {
    if (ms <= 0) return Triple(0, 5, 0)
    val totalSec = (ms / 1000).toInt()
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return Triple(h.coerceIn(0, 99), m, s)
}

/* ------------------ Vortex (Neon Holographic) ------------------ */
@RequiresApi(Build.VERSION_CODES.O)
@Composable
private fun VortexHoloScreen(
    state: CountdownUiState,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onApplyDuration: (h: Int, m: Int, s: Int) -> Unit,
    showTitle: Boolean,
    modifier: Modifier = Modifier
) {
    val phase by rememberVortexPhase()
    val stage = suggestStageSize()
    val outerPad = sdp(16.dp)

    var showSheet by rememberSaveable { mutableStateOf(false) }
    if (showSheet) {
        val (ih, im, isec) = msToHMS(state.remainingMs)
        DurationBottomSheet(
            initialH = ih, initialM = im, initialS = isec,
            onDismiss = { showSheet = false },
            onConfirm = { h, m, s ->
                showSheet = false
                onApplyDuration(h, m, s)
            }
        )
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xFF05060A))
            .navigationBarsPadding()
            .padding(outerPad)
    ) {
        VortexBackdrop(phase = phase)

        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showTitle) {
                Text("Vortex Neon Holographic", color = Color(0xFFEDE7FF), fontSize = sdpText(20.sp))
                Spacer(Modifier.height(sdp(8.dp)))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                VortexStage(
                    progress = state.progress,
                    phase = phase,
                    stageSize = stage
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GradientDigits(text = formatTime(state.remainingMs))
                    Spacer(Modifier.height(sdp(8.dp)))
                    InfoPill(text = "Bitiş • ${formatEndHHmm(state.remainingMs)}")
                }
            }

            Spacer(Modifier.height(sdp(12.dp)))

            CountdownControls(
                running = state.isRunning,
                onToggle = onToggle,
                onReset = onReset,
                onOpenPicker = { showSheet = true },
                onQuickPick = { secs ->
                    onApplyDuration(secs / 3600, (secs % 3600) / 60, secs % 60)
                },
                modifier = Modifier.offset(y = -sdp(8.dp))
            )
        }
    }
}

@Composable private fun rememberVortexPhase(durationMillis: Int = 9000): State<Float> {
    val t = rememberInfiniteTransition(label = "vortex")
    return t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vortexPhase"
    )
}
@Composable private fun VortexBackdrop(phase: Float) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF05060A), Color(0xFF070A14))))
        val w = size.width
        val h = size.height
        val bandCount = 5
        repeat(bandCount) { i ->
            val p = (phase + i / bandCount.toFloat()) % 1f
            val y = h * (0.15f + 0.7f * p)
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.25f to Color(0xFF00E5FF).copy(0.06f),
                    0.55f to Color(0xFF7C4DFF).copy(0.08f),
                    0.85f to Color(0xFFFF6FD3).copy(0.06f),
                    1f to Color.Transparent
                ),
                topLeft = Offset(0f, y - h * 0.02f),
                size = androidx.compose.ui.geometry.Size(w, h * 0.04f)
            )
        }
    }
}
@Composable private fun VortexStage(progress: Float, phase: Float, stageSize: Dp) {
    val density = LocalDensity.current
    val strokeBgDp = sdp(10.dp)
    val strokeFgDp = sdp(14.dp)
    val ringGapDp  = sdp(10.dp)
    val tickStrokeDp = sdp(2.5.dp)
    val strokeBg = with(density) { strokeBgDp.toPx() }
    val strokeFg = with(density) { strokeFgDp.toPx() }
    val ringGap  = with(density) { ringGapDp.toPx() }
    val tickStroke = with(density) { tickStrokeDp.toPx() }
    Box(Modifier.size(stageSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val canvasSize = this.size
            val cx = canvasSize.width / 2f
            val cy = canvasSize.height / 2f
            val baseR = min(canvasSize.width, canvasSize.height) / 2f

            val arms = 4
            val baseSweep = 260f
            repeat(arms) { k ->
                val sweep = baseSweep - 20f * k
                val startAngle = -90f + 360f * (phase + k / arms.toFloat())
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color(0xFF00E5FF).copy(0.14f),
                        0.5f to Color(0xFF7C4DFF).copy(0.18f),
                        1f to Color(0xFFFF6FD3).copy(0.14f)
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(width = strokeBg, cap = StrokeCap.Round),
                    topLeft = Offset(cx - baseR * 0.88f, cy - baseR * 0.88f),
                    size = androidx.compose.ui.geometry.Size(baseR * 1.76f, baseR * 1.76f)
                )
            }

            val outerR = baseR * 0.86f

            drawCircle(
                color = Color.White.copy(0.06f),
                radius = outerR,
                style = Stroke(width = strokeBg, cap = StrokeCap.Round),
                center = Offset(cx, cy)
            )

            val sweepProgress = progress.coerceIn(0f, 1f) * 360f
            drawArc(
                brush = Brush.sweepGradient(
                    0f to Color(0xFF00E5FF),
                    0.45f to Color(0xFF7C4DFF),
                    1f to Color(0xFFFF6FD3)
                ),
                startAngle = -90f,
                sweepAngle = sweepProgress,
                useCenter = false,
                topLeft = Offset(cx - outerR, cy - outerR),
                size = androidx.compose.ui.geometry.Size(outerR * 2, outerR * 2),
                style = Stroke(width = strokeFg, cap = StrokeCap.Round)
            )

            val tickCount = 120
            repeat(tickCount) { i ->
                val deg = i * (360f / tickCount)
                val ang = Math.toRadians((-90 + deg).toDouble())
                val isMajor = i % 10 == 0
                val tickLen = if (isMajor) ringGap * 0.85f else ringGap * 0.55f
                val r1 = outerR + strokeFg * 0.2f
                val r2 = r1 + tickLen
                val p1 = Offset(cx + (cos(ang) * r1).toFloat(), cy + (sin(ang) * r1).toFloat())
                val p2 = Offset(cx + (cos(ang) * r2).toFloat(), cy + (sin(ang) * r2).toFloat())
                val passed = deg <= sweepProgress + 0.001f
                drawLine(
                    color = if (passed) Color(0xFF8CEBFF) else Color.White.copy(0.18f),
                    start = p1,
                    end = p2,
                    strokeWidth = tickStroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/* ------------------ Ortak metin kapsülleri ------------------ */
@Composable private fun GradientDigits(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(sdp(14.dp)))
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(sdp(14.dp)))
            .padding(horizontal = sdp(16.dp), vertical = sdp(8.dp))
    ) {
        Text(
            text = text,
            fontSize = sdpText(58.sp),
            lineHeight = sdpText(58.sp),
            fontWeight = FontWeight.Black,
            letterSpacing = sdpText(1.5.sp),
            color = Color.White
        )
    }
}
@Composable private fun InfoPill(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
            .padding(horizontal = sdp(10.dp), vertical = sdp(4.dp))
    ) { Text(text, color = Color(0xFFEDE7FF), fontSize = sdpText(12.sp)) }
}

/* ------------------ Aurora + Glass ------------------ */
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun AuroraGlassScreen(
    state: CountdownUiState,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onApplyDuration: (h: Int, m: Int, s: Int) -> Unit,
    showTitle: Boolean,
    modifier: Modifier = Modifier
) {
    val outerPad = sdp(16.dp)
    val stageSize = suggestStageSize()
    val stroke = sdpPx(18.dp)

    var showSheet by rememberSaveable { mutableStateOf(false) }
    if (showSheet) {
        val (ih, im, isec) = msToHMS(state.remainingMs)
        DurationBottomSheet(
            initialH = ih, initialM = im, initialS = isec,
            onDismiss = { showSheet = false },
            onConfirm = { h, m, s ->
                showSheet = false
                onApplyDuration(h, m, s)
            }
        )
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xFF0B0A16))
            .navigationBarsPadding()
            .padding(outerPad)
    ) {
        Canvas(Modifier.matchParentSize()) {
            fun aurora(cx: Float, cy: Float, r: Float, c: Color, a: Float) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(c, Color.Transparent)),
                    center = Offset(cx, cy),
                    radius = r,
                    alpha = a
                )
            }
            aurora(size.width*0.25f, size.height*0.35f, size.minDimension*0.5f, Color(0xFF7C4DFF), 0.35f)
            aurora(size.width*0.8f, size.height*0.7f, size.minDimension*0.55f, Color(0xFF6DE4FF), 0.28f)
            aurora(size.width*0.5f, size.height*0.95f, size.minDimension*0.6f, Color(0xFFFF8AD7), 0.25f)
        }

        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (showTitle) {
                Text("Aurora + Glass", color = Color(0xFFEDE7FF), fontSize = sdpText(20.sp))
                Spacer(Modifier.height(sdp(8.dp)))
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(stageSize)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(0.06f))
                        .border(1.dp, Color.White.copy(0.12f), RoundedCornerShape(999.dp))
                )
                Canvas(Modifier.size(stageSize)) {
                    val sweep = state.progress.coerceIn(0f,1f) * 360f
                    drawArc(
                        brush = Brush.sweepGradient(
                            0f to Color(0xFF6DE4FF),
                            0.6f to Color(0xFF7C4DFF),
                            1f to Color(0xFFFF8AD7)
                        ),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        size = this.size,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        formatTime(state.remainingMs),
                        color = Color(0xFFF6FAFF),
                        fontSize = sdpText(54.sp),
                        fontWeight = FontWeight.Black
                    )
                    Spacer(Modifier.height(sdp(8.dp)))
                    Text("Bitiş • ${formatEndHHmm(state.remainingMs)}",
                        color = Color(0xFFEDE7FF), fontSize = sdpText(12.sp))
                }
            }

            Spacer(Modifier.height(sdp(2.dp)))

            CountdownControls(
                running = state.isRunning,
                onToggle = onToggle,
                onReset = onReset,
                onOpenPicker = { showSheet = true },
                onQuickPick = { secs ->
                    onApplyDuration(secs / 3600, (secs % 3600) / 60, secs % 60)
                },
                modifier = Modifier.offset(y = -sdp(8.dp))
            )
        }
    }
}

/* ------------------ Minimal Neon ------------------ */
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun MinimalNeonScreen(
    state: CountdownUiState,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onApplyDuration: (h: Int, m: Int, s: Int) -> Unit,
    showTitle: Boolean,
    modifier: Modifier = Modifier
) {
    val outerPad = sdp(16.dp)
    val stage = suggestStageSize() * 0.94f
    val bgStrokePx = sdpPx(10.dp)
    val fgStrokePx = sdpPx(12.dp)

    var showSheet by rememberSaveable { mutableStateOf(false) }
    if (showSheet) {
        val (ih, im, isec) = msToHMS(state.remainingMs)
        DurationBottomSheet(
            initialH = ih, initialM = im, initialS = isec,
            onDismiss = { showSheet = false },
            onConfirm = { h, m, s ->
                showSheet = false
                onApplyDuration(h, m, s)
            }
        )
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0F))
            .navigationBarsPadding()
            .padding(outerPad)
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (showTitle) {
                Text("Minimal Neon", color = Color(0xFFEDE7FF), fontSize = sdpText(20.sp))
                Spacer(Modifier.height(sdp(8.dp)))
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(stage)) {
                    drawArc(
                        color = Color.White.copy(0.08f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        size = this.size,
                        style = Stroke(width = bgStrokePx, cap = StrokeCap.Round)
                    )
                    val sweep = state.progress.coerceIn(0f,1f) * 360f
                    drawArc(
                        brush = Brush.sweepGradient(
                            0f to Color(0xFF00E5FF),
                            0.7f to Color(0xFF7C4DFF),
                            1f to Color(0xFFFF6FD3)
                        ),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        size = this.size,
                        style = Stroke(width = fgStrokePx, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        formatTime(state.remainingMs),
                        color = Color.White,
                        fontSize = sdpText(52.sp),
                        fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(sdp(6.dp)))
                    Text("Bitiş • ${formatEndHHmm(state.remainingMs)}",
                        color = Color(0xFFBFD7FF), fontSize = sdpText(12.sp))
                }
            }

            Spacer(Modifier.height(sdp(2.dp)))

            CountdownControls(
                running = state.isRunning,
                onToggle = onToggle,
                onReset = onReset,
                onOpenPicker = { showSheet = true },
                onQuickPick = { secs ->
                    onApplyDuration(secs / 3600, (secs % 3600) / 60, secs % 60)
                },
                modifier = Modifier.offset(y = -sdp(8.dp))
            )
        }
    }
}

/* --------- Aurora + Glass (Nebula) --------- */
@OptIn(ExperimentalMaterial3Api::class)
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun AuroraGlassNebulaScreen(
    state: CountdownUiState,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onApplyDuration: (h: Int, m: Int, s: Int) -> Unit,
    showTitle: Boolean,
    modifier: Modifier = Modifier
) {
    val pulse by rememberInfinitePulse()
    val orbit by rememberInfiniteOrbit()
    val shimmer by rememberShimmerSlow()

    val outerPad = sdp(16.dp)
    val stage = suggestStageSize()

    var showSheet by rememberSaveable { mutableStateOf(false) }
    if (showSheet) {
        val (ih, im, isec) = msToHMS(state.remainingMs)
        DurationBottomSheet(
            initialH = ih, initialM = im, initialS = isec,
            onDismiss = { showSheet = false },
            onConfirm = { h, m, s ->
                showSheet = false
                onApplyDuration(h, m, s)
            }
        )
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xFF0A0716))
            .navigationBarsPadding()
            .padding(outerPad)
    ) {
        AuroraBackdrop(phase = orbit, shimmer = shimmer)

        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showTitle) {
                FrostedTopBar(
                    title = "Zamanlayıcı",
                    endText = "Bitiş: ${formatEndHHmm(state.remainingMs)}",
                    running = state.isRunning
                )
                Spacer(Modifier.height(sdp(12.dp)))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                NebulaStage(
                    progress = state.progress,
                    orbit = orbit,
                    pulse = pulse,
                    size = stage
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GradientDigits(text = formatTime(state.remainingMs))
                    Spacer(Modifier.height(sdp(10.dp)))
                    InfoPill(text = "Bitiş • ${formatEndHHmm(state.remainingMs)}")
                }
            }
            Spacer(Modifier.height(sdp(2.dp)))

            CountdownControls(
                running = state.isRunning,
                onToggle = onToggle,
                onReset = onReset,
                onOpenPicker = { showSheet = true },
                onQuickPick = { secs ->
                    onApplyDuration(secs / 3600, (secs % 3600) / 60, secs % 60)
                },
                modifier = Modifier.offset(y = -sdp(8.dp))
            )
        }
    }
}

/* ------------------ Nebula yardımcıları, önizlemeler, animler ------------------ */
@Composable private fun FrostedTopBar(title: String, endText: String, running: Boolean) {
    val chipBorderColor =
        if (running) Color(0xFF69E0FF).copy(alpha = 0.45f)
        else Color(0xFFB388FF).copy(alpha = 0.40f)

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(sdp(18.dp)))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(sdp(18.dp)))
            .padding(horizontal = sdp(14.dp), vertical = sdp(10.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = Color(0xFFEDE7FF), fontSize = sdpText(20.sp), fontWeight = FontWeight.SemiBold)

        AssistChip(
            label = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Replay, contentDescription = null, tint = Color(0xFFE2DCFF))
                    Spacer(Modifier.width(sdp(6.dp)))
                    Text(endText, color = Color(0xFFE2DCFF), fontSize = sdpText(12.sp))
                }
            },
            onClick = {},
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .border(1.dp, chipBorderColor, RoundedCornerShape(50)),
            colors = AssistChipDefaults.assistChipColors(
                containerColor = Color.White.copy(alpha = 0.06f),
                labelColor = Color(0xFFE2DCFF)
            )
        )
    }
}
@Composable private fun AuroraBackdrop(phase: Float, shimmer: Float) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF0F1028), Color(0xFF090716)),
                center = center,
                radius = size.minDimension * 0.9f
            )
        )

        fun aurora(cx: Float, cy: Float, r: Float, c1: Color, c2: Color, alpha: Float) {
            drawCircle(
                brush = Brush.radialGradient(listOf(c1, c2)),
                center = Offset(
                    cx + (sin(phase * 6.283f) * r * 0.25f),
                    cy + (cos(phase * 6.283f) * r * 0.18f)
                ),
                radius = r,
                alpha = alpha
            )
        }
        aurora(size.width * 0.25f, size.height * 0.35f, size.minDimension * 0.45f,
            Color(0xFF7C4DFF).copy(alpha = 0.55f), Color.Transparent, 0.45f)
        aurora(size.width * 0.8f, size.height * 0.6f, size.minDimension * 0.55f,
            Color(0xFF6DE4FF).copy(alpha = 0.5f), Color.Transparent, 0.35f)
        aurora(size.width * 0.5f, size.height * 0.9f, size.minDimension * 0.6f,
            Color(0xFFFF8AD7).copy(alpha = 0.45f), Color.Transparent, 0.28f)

        drawRect(
            brush = Brush.linearGradient(
                0f to Color.White.copy(alpha = 0f),
                0.5f to Color.White.copy(alpha = 0.06f * shimmer),
                1f to Color.White.copy(alpha = 0f),
                start = Offset(0f, size.height * 0.2f),
                end   = Offset(size.width, size.height * 0.8f)
            )
        )
    }
}
@Composable private fun NebulaStage(
    progress: Float,
    orbit: Float,
    pulse: Float,
    size: Dp
) {
    val density = LocalDensity.current
    val px = with(density) { size.toPx() }

    val strokeMainDp = sdp(18.dp)
    val strokeGhostDp = sdp(10.dp)
    val tickStrokeDp  = sdp(3.dp)
    val tickLongDp    = sdp(12.dp)
    val tickShortDp   = sdp(7.dp)
    val headGlowDp    = sdp(30.dp)
    val sparkInsetDp  = sdp(6.dp)

    val strokeMain = with(density) { strokeMainDp.toPx() }
    val strokeGhost = with(density) { strokeGhostDp.toPx() }
    val tickStroke = with(density) { tickStrokeDp.toPx() }
    val tickLong = with(density) { tickLongDp.toPx() }
    val tickShort = with(density) { tickShortDp.toPx() }
    val headGlowPxBase = with(density) { headGlowDp.toPx() }
    val sparkInset = with(density) { sparkInsetDp.toPx() }

    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(px / 2f, px / 2f)
            val r = px / 2f - strokeMain

            drawArc(
                brush = Brush.sweepGradient(
                    0f to Color.White.copy(alpha = 0.06f),
                    1f to Color.Transparent
                ),
                startAngle = -90f, sweepAngle = 360f, useCenter = false,
                size = this.size, style = Stroke(width = strokeGhost, cap = StrokeCap.Round)
            )

            val ticks = 120
            val sweep = progress.coerceIn(0f, 1f) * 360f
            val activeAngle = -90f + sweep
            repeat(ticks) { i ->
                val ang = -90f + i * (360f / ticks)
                val isPast = ang <= activeAngle
                val len = if (i % 10 == 0) tickLong else tickShort
                val a = Math.toRadians(ang.toDouble())
                val o1 = Offset(
                    x = c.x + cos(a).toFloat() * (r + strokeMain * 0.1f),
                    y = c.y + sin(a).toFloat() * (r + strokeMain * 0.1f)
                )
                val o2 = Offset(
                    x = c.x + cos(a).toFloat() * (r + strokeMain * 0.1f + len),
                    y = c.y + sin(a).toFloat() * (r + strokeMain * 0.1f + len)
                )
                drawLine(
                    color = if (isPast) Color(0xFF86E7FF) else Color.White.copy(alpha = 0.18f),
                    start = o1, end = o2, strokeWidth = tickStroke, cap = StrokeCap.Round
                )
            }

            val gradient = Brush.sweepGradient(
                0f to Color(0xFF6DE4FF),
                0.45f to Color(0xFF7C4DFF),
                1f to Color(0xFFFF8AD7)
            )
            drawArc(
                brush = gradient, startAngle = -90f, sweepAngle = sweep,
                useCenter = false, size = this.size,
                style = Stroke(width = strokeMain, cap = StrokeCap.Round)
            )

            val headRad = Math.toRadians(activeAngle.toDouble())
            val head = Offset(
                x = c.x + cos(headRad).toFloat() * r,
                y = c.y + sin(headRad).toFloat() * r
            )
            val glow = headGlowPxBase * pulse
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFF7C4DFF), Color.Transparent)),
                radius = min(glow, px / 2f),
                center = head
            )

            repeat(6) { k ->
                val t = (orbit + k / 6f) % 1f
                val angle = activeAngle - 12f * t
                val rad = Math.toRadians(angle.toDouble())
                val pos = Offset(
                    x = c.x + cos(rad).toFloat() * (r - sparkInset),
                    y = c.y + sin(rad).toFloat() * (r - sparkInset)
                )
                val sparkRadiusDp = (2.5f + 1.5f * (1f - t)).dp
                val sparkRadius = with(density) { sparkRadiusDp.toPx() }
                drawCircle(
                    color = Color(0xFFFFB3E6).copy(alpha = 0.4f * (1f - t)),
                    radius = sparkRadius,
                    center = pos
                )
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                    center = c,
                    radius = r * 0.8f
                ),
                radius = r * 0.8f, center = c
            )
        }
    }
}

/* ---------- Tema kartı önizlemeleri ---------- */
@Composable private fun ThemePreviewVortex() {
    val stroke = sdpPx(8.dp)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxSize()
                .blur(sdp(6.dp), BlurredEdgeTreatment.Unbounded)
        ) {
            val cx = size.width / 2
            val cy = size.height * 0.6f
            val r = min(size.width, size.height) * 0.8f
            val colors = listOf(Color(0xFF72E9FF), Color(0xFF7C4DFF), Color(0xFFFF86D5))
            repeat(4) { k ->
                drawArc(
                    color = colors[k % 3].copy(0.35f),
                    startAngle = -30f + 30f * k,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(cx - r / 2, cy - r / 2),
                    size = androidx.compose.ui.geometry.Size(r, r),
                    style = Stroke(width = stroke / 4f)
                )
            }
        }
        Text("VORTEX", color = Color(0xFFEDE7FF), fontSize = sdpText(20.sp), fontWeight = FontWeight.SemiBold)
    }
}
@Composable private fun ThemePreviewAurora() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(Color(0xFF7C4DFF), Color.Transparent)), alpha = 0.35f)
        }
        Box(
            Modifier
                .size(sdp(90.dp))
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(0.10f))
                .border(1.dp, Color.White.copy(0.15f), RoundedCornerShape(999.dp))
        )
        Text("AURORA", color = Color(0xFFEDE7FF), fontSize = sdpText(20.sp), fontWeight = FontWeight.SemiBold)
    }
}
@Composable private fun ThemePreviewMinimal() {
    val strokePx = sdpPx(10.dp)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(sdp(90.dp))) {
            drawArc(
                brush = Brush.sweepGradient(0f to Color(0xFF00E5FF), 1f to Color(0xFFFF6FD3)),
                startAngle = -90f, sweepAngle = 260f, useCenter = false,
                size = this.size, style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Text("NEON", color = Color(0xFFEDE7FF), fontSize = sdpText(20.sp), fontWeight = FontWeight.SemiBold)
    }
}

/* ------------------ ZAMAN ------------------ */
@RequiresApi(Build.VERSION_CODES.O)
private fun formatEndHHmm(remainingMs: Long): String {
    if (remainingMs <= 0L) return "Şimdi"
    val instant = java.time.Instant.ofEpochMilli(System.currentTimeMillis() + remainingMs)
    val zoned = instant.atZone(java.time.ZoneId.systemDefault())
    val fmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
    return fmt.format(zoned)
}

/* ------------------ Animasyon yardımcıları ------------------ */
@Composable
private fun rememberInfinitePulse(min: Float = 0.92f, max: Float = 1.10f, durationMillis: Int = 1500)
    : State<Float> {
    val t = rememberInfiniteTransition(label = "pulse")
    return t.animateFloat(
        initialValue = min, targetValue = max,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "pulseValue"
    )
}
@Composable
private fun rememberInfiniteOrbit(durationMillis: Int = 7000): State<Float> {
    val t = rememberInfiniteTransition(label = "orbit")
    return t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "orbitValue"
    )
}
@Composable
private fun rememberShimmerSlow(durationMillis: Int = 6800): State<Float> {
    val t = rememberInfiniteTransition(label = "shimmer")
    return t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "shimmerValue"
    )
}

/* ------------------ SES / TİTREŞİM ------------------ */
private fun defaultAlarmUri(context: Context): Uri? {
    return runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) }.getOrNull()
        ?: runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) }.getOrNull()
        ?: runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) }.getOrNull()
}
private fun startLoopingAlarm(context: Context, holder: MutableState<MediaPlayer?>) {
    stopLoopingAlarm(holder)
    val uri = defaultAlarmUri(context) ?: return
    val mp = MediaPlayer()
    val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    try {
        mp.setAudioAttributes(attrs)
        mp.setDataSource(context, uri)
        mp.isLooping = true
        mp.setOnPreparedListener { it.start() }
        mp.setOnErrorListener { player, _, _ ->
            runCatching { player.stop() }
            runCatching { player.release() }
            holder.value = null
            true
        }
        mp.prepare()
        holder.value = mp
    } catch (_: Throwable) {
        runCatching { mp.release() }
        holder.value = null
    }
}
private fun stopLoopingAlarm(holder: MutableState<MediaPlayer?>) {
    holder.value?.let { p ->
        runCatching { p.stop() }
        runCatching { p.release() }
    }
    holder.value = null
}
private fun vibrateOnce(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(VibratorManager::class.java)
            vm?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator?
            v?.vibrate(350)
        }
    } catch (_: Throwable) { }
}

// Activity bulucu — Interstitial.show için şart
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object Ads {
    val BANNER_ID: String
        get() = if (BuildConfig.DEBUG)
            "ca-app-pub-3940256099942544/6300978111"
        else
            "ca-app-pub-9626418832528901/1641987403"

    val INTERSTITIAL_ID: String
        get() = if (BuildConfig.DEBUG)
            "ca-app-pub-3940256099942544/1033173712"
        else
            "ca-app-pub-9626418832528901/1043221608"

    var interstitial: InterstitialAd? = null
    private var lastShownMs: Long = 0L

    fun loadInterstitial(context: Context, onLoaded: (() -> Unit)? = null) {
        val req = AdRequest.Builder().build()
        InterstitialAd.load(
            context, INTERSTITIAL_ID, req,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                    Log.d("Ads", "Interstitial loaded")
                    onLoaded?.invoke()
                }
                override fun onAdFailedToLoad(err: LoadAdError) {
                    interstitial = null
                    Log.e("Ads", "Interstitial failed: ${err.code} / ${err.message}")
                }
            }
        )
    }

    fun maybeShowInterstitial(context: Context, coolDownMs: Long = 60_000) {
        val act = context.findActivity() ?: return
        val now = System.currentTimeMillis()
        val ad = interstitial
        if (ad != null && now - lastShownMs > coolDownMs) {
            ad.show(act)
            lastShownMs = now
            interstitial = null
            loadInterstitial(act)
        } else if (ad == null) {
            loadInterstitial(act)
        }
    }
}
