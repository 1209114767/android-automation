package com.codex.localscheduler;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Process;
import android.os.Build;
import android.util.Base64;
import android.util.Log;

import java.nio.charset.StandardCharsets;

public final class ManageTaskReceiver extends BroadcastReceiver {
    private static final String TAG = "ManageTaskReceiver";
    private static final int SHELL_UID = 2000;

    public static final String ACTION_UPSERT =
            "com.codex.localscheduler.action.UPSERT_TASK";
    public static final String ACTION_DELETE =
            "com.codex.localscheduler.action.DELETE_TASK";
    public static final String ACTION_RUN =
            "com.codex.localscheduler.action.RUN_TASK";

    @Override
    public void onReceive(Context context, Intent intent) {
        // Sender identity was added in API 34. Earlier systems still enforce
        // the receiver's manifest-level android.permission.DUMP requirement.
        int sender = Build.VERSION.SDK_INT >= 34 ? getSentFromUid() : -1;
        int self = Process.myUid();
        if (sender >= 0 && sender != self && sender != SHELL_UID) {
            Log.w(TAG, "Rejected task command from uid " + sender);
            setResultCode(Activity.RESULT_CANCELED);
            return;
        }

        String action = intent.getAction();
        if (action == null) {
            setResultCode(Activity.RESULT_CANCELED);
            return;
        }

        TaskRepository repository = new TaskRepository(context);
        try {
            if (ACTION_UPSERT.equals(action)) {
                upsert(context, repository, intent);
                setResultCode(Activity.RESULT_OK);
            } else if (ACTION_DELETE.equals(action)) {
                String id = intent.getStringExtra("task_id");
                if (id == null || id.isEmpty()) {
                    setResultCode(Activity.RESULT_CANCELED);
                    return;
                }
                ScheduleManager.cancel(context, id);
                repository.delete(id);
                setResultCode(Activity.RESULT_OK);
            } else if (ACTION_RUN.equals(action)) {
                Task task = repository.get(intent.getStringExtra("task_id"));
                if (task == null || !AutomationService.runTask(task)) {
                    setResultCode(Activity.RESULT_CANCELED);
                    return;
                }
                setResultCode(Activity.RESULT_OK);
            } else {
                setResultCode(Activity.RESULT_CANCELED);
            }
        } catch (Exception error) {
            Log.e(TAG, "Task command failed", error);
            setResultCode(Activity.RESULT_CANCELED);
        }
    }

    private static void upsert(
            Context context,
            TaskRepository repository,
            Intent intent) {
        String id = intent.getStringExtra("task_id");
        Task task;
        if (id == null || id.isEmpty()) {
            task = new Task();
        } else {
            task = repository.get(id);
            if (task == null) {
                task = new Task();
                task.id = id;
            }
        }
        Log.i(TAG, "UPSERT requested=" + id + " resolved=" + task.id);

        String name = decodeOptionalText(intent.getStringExtra("name_b64"));
        if (name == null) {
            name = intent.getStringExtra("name");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("name is required");
        }
        task.name = name.trim();

        String time = intent.getStringExtra("time");
        if (time == null) {
            throw new IllegalArgumentException("time is required");
        }
        task.timeMinutes = parseTime(time);
        task.dayMask = intent.getIntExtra("day_mask", task.dayMask);
        task.enabled = intent.getBooleanExtra("enabled", true);

        String encoded = intent.getStringExtra("actions_b64");
        if (encoded != null) {
            task.actions = new String(
                    Base64.decode(encoded, Base64.DEFAULT),
                    StandardCharsets.UTF_8);
        } else {
            String actions = intent.getStringExtra("actions");
            if (actions != null) {
                task.actions = actions;
            }
        }
        if (task.actions.trim().isEmpty()) {
            throw new IllegalArgumentException("actions are required");
        }

        repository.upsert(task);
        if (task.enabled) {
            ScheduleManager.schedule(context, task, repository);
        } else {
            ScheduleManager.cancel(context, task.id);
        }
    }

    private static int parseTime(String value) {
        String[] pieces = value.trim().split(":");
        if (pieces.length != 2) {
            throw new IllegalArgumentException("time must use HH:mm");
        }
        int hour = Integer.parseInt(pieces[0]);
        int minute = Integer.parseInt(pieces[1]);
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            throw new IllegalArgumentException("time is out of range");
        }
        return hour * 60 + minute;
    }

    private static String decodeOptionalText(String encoded) {
        if (encoded == null) {
            return null;
        }
        return new String(
                Base64.decode(encoded, Base64.DEFAULT),
                StandardCharsets.UTF_8);
    }
}
