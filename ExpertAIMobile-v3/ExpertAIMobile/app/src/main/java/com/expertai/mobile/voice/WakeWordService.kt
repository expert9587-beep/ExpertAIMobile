package com.expertai.mobile.voice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import ai.picovoice.porcupine.PorcupineManager
import com.expertai.mobile.MainActivity
import com.expertai.mobile.data.ProviderSettings
import com.expertai.mobile.data.SecureKeyStore
import kotlinx.coroutines.flow.MutableSharedFlow
import java.io.File

/** Fired when "Hey Expert AI" is heard. The ViewModel listens and starts a command. */
object WakeBus {
    val events = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
}

/**
 * Foreground service that listens for the wake phrase with Picovoice Porcupine.
 * Shown as a persistent notification, as Android requires for background mic use.
 * Needs a Picovoice AccessKey (entered in Settings) and a trained "hey_expert_ai.ppn" in assets.
 */
class WakeWordService : Service() {

    private var manager: PorcupineManager? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        when (intent?.action) {
            ACTION_PAUSE -> runCatching { manager?.stop() }
            ACTION_START, ACTION_RESUME -> {
                if (manager == null) initManager() else runCatching { manager?.start() }
            }
        }
        return START_NOT_STICKY
    }

    private fun initManager() {
        val key = ProviderSettings(SecureKeyStore(this)).porcupineKey()
        if (key == null) {
            updateNotification("Picovoice AccessKey nahi hai")
            stopSelf()
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            updateNotification("Mic permission do, phir wake word on karo")
            stopSelf()
            return
        }
        try {
            manager = PorcupineManager.Builder()
                .setAccessKey(key)
                .setKeywordPath(keywordFile().absolutePath)
                .build(this) { _ -> onWakeWord() }
            manager?.start()
        } catch (e: Exception) {
            updateNotification("Wake word start nahi hua: ${e.message?.take(80)}")
            stopSelf()
        }
    }

    private fun keywordFile(): File {
        val file = File(filesDir, KEYWORD_ASSET)
        if (!file.exists()) {
            assets.open(KEYWORD_ASSET).use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
        }
        return file
    }

    private fun onWakeWord() {
        runCatching { manager?.stop() }
        WakeBus.events.tryEmit(Unit)
        // Background se activity start karna Android 10+ par restricted hai.
        // Ye tab kaam karta hai jab app already kisi task mein ho, warna notification se open karna padega.
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Wake word", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = buildNotification("\"Hey Expert AI\" ka intezaar hai")
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification =
        Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("ExpertAI Mobile")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()

    override fun onDestroy() {
        runCatching { manager?.delete() }
        manager = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.expertai.mobile.WAKE_START"
        const val ACTION_PAUSE = "com.expertai.mobile.WAKE_PAUSE"
        const val ACTION_RESUME = "com.expertai.mobile.WAKE_RESUME"
        private const val CHANNEL_ID = "wake_word"
        private const val NOTIF_ID = 42
        private const val KEYWORD_ASSET = "hey_expert_ai.ppn"

        private fun intent(ctx: Context, action: String) =
            Intent(ctx, WakeWordService::class.java).setAction(action)

        fun start(ctx: Context) = ContextCompat.startForegroundService(ctx, intent(ctx, ACTION_START))
        fun pause(ctx: Context) = ContextCompat.startForegroundService(ctx, intent(ctx, ACTION_PAUSE))
        fun resume(ctx: Context) = ContextCompat.startForegroundService(ctx, intent(ctx, ACTION_RESUME))
        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, WakeWordService::class.java)) }
    }
}
