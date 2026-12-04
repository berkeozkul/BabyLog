package com.bebektakip.app.sound

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/**
 * Çalmayı foreground service'e devreder: ekran kapansa da ses sürer,
 * bildirimden tek dokunuşla durdurulabilir.
 */
actual class NoisePlayer(private val context: Context) {

    actual fun play(type: NoiseType, timerMinutes: Int) {
        val intent = Intent(context, NoiseService::class.java)
            .putExtra("type", type.name)
            .putExtra("timer", timerMinutes)
        context.startForegroundService(intent)
    }

    actual fun stop() {
        context.startService(
            Intent(context, NoiseService::class.java).setAction(NoiseService.ACTION_STOP)
        )
    }
}

class NoiseService : Service() {

    companion object {
        const val ACTION_STOP = "com.bebektakip.app.sound.STOP"
        private const val CHANNEL_ID = "bebektakip_sound"
        private const val NOTIF_ID = 42
    }

    private var track: AudioTrack? = null
    private var thread: Thread? = null

    @Volatile
    private var running = false

    private val handler = Handler(Looper.getMainLooper())
    private val stopRunnable = Runnable { stopEverything() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Uyku Sesleri",
                NotificationManager.IMPORTANCE_LOW
            )
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopEverything()
            return START_NOT_STICKY
        }
        val type = intent?.getStringExtra("type")
            ?.let { runCatching { NoiseType.valueOf(it) }.getOrNull() }
        if (type == null) {
            stopEverything()
            return START_NOT_STICKY
        }
        val timerMinutes = intent.getIntExtra("timer", 0)

        startForeground(NOTIF_ID, buildNotification(type, timerMinutes))
        startPlayback(type)

        handler.removeCallbacks(stopRunnable)
        if (timerMinutes > 0) {
            handler.postDelayed(stopRunnable, timerMinutes * 60_000L)
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(type: NoiseType, timerMinutes: Int): Notification {
        val label = when (type) {
            NoiseType.WHITE -> "📻 Beyaz gürültü"
            NoiseType.VACUUM -> "🧹 Süpürge sesi"
            NoiseType.PINK -> "🌊 Pembe gürültü"
        }
        val stopIntent = PendingIntent.getService(
            this, 0,
            Intent(this, NoiseService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("$label çalıyor")
            .setContentText(
                if (timerMinutes > 0) "$timerMinutes dk sonra duracak" else "Durdurmak için dokun"
            )
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(null, "⏹ Durdur", stopIntent).build()
            )
            .build()
    }

    private fun startPlayback(type: NoiseType) {
        stopPlayback()
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 4)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = audioTrack
        running = true
        audioTrack.play()
        thread = Thread {
            val generator = NoiseGenerator(type)
            val buffer = ShortArray(2048)
            while (running) {
                for (i in buffer.indices) {
                    val s = (generator.nextSample() * 32767f).toInt().coerceIn(-32768, 32767)
                    buffer[i] = s.toShort()
                }
                audioTrack.write(buffer, 0, buffer.size)
            }
        }.also { it.start() }
    }

    private fun stopPlayback() {
        running = false
        thread?.join(500)
        thread = null
        track?.let {
            runCatching { it.stop() }
            it.release()
        }
        track = null
    }

    private fun stopEverything() {
        handler.removeCallbacks(stopRunnable)
        stopPlayback()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopPlayback()
        super.onDestroy()
    }
}
