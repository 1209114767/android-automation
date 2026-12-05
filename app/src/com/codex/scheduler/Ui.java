package com.codex.localscheduler;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    private Ui() {
    }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static int color(Context context, int id) {
        return context.getColor(id);
    }

    static Typeface displayTypeface() {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    static TextView text(Context context, String value, float size, int color) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setLineSpacing(0f, 1.2f);
        return view;
    }

    static TextView title(Context context, String value, float size) {
        TextView view = text(context, value, size, color(context, R.color.text_primary));
        view.setTypeface(displayTypeface());
        view.setLetterSpacing(0f);
        return view;
    }

    static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return layout;
    }

    static LinearLayout row(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        layout.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return layout;
    }

    static GradientDrawable rounded(int fill, int radiusDp, int stroke, Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(context, radiusDp));
        if (stroke != Color.TRANSPARENT) {
            drawable.setStroke(dp(context, 1), stroke);
        }
        return drawable;
    }

    static Drawable ripple(Context context, Drawable content, int color) {
        return new RippleDrawable(
                ColorStateList.valueOf(color),
                content,
                null);
    }

    static Button primaryButton(Context context, String label) {
        Button button = new Button(context);
        button.setText(label);
        button.setTextSize(15);
        button.setAllCaps(false);
        button.setTypeface(displayTypeface());
        button.setTextColor(color(context, R.color.white));
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(context, 48));
        button.setPadding(dp(context, 18), dp(context, 10),
                dp(context, 18), dp(context, 10));
        button.setBackground(ripple(
                context,
                rounded(color(context, R.color.primary), 8,
                        Color.TRANSPARENT, context),
                color(context, R.color.primary_soft)));
        return button;
    }

    static Button secondaryButton(Context context, String label) {
        Button button = primaryButton(context, label);
        button.setTextColor(color(context, R.color.primary));
        button.setBackground(ripple(
                context,
                rounded(color(context, R.color.surface), 8,
                        color(context, R.color.border), context),
                color(context, R.color.primary_soft)));
        return button;
    }

    static Button textButton(Context context, String label, int textColor) {
        Button button = new Button(context);
        button.setText(label);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTypeface(displayTypeface());
        button.setTextColor(textColor);
        button.setMinHeight(dp(context, 44));
        button.setMinWidth(dp(context, 44));
        button.setPadding(dp(context, 12), dp(context, 8),
                dp(context, 12), dp(context, 8));
        button.setBackground(ripple(
                context,
                rounded(Color.TRANSPARENT, 8, Color.TRANSPARENT, context),
                color(context, R.color.primary_soft)));
        return button;
    }

    static ImageButton iconButton(
            Context context,
            int drawableId,
            String description,
            int backgroundFill) {
        ImageButton button = new ImageButton(context);
        button.setImageResource(drawableId);
        button.setContentDescription(description);
        button.setPadding(dp(context, 12), dp(context, 12),
                dp(context, 12), dp(context, 12));
        Drawable background = backgroundFill == Color.TRANSPARENT
                ? rounded(Color.TRANSPARENT, 8, Color.TRANSPARENT, context)
                : rounded(backgroundFill, 8, Color.TRANSPARENT, context);
        button.setBackground(ripple(context, background,
                color(context, R.color.primary_soft)));
        button.setMinimumWidth(dp(context, 44));
        button.setMinimumHeight(dp(context, 44));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            button.setTooltipText(description);
        }
        return button;
    }

    static View divider(Context context) {
        View divider = new View(context);
        divider.setBackgroundColor(color(context, R.color.border));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 1));
        divider.setLayoutParams(params);
        return divider;
    }

    static void margin(View view, int left, int top, int right, int bottom) {
        ViewGroup.LayoutParams raw = view.getLayoutParams();
        if (!(raw instanceof ViewGroup.MarginLayoutParams)) {
            return;
        }
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) raw;
        Context context = view.getContext();
        params.setMargins(dp(context, left), dp(context, top),
                dp(context, right), dp(context, bottom));
        view.setLayoutParams(params);
    }
}
