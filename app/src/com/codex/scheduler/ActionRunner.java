package com.codex.localscheduler;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.content.ComponentName;
import android.content.pm.ResolveInfo;
import android.content.pm.PackageManager;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ActionRunner {
    private static final String TAG = "ActionRunner";
    interface Callback {
        void finished(boolean success, String message);
    }

    private static final long DEFAULT_SETTLE_MS = 700L;
    private static final long LAUNCH_SETTLE_MS = 1600L;
    private static final int MAX_NODES = 1200;

    private final AccessibilityService service;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<String> lines;
    private final Callback callback;
    private boolean finished;

    ActionRunner(AccessibilityService service, String script, Callback callback) {
        this.service = service;
        this.lines = new ArrayList<>();
        this.callback = callback;
        if (script != null) {
            for (String line : script.split("\\r?\\n")) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                    lines.add(trimmed);
                }
            }
        }
    }

    void start() {
        if (lines.isEmpty()) {
            finish(false, "没有可执行步骤");
            return;
        }
        runStep(0);
    }

    private void runStep(final int index) {
        if (finished) {
            return;
        }
        if (index >= lines.size()) {
            finish(true, "执行完成");
            return;
        }

        String line = lines.get(index);
        String command = commandOf(line);
        String argument = argumentOf(line);

        if ("wait".equals(command) || "sleep".equals(command)) {
            long delay;
            try {
                delay = Long.parseLong(argument);
            } catch (Exception error) {
                finish(false, "wait 需要毫秒数");
                return;
            }
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    runStep(index + 1);
                }
            }, Math.max(0L, Math.min(delay, 60000L)));
            return;
        }

        if ("launch".equals(command)) {
            launchPackage(argument, index);
            return;
        }

        if ("click".equals(command)) {
            if (argument.isEmpty() || !clickTextOrDescription(argument)) {
                finish(false, "未找到可点击目标：" + argument);
                return;
            }
            scheduleNext(index, DEFAULT_SETTLE_MS);
            return;
        }

        if ("tap".equals(command)) {
            int[] point = parseIntegers(argument, 2);
            if (point == null) {
                finish(false, "tap 需要 x y");
                return;
            }
            dispatchTap(point[0], point[1], index);
            return;
        }

        if ("swipe".equals(command)) {
            int[] values = parseIntegers(argument, 5);
            if (values == null) {
                finish(false, "swipe 需要 x1 y1 x2 y2 duration");
                return;
            }
            dispatchSwipe(values, index);
            return;
        }

        if ("back".equals(command)
                || "home".equals(command)
                || "recents".equals(command)) {
            int action = AccessibilityService.GLOBAL_ACTION_BACK;
            if ("home".equals(command)) {
                action = AccessibilityService.GLOBAL_ACTION_HOME;
            } else if ("recents".equals(command)) {
                action = AccessibilityService.GLOBAL_ACTION_RECENTS;
            }
            if (!service.performGlobalAction(action)) {
                finish(false, "系统操作失败：" + command);
                return;
            }
            scheduleNext(index, DEFAULT_SETTLE_MS);
            return;
        }

        if ("text".equals(command)) {
            if (!setFocusedText(argument)) {
                finish(false, "当前没有可输入文本框");
                return;
            }
            scheduleNext(index, DEFAULT_SETTLE_MS);
            return;
        }

        if ("root".equals(command)) {
            if (argument.isEmpty()) {
                finish(false, "root 需要 shell 命令");
                return;
            }
            RootManager.executeRoot(
                    service,
                    argument,
                    30,
                    new RootManager.Callback() {
                        @Override
                        public void done(boolean success, String message) {
                            if (success) {
                                scheduleNext(index, DEFAULT_SETTLE_MS);
                            } else {
                                finish(false, message);
                            }
                        }
                    });
            return;
        }

        finish(false, "未知步骤：" + command);
    }

    private void scheduleNext(final int index, long delay) {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                runStep(index + 1);
            }
        }, delay);
    }

    private void launchPackage(String packageName, final int index) {
        if (packageName == null || packageName.isEmpty()) {
            finish(false, "launch 需要包名");
            return;
        }
        Intent launch = service.getPackageManager().getLaunchIntentForPackage(packageName);
        if (launch == null) {
            finish(false, "无法启动 " + packageName);
            return;
        }
        ComponentName launchComponent = launch.getComponent();
        if (launchComponent == null) {
            ResolveInfo resolved = service.getPackageManager().resolveActivity(
                    launch, PackageManager.MATCH_DEFAULT_ONLY);
            if (resolved != null && resolved.activityInfo != null) {
                launchComponent = new ComponentName(
                        resolved.activityInfo.packageName,
                        resolved.activityInfo.name);
            }
        }
        if (RootManager.isGranted(service) && launchComponent != null) {
            String component = launchComponent.flattenToShortString();
            Log.i(TAG, "root launch " + packageName + " component=" + component);
            RootManager.executeRoot(
                    service,
                    "am start -n " + component,
                    20,
                    new RootManager.Callback() {
                        @Override
                        public void done(boolean success, String message) {
                            if (success) {
                                scheduleNext(index, LAUNCH_SETTLE_MS);
                            } else {
                                finish(false, "Root 启动失败：" + message);
                            }
                        }
                    });
            return;
        }
        Log.i(TAG, "direct launch " + packageName
                + " root=" + RootManager.isGranted(service));
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        service.startActivity(launch);
        scheduleNext(index, LAUNCH_SETTLE_MS);
    }

    private boolean clickTextOrDescription(String target) {
        AccessibilityNodeInfo root = service.getRootInActiveWindow();
        if (root == null) {
            return false;
        }

        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        int visited = 0;
        while (!queue.isEmpty() && visited < MAX_NODES) {
            AccessibilityNodeInfo node = queue.removeFirst();
            visited++;
            String text = node.getText() == null ? "" : node.getText().toString();
            String description = node.getContentDescription() == null
                    ? "" : node.getContentDescription().toString();
            if (text.contains(target) || description.contains(target)) {
                if (performClick(node)) {
                    return true;
                }
                Rect bounds = new Rect();
                node.getBoundsInScreen(bounds);
                if (!bounds.isEmpty() && dispatchTapSync(bounds.centerX(), bounds.centerY())) {
                    return true;
                }
            }
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) {
                    queue.add(child);
                }
            }
        }
        return false;
    }

    private boolean performClick(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo current = node;
        for (int depth = 0; current != null && depth < 5; depth++) {
            if (current.isClickable()
                    && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }

    private boolean setFocusedText(String value) {
        AccessibilityNodeInfo root = service.getRootInActiveWindow();
        AccessibilityNodeInfo focused = root == null
                ? null
                : root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (focused == null) {
            return false;
        }
        Bundle arguments = new Bundle();
        arguments.putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                value);
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments);
    }

    private boolean dispatchTapSync(int x, int y) {
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0L, 60L))
                .build();
        return service.dispatchGesture(gesture, null, null);
    }

    private void dispatchTap(final int x, final int y, final int index) {
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0L, 60L))
                .build();
        boolean dispatched = service.dispatchGesture(gesture, gestureCallback(index), null);
        if (!dispatched) {
            finish(false, "点击手势未发送");
        }
    }

    private void dispatchSwipe(final int[] values, final int index) {
        Path path = new Path();
        path.moveTo(values[0], values[1]);
        path.lineTo(values[2], values[3]);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(
                        path, 0L, Math.max(80, values[4])))
                .build();
        boolean dispatched = service.dispatchGesture(gesture, gestureCallback(index), null);
        if (!dispatched) {
            finish(false, "滑动手势未发送");
        }
    }

    private AccessibilityService.GestureResultCallback gestureCallback(final int index) {
        return new AccessibilityService.GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription gestureDescription) {
                scheduleNext(index, DEFAULT_SETTLE_MS);
            }

            @Override
            public void onCancelled(GestureDescription gestureDescription) {
                finish(false, "手势被系统取消");
            }
        };
    }

    private void finish(boolean success, String message) {
        if (finished) {
            return;
        }
        finished = true;
        handler.removeCallbacksAndMessages(null);
        callback.finished(success, message);
    }

    private static String commandOf(String line) {
        int split = line.indexOf(' ');
        String command = split < 0 ? line : line.substring(0, split);
        return command.toLowerCase(Locale.US);
    }

    private static String argumentOf(String line) {
        int split = line.indexOf(' ');
        return split < 0 ? "" : line.substring(split + 1).trim();
    }

    private static int[] parseIntegers(String text, int count) {
        String[] parts = text.trim().split("\\s+");
        if (parts.length != count) {
            return null;
        }
        int[] result = new int[count];
        try {
            for (int i = 0; i < count; i++) {
                result[i] = Integer.parseInt(parts[i]);
            }
            return result;
        } catch (NumberFormatException error) {
            return null;
        }
    }
}
