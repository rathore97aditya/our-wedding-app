package app.ourwedding;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The handful of building blocks every screen uses, so they all look alike. */
final class Ui {
    static final int BG = 0xFFFBF6EE, CARD = 0xFFFFFFFF, MAROON = 0xFF7A1E33, MARIGOLD = 0xFFB9761A,
            TEXT = 0xFF2F1A1F, MUTED = 0xFF75635F, LINE = 0xFFEADFD0, TINT = 0xFFF6E7E9,
            GREEN = 0xFF2E7D4F, RED = 0xFFB3261E, CREAM = 0xFFF6E9D7, GOLD = 0xFFEBCB8B;

    final Activity activity;
    private final float density;

    Ui(Activity activity) {
        this.activity = activity;
        density = activity.getResources().getDisplayMetrics().density;
    }

    int dp(int v) {
        return Math.round(v * density);
    }

    static LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
    }

    LinearLayout.LayoutParams spaced(int top) {
        LinearLayout.LayoutParams p = match();
        p.topMargin = dp(top);
        return p;
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(activity);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(activity);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    TextView text(String s, int sp, int color) {
        TextView t = new TextView(activity);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.08f);
        return t;
    }

    TextView bold(String s, int sp, int color) {
        TextView t = text(s, sp, color);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    TextView serif(String s, int sp, int color) {
        TextView t = text(s, sp, color);
        t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        return t;
    }

    GradientDrawable shape(int fill, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private void press(View v, GradientDrawable back, View.OnClickListener click) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000), back, null));
        v.setClickable(true);
        v.setFocusable(true);
        v.setOnClickListener(click);
    }

    /** A white rounded panel; tappable when a listener is given. */
    LinearLayout card(View.OnClickListener click) {
        LinearLayout l = column();
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable back = shape(CARD, 14, LINE);
        if (click == null) l.setBackground(back);
        else press(l, back, click);
        return l;
    }

    TextView button(String label, boolean filled, View.OnClickListener click) {
        TextView t = bold(label, 14, filled ? 0xFFFFFFFF : MAROON);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(10), dp(16), dp(10));
        t.setMinHeight(dp(44));
        press(t, shape(filled ? MAROON : CARD, 22, filled ? 0 : MAROON), click);
        return t;
    }

    TextView chip(String label, boolean on, View.OnClickListener click) {
        TextView t = text(label, 13, on ? 0xFFFFFFFF : TEXT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(13), dp(7), dp(13), dp(7));
        t.setMinHeight(dp(36));
        press(t, shape(on ? MAROON : CARD, 18, on ? 0 : LINE), click);
        return t;
    }

    /** A thin bar: how much of a budget is used. */
    View bar(long used, long of) {
        LinearLayout track = row();
        track.setBackground(shape(LINE, 4, 0));
        float share = of <= 0 ? (used > 0 ? 1 : 0) : Math.min(1f, used / (float) of);
        View fill = new View(activity);
        fill.setBackground(shape(used > of && of > 0 ? RED : MARIGOLD, 4, 0));
        track.addView(fill, new LinearLayout.LayoutParams(0, dp(7), share));
        track.addView(new View(activity), new LinearLayout.LayoutParams(0, dp(7), 1 - share));
        return track;
    }
}
