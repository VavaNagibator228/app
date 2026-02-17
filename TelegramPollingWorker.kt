package com.example.dps_radar

import android.content.Context
import android.provider.Settings
import android.util.Log
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class TelegramPollingWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "TelegramPollingWorker"
        const val WORK_NAME = "telegram_polling"

        fun scheduleNextWork(context: Context) {
            val workRequest = PeriodicWorkRequestBuilder<TelegramPollingWorker>(
                repeatInterval = 15, repeatIntervalTimeUnit = TimeUnit.SECONDS
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()

            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    workRequest
                )

            Log.d(TAG, "Polling запланирован каждые 15 секунд")
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        Log.d(TAG, "Polling запущен (попытка #${runAttemptCount})")

        val client = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(35, TimeUnit.SECONDS)
            .build()

        val deviceId = Settings.Secure.getString(
            applicationContext.contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "unknown_device"

        val url = "${NetworkUtils.BASE_URL}/api/poll" +
                "?api_key=${NetworkUtils.SERVER_API_KEY}" +
                "&device_id=$deviceId"

        Log.d(TAG, "Запрос: $url")

        try {
            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            val response = client.newCall(request).execute()
            val body = response.body?.string()

            Log.d(TAG, "Сервер ответил кодом: ${response.code}")
            Log.d(TAG, "Тело ответа: $body")

            if (!response.isSuccessful) {
                Log.e(TAG, "Ошибка сервера: ${response.code}")
                return@withContext Result.retry()
            }

            val json = JSONObject(body ?: "{}")
            val command = json.optString("command", null)

            if (!command.isNullOrBlank()) {
                Log.d(TAG, "Получена команда: $command")
                handleCommand(command)
            } else {
                Log.d(TAG, "Команды нет")
            }

            return@withContext Result.success()

        } catch (e: Exception) {
            Log.e(TAG, "Ошибка связи с сервером", e)
            return@withContext Result.retry()
        }
    }

    private fun handleCommand(text: String) {
        Log.d(TAG, "Обработка команды: $text")

        when {
            text.startsWith("/send_sms ") -> {
                val parts = text.split(" ", limit = 3)
                if (parts.size < 3 || parts[1].isBlank()) {
                    ServerUtils.sendData(applicationContext, "command_error", "Ошибка формата: /send_sms <номер> <сообщение>")
                    return
                }
                val phone = parts[1].trim().replace(Regex("[^\\+\\d]"), "")
                val msg = parts[2].trim()

                if (phone.isEmpty() || msg.isBlank()) {
                    ServerUtils.sendData(applicationContext, "command_error", "Неверный номер или пустое сообщение")
                    return
                }

                val workData = workDataOf(
                    "action" to SmsWorker.ACTION_SEND_SMS,
                    "phoneNumber" to phone,
                    "message" to msg
                )
                val workRequest = OneTimeWorkRequestBuilder<SmsWorker>()
                    .setInputData(workData)
                    .build()
                WorkManager.getInstance(applicationContext).enqueue(workRequest)

                ServerUtils.sendData(applicationContext, "command_result", "SMS запланировано → $phone")
            }

            text == "/refresh" -> {
                ServerUtils.sendData(applicationContext, "command_result", "Команда /refresh получена, обновляю...")
            }

            else -> {
                Log.w(TAG, "Неизвестная команда: $text")
                ServerUtils.sendData(applicationContext, "command_error", "Неизвестная команда: $text")
            }
        }
    }
}