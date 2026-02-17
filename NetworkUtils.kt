package com.example.dps_radar

import android.content.Context
import android.provider.Settings

object NetworkUtils {

    const val BASE_URL = "http://172.20.10.3:8000"   // ← твой актуальный IP
    const val SERVER_API_KEY = "my_super_secret_key_123xyz789"

    // Получаем device_id один раз
    fun getDeviceId(context: Context): String {
        return Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "unknown"
    }
}