package com.example.dps_radar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BootReceiver : BroadcastReceiver() {

    private val TAG = "BootReceiver"

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d(TAG, "BOOT_COMPLETED → запуск SmsWorker")
            SmsWorker.scheduleNextWork(context, SmsWorker.ACTION_START_BACKUP_AND_FORWARDING)

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val currentTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                    val message = "🚨 Устройство перезагружено в $currentTime"

                    ServerUtils.sendData(context, "boot_event", message)
                    Log.d(TAG, "Отправлено уведомление о перезагрузке")
                } catch (e: Exception) {
                    Log.e(TAG, "Ошибка отправки boot-события: ${e.message}")
                }
            }
        }
    }
}