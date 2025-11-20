package com.greyinc.counter

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import com.greyinc.counter.countdown.CountdownViewModel
import com.greyinc.counter.service.StopwatchService
import com.greyinc.counter.ui.home.HomePagerScreen
import com.greyinc.counter.ui.stopwatch.StopwatchViewModel
import com.greyinc.counter.ui.theme.CounterTheme

class MainActivity : ComponentActivity() {

    @get:RequiresApi(Build.VERSION_CODES.O)
    private val countdownVm: CountdownViewModel by viewModels()
    private val stopwatchVm: StopwatchViewModel by viewModels()

    // Android 13+ (API 33) için bildirim izni isteme launcher'ı
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // granted/denied sonucu burada; şu an için ek işlem gerekmiyor
        }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // ➜ Bildirim iznini iste
        requestPostNotificationsIfNeeded()

        // ➜ App ön/arka plan geçişlerini TimerAlarmService'e otomatik bildirmek için
        //    AppForegroundBridge'i kur (tek satır yeterli).

        setContent {
            CounterTheme {
                val countdownState by countdownVm.ui.collectAsState()
                val stopwatchState by stopwatchVm.ui.collectAsState()

                // Uygulama yaşam döngüsü: mevcut ViewModel mantığını koruyoruz
                DisposableEffect(Unit) {
                    val lifecycle = ProcessLifecycleOwner.get().lifecycle
                    val obs = LifecycleEventObserver { _, e ->
                        when (e) {
                            Lifecycle.Event.ON_STOP -> {
                                // App background
                                countdownVm.onAppBackground()
                            }
                            Lifecycle.Event.ON_START -> {
                                // App foreground
                                countdownVm.onAppForeground()

                                // Kronometre bildirimi kapat
                                StopwatchService.stop(this@MainActivity)
                            }
                            else -> Unit
                        }
                    }
                    lifecycle.addObserver(obs)
                    onDispose { lifecycle.removeObserver(obs) }
                }

                HomePagerScreen(
                    // Zamanlayıcı
                    countdownState = countdownState,
                    onToggleCountdown = countdownVm::onToggle,
                    onResetCountdown = countdownVm::onReset,
                    onOpenPicker = countdownVm::onShowPicker,
                    onApplyDuration = countdownVm::onApplyDuration,
                    // Kronometre
                    stopwatchState = stopwatchState,
                    onStartStopwatch = stopwatchVm::onStartStop,
                    onLapStopwatch = stopwatchVm::onLap,
                    onResetStopwatch = stopwatchVm::onReset
                )
            }
        }
    }

    private fun requestPostNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!granted) {
                // İzin daha önce verilmemişse iste
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        // Not: VIBRATE çalışma-zamanı istemez; manifest yeterlidir.
    }
}
