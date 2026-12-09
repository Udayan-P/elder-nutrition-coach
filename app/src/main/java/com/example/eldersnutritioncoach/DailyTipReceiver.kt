package com.example.eldersnutritioncoach

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.eldersnutritioncoach.network.NetworkModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Alarm receiver that fetches a daily tip and posts a notification.
 */
class DailyTipReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = Prefs(appContext)
                if (!prefs.getDailyTipReminder()) {
                    pendingResult.finish()
                    return@launch
                }

                val tipResponse = NetworkModule.api.getRandomDailyTip()
                prefs.updateTipHistory(tipResponse.tip)

                NotificationHelper.showDailyTipNotification(
                    appContext,
                    tipResponse.tip
                )

                DailyTipScheduler.schedule(
                    appContext,
                    prefs.getDailyTipHour(),
                    prefs.getDailyTipMinute()
                )
            } catch (e: Exception) {
                // Retry next day even if the network fails
                val prefs = Prefs(appContext)
                DailyTipScheduler.schedule(
                    appContext,
                    prefs.getDailyTipHour(),
                    prefs.getDailyTipMinute()
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
