package com.example.voice

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.ai.AssistantPrefs

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = context.getSharedPreferences(AssistantPrefs.NAME, Context.MODE_PRIVATE)
            val hasMic = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (Build.VERSION.SDK_INT < 34 && hasMic && prefs.getBoolean(AssistantPrefs.KEY_ALWAYS_ON, false)) {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, AssistantForegroundService::class.java)
                )
            }
        }
    }
}
