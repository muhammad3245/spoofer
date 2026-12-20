package com.spooferpro.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class ScheduledSpoofReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val routineId = intent.getLongExtra(MockLocationService.EXTRA_ROUTINE_ID, -1L)
        if (routineId <= 0L) return
        val label = intent.getStringExtra(MockLocationService.EXTRA_LABEL).orEmpty()
        val serviceIntent =
            Intent(context, MockLocationService::class.java).apply {
                action = MockLocationService.ACTION_START_ROUTINE
                putExtra(MockLocationService.EXTRA_ROUTINE_ID, routineId)
                putExtra(MockLocationService.EXTRA_LABEL, label)
            }
        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (_: Exception) {
        }
    }
}
