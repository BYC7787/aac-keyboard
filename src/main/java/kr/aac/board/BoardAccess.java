package kr.aac.board;

import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import static android.view.KeyEvent.*;
import static kr.aac.board.Ui.*;

/** Logical focus stays in the IME. The editor retains its actual text focus. */
final class BoardAccess {
    private final Ui ui;
    private final SharedPreferences prefs;
    private final ArrayList<ArrayList<TextView>> lines=new ArrayList<>();
    private TextView focus, hover;
    private int first;
    private boolean armed;
    private final Rect latch=new Rect();
    private final int[] origin=new int[2];
    private long entered;
    private int wait;
    private Ring ring;

    BoardAccess(Ui ui,SharedPreferences prefs) {
        this.ui=ui;
        this.prefs=prefs;
    }

    void reset() {
        clearFocus();
        cancelHover();
        lines.clear();
    }

    void end() {
        armed=false;
        reset();
    }

    void bind(LinearLayout pins, LinearLayout bar, LinearLayout grid) {
        row(pins,false);
        row(bar,true);
        first=lines.size();
        for (int i=0;i<grid.getChildCount();i++) row((LinearLayout)grid.getChildAt(i),false);
        if (armed && first<lines.size()) mark(lines.get(first).get(0));
    }

    private void row(LinearLayout row,boolean control) {
        ArrayList<TextView> line=new ArrayList<>();
        for (int i=0;i<row.getChildCount();i++) {
            View child=row.getChildAt(i);
            if (!(child instanceof TextView) || !child.isClickable()) continue;
            TextView key=(TextView)child;
            line.add(key);
            // Never trigger erase or the keyboard picker just by passing over it.
            boolean canWait=!control || (i<row.getChildCount()-2);
            key.setOnHoverListener((v,e)->pointer(key,e,canWait));
        }
        if (!line.isEmpty()) lines.add(line);
    }

    void contact() {
        armed=false;
        clearFocus();
        cancelHover();
    }

    private void clearFocus() {
        if (focus!=null) {
            focus.setForeground(null);
            focus.setSelected(false);
            focus=null;
        }
    }

    private void mark(TextView key) {
        clearFocus();
        focus=key;
        key.setSelected(true);
        key.setForeground(new ScanController.Marker(ui.dp(1)));
        key.requestRectangleOnScreen(new Rect(0,0,key.getWidth(),key.getHeight()),true);
    }

    private int center(View v) {
        v.getLocationOnScreen(origin);
        return origin[0]+v.getWidth()/2;
    }

    boolean handles(int code) {
        if (first>=lines.size()) return false;
        if (code>=KEYCODE_DPAD_UP && code<=KEYCODE_DPAD_RIGHT) return true;
        return armed && focus!=null && (code==KEYCODE_DPAD_CENTER || code==KEYCODE_ENTER
                || code==KEYCODE_NUMPAD_ENTER || code==KEYCODE_SPACE || code==KEYCODE_BUTTON_A);
    }

    void key(int code) {
        cancelHover();
        if (focus==null) {
            armed=true;
            mark(lines.get(first).get(0));
            return;
        }
        if (code<KEYCODE_DPAD_UP || code>KEYCODE_DPAD_RIGHT) {
            focus.performClick();
            return;
        }
        int y=0;
        while (y<lines.size() && !lines.get(y).contains(focus)) y++;
        if (y>=lines.size()) return;
        ArrayList<TextView> line=lines.get(y);
        if (code==KEYCODE_DPAD_LEFT || code==KEYCODE_DPAD_RIGHT) {
            int x=line.indexOf(focus)+(code==KEYCODE_DPAD_LEFT ? -1 : 1);
            if (x>=0 && x<line.size()) mark(line.get(x));
            return;
        }
        y+=code==KEYCODE_DPAD_UP ? -1 : 1;
        if (y<0 || y>=lines.size()) return;
        int x=center(focus), best=Integer.MAX_VALUE;
        TextView nearest=null;
        for (TextView v:lines.get(y)) {
            int distance=Math.abs(center(v)-x);
            if (distance<best) { nearest=v; best=distance; }
        }
        mark(nearest);
    }

    private boolean pointer(TextView key,MotionEvent e,boolean canWait) {
        if (!e.isFromSource(InputDevice.SOURCE_MOUSE) || e.getButtonState()!=0) return false;
        int x=(int)e.getRawX(), y=(int)e.getRawY();
        if (!latch.contains(x,y)) latch.setEmpty();
        int action=e.getActionMasked();
        if (action==MotionEvent.ACTION_HOVER_EXIT || action==MotionEvent.ACTION_CANCEL) {
            if (hover==key) cancelHover();
            return false;
        }
        if (action!=MotionEvent.ACTION_HOVER_ENTER && action!=MotionEvent.ACTION_HOVER_MOVE) return false;
        if (hover==key) return false;
        contact();
        if (!canWait || !latch.isEmpty()) return false;
        wait=prefs.getInt("dwell",0);
        if (wait==0 || Settings.Secure.getInt(ui.context.getContentResolver(),
                "accessibility_autoclick_enabled",0)!=0) return false;
        hover=key;
        ring=new Ring(ui.dp(1));
        key.setForeground(ring);
        entered=SystemClock.uptimeMillis();
        key.postOnAnimation(progress);
        return false;
    }

    void cancelHover() {
        if (hover==null) return;
        hover.removeCallbacks(progress);
        hover.setForeground(null);
        hover=null;
    }

    private final Runnable progress=new Runnable() {
        @Override public void run() {
            TextView key=hover;
            if (key==null) return;
            if (!key.isShown() || !key.isAttachedToWindow()) { cancelHover(); return; }
            if (Settings.Secure.getInt(ui.context.getContentResolver(),"accessibility_autoclick_enabled",0)!=0) {
                cancelHover();
                return;
            }
            ring.fraction=Math.min(1f,(SystemClock.uptimeMillis()-entered)/(float)wait);
            ring.invalidateSelf();
            if (ring.fraction<1) { key.postOnAnimation(this); return; }
            key.getLocationOnScreen(origin);
            latch.set(origin[0],origin[1],origin[0]+key.getWidth(),origin[1]+key.getHeight());
            cancelHover();
            key.performClick();
        }
    };

    static final class Ring extends Drawable {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final float d;
        float fraction;
        Ring(int unit) { d=unit; }
        public void draw(Canvas canvas) {
            RectF rect=new RectF(getBounds());
            rect.inset(3*d,3*d);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(BLUE);
            paint.setStrokeWidth(4*d);
            canvas.drawRoundRect(rect,12*d,12*d,paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(WHITE);
            canvas.drawCircle(rect.right-13*d,rect.top+13*d,12*d,paint);
            paint.setColor(BLUE);
            canvas.drawArc(rect.right-23*d,rect.top+3*d,rect.right-3*d,rect.top+23*d,-90,360*fraction,true,paint);
        }
        public void setAlpha(int a) { paint.setAlpha(a); }
        public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
        public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
