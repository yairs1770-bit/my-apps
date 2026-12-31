package il.shopsearch.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

final class Ui {
    static final int BLUE = 0xFF1A73E8, SEL = 0xFFD3E3FD, ON_SEL = 0xFF041E49, TEXT = 0xFF202124, TEXT2 = 0xFF5F6368,
        LINE = 0xFFDADCE0, NIGHT = 0xFF202124, GREEN = 0xFF188038, RED = 0xFFC5221F, WHITE = 0xFFFFFFFF;
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable shape(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(c, radius));
        return g;
    }

    static TextView text(Context c, String s, float size, int color, boolean strong) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        if (strong) t.setTypeface(MEDIUM);
        return t;
    }

    static TextView button(Context c, String s, boolean filled, View.OnClickListener l) {
        TextView t = text(c, s, 16, filled ? WHITE : BLUE, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, filled ? 54 : 48));
        t.setPadding(dp(c, 24), 0, dp(c, 24), 0);
        GradientDrawable g = shape(c, filled ? BLUE : WHITE, 27);
        if (!filled) g.setStroke(dp(c, 1), LINE);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(filled ? 0xFF0B57D0 : 0xFFE8F0FE), g, null));
        t.setOnClickListener(l);
        t.setAccessibilityDelegate(asButton());
        return t;
    }

    static View.AccessibilityDelegate asButton() {
        return new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(v, i);
                i.setClassName("android.widget.Button");
            }
        };
    }
}
