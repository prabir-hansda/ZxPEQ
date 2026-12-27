package com.pulseeq.studio.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pulseeq.studio.PulseEqApp

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            val s = PulseEqApp.instance.settings.value
            if (s.runAtBoot && s.eqMasterEnabled) {
                EqualizerService.start(context)
            }
        }
    }
}
