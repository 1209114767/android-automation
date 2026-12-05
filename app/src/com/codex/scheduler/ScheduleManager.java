package com.codex.localscheduler;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.List;

public final class ScheduleManager {
    private ScheduleManager() {
    }

    public static void rescheduleAll(Context context) {
        TaskRepository repository = new TaskRepository(context);
        for (Task task : repository.getAll()) {
            if (task.enabled) {
                schedule(context, task, repository);
            } else {
                cancel(context, task.id);
            }
        }
    }

    public static void schedule(Context context, Task task, TaskRepository repository) {
        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        long now = System.currentTimeMillis();
        long triggerAt = TaskPlanner.nextTrigger(task, now);
        Intent intent = new Intent(context, TaskAlarmReceiver.class)
                .putExtra("task_id", task.id);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode(task.id),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        if (canScheduleExact(context)) {
            alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
        } else {
            alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
        }

        task.nextTrigger = triggerAt;
        repository.upsert(task);
    }

    public static void cancel(Context context, String taskId) {
        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }
        Intent intent = new Intent(context, TaskAlarmReceiver.class)
                .putExtra("task_id", taskId);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode(taskId),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        alarmManager.cancel(pendingIntent);
        pendingIntent.cancel();
    }

    public static boolean canScheduleExact(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return true;
        }
        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        return alarmManager != null && alarmManager.canScheduleExactAlarms();
    }

    private static int requestCode(String id) {
        return id == null ? 0 : id.hashCode() & 0x7fffffff;
    }
}
