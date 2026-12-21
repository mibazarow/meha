package com.andharness.ru.data.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.andharness.ru.bg.ScheduleWorker
import com.andharness.ru.domain.common.OccurrenceGuard
import com.andharness.ru.domain.common.TimeProvider
import com.andharness.ru.domain.schedule.ScheduleScheduler
import com.andharness.ru.domain.schedule.ScheduleTime
import com.andharness.ru.domain.schedule.ScheduledTask
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules each task as a unique one-time [ScheduleWorker] delayed to its next occurrence; the
 * worker re-enqueues itself after running (self-chaining), which gives exact-to-the-minute,
 * weekday-aware scheduling that PeriodicWorkRequest (fixed 15-min minimum) cannot express.
 *
 * Reference: https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started
 */
@Singleton
class ScheduleSchedulerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val timeProvider: TimeProvider
) : ScheduleScheduler {

    private val workManager: WorkManager get() = WorkManager.getInstance(context)
    private val alarmManager: AlarmManager? get() = context.getSystemService(AlarmManager::class.java)

    override fun schedule(task: ScheduledTask) {
        if (!task.enabled) {
            cancel(task.id)
            return
        }
        val now = timeProvider.nowMillis()
        val delay = ScheduleTime.nextDelayMillis(task, now, timeProvider.zoneId())
        // The exact occurrence this work item is for; carried in the persisted inputData so a
        // re-delivery after a process death can be recognised and skipped (WorkManager is
        // at-least-once). See [com.andharness.ru.domain.common.OccurrenceGuard].
        val slot = OccurrenceGuard.slotMillis(now, delay)
        val request = OneTimeWorkRequestBuilder<ScheduleWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    ScheduleWorker.KEY_TASK_ID to task.id,
                    ScheduleWorker.KEY_SLOT_MS to slot
                )
            )
            .addTag(tag(task.id))
            .build()
        workManager.enqueueUniqueWork(uniqueName(task.id), ExistingWorkPolicy.REPLACE, request)
        armExactAlarm(task.id, slot, now + delay)
    }

    /**
     * Exact delivery side-car: WorkManager is inexact by design, so when the system allows exact
     * alarms (SCHEDULE_EXACT_ALARM / USE_EXACT_ALARM) the same occurrence is ALSO armed with
     * AlarmManager.setExactAndAllowWhileIdle. At fire time [ExactScheduleReceiver] enqueues the very
     * same unique ScheduleWorker immediately; the worker's atomic OccurrenceGuard claim makes the
     * two deliveries idempotent. Without exact-alarm access the exact step is skipped silently and
     * the WorkManager path remains the honest (slightly delayed) fallback.
     */
    private fun armExactAlarm(taskId: Long, slotMs: Long, triggerAtMs: Long) {
        val am = alarmManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) return
        val pi = exactPendingIntent(taskId, slotMs) ?: return
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        } catch (e: SecurityException) {
            // Exact-alarm access revoked between the check and the call: WorkManager still fires.
        } catch (e: Exception) {
            // Any OEM-specific refusal must never break scheduling: WorkManager is still armed.
        }
    }

    private fun cancelExactAlarm(taskId: Long) {
        val am = alarmManager ?: return
        val intent = Intent(context, ExactScheduleReceiver::class.java).setAction(ExactScheduleReceiver.ACTION_FIRE)
        val existing = PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            runCatching { am.cancel(existing) }
            existing.cancel()
        }
    }

    private fun exactPendingIntent(taskId: Long, slotMs: Long): PendingIntent? = try {
        val intent = Intent(context, ExactScheduleReceiver::class.java)
            .setAction(ExactScheduleReceiver.ACTION_FIRE)
            .putExtra(ExactScheduleReceiver.EXTRA_TASK_ID, taskId)
            .putExtra(ExactScheduleReceiver.EXTRA_SLOT_MS, slotMs)
        PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    } catch (e: Exception) {
        null
    }

    /**
     * Catch-up path: arm the SAME unique [ScheduleWorker], but for an occurrence ([slotMs]) that is
     * already due, with no initial delay. The slot travels in `inputData` so the worker's atomic
     * claim ([OccurrenceGuard]) keeps the run idempotent even if this races the normal delivery.
     */
    override fun scheduleOverdue(task: ScheduledTask, slotMs: Long) {
        if (!task.enabled) {
            cancel(task.id)
            return
        }
        cancelExactAlarm(task.id)
        val request = OneTimeWorkRequestBuilder<ScheduleWorker>()
            .setInputData(
                workDataOf(
                    ScheduleWorker.KEY_TASK_ID to task.id,
                    ScheduleWorker.KEY_SLOT_MS to slotMs
                )
            )
            .addTag(tag(task.id))
            .build()
        workManager.enqueueUniqueWork(uniqueName(task.id), ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel(taskId: Long) {
        workManager.cancelUniqueWork(uniqueName(taskId))
        cancelExactAlarm(taskId)
    }

    override fun rescheduleAll(tasks: List<ScheduledTask>) {
        tasks.forEach { schedule(it) }
    }

    private fun uniqueName(taskId: Long) = ScheduleScheduler.uniqueName(taskId)
    private fun tag(taskId: Long) = ScheduleScheduler.tag(taskId)
}
