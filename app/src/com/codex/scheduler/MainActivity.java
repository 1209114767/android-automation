package com.codex.localscheduler;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private TaskRepository repository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Ui.color(this, R.color.canvas));
        getWindow().setNavigationBarColor(Ui.color(this, R.color.canvas));
        repository = new TaskRepository(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ScheduleManager.rescheduleAll(this);
        setContentView(buildScreen());
    }

    private View buildScreen() {
        LinearLayout page = Ui.column(this);
        page.setBackgroundColor(Ui.color(this, R.color.canvas));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout content = Ui.column(this);
        content.setPadding(Ui.dp(this, 20), Ui.dp(this, 22),
                Ui.dp(this, 20), Ui.dp(this, 28));
        scroll.addView(content);
        page.addView(scroll);

        content.addView(header());

        LinearLayout readiness = readinessPanel();
        Ui.margin(readiness, 0, 24, 0, 0);
        content.addView(readiness);

        LinearLayout sectionHeader = Ui.row(this);
        sectionHeader.setGravity(Gravity.CENTER_VERTICAL);
        Ui.margin(sectionHeader, 0, 28, 0, 0);

        TextView sectionTitle = Ui.title(
                this, getString(R.string.task_section), 20);
        sectionTitle.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sectionHeader.addView(sectionTitle);

        List<Task> tasks = repository.getAll();
        TextView count = Ui.text(
                this,
                getString(R.string.task_count, tasks.size()),
                13,
                Ui.color(this, R.color.text_muted));
        sectionHeader.addView(count);
        content.addView(sectionHeader);

        if (tasks.isEmpty()) {
            content.addView(emptyState());
        } else {
            LinearLayout list = Ui.column(this);
            Ui.margin(list, 0, 12, 0, 0);
            for (int i = 0; i < tasks.size(); i++) {
                View taskView = taskRow(tasks.get(i));
                if (i > 0) {
                    Ui.margin(taskView, 0, 10, 0, 0);
                }
                list.addView(taskView);
            }
            content.addView(list);
        }

        return page;
    }

    private View header() {
        LinearLayout header = Ui.row(this);
        header.setGravity(Gravity.TOP);

        LinearLayout copy = Ui.column(this);
        copy.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = Ui.title(this, getString(R.string.home_title), 30);
        copy.addView(title);

        TextView subtitle = Ui.text(
                this,
                getString(R.string.home_subtitle),
                15,
                Ui.color(this, R.color.text_secondary));
        Ui.margin(subtitle, 0, 6, 0, 0);
        copy.addView(subtitle);
        header.addView(copy);

        android.widget.ImageButton settings = Ui.iconButton(
                this,
                R.drawable.ic_settings,
                getString(R.string.background_settings),
                Ui.color(this, R.color.surface));
        settings.setLayoutParams(new LinearLayout.LayoutParams(
                Ui.dp(this, 48), Ui.dp(this, 48)));
        settings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openBatterySettings();
            }
        });
        Button add = Ui.primaryButton(
                this, getString(R.string.new_task));
        add.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_add, 0, 0, 0);
        add.setCompoundDrawablePadding(Ui.dp(this, 6));
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48));
        addParams.setMargins(Ui.dp(this, 8), 0, 0, 0);
        add.setLayoutParams(addParams);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openEditor(null);
            }
        });

        LinearLayout actions = Ui.column(this);
        actions.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        actions.setGravity(Gravity.END);
        actions.addView(settings);
        Ui.margin(settings, 0, 0, 0, 6);
        actions.addView(add);
        header.addView(actions);
        return header;
    }

    private LinearLayout readinessPanel() {
        LinearLayout panel = Ui.column(this);
        panel.setPadding(Ui.dp(this, 16), Ui.dp(this, 14),
                Ui.dp(this, 16), Ui.dp(this, 14));
        panel.setBackground(Ui.rounded(
                Ui.color(this, R.color.surface),
                8,
                Ui.color(this, R.color.border),
                this));
        addReadinessRow(
                panel,
                isAccessibilityEnabled(),
                getString(isAccessibilityEnabled()
                        ? R.string.accessibility_ready
                        : R.string.accessibility_off),
                getString(R.string.accessibility_action),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                    }
                });

        panel.addView(Ui.divider(this));

        addReadinessRow(
                panel,
                ScheduleManager.canScheduleExact(this),
                getString(ScheduleManager.canScheduleExact(this)
                        ? R.string.exact_ready
                        : R.string.exact_off),
                getString(R.string.exact_action),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openExactAlarmSettings();
                    }
                });

        panel.addView(Ui.divider(this));

        addReadinessRow(
                panel,
                RootManager.isGranted(this),
                getString(RootManager.isGranted(this)
                        ? R.string.root_ready
                        : R.string.root_off),
                getString(R.string.root_action),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        requestRoot();
                    }
                });
        return panel;
    }

    private void addReadinessRow(
            LinearLayout panel,
            boolean ready,
            String label,
            String actionLabel,
            View.OnClickListener action) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

        View dot = new View(this);
        int dotColor = Ui.color(
                this, ready ? R.color.success : R.color.warning);
        dot.setBackground(Ui.rounded(dotColor, 20, Color.TRANSPARENT, this));
        LinearLayout.LayoutParams dotParams =
                new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8));
        dotParams.setMargins(0, 0, Ui.dp(this, 10), 0);
        dot.setLayoutParams(dotParams);
        row.addView(dot);

        TextView text = Ui.text(
                this, label, 14, Ui.color(this, R.color.text_secondary));
        text.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(text);

        if (!ready) {
            Button actionButton = Ui.textButton(
                    this, actionLabel, Ui.color(this, R.color.primary));
            actionButton.setOnClickListener(action);
            row.addView(actionButton);
        }
        panel.addView(row);
    }

    private View emptyState() {
        LinearLayout empty = Ui.column(this);
        empty.setGravity(Gravity.CENTER_HORIZONTAL);
        empty.setPadding(Ui.dp(this, 24), Ui.dp(this, 44),
                Ui.dp(this, 24), Ui.dp(this, 44));
        Ui.margin(empty, 0, 12, 0, 0);
        empty.setBackground(Ui.rounded(
                Ui.color(this, R.color.surface_soft),
                8,
                Color.TRANSPARENT,
                this));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_clock);
        icon.setContentDescription(null);
        empty.addView(icon, new LinearLayout.LayoutParams(
                Ui.dp(this, 40), Ui.dp(this, 40)));

        TextView title = Ui.title(this, getString(R.string.empty_title), 20);
        title.setGravity(Gravity.CENTER);
        Ui.margin(title, 0, 14, 0, 0);
        empty.addView(title);

        TextView body = Ui.text(
                this,
                getString(R.string.empty_body),
                15,
                Ui.color(this, R.color.text_secondary));
        body.setGravity(Gravity.CENTER);
        body.setMaxWidth(Ui.dp(this, 320));
        Ui.margin(body, 0, 8, 0, 0);
        empty.addView(body);

        Button create = Ui.secondaryButton(
                this, getString(R.string.empty_action));
        Ui.margin(create, 0, 20, 0, 0);
        create.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openEditor(null);
            }
        });
        empty.addView(create);
        return empty;
    }

    private View taskRow(final Task task) {
        LinearLayout shell = Ui.row(this);
        shell.setGravity(Gravity.CENTER_VERTICAL);
        shell.setPadding(Ui.dp(this, 16), Ui.dp(this, 15),
                Ui.dp(this, 12), Ui.dp(this, 15));
        shell.setMinimumHeight(Ui.dp(this, 104));
        shell.setFocusable(true);
        shell.setClickable(true);
        shell.setContentDescription(task.name + "，点击编辑");
        shell.setBackground(Ui.ripple(
                this,
                Ui.rounded(
                        Ui.color(this, R.color.surface),
                        8,
                        Ui.color(this, R.color.border),
                        this),
                Ui.color(this, R.color.primary_soft)));
        shell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openEditor(task.id);
            }
        });

        TextView time = Ui.title(
                this,
                String.format(Locale.CHINA, "%02d:%02d",
                        task.timeMinutes / 60, task.timeMinutes % 60),
                24);
        time.setMinWidth(Ui.dp(this, 82));
        time.setGravity(Gravity.CENTER_VERTICAL);
        shell.addView(time);

        LinearLayout info = Ui.column(this);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        infoParams.setMargins(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        info.setLayoutParams(infoParams);

        TextView name = Ui.title(this, task.name, 17);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.addView(name);

        String schedule = scheduleSummary(task);
        TextView recurrence = Ui.text(
                this, schedule, 13, Ui.color(this, R.color.text_muted));
        Ui.margin(recurrence, 0, 4, 0, 0);
        info.addView(recurrence);

        TextView next = Ui.text(
                this,
                nextRunLabel(task),
                12,
                Ui.color(this, R.color.text_secondary));
        Ui.margin(next, 0, 5, 0, 0);
        info.addView(next);
        shell.addView(info);

        TextView badge = Ui.text(
                this,
                getString(task.enabled ? R.string.enabled : R.string.disabled),
                12,
                Ui.color(this, task.enabled ? R.color.success : R.color.text_muted));
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(Ui.dp(this, 9), Ui.dp(this, 5),
                Ui.dp(this, 9), Ui.dp(this, 5));
        int badgeBackground = task.enabled
                ? R.color.primary_soft : R.color.surface_soft;
        badge.setBackground(Ui.rounded(
                Ui.color(this, badgeBackground),
                20,
                Color.TRANSPARENT,
                this));
        shell.addView(badge);
        return shell;
    }

    private String scheduleSummary(Task task) {
        if (task.dayMask == 127) {
            return getString(R.string.every_day);
        }
        if (task.dayMask == 0) {
            return getString(R.string.once);
        }
        String[] days = {
                getString(R.string.monday),
                getString(R.string.tuesday),
                getString(R.string.wednesday),
                getString(R.string.thursday),
                getString(R.string.friday),
                getString(R.string.saturday),
                getString(R.string.sunday)
        };
        StringBuilder builder = new StringBuilder("周");
        for (int i = 0; i < days.length; i++) {
            if ((task.dayMask & (1 << i)) != 0) {
                builder.append(days[i]);
            }
        }
        return builder.toString();
    }

    private String nextRunLabel(Task task) {
        if (!task.enabled || task.nextTrigger <= 0L) {
            return getString(R.string.no_next_run);
        }
        String value = new SimpleDateFormat(
                "MM月dd日 HH:mm", Locale.CHINA)
                .format(new Date(task.nextTrigger));
        return getString(R.string.next_run, value);
    }

    private boolean isAccessibilityEnabled() {
        AccessibilityManager manager =
                (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        if (manager == null) {
            return false;
        }
        List<AccessibilityServiceInfo> services =
                manager.getEnabledAccessibilityServiceList(
                        AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
        for (AccessibilityServiceInfo service : services) {
            ResolveInfo resolve = service.getResolveInfo();
            if (resolve == null || resolve.serviceInfo == null) {
                continue;
            }
            ComponentName component = new ComponentName(
                    resolve.serviceInfo.packageName,
                    resolve.serviceInfo.name);
            if (getPackageName().equals(component.getPackageName())
                    && component.getClassName().endsWith(".AutomationService")) {
                return true;
            }
        }
        return false;
    }

    private void openEditor(String taskId) {
        Intent intent = new Intent(this, TaskEditorActivity.class);
        if (taskId != null) {
            intent.putExtra("task_id", taskId);
        }
        startActivity(intent);
    }

    private void openExactAlarmSettings() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            Intent intent = new Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + getPackageName()));
            try {
                startActivity(intent);
            } catch (ActivityNotFoundException error) {
                startActivity(new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
        }
    }

    private void openBatterySettings() {
        try {
            startActivity(new Intent(
                    Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        } catch (ActivityNotFoundException error) {
            startActivity(new Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        }
    }

    private void requestRoot() {
        Toast.makeText(
                this,
                R.string.root_confirm,
                Toast.LENGTH_LONG).show();
        RootManager.request(this, new RootManager.Callback() {
            @Override
            public void done(boolean granted, String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(
                        MainActivity.this,
                        message,
                        granted ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
                onResume();
            }
        });
    }
}
