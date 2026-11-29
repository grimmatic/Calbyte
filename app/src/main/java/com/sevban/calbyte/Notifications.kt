package com.sevban.calbyte

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlin.math.abs

object Notifier {
    private const val CHANNEL = "calbyte_motivation"

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "Hatırlatmalar", NotificationManager.IMPORTANCE_DEFAULT)
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    @SuppressLint("MissingPermission")
    fun show(ctx: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(id, n)
    }
}

class MorningWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val repo = CalorieRepository(applicationContext)
        val entries = repo.loadEntries()
        val today = LocalDate.now()

        val yesterdayKcal = Insights.kcalByDate(entries)[today.minusDays(1).toString()]
        if (yesterdayKcal != null && yesterdayKcal > repo.budget) {
            val over = yesterdayKcal - repo.budget
            val msg = listOf(
                "Dün bütçeyi $over kcal aştın ama 1 günden bir şey olmaz. Önemli olan pes etmemek, bugün yeni sayfa.",
                "Dün biraz fazla oldu (+$over kcal). Tek gün trendi bozmaz, bugün devam.",
                "Dün $over kcal fazlaydı, olur. Bugünü iyi bir günle dengele."
            ).random()
            Notifier.show(applicationContext, 1, "Dün biraz fazla oldu", msg)
        }

        if (today.dayOfWeek == DayOfWeek.MONDAY) {
            val profile = repo.loadProfile()
            val kg = Insights.latestWeight(repo.loadWeights())
            if (profile != null && kg != null) {
                val w = Insights.weekSummary(entries, Insights.tdee(profile, kg, today), today)
                if (w.loggedDays >= 3) {
                    val amount = String.format(trLocale, "%.1f", abs(w.kg))
                    val msg = if (w.kg >= 0)
                        "Kayıt girdiğin ${w.loggedDays} günde tahmini ~$amount kg'lık kalori açığın oluştu. Tartıdan çok trende bak."
                    else
                        "Kayıt girdiğin ${w.loggedDays} günde tahmini ~$amount kg'lık fazlalık oluştu. Yeni haftada tekrar dene."
                    Notifier.show(applicationContext, 2, "Haftalık özet", msg)
                }
            }
        }
        return Result.success()
    }
}

class EveningWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val entries = CalorieRepository(applicationContext).loadEntries()
        val today = LocalDate.now()

        if (entries.none { it.date == today.toString() }) {
            val streak = Insights.streakEndingYesterday(entries, today)
            val msg = if (streak >= 2)
                "$streak günlük serin var, bozma! Bugünü loglamak 1 dakika."
            else
                "Bu akşam kalori logu girmedin. Bugünü kaydetmeyi unutma."
            Notifier.show(applicationContext, 3, "Calbyte", msg)
        }
        return Result.success()
    }
}

object Reminders {
    fun schedule(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        wm.enqueueUniquePeriodicWork("morning", ExistingPeriodicWorkPolicy.KEEP, daily<MorningWorker>(9, 0))
        wm.enqueueUniquePeriodicWork("evening", ExistingPeriodicWorkPolicy.KEEP, daily<EveningWorker>(21, 0))
    }

    private inline fun <reified W : ListenableWorker> daily(hour: Int, minute: Int): PeriodicWorkRequest {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(hour, minute)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delayMs = Duration.between(now, next).toMillis()
        return PeriodicWorkRequestBuilder<W>(1, TimeUnit.DAYS)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
    }
}