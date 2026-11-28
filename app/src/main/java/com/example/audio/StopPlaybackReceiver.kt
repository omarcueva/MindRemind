package com.example.audio

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class StopPlaybackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        ProgressiveAudioPlayer.stop()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(NotificationPlaybackService.NOTIFICATION_ID)
        nm?.cancel(NotificationPlaybackService.SUMMARY_NOTIFICATION_ID)
        try {
            context.stopService(Intent(context, NotificationPlaybackService::class.java))
        } catch (_: Exception) {
        }
    }
}
