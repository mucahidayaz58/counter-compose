package com.greyinc.counter.countdown

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import com.greyinc.counter.ui.components.DurationPickerContent
import com.greyinc.counter.ui.components.FireworkSparkles
import com.greyinc.counter.ui.countdown.CountdownUiState
import com.greyinc.counter.util.formatTime
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/* ===============================================================================================
 * COSMIC VORTEX COUNTDOWN
 * - Hızlı seçimler dakika
 * - Süre bittiğinde: MediaPlayer + USAGE_ALARM + AudioFocus
 * - Titreşim (izin ve donanım kontrolü)
 * - Aynı tamamlanma için tek tetik + reset/cleanup
 * - Uygulama içi "Alarmı kapat" butonu (zil çalarken görünür)
 * =============================================================================================*/

@OptIn(ExperimentalMaterial3Api::class)
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun CountdownScreen(
    state: CountdownUiState,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onOpenPicker: (Boolean) -> Unit,
    onApplyDuration: (h: Int, m: Int, s: Int) -> Unit,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true
) {
    // Android 13+ bildirim izni (bazı cihazlarda şart olmasa da iyi pratik)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val launcher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { }
        LaunchedEffect(Unit) { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }

    val context = LocalContext.current

    // Sonsuz animasyonlar
    val orbit by rememberInfiniteOrbitVortex()
    val breathe by rememberBreathe()
    val twinkle by rememberTwinkle()

    // --- Tamamlanma sesi/titreşimi kontrolü ---
    var playedForThisCompletion by remember { mutableStateOf(false) }
    var lastRemaining by remember { mutableStateOf(state.remainingMs) }

    // Çalan player ve audio focus’u sakla ki durdurabilelim
    val currentPlayer = remember { mutableStateOf<MediaPlayer?>(null) }
    val currentFocus = remember { mutableStateOf<FocusBundle?>(null) }

    // Zil çalıyorsa ekranda "Alarmı kapat" şeridini göster
    var alarmActive by remember { mutableStateOf(false) }

    // Sayaç akışını izleyelim
    LaunchedEffect(state.remainingMs, state.isRunning) {
        // yeni periyoda girerken flag reset
        if (state.isRunning && state.remainingMs > 0 && lastRemaining <= 0) {
            playedForThisCompletion = false
        }

        // Pozitiften 0/altına geçişte bir defa çal
        if (!playedForThisCompletion && lastRemaining > 0 && state.remainingMs <= 0) {
            // Önce butonu görünür yap — ses çalmasa bile kullanıcı susturabilir
            alarmActive = true

            // Ses
            stopSoundIfAny(currentPlayer, currentFocus) // olası eskisini kes
            val (player, focus) = playCompletionChimeWithFocus(context)
            currentPlayer.value = player
            currentFocus.value = focus

            // Çalma bitince veya başaramazsa butonu kapat
            player?.setOnCompletionListener {
                stopSoundIfAny(currentPlayer, currentFocus)
                alarmActive = false
            }

            // Titreşim
            vibrateOnce(context)

            playedForThisCompletion = true
        }

        lastRemaining = state.remainingMs
    }

    // onReset / durdurma senaryosunda çalan sesi kes
    LaunchedEffect(state.isRunning) {
        // Kullanıcı durdurdu ve süre > 0 ise (yeni bir döngü)
        if (!state.isRunning && state.remainingMs > 0) {
            stopSoundIfAny(currentPlayer, currentFocus)
            alarmActive = false
            playedForThisCompletion = false
        }
    }

    // Composable dispose olduğunda temizle
    DisposableEffect(Unit) {
        onDispose {
            stopSoundIfAny(currentPlayer, currentFocus)
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xFF06040D))
            .statusBarsPadding()
            .padding(16.dp)
    ) {
        // 0) ARKA PLAN
        VortexBackground(orbit = orbit, twinkle = twinkle, breathe = breathe)

        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showTitle) {
                VortexTopBar(
                    title = "Vortex Timer",
                    endText = "Bitiş: ${formatEndTimeV2(state.remainingMs)}",
                    running = state.isRunning
                )
                Spacer(Modifier.height(8.dp))
            }

            // 1) SAHNE
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onToggle() },
                            onLongPress = {
                                stopSoundIfAny(currentPlayer, currentFocus)
                                alarmActive = false
                                playedForThisCompletion = false
                                onReset()
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                HoloProgressStage(
                    progress = state.progress.coerceIn(0f, 1f),
                    orbit = orbit,
                    ringSizeDp = 330.dp
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FlipDigitsTimer(text = formatTime(state.remainingMs))
                    Spacer(Modifier.height(10.dp))
                    NeonInfo(text = "Bitiş • ${formatEndTimeV2(state.remainingMs)}")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (state.isRunning)
                            "Dokun → Duraklat | Uzun bas → Sıfırla"
                        else
                            "Dokun → Başlat | Uzun bas → Sıfırla",
                        color = if (state.isRunning) Color(0xFFB6F3FF) else Color(0xFFD7C8FF),
                        fontSize = 12.sp
                    )
                }

                this@Column.AnimatedVisibility(visible = state.firework) {
                    FireworkSparkles()
                }
            }

            Spacer(Modifier.height(12.dp))

            // 2) KONTROL BAR
            VortexControls(
                running = state.isRunning,
                onToggle = onToggle,
                onReset = {
                    stopSoundIfAny(currentPlayer, currentFocus)
                    alarmActive = false
                    playedForThisCompletion = false
                    onReset()
                },
                onOpenPicker = { onOpenPicker(true) },
                onQuickPickMinutes = { minutes ->
                    onApplyDuration(0, minutes, 0)
                }
            )
        }

        // 🔕 Zil çalarken ekranda büyük "Alarmı kapat" şeridi — her şeyin üstünde
        AnimatedVisibility(
            visible = alarmActive,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding()
                .zIndex(10f)
        ) {
            Surface(
                color = Color(0xFF1D0B12),
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFFFFB3C1).copy(alpha = 0.35f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        "Alarm çalıyor",
                        color = Color(0xFFFFDDE3),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            stopSoundIfAny(currentPlayer, currentFocus)
                            alarmActive = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF1744),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text("Alarmı kapat")
                    }
                }
            }
        }
    }

    // Alt sayfa süre seçici
    if (state.showPicker) {
        ModalBottomSheet(
            onDismissRequest = { onOpenPicker(false) },
            containerColor = Color(0xFF0A0817),
            dragHandle = {
                Box(
                    Modifier
                        .padding(top = 8.dp, bottom = 4.dp)
                        .size(width = 40.dp, height = 4.dp)
                        .background(Color(0x33FFFFFF), CircleShape)
                )
            }
        ) {
            DurationPickerContent(
                initialMillis = state.startDurationMs,
                onCancel = { onOpenPicker(false) },
                onConfirm = onApplyDuration
            )
        }
    }
}

/* ---------------------------------- TOP BAR -------------------------------------------------- */

@Composable
private fun VortexTopBar(title: String, endText: String, running: Boolean) {
    val border = if (running) Color(0xFF73E8FF).copy(0.40f) else Color(0xFFB085FF).copy(0.38f)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(0.05f))
            .border(1.dp, Color.White.copy(0.08f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = Color(0xFFF0EBFF), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)

        AssistChip(
            label = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Alarm, contentDescription = null, tint = Color(0xFFE8E1FF))
                    Spacer(Modifier.width(6.dp))
                    Text(endText, color = Color(0xFFE8E1FF))
                }
            },
            onClick = {},
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .border(1.dp, border, RoundedCornerShape(50)),
            colors = AssistChipDefaults.assistChipColors(
                containerColor = Color.White.copy(0.06f),
                labelColor = Color(0xFFE8E1FF)
            )
        )
    }
}

/* -------------------------------- VORTEX BACKGROUND ----------------------------------------- */

@Composable
private fun VortexBackground(orbit: Float, twinkle: Float, breathe: Float) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xFF070513),
                        0.5f to Color(0xFF0B0920),
                        1f to Color(0xFF06040D)
                    )
                )
        )

        Canvas(Modifier.fillMaxSize()) {
            val n = 140
            repeat(n) { i ->
                val x = (size.width * (i * 73 % 997) / 997f)
                val y = (size.height * (i * 137 % 1231) / 1231f)
                val p = ((i * 31) % 100) / 100f
                val a = 0.25f + 0.75f * abs(sin((twinkle + p) * 2 * PI).toFloat())
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f + 0.12f * a),
                    radius = 0.8f + 1.6f * a,
                    center = Offset(x, y)
                )
            }
        }

        Canvas(Modifier.fillMaxSize().blur(8.dp, BlurredEdgeTreatment.Unbounded)) {
            val cx = size.width / 2
            val cy = size.height * 0.55f
            val maxR = min(size.width, size.height) * 0.9f
            val layers = 6
            repeat(layers) { k ->
                val t = (k / layers.toFloat())
                val r = maxR * (0.20f + 0.75f * t)
                val phase = orbit * 360f * (1f + t)
                val col = when (k % 3) {
                    0 -> Color(0xFF72E9FF)
                    1 -> Color(0xFF7C4DFF)
                    else -> Color(0xFFFF86D5)
                }.copy(alpha = 0.22f * (1f - t))
                val strokeW = 1.5f + 2.2f * (1f - t)
                drawArc(
                    color = col,
                    startAngle = -60f + phase,
                    sweepAngle = 220f + 40f * (sin((orbit + t) * 2 * PI).toFloat()),
                    useCenter = false,
                    topLeft = Offset(cx - r / 2, cy - r / 2),
                    size = androidx.compose.ui.geometry.Size(r, r),
                    style = Stroke(width = strokeW)
                )
            }
        }

        Box(
            Modifier
                .matchParentSize()
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.radialGradient(
                            listOf(
                                Color(0xFF76EFFF).copy(alpha = 0.12f * breathe),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension * 0.75f
                        )
                    )
                }
        )
    }
}

/* -------------------------------- HOLOGRAPHIC PROGRESS -------------------------------------- */

@Composable
private fun HoloProgressStage(
    progress: Float,
    orbit: Float,
    ringSizeDp: Dp
) {
    val strokeMain = 18.dp
    val strokeInner = 8.dp

    Box(Modifier.size(ringSizeDp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(ringSizeDp)
                .blur(22.dp, BlurredEdgeTreatment.Unbounded)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF72E9FF).copy(0.18f),
                            Color(0xFF7C4DFF).copy(0.10f),
                            Color.Transparent
                        )
                    )
                )
        )

        Canvas(Modifier.fillMaxSize()) {
            val sweep = progress * 360f

            drawArc(
                brush = Brush.sweepGradient(
                    0f to Color.White.copy(0.06f),
                    1f to Color.Transparent
                ),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                size = this.size,
                style = Stroke(width = strokeMain.toPx(), cap = StrokeCap.Round)
            )

            val holo = Brush.sweepGradient(
                0f to Color(0xFF72E9FF),
                0.33f to Color(0xFF7C4DFF),
                0.66f to Color(0xFFFF86D5),
                1f to Color(0xFF72E9FF)
            )
            drawArc(
                brush = holo,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                size = this.size,
                style = Stroke(width = strokeMain.toPx(), cap = StrokeCap.Round)
            )

            drawArc(
                brush = Brush.sweepGradient(
                    0f to Color.White.copy(0.65f),
                    0.2f to Color.Transparent,
                    0.8f to Color.Transparent,
                    1f to Color.White.copy(0.65f)
                ),
                startAngle = -90f + sweep - 6f,
                sweepAngle = 12f,
                useCenter = false,
                size = this.size,
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
            )

            val c = center
            val r = this.size.minDimension / 2 - strokeMain.toPx() * 0.5f
            val headAngle = -90f + sweep
            repeat(5) { i ->
                val t = (orbit + i / 5f) % 1f
                val a = Math.toRadians((headAngle - 16f * t).toDouble())
                val p = Offset(
                    x = c.x + cos(a).toFloat() * r,
                    y = c.y + sin(a).toFloat() * r
                )
                drawCircle(
                    color = Color(0xFFFFB3E6).copy(alpha = 0.55f * (1f - t)),
                    radius = 3.5f + 2f * (1f - t),
                    center = p
                )
            }
        }
    }
}

/* -------------------------------- FLIP DIGITS ------------------------------------------------ */

@Composable
private fun FlipDigitsTimer(text: String) {
    val chars = text.toCharArray().map { it.toString() }
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        chars.forEachIndexed { index, ch ->
            if (ch == ":") {
                Text(
                    ":",
                    color = Color(0xFFEFE9FF),
                    fontSize = 42.sp,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            } else {
                FlipDigitBox(digit = ch, key = "$index-$ch")
                Spacer(Modifier.width(4.dp))
            }
        }
    }
}

@SuppressLint("UnusedTransitionTargetStateParameter")
@Composable
private fun FlipDigitBox(digit: String, key: String) {
    val transition = updateTransition(targetState = digit, label = "flip")
    val rot by transition.animateFloat(
        transitionSpec = { tween(380, easing = FastOutSlowInEasing) },
        label = "rot"
    ) { 0f }

    Box(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(0.04f))
            .border(1.dp, Color.White.copy(0.07f), RoundedCornerShape(14.dp))
            .size(width = 52.dp, height = 68.dp)
            .graphicsLayer {
                rotationX = rot
                cameraDistance = 16 * density
            }
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFBFF2FF).copy(alpha = 0.18f), Color.Transparent)
                    ),
                    radius = size.minDimension * 0.7f,
                    center = center
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            digit,
            fontSize = 44.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.2.sp,
            fontFamily = FontFamily.Monospace,
            color = Color(0xFFF6FAFF)
        )
    }
}

/* -------------------------------- INFO PILL -------------------------------------------------- */

@Composable
private fun NeonInfo(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) { Text(text, color = Color(0xFFEDE7FF), fontSize = 12.sp) }
}

/* -------------------------------- CONTROLS --------------------------------------------------- */

@Composable
private fun VortexControls(
    running: Boolean,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onOpenPicker: () -> Unit,
    onQuickPickMinutes: (minutes: Int) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(0.04f))
            .border(1.dp, Color.White.copy(0.08f), RoundedCornerShape(22.dp))
            .padding(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            QuickChipV2("1 dk") { onQuickPickMinutes(1) }
            QuickChipV2("5 dk") { onQuickPickMinutes(5) }
            QuickChipV2("10 dk") { onQuickPickMinutes(10) }
            OutlinedButton(
                onClick = onOpenPicker,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE0D9FF)),
                border = BorderStroke(1.dp, Color(0x55FFFFFF))
            ) { Text("Özel") }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                onClick = onReset,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE0D9FF)),
                border = BorderStroke(1.dp, Color(0x66FFFFFF))
            ) {
                Icon(Icons.Filled.Replay, contentDescription = null, tint = Color(0xFFE0D9FF))
                Spacer(Modifier.width(6.dp))
                Text("Sıfırla")
            }

            Box(
                modifier = Modifier
                    .size(74.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF72E9FF), Color(0xFF7C4DFF))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = onToggle, modifier = Modifier.size(74.dp)) {
                    Icon(
                        imageVector = if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (running) "Duraklat" else "Başlat",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickChipV2(text: String, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(text, color = Color(0xFFEDE7FF)) },
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        colors = AssistChipDefaults.assistChipColors(
            containerColor = Color.White.copy(alpha = 0.07f)
        ),
        modifier = Modifier.height(36.dp)
    )
}

/* -------------------------------- ANIMATION HELPERS ------------------------------------------ */

@Composable
private fun rememberInfiniteOrbitVortex(durationMillis: Int = 9000): State<Float> {
    val t = rememberInfiniteTransition(label = "orbit")
    return t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitValue"
    )
}

@Composable
private fun rememberBreathe(): State<Float> {
    val t = rememberInfiniteTransition(label = "breathe")
    return t.animateFloat(
        0.8f, 1.2f,
        animationSpec = infiniteRepeatable(
            tween(2400, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "breatheValue"
    )
}

@Composable
private fun rememberTwinkle(): State<Float> {
    val t = rememberInfiniteTransition(label = "twinkle")
    return t.animateFloat(
        0f, 1f,
        animationSpec = infiniteRepeatable(
            tween(5000, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "twinkleValue"
    )
}

/* -------------------------------- TIME ------------------------------------------------------- */

@RequiresApi(Build.VERSION_CODES.O)
private fun formatEndTimeV2(remainingMs: Long): String {
    if (remainingMs <= 0L) return "Şimdi"
    val instant = Instant.ofEpochMilli(System.currentTimeMillis() + remainingMs)
    val zoned = instant.atZone(ZoneId.systemDefault())
    val fmt = DateTimeFormatter.ofPattern("HH:mm")
    return fmt.format(zoned)
}

/* -------------------------------- SOUND / AUDIO FOCUS --------------------------------------- */

// AudioFocus ve MediaPlayer tutmak için küçük bir paket
private data class FocusBundle(
    val audioManager: AudioManager,
    val focusRequest: AudioFocusRequest?
)

private fun stopSoundIfAny(
    playerRef: MutableState<MediaPlayer?>,
    focusRef: MutableState<FocusBundle?>
) {
    playerRef.value?.let { p ->
        runCatching {
            p.setOnCompletionListener(null)
            if (p.isPlaying) p.stop()
            p.reset()
            p.release()
        }
    }
    playerRef.value = null

    focusRef.value?.let { fb ->
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                fb.focusRequest?.let { fb.audioManager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                fb.audioManager.abandonAudioFocus(null)
            }
        }
    }
    focusRef.value = null
}

/**
 * Varsayılan ALARM -> yoksa NOTIFICATION -> yoksa RINGTONE URI'sını alıp
 * MediaPlayer ile USAGE_ALARM olarak çalar. Geçici audio focus ister.
 * Dönen player ve focus, sonradan durdurmak için saklanabilir.
 */
private fun playCompletionChimeWithFocus(
    context: android.content.Context
): Pair<MediaPlayer?, FocusBundle?> {
    val alarm: Uri? = runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) }.getOrNull()
    val uri = alarm
        ?: runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) }.getOrNull()
        ?: runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) }.getOrNull()
        ?: return 0.let { null to null }

    val audioAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    val am = context.getSystemService(AudioManager::class.java)

    // Audio focus iste
    var focusReq: AudioFocusRequest? = null
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(audioAttrs)
                .setOnAudioFocusChangeListener { /* yok say */ }
                .build()
            am?.requestAudioFocus(focusReq)
        } else {
            @Suppress("DEPRECATION")
            am?.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
    } catch (_: Throwable) { }

    val mp = MediaPlayer()
    return try {
        mp.setAudioAttributes(audioAttrs)
        mp.setDataSource(context, uri)
        mp.isLooping = false
        mp.setOnPreparedListener { it.start() }
        // Completion listener’ı UI tarafında alarmActive state’i ile ayarlanıyor
        mp.prepareAsync()
        mp to FocusBundle(am ?: return mp to null, focusReq)
    } catch (_: Throwable) {
        runCatching { mp.reset(); mp.release() }
        null to null
    }
}

/* -------------------------------- VIBRATION -------------------------------------------------- */

/**
 * Tek, kısa titreşim – izin ve donanım desteği varsa çalışır.
 * VIBRATE normal permission olduğundan runtime prompt yok; manifest şart.
 */
@SuppressLint("MissingPermission")
private fun vibrateOnce(context: android.content.Context) {
    val hasPermission = ContextCompat.checkSelfPermission(
        context, Manifest.permission.VIBRATE
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasPermission) return

    val pm = context.packageManager
    val hasVibratorHardware = pm.hasSystemFeature("android.hardware.vibrator")
    if (!hasVibratorHardware) return

    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(VibratorManager::class.java)
            vm?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(220, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            val v = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as Vibrator?
            v?.vibrate(200)
        }
    } catch (_: Throwable) { }
}
