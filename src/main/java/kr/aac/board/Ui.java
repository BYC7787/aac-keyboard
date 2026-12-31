package kr.aac.board;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;

final class Ui {
    static final int INK = 0xff191f28, BLUE = 0xff1664d9, WHITE = 0xffffffff;
    static final int MIST = 0xfff2f4f7, TINT = 0xffe9f2ff, MUTED = 0xff536276;
    final Context context;

    void icon(TextView label, boolean tiles) {
        android.graphics.drawable.Drawable icon = new android.graphics.drawable.Drawable() {
            final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(android.graphics.Canvas c) {
                int saved = c.save();
                float unit = getBounds().width()/24f;
                c.scale(unit,unit);
                paint.setColor(BLUE);
                if (tiles) {
                    for (int x : new int[]{2,13}) for (int y : new int[]{2,13}) {
                        paint.setAlpha(x==y ? 255 : 155);
                        c.drawRoundRect(x,y,x+9,y+9,2.5f,2.5f,paint);
                    }
                } else {
                    paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                    paint.setStrokeWidth(2);
                    c.drawLine(3,21,21,21,paint);
                    c.rotate(-45,12,10);
                    c.drawRoundRect(4,7,18,13,1,1,paint);
                    c.drawRoundRect(19,7,22,13,1,1,paint);
                    android.graphics.Path tip = new android.graphics.Path();
                    tip.moveTo(0,10);
                    tip.lineTo(3,7);
                    tip.lineTo(3,13);
                    tip.close();
                    c.drawPath(tip,paint);
                }
                c.restoreToCount(saved);
            }
            @Override public void setAlpha(int value) { paint.setAlpha(value); }
            @Override public void setColorFilter(android.graphics.ColorFilter f) { paint.setColorFilter(f); }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
        icon.setBounds(0,0,dp(20),dp(20));
        label.setCompoundDrawablesRelative(icon,null,null,null);
        label.setCompoundDrawablePadding(dp(7));
    }

    TextView sectionTitle(String text, boolean tiles) {
        TextView title = label(text,19,INK);
        icon(title,tiles);
        return title;
    }

    void gap(LinearLayout parent, int height) {
        parent.addView(new Space(context),-1,dp(height));
    }

    LinearLayout section(LinearLayout page) {
        gap(page,12);
        LinearLayout box = column();
        int p = dp(18);
        box.setPadding(p,p,p,p);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(22));
        bg.setColor(WHITE);
        box.setBackground(bg);
        page.addView(box,-1,-2);
        return box;
    }

    TextView note(String text) {
        TextView v = label(text,14,MUTED);
        v.setTypeface(Typeface.DEFAULT);
        v.setPadding(0,dp(6),0,dp(14));
        return v;
    }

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
