package com.codex.localscheduler;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public final class TaskRepository {
    private static final String PREFS = "scheduled_tasks";
    private static final String KEY_TASKS = "tasks_json";
    private static final Object LOCK = new Object();

    private final SharedPreferences preferences;

    public TaskRepository(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<Task> getAll() {
        synchronized (LOCK) {
            ArrayList<Task> tasks = new ArrayList<>();
            String json = preferences.getString(KEY_TASKS, "[]");
            try {
                JSONArray array = new JSONArray(json);
                for (int i = 0; i < array.length(); i++) {
                    tasks.add(Task.fromJson(array.getJSONObject(i)));
                }
            } catch (Exception ignored) {
                // Keep the app usable if an interrupted write left invalid data.
            }
            Collections.sort(tasks, new Comparator<Task>() {
                @Override
                public int compare(Task left, Task right) {
                    int time = Integer.compare(left.timeMinutes, right.timeMinutes);
                    if (time != 0) {
                        return time;
                    }
                    return left.name.compareToIgnoreCase(right.name);
                }
            });
            return tasks;
        }
    }

    public Task get(String id) {
        if (id == null) {
            return null;
        }
        for (Task task : getAll()) {
            if (id.equals(task.id)) {
                return task;
            }
        }
        return null;
    }

    public void upsert(Task task) {
        synchronized (LOCK) {
            List<Task> tasks = getAll();
            boolean replaced = false;
            for (int i = 0; i < tasks.size(); i++) {
                if (tasks.get(i).id.equals(task.id)) {
                    tasks.set(i, task.copy());
                    replaced = true;
                    break;
                }
            }
            if (!replaced) {
                tasks.add(task.copy());
            }
            write(tasks);
        }
    }

    public void delete(String id) {
        synchronized (LOCK) {
            List<Task> tasks = getAll();
            for (int i = tasks.size() - 1; i >= 0; i--) {
                if (tasks.get(i).id.equals(id)) {
                    tasks.remove(i);
                }
            }
            write(tasks);
        }
    }

    public void updateRunStatus(String id, String status, long triggeredAt) {
        synchronized (LOCK) {
            List<Task> tasks = getAll();
            for (Task task : tasks) {
                if (task.id.equals(id)) {
                    task.lastStatus = status;
                    task.lastRun = triggeredAt;
                    write(tasks);
                    return;
                }
            }
        }
    }

    private void write(List<Task> tasks) {
        JSONArray array = new JSONArray();
        for (Task task : tasks) {
            try {
                array.put(task.toJson());
            } catch (Exception ignored) {
                // Skip only the malformed task.
            }
        }
        preferences.edit().putString(KEY_TASKS, array.toString()).commit();
    }
}
