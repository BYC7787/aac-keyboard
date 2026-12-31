package kr.aac.board;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;

final class Ui {
    static final int INK = 0xff192c47, BLUE = 0xff165bd2, WHITE = 0xffffffff;
    final Context context;

    Ui(Context context) { this.context = context; }

    int dp(int n) { return Math.round(n * context.getResources().getDisplayMetrics().density); }

    LinearLayout column() {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    TextView label(String text, int size, int color) {
        TextView t = new TextView(context);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    void surface(View v, int color) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(15));
        bg.setColor(color);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x352776ff), bg, null));
    }

    TextView button(String text, int color, int fill, Runnable action) {
        TextView b = label(text, 16, color);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(48));
        surface(b, fill);
        b.setFocusable(true);
        b.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(v, info);
                info.setClassName(Button.class.getName());
            }
        });
        b.setOnClickListener(v -> action.run());
        return b;
    }
}
