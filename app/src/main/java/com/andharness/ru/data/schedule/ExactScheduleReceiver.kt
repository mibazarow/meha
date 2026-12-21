package com.andharness.ru.data.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.andharness.ru.bg.ScheduleWorker
import com.andharness.ru.domain.schedule.ScheduleScheduler

/**
 * Fires a scheduled task (one-shot reminder or recurring cron entry) at an EXACT alarm time armed
 * by [ScheduleSchedulerImpl]. It enqueues the same unique [ScheduleWorker] the WorkManager path
 * uses, with the occurrence slot in inputData; the worker's atomic OccurrenceGuard claim keeps the
 * exact delivery and a later inexact WorkManager delivery from running the same slot twice.
 *
 * Not exported: the only sender is this app's own AlarmManager PendingIntent.
 */
class ExactScheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        val slotMs = intent.getLongExtra(EXTRA_SLOT_MS, -1L)
        if (taskId <= 0L || slotMs <= 0L) return
        try {
            val request = OneTimeWorkRequestBuilder<ScheduleWorker>()
                .setInputData(
                    workDataOf(
                        ScheduleWorker.KEY_TASK_ID to taskId,
                        ScheduleWorker.KEY_SLOT_MS to slotMs
                    )
                )
                .addTag(ScheduleScheduler.tag(taskId))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ScheduleScheduler.uniqueName(taskId),
                ExistingWorkPolicy.REPLACE,
                request
            )
        } catch (e: Exception) {
            Log.e(TAG, "Exact schedule delivery failed for task $taskId", e)
        }
    }

    companion object {
        const val ACTION_FIRE = "com.andharness.ru.action.EXACT_SCHEDULE_FIRE"
        const val EXTRA_TASK_ID = "schedule_task_id"
        const val EXTRA_SLOT_MS = "schedule_slot_ms"
        private const val TAG = "Andharness"
    }
}
