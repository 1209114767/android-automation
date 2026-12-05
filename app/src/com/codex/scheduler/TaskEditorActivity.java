package com.codex.localscheduler;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.util.Locale;

public final class TaskEditorActivity extends Activity {
    private Task task;
    private TaskRepository repository;
    private EditText nameField;
    private EditText actionField;
    private Button timeButton;
    private Switch enabledSwitch;
    private TextView errorText;
    private final TextView[] dayChips = new TextView[7];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Ui.color(this, R.color.canvas));
        getWindow().setNavigationBarColor(Ui.color(this, R.color.canvas));

        repository = new TaskRepository(this);
        String taskId = getIntent().getStringExtra("task_id");
        Task existing = repository.get(taskId);
        task = existing == null ? new Task() : existing.copy();
        setContentView(buildEditor(existing != null));
    }

    private View buildEditor(boolean editing) {
        LinearLayout page = Ui.column(this);
        page.setBackgroundColor(Ui.color(this, R.color.canvas));

        LinearLayout top = Ui.row(this);
        top.setPadding(Ui.dp(this, 12), Ui.dp(this, 10),
                Ui.dp(this, 20), Ui.dp(this, 10));

        ImageButton back = Ui.iconButton(
                this,
                R.drawable.ic_back,
                getString(R.string.back),
                Color.TRANSPARENT);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });
        top.addView(back, new LinearLayout.LayoutParams(
                Ui.dp(this, 48), Ui.dp(this, 48)));

        TextView title = Ui.title(
                this,
                getString(editing
                        ? R.string.editor_edit_title
                        : R.string.editor_new_title),
                24);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.setMargins(Ui.dp(this, 4), 0, 0, 0);
        title.setLayoutParams(titleParams);
        top.addView(title);

        if (editing) {
            ImageButton delete = Ui.iconButton(
                    this,
                    R.drawable.ic_delete,
                    getString(R.string.delete_icon),
                    Color.TRANSPARENT);
            delete.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    confirmDelete();
                }
            });
            top.addView(delete, new LinearLayout.LayoutParams(
                    Ui.dp(this, 48), Ui.dp(this, 48)));
        }
        page.addView(top);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        page.addView(scroll);

        LinearLayout form = Ui.column(this);
        form.setPadding(Ui.dp(this, 20), Ui.dp(this, 8),
                Ui.dp(this, 20), Ui.dp(this, 24));
        scroll.addView(form);

        form.addView(label(getString(R.string.field_name)));
        nameField = input();
        nameField.setHint(R.string.name_hint);
        nameField.setSingleLine(true);
        nameField.setText(task.name);
        Ui.margin(nameField, 0, 8, 0, 0);
        form.addView(nameField);

        form.addView(labelWithTopMargin(getString(R.string.field_time), 22));
        timeButton = Ui.secondaryButton(this, timeLabel());
        timeButton.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        timeButton.setCompoundDrawablesWithIntrinsicBounds(
                R.drawable.ic_clock, 0, 0, 0);
        timeButton.setCompoundDrawablePadding(Ui.dp(this, 10));
        timeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openTimePicker();
            }
        });
        Ui.margin(timeButton, 0, 8, 0, 0);
        form.addView(timeButton);

        form.addView(labelWithTopMargin(getString(R.string.field_repeat), 22));
        form.addView(dayPicker());

        TextView repeatHint = Ui.text(
                this,
                getString(R.string.repeat_once_hint),
                13,
                Ui.color(this, R.color.text_muted));
        Ui.margin(repeatHint, 0, 8, 0, 0);
        form.addView(repeatHint);

        LinearLayout enabledRow = Ui.row(this);
        Ui.margin(enabledRow, 0, 22, 0, 0);
        TextView enabledLabel = Ui.text(
                this,
                getString(R.string.enabled_label),
                16,
                Ui.color(this, R.color.text_primary));
        enabledLabel.setTypeface(Ui.displayTypeface());
        enabledLabel.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        enabledRow.addView(enabledLabel);
        enabledSwitch = new Switch(this);
        enabledSwitch.setChecked(task.enabled);
        enabledSwitch.setContentDescription(getString(R.string.enabled_label));
        enabledRow.addView(enabledSwitch);
        form.addView(enabledRow);

        form.addView(labelWithTopMargin(getString(R.string.field_actions), 22));
        actionField = input();
        actionField.setGravity(Gravity.TOP | Gravity.START);
        actionField.setHint(R.string.actions_hint);
        actionField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        actionField.setTypeface(Typeface.MONOSPACE);
        actionField.setMinLines(6);
        actionField.setMaxLines(12);
        actionField.setHorizontallyScrolling(false);
        actionField.setText(task.actions);
        Ui.margin(actionField, 0, 8, 0, 0);
        form.addView(actionField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 168)));

        errorText = Ui.text(
                this, "", 13, Ui.color(this, R.color.error));
        errorText.setVisibility(View.GONE);
        Ui.margin(errorText, 0, 10, 0, 0);
        form.addView(errorText);

        updateDayChips();

        LinearLayout footer = Ui.row(this);
        footer.setPadding(Ui.dp(this, 20), Ui.dp(this, 10),
                Ui.dp(this, 20), Ui.dp(this, 18));
        footer.setBackgroundColor(Ui.color(this, R.color.canvas));
        Button save = Ui.primaryButton(
                this, getString(R.string.save_task));
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                saveTask();
            }
        });
        footer.addView(save, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 50)));
        page.addView(footer);
        return page;
    }

    private TextView label(String text) {
        TextView label = Ui.text(
                this, text, 14, Ui.color(this, R.color.text_primary));
        label.setTypeface(Ui.displayTypeface());
        return label;
    }

    private TextView labelWithTopMargin(String text, int top) {
        TextView label = label(text);
        Ui.margin(label, 0, top, 0, 0);
        return label;
    }

    private EditText input() {
        EditText input = new EditText(this);
        input.setTextSize(16);
        input.setTextColor(Ui.color(this, R.color.text_primary));
        input.setHintTextColor(Ui.color(this, R.color.text_muted));
        input.setPadding(Ui.dp(this, 14), Ui.dp(this, 12),
                Ui.dp(this, 14), Ui.dp(this, 12));
        input.setMinHeight(Ui.dp(this, 52));
        input.setBackground(Ui.rounded(
                Ui.color(this, R.color.surface),
                8,
                Ui.color(this, R.color.border),
                this));
        return input;
    }

    private View dayPicker() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        Ui.margin(scroll, 0, 8, 0, 0);

        LinearLayout days = Ui.row(this);
        String[] labels = {
                getString(R.string.monday),
                getString(R.string.tuesday),
                getString(R.string.wednesday),
                getString(R.string.thursday),
                getString(R.string.friday),
                getString(R.string.saturday),
                getString(R.string.sunday)
        };
        for (int i = 0; i < dayChips.length; i++) {
            final int index = i;
            TextView chip = Ui.text(
                    this,
                    labels[i],
                    14,
                    Ui.color(this, R.color.text_secondary));
            chip.setTypeface(Ui.displayTypeface());
            chip.setGravity(Gravity.CENTER);
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setContentDescription("周" + labels[i]);
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
            params.setMargins(0, 0, Ui.dp(this, 8), 0);
            chip.setLayoutParams(params);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    task.dayMask ^= 1 << index;
                    updateDayChips();
                }
            });
            dayChips[i] = chip;
            days.addView(chip);
        }
        scroll.addView(days);
        return scroll;
    }

    private void updateDayChips() {
        for (int i = 0; i < dayChips.length; i++) {
            boolean selected = (task.dayMask & (1 << i)) != 0;
            TextView chip = dayChips[i];
            chip.setTextColor(Ui.color(
                    this,
                    selected ? R.color.white : R.color.text_secondary));
            chip.setBackground(Ui.ripple(
                    this,
                    Ui.rounded(
                            Ui.color(this, selected
                                    ? R.color.primary
                                    : R.color.surface),
                            22,
                            Ui.color(this, selected
                                    ? R.color.primary
                                    : R.color.border),
                            this),
                    Ui.color(this, R.color.primary_soft)));
        }
    }

    private String timeLabel() {
        return String.format(
                Locale.CHINA,
                "%02d:%02d",
                task.timeMinutes / 60,
                task.timeMinutes % 60);
    }

    private void openTimePicker() {
        new TimePickerDialog(
                this,
                new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker picker, int hour, int minute) {
                        task.timeMinutes = hour * 60 + minute;
                        timeButton.setText(timeLabel());
                    }
                },
                task.timeMinutes / 60,
                task.timeMinutes % 60,
                true).show();
    }

    private void saveTask() {
        String name = nameField.getText().toString().trim();
        String actions = actionField.getText().toString().trim();
        if (name.isEmpty()) {
            showError(getString(R.string.missing_name));
            nameField.requestFocus();
            return;
        }
        if (actions.isEmpty()) {
            showError(getString(R.string.missing_actions));
            actionField.requestFocus();
            return;
        }

        task.name = name;
        task.actions = actions;
        task.enabled = enabledSwitch.isChecked();
        task.nextTrigger = 0L;
        repository.upsert(task);
        if (task.enabled) {
            ScheduleManager.schedule(this, task, repository);
        } else {
            ScheduleManager.cancel(this, task.id);
        }
        Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_confirm_title)
                .setMessage(R.string.delete_confirm_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        ScheduleManager.cancel(TaskEditorActivity.this, task.id);
                        repository.delete(task.id);
                        Toast.makeText(
                                TaskEditorActivity.this,
                                R.string.deleted,
                                Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .show();
    }
}
