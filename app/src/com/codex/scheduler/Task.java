package com.codex.localscheduler;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

public final class Task {
    public String id;
    public String name;
    public int timeMinutes;
    public int dayMask;
    public boolean enabled;
    public String actions;
    public long nextTrigger;
    public long lastRun;
    public String lastStatus;

    public Task() {
        id = UUID.randomUUID().toString();
        name = "";
        timeMinutes = 8 * 60;
        dayMask = 127;
        enabled = true;
        actions = "";
        nextTrigger = 0L;
        lastRun = 0L;
        lastStatus = "";
    }

    public Task copy() {
        Task task = new Task();
        task.id = id;
        task.name = name;
        task.timeMinutes = timeMinutes;
        task.dayMask = dayMask;
        task.enabled = enabled;
        task.actions = actions;
        task.nextTrigger = nextTrigger;
        task.lastRun = lastRun;
        task.lastStatus = lastStatus;
        return task;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject object = new JSONObject();
        object.put("id", id);
        object.put("name", name);
        object.put("timeMinutes", timeMinutes);
        object.put("dayMask", dayMask);
        object.put("enabled", enabled);
        object.put("actions", actions);
        object.put("nextTrigger", nextTrigger);
        object.put("lastRun", lastRun);
        object.put("lastStatus", lastStatus);
        return object;
    }

    public static Task fromJson(JSONObject object) {
        Task task = new Task();
        task.id = object.optString("id", UUID.randomUUID().toString());
        task.name = object.optString("name", "");
        task.timeMinutes = object.optInt("timeMinutes", 8 * 60);
        task.dayMask = object.optInt("dayMask", 127);
        task.enabled = object.optBoolean("enabled", true);
        task.actions = object.optString("actions", "");
        task.nextTrigger = object.optLong("nextTrigger", 0L);
        task.lastRun = object.optLong("lastRun", 0L);
        task.lastStatus = object.optString("lastStatus", "");
        return task;
    }
}
