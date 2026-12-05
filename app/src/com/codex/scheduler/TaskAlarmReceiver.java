package com.codex.localscheduler;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class TaskAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String taskId = intent.getStringExtra("task_id");
        TaskRepository repository = new TaskRepository(context);
        Task task = repository.get(taskId);
        if (task == null || !task.enabled) {
            return;
        }

        if (task.dayMask == 0) {
            task.enabled = false;
            repository.upsert(task);
        } else {
            ScheduleManager.schedule(context, task, repository);
        }

        if (!AutomationService.runTask(task)) {
            repository.updateRunStatus(
                    task.id,
                    "自动化服务未开启",
                    System.currentTimeMillis());
        }
    }
}
