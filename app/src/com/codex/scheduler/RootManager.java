package com.codex.localscheduler;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

final class RootManager {
    private static final String TAG = "RootManager";
    interface Callback {
        void done(boolean granted, String message);
    }

    static final class Result {
        final boolean success;
        final int exitCode;
        final String message;

        Result(boolean success, int exitCode, String message) {
            this.success = success;
            this.exitCode = exitCode;
            this.message = message == null ? "" : message;
        }
    }

    private static final String PREFS = "root_state";
    private static final String KEY_GRANTED = "granted";
    private static final String[] SU_CANDIDATES = {
            "/product/bin/su",
            "/system/bin/su",
            "/sbin/su",
            "su"
    };
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private RootManager() {
    }

    static boolean isGranted(Context context) {
        return preferences(context).getBoolean(KEY_GRANTED, false);
    }

    static void request(Context context, Callback callback) {
        execute(context, "id", 20, new Callback() {
            @Override
            public void done(boolean granted, String message) {
                setGranted(context, granted);
                callback.done(granted, message);
            }
        });
    }

    static void executeRoot(
            Context context,
            String command,
            int timeoutSeconds,
            Callback callback) {
        if (!isGranted(context)) {
            callback.done(false, "Root 未授权");
            return;
        }
        execute(context, command, timeoutSeconds, new Callback() {
            @Override
            public void done(boolean success, String message) {
                if (!success && message.contains("权限")) {
                    setGranted(context, false);
                }
                callback.done(success, message);
            }
        });
    }

    private static void execute(
            Context context,
            String command,
            int timeoutSeconds,
            Callback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                Result result = executeBlocking(command, timeoutSeconds);
                boolean success = result.success;
                if ("id".equals(command.trim())) {
                    success = success && result.message.contains("uid=0")
                            && result.message.contains("gid=0");
                }
                final boolean finalSuccess = success;
                final String userMessage;
                if (success) {
                    userMessage = "Root 已授权";
                } else if (result.message.contains("超时")) {
                    userMessage = "Root 授权超时";
                } else if (result.message.contains("Permission denied")
                        || result.message.contains("权限")) {
                    userMessage = "Root 权限被拒绝";
                } else {
                    userMessage = "Root 不可用";
                }
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        Log.i(TAG, "result success=" + finalSuccess
                                + " exit=" + result.exitCode);
                        callback.done(finalSuccess, userMessage);
                    }
                });
            }
        });
    }

    private static Result executeBlocking(String command, int timeoutSeconds) {
        Exception lastError = null;
        for (String su : SU_CANDIDATES) {
            Process process = null;
            try {
                process = new ProcessBuilder(su, "-c", command)
                        .redirectErrorStream(true)
                        .start();
                final Process active = process;
                final ByteArrayOutputStream output = new ByteArrayOutputStream();
                Thread reader = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        drain(active.getInputStream(), output);
                    }
                });
                reader.start();

                boolean finished = process.waitFor(
                        Math.max(1, timeoutSeconds), TimeUnit.SECONDS);
                if (!finished) {
                    process.destroyForcibly();
                    reader.join(1000L);
                    return new Result(false, -1, "Root 命令超时");
                }
                reader.join(1000L);
                int exit = process.exitValue();
                String text = output.toString("UTF-8");
                return new Result(exit == 0, exit, text);
            } catch (Exception error) {
                lastError = error;
            } finally {
                if (process != null) {
                    process.destroy();
                }
            }
        }
        return new Result(false, -1,
                lastError == null ? "su not found" : lastError.getMessage());
    }

    private static void drain(InputStream input, ByteArrayOutputStream output) {
        byte[] buffer = new byte[1024];
        try {
            int count;
            while ((count = input.read(buffer)) >= 0) {
                if (output.size() < 16384) {
                    output.write(buffer, 0, Math.min(
                            count, 16384 - output.size()));
                }
            }
        } catch (Exception ignored) {
            // The result is reported by the process exit status.
        }
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static void setGranted(Context context, boolean granted) {
        preferences(context).edit().putBoolean(KEY_GRANTED, granted).commit();
    }
}
