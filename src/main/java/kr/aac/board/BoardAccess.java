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
    private int first,toolbar;
    private CardWheel wheel;
    private boolean armed;
    boolean dwelling;
    private TextView erase,send;
    private long armedUntil;
    private CharSequence saved;
    private final Runnable expire=this::disarm;

    void actions(TextView delete,TextView submit){
        erase=delete;
        send=submit;
    }
    boolean pendingSend(){return saved!=null;}
    void disarm(){
        if(saved!=null){
            send.removeCallbacks(expire);
            send.setText(saved);
            saved=null;
        }
        armedUntil=0;
    }
    void editorChanged(){
        disarm();
        cancelHover();
    }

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
        disarm(); erase=null; send=null;
        clearFocus();
        cancelHover();
        lines.clear();
        wheel=null;
    }

    void end() {
        armed=false;
        latch.setEmpty();
        reset();
    }

    void bindWheel(LinearLayout bar,CardWheel strip) {
        wheel=strip;
        toolbar=-1;
        if(prefs.getInt("actionEdge",0)!=2){toolbar=lines.size();row(bar);}
        first=lines.size();
        ArrayList<TextView> centerLine=new ArrayList<>();
        centerLine.add(strip.center());
        lines.add(centerLine);
        if(toolbar<0){toolbar=lines.size();row(bar);}
        if (armed) mark(strip.center());
    }

    void bind(LinearLayout pins, LinearLayout bar, LinearLayout grid) {
        int edge=prefs.getInt("actionEdge",0);
        toolbar=-1;
        if(edge!=1)row(pins);
        if(edge!=2){toolbar=lines.size();row(bar);}
        if(edge==1)row(pins);
        first=lines.size();
        for (int i=0;i<grid.getChildCount();i++) row((LinearLayout)grid.getChildAt(i));
        if(toolbar<0){toolbar=lines.size();row(bar);}
        if (armed && first<lines.size()) mark(lines.get(first).get(0));
    }

    private void row(LinearLayout row) {
        ArrayList<TextView> line=new ArrayList<>();
        for (int i=0;i<row.getChildCount();i++) {
            View child=row.getChildAt(i);
            if (!(child instanceof TextView) || !child.isClickable()) continue;
            TextView key=(TextView)child;
            line.add(key);
        }
        if (!line.isEmpty()) lines.add(line);
    }

    // Android can deliver a synthetic exit from the old child after entering a
    // new child. Resolve the final hit once per event, in screen coordinates.
    void afterHover(MotionEvent e) {
        if (!e.isFromSource(InputDevice.SOURCE_MOUSE)) return;
        int action=e.getActionMasked();
        int x=(int)e.getRawX(),y=(int)e.getRawY();
        if (!latch.isEmpty() && !latch.contains(x,y)) {
            if(!pendingSend())latch.setEmpty();
            else {
                Rect margin=new Rect(latch);
                margin.inset(-ui.dp(10),-ui.dp(10));
                if(!margin.contains(x,y))latch.setEmpty();
            }
        }
        if (action==MotionEvent.ACTION_HOVER_EXIT || action==MotionEvent.ACTION_CANCEL || e.getButtonState()!=0) {
            cancelHover();
            return;
        }
        if (action!=MotionEvent.ACTION_HOVER_MOVE && action!=MotionEvent.ACTION_HOVER_ENTER) return;
        if (armed) contact();
        if (prefs.getInt("dwell",0)==0 || !latch.isEmpty()) return;
        for (int i=0;i<lines.size();i++) {
            ArrayList<TextView> line=lines.get(i);
            for (int j=0;j<line.size();j++) {
                TextView t=line.get(j);
                if(t!=erase && t!=send){
                    if(wheel!=null && t!=wheel.center())continue;
                    if(i==toolbar && j>=line.size()-3)continue;
                }
                if (!t.isShown() || !t.getLocalVisibleRect(visible)) continue;
                t.getLocationOnScreen(origin);
                if (visible.contains(x-origin[0],y-origin[1])) {
                    if (hover!=t) beginHover(t);
                    return;
                }
            }
        }
        cancelHover();
    }
    private final Rect visible=new Rect();

    void contact() {
        disarm();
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

    boolean focusedOn(TextView key){return armed && focus==key;}
    boolean usingKeys() { return armed; }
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
            if (wheel==null) return;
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
            if (wheel!=null && focus==wheel.center()) {
                wheel.step(code==KEYCODE_DPAD_LEFT ? -1 : 1);
                return;
            }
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

    private void beginHover(TextView key) {
        cancelHover();
        // Crossing another target briefly is allowed. Completing its dwell disarms send.
        wait=prefs.getInt("dwell",0);
        if (wait==0 || Settings.Secure.getInt(ui.context.getContentResolver(),
                "accessibility_autoclick_enabled",0)!=0) return;
        hover=key;
        ring=new Ring(ui.dp(1));
        key.setForeground(ring);
        entered=SystemClock.uptimeMillis();
        key.postOnAnimation(progress);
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
            if(key==send && SystemClock.uptimeMillis()>=armedUntil){
                disarm();
                saved=send.getText();
                send.setText("다시 가리켜요");
                send.announceForAccessibility("보내려면 밖으로 나갔다 다시 가리키세요");
                armedUntil=SystemClock.uptimeMillis()+wait+5000;
                send.postDelayed(expire,wait+5000);
                return;
            }
            disarm();
            dwelling=true;
            try{key.performClick();}finally{dwelling=false;}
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
            paint.setColor(FOREST);
            paint.setStrokeWidth(4*d);
            canvas.drawRoundRect(rect,12*d,12*d,paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(WHITE);
            canvas.drawCircle(rect.right-13*d,rect.top+13*d,12*d,paint);
            paint.setColor(FOREST);
            canvas.drawArc(rect.right-23*d,rect.top+3*d,rect.right-3*d,rect.top+23*d,-90,360*fraction,true,paint);
        }
        public void setAlpha(int a) { paint.setAlpha(a); }
        public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
        public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
