package com.codex.localscheduler;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.os.PowerManager;
import android.view.accessibility.AccessibilityEvent;

public final class AutomationService extends AccessibilityService {
    private static volatile AutomationService instance;

    private PowerManager.WakeLock wakeLock;

    public static boolean isConnected() {
        return instance != null;
    }

    public static boolean runTask(Task task) {
        AutomationService service = instance;
        if (service == null) {
            return false;
        }
        service.execute(task);
        return true;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onDestroy() {
        if (instance == this) {
            instance = null;
        }
        releaseWakeLock();
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // The service is event-driven by the scheduler, not by global event hooks.
    }

    @Override
    public void onInterrupt() {
        // No continuous feedback stream is maintained.
    }

    private void execute(Task task) {
        final Context appContext = getApplicationContext();
        final TaskRepository repository = new TaskRepository(appContext);
        acquireWakeLock();
        repository.updateRunStatus(task.id, "正在执行", System.currentTimeMillis());

        ActionRunner runner = new ActionRunner(this, task.actions,
                new ActionRunner.Callback() {
                    @Override
                    public void finished(boolean success, String message) {
                        repository.updateRunStatus(
                                task.id,
                                message,
                                System.currentTimeMillis());
                        releaseWakeLock();
                    }
                });
        runner.start();
    }

    @SuppressWarnings("deprecation")
    private void acquireWakeLock() {
        PowerManager manager =
                (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (manager == null) {
            return;
        }
        if (wakeLock == null) {
            wakeLock = manager.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                            | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "定时执行::Automation");
            wakeLock.setReferenceCounted(false);
        }
        wakeLock.acquire(5L * 60L * 1000L);
    }

    private void releaseWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
    }
}
