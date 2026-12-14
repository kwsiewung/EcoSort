package com.ecosort.app

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.TaskStackBuilder
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.concurrent.TimeUnit

val reminderFrequencies = listOf("Daily", "Weekly")
val reminderDays: List<String> = DayOfWeek.values().map {
    it.name.lowercase(Locale.ENGLISH).replaceFirstChar { c -> c.uppercase() }
}

private val TIME_PATTERN = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

data class ReminderSettings(
    val enabled: Boolean = false,
    val frequency: String = "Weekly",
    val time: String = "09:00",
    val day: String = "Saturday"
)

/** Stores the reminder preferences on the device and validates them before saving. */
class ReminderSettingsRepository(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("reminders" + AccountSession.key(context), Context.MODE_PRIVATE)

    fun read(): ReminderSettings {
        val defaults = ReminderSettings()
        val frequency = preferences.getString("frequency", defaults.frequency).orEmpty()
        val time = preferences.getString("time", defaults.time).orEmpty()
        val day = preferences.getString("day", defaults.day).orEmpty()
        return ReminderSettings(
            enabled = preferences.getBoolean("enabled", false),
            frequency = if (frequency in reminderFrequencies) frequency else defaults.frequency,
            time = if (TIME_PATTERN.matches(time)) time else defaults.time,
            day = if (day in reminderDays) day else defaults.day
        )
    }

    fun save(settings: ReminderSettings): ReminderSettings {
        require(settings.frequency in reminderFrequencies) { "Choose Daily or Weekly." }
        require(TIME_PATTERN.matches(settings.time)) { "Enter a time as HH:mm, for example 09:00." }
        require(settings.day in reminderDays) { "Choose a day of the week." }
        preferences.edit()
            .putBoolean("enabled", settings.enabled)
            .putString("frequency", settings.frequency)
            .putString("time", settings.time)
            .putString("day", settings.day)
            .apply()
        return settings
    }
}

data class ReminderMessage(val title: String, val body: String)

/** Builds the notification text from the user's real recycling records. */
object ReminderMessages {
    fun compose(records: List<RecyclingRecord>, today: LocalDate, favourite: String = ""): ReminderMessage {
        val dates = records.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
        val last = dates.maxOrNull()
        val tip = if (favourite.isNotBlank()) " Check the Guide for $favourite items." else ""
        if (last == null) {
            return ReminderMessage(
                "Start your recycling log",
                "You have no records yet. Log what you recycled today.$tip"
            )
        }
        val daysSince = ChronoUnit.DAYS.between(last, today)
        val weekCount = dates.count { !it.isBefore(today.minusDays(6)) && !it.isAfter(today) }
        if (daysSince == 0L) return ReminderMessage("Great job today!",
            "You've logged today's recycling. Keep it going!$tip")
        return if (daysSince >= 3) {
            ReminderMessage(
                "Time to recycle?",
                "It has been $daysSince days since your last record. Sorted anything lately?$tip"
            )
        } else {
            val noun = if (weekCount == 1) "record" else "records"
            ReminderMessage(
                "Keep it going!",
                "You logged $weekCount $noun in the last 7 days. Add today's recycling to your history.$tip"
            )
        }
    }
}

object ReminderNotifier {
    const val CHANNEL_ID = "recycling_reminders"
    private const val NOTIFICATION_ID = 1001

    /** True when EcoSort may post notifications (runtime permission on Android 13+, system switch before). */
    fun canNotify(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID, "Recycling reminders", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Reminders to log what you recycle." }
        manager.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun show(context: Context, message: ReminderMessage) {
        if (!canNotify(context)) return
        ensureChannel(context)
        // Back from Add Record returns to Welcome instead of leaving the app.
        val pending = TaskStackBuilder.create(context)
            .addNextIntent(Intent(context, WelcomeActivity::class.java))
            .addNextIntent(Intent(context, AddRecordActivity::class.java)
                .putExtra("notificationOwner", AccountSession.active(context)))
            .getPendingIntent(0, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}

/** Runs in the background (even when the app is closed): reads the records, then posts a reminder. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val owner = inputData.getString("owner").orEmpty()
        if (AccountSession.active(applicationContext) != owner) return Result.success()
        val isTest = inputData.getBoolean(KEY_TEST, false)
        if (!isTest && !ReminderSettingsRepository(applicationContext).read().enabled) return Result.success()
        if (!ReminderNotifier.canNotify(applicationContext)) return Result.success()
        return try {
            val records = EcoDatabase.open(applicationContext, owner).records().observe().first()
            val favourite = UserProfileRepository(applicationContext, owner).read().favourite
            if (AccountSession.active(applicationContext) != owner) return Result.success()
            ReminderNotifier.show(applicationContext, ReminderMessages.compose(records, LocalDate.now(), favourite))
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_TEST = "test"
    }
}

object ReminderScheduler {
    private const val UNIQUE_NAME = "ecosort_recycling_reminder"

    /** The next time the reminder should fire, after [now]. */
    fun nextTrigger(settings: ReminderSettings, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime {
        val weekly = settings.frequency == "Weekly"
        var date = now.toLocalDate()
        if (weekly) {
            val day = DayOfWeek.valueOf(settings.day.uppercase(Locale.ENGLISH))
            date = date.with(TemporalAdjusters.nextOrSame(day))
        }
        var local = date.atTime(LocalTime.parse(settings.time))
        if (!local.atZone(now.zone).isAfter(now)) local = local.plusDays(if (weekly) 7 else 1)
        return local.atZone(now.zone)
    }

    fun describeNext(settings: ReminderSettings): String =
        nextTrigger(settings).format(DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH))

    /** Schedules (or replaces) the repeating reminder. */
    fun schedule(context: Context, settings: ReminderSettings) {
        val delay = Duration.between(Instant.now(), nextTrigger(settings).toInstant()).toMillis()
        val days = if (settings.frequency == "Weekly") 7L else 1L
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(days, TimeUnit.DAYS)
            .setInputData(workDataOf("owner" to AccountSession.key(context)))
            .setInitialDelay(delay.coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_NAME)
    }

    /** Fires the same worker once, right now, so the notification can be checked without waiting. */
    fun sendTest(context: Context) {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(workDataOf(ReminderWorker.KEY_TEST to true, "owner" to AccountSession.key(context)))
            .build()
        WorkManager.getInstance(context.applicationContext).enqueue(request)
    }
}
