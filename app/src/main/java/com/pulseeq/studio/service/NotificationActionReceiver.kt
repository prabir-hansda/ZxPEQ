package com.pulseeq.studio.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == EqualizerService.ACTION_TOGGLE_BYPASS) {
            val svc = Intent(context, EqualizerService::class.java).setAction(EqualizerService.ACTION_TOGGLE_BYPASS)
            context.startService(svc)
        }
    }
}
