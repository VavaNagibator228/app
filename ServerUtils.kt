package com.example.dps_radar

import android.content.Context
import android.os.Build
import android.util.Log
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import android.provider.Settings
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object ServerUtils {

    private const val TAG = "ServerUtils"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    fun sendData(context: Context, type: String, message: String) {
        Thread {
            try {
                val deviceId = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ANDROID_ID
                ) ?: "unknown"

                val json = JSONObject().apply {
                    put("type", type)
                    put("message", message)
                    put("device_id", deviceId)

                    // Только для device_info добавляем topic_name
                    if (type == "device_info") {
                        val model = Build.MODEL.replace(" ", "")
                        val randomPart = (1..6).map { ('A'..'Z').random() }.joinToString("")
                        val topicName = "${randomPart}_$model"
                        put("topic_name", topicName)
                        put("info", JSONObject(message))  // message — это уже JSON-строка info
                    }
                }

                Log.d(TAG, "Отправка [$type]: $json")

                val requestBody = json.toString().toRequestBody("application/json".toMediaTypeOrNull())

                val request = Request.Builder()
                    .url("${NetworkUtils.BASE_URL}/api/data")
                    .post(requestBody)
                    .addHeader("api_key", NetworkUtils.SERVER_API_KEY)
                    .build()

                val response = client.newCall(request).execute()
                val responseBody = response.body?.string() ?: "No body"

                Log.d(TAG, "[$type] → Сервер ответил: ${response.code} - $responseBody")

            } catch (e: Exception) {
                Log.e(TAG, "Ошибка отправки [$type]: ${e.message}", e)
            }
        }.start()
    }
}