package kr.aac.board;

import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import static kr.aac.board.Ui.*;

/** One switch, one scheduled callback and one visible target at a time. */
final class ScanController {
    static final String ENABLED = "scan", INTERVAL = "scan_ms";
    static final int[] CODES={KeyEvent.KEYCODE_SPACE,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BUTTON_B};
    static final String[] KEYS={"Space","Enter","오른쪽 방향","가운데 버튼","왼쪽 방향","게임패드 A","게임패드 B"};
    static int code(SharedPreferences p,boolean move) {
        return p.getInt(move ? "moveKey" : "pickKey",move ? KeyEvent.KEYCODE_SPACE : KeyEvent.KEYCODE_ENTER);
    }
    boolean manual() { return prefs.getBoolean("manual",false); }
    boolean handles(int code) {
        return manual() ? code==code(prefs,true) || code==code(prefs,false)
                : code==KeyEvent.KEYCODE_ENTER || code==KeyEvent.KEYCODE_NUMPAD_ENTER || code==KeyEvent.KEYCODE_SPACE;
    }
    private TextView guarded,instantDelete;
    private boolean dialog;
    private int pending=-1;
    private long began;
    private boolean safe;
    void guardAction(TextView target,TextView erase){guarded=target;instantDelete=erase;}
    void invalidatePress(){safe=false;}
    void protect(TextView target){guarded=target;dialog=true;}
    private boolean sensitive(){
        return guarded!=null && running && !targets.isEmpty() && (targets.get(index)==guarded || targets.get(index)==instantDelete);
    }
    private void arm(int code){
        pending=code;safe=true;began=android.os.SystemClock.uptimeMillis();
    }
    void release(int code,boolean valid){
        if(pending!=code)return;
        pending=-1;
        if(valid && safe && sensitive() && android.os.SystemClock.uptimeMillis()-began<650)press();
    }
    void input(int code) {
        if(sensitive() && !(manual() && code==code(prefs,true))){arm(code);return;}
        if (manual() && code==code(prefs,true)) next(); else press();
    }
    private long lastNext=-1000;
    void next() {
        if (!manual() || targets.isEmpty()) return;
        long now=SystemClock.uptimeMillis();
        if (now-lastNext<180) return;
        lastNext=now;
        if (!running) start(); else tick.run();
    }

    private final Handler timer = new Handler(Looper.getMainLooper());
    private final ArrayList<TextView> targets = new ArrayList<>();
    private final SharedPreferences prefs;
    private final Ui ui;
    private final LocalCues cues=new LocalCues();
    void close() { reset(); cues.close(); }
    private final TextView select, pause;
    private final ScrollView viewport;
    private final ViewGroup controls;
    private int index, rowStart=-1, rowEnd;
    private boolean cancelling;
    private final TextView cancel;
    TextView cancelButton() { return cancel; }
    private CardWheel wheel;
    boolean rows() { return !InputMode.focused(prefs) && prefs.getBoolean("rows",false); }

    void bindWheel(CardWheel strip) {
        wheel=strip;
        for (int i=0;i<strip.count();i++) add(strip.center());
        strip.onMove(next->{
            if (wheel!=strip) return;
            timer.removeCallbacks(tick);
            clear();
            index=next;
            strip.show(index);
            if (running) highlight();
        });
    }

    private int endOfRow(int from) {
        int end=from+1;
        while (end<targets.size() && targets.get(end).getParent()==targets.get(from).getParent()) end++;
        return end;
    }
    private boolean group() {
        if (dialog || !rows() || rowStart>=0) return false;
        TextView t=targets.get(index);
        return t!=pause && t.getParent()!=controls && t.getParent()!=select.getParent();
    }
    private void leaveRow() {
        clear();
        timer.removeCallbacks(tick);
        if (rowStart>=0) index=rowStart;
        rowStart=-1;
        cancelling=false;
        cancel.setVisibility(View.GONE);
        if (running) highlight();
    }
    private boolean running;
    private long lastPress = -1000;
    private final Runnable tick = () -> {
        if (!running || !button().isShown()) { stop(); return; }
        clear();
        if (rowStart>=0) {
            if (cancelling) { cancelling=false; index=rowStart; }
            else if (index+1==rowEnd) cancelling=true;
            else index++;
        } else index = (group() ? endOfRow(index) : index+1)%targets.size();
        highlight();
    };

    ScanController(Ui ui, SharedPreferences prefs, ScrollView viewport, ViewGroup controls) {
        this.controls=controls;
        this.ui = ui;
        this.prefs = prefs;
        this.viewport = viewport;
        select = ui.button("시작",WHITE,BLUE,this::press);
        select.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        // Act on contact, so releasing after a step cannot choose a different card.
        select.setOnTouchListener((v,event) -> {
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN && sensitive()){arm(-2);return true;}
            if(pending==-2){
                boolean inside=event.getX()>=0 && event.getX()<v.getWidth() && event.getY()>=0 && event.getY()<v.getHeight();
                if(!inside || event.getPointerCount()!=1 || event.getActionMasked()==MotionEvent.ACTION_CANCEL)pending=-1;
                else if(event.getActionMasked()==MotionEvent.ACTION_UP)release(-2,true);
                return true;
            }
            if (event.getActionMasked()==MotionEvent.ACTION_DOWN) v.performClick();
            return true;
        });
        cancel = ui.button("취소",BLUE,TINT,this::leaveRow);
        cancel.setContentDescription("줄 선택 취소");
        cancel.setVisibility(View.GONE);
        pause = ui.button("멈춤",INK,WHITE,this::pause);
        pause.setOnTouchListener((v,event)->{
            if (event.getActionMasked()==MotionEvent.ACTION_DOWN) v.performClick();
            return true;
        });
        Visuals.decorate(select);
        Visuals.decorate(pause);
        pause.setContentDescription("순차 스캐닝 일시정지");
        select.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) {}
            public void onViewDetachedFromWindow(View v) { stop(); }
        });
    }

    boolean enabled() { return prefs.getBoolean(ENABLED,false); }
    boolean running() { return running; }
    TextView button() { return select; }
    TextView pauseButton() { return pause; }
    void add(TextView target) { targets.add(target); }

    void reset() {
        stop();
        dialog=false;guarded=null;instantDelete=null;pending=-1;
        wheel=null;
        targets.clear();
    }

    void stop() {
        pending=-1;safe=false;
        cues.quiet();
        if (!enabled() || !prefs.getBoolean("speak",false)) cues.close();
        timer.removeCallbacks(tick);
        clear();
        index = 0;
        rowStart=-1;
        cancelling=false;
        cancel.setVisibility(View.GONE);
        running = false;
        label(manual() ? "선택" : "시작");
    }

    private void label(String text) {
        ui.surface(pause,WHITE);
        pause.setContentDescription("순차 스캐닝 일시정지");
        Visuals.control(select,text);
        select.setContentDescription("순차 스캐닝 " + text);
    }

    private void pause() {
        cues.quiet();
        if (!running) return;
        timer.removeCallbacks(tick);
        running = false;
        if (targets.get(index)==pause) {
            clear();
            index = 0;
            if(wheel!=null)wheel.show(0);
        }
        label("계속");
        Visuals.control(pause,"멈춤");
        ui.surface(pause,TINT);
        pause.setContentDescription("일시정지 중, 계속 버튼으로 다시 시작");
    }

    void start() {
        if (!enabled() || targets.isEmpty()) return;
        if (prefs.getBoolean("speak",false)) cues.open(ui.context);
        ui.surface(pause,WHITE);
        pause.setContentDescription("순차 스캐닝 일시정지");
        running = true;
        highlight();
    }

    void press() {
        long now = SystemClock.uptimeMillis();
        if (now-lastPress < 300 || targets.isEmpty()) return;
        lastPress = now;
        if (!running) { start(); if (!manual()) return; }
        if (cancelling) { leaveRow(); return; }
        if (group()) {
            clear();
            rowStart=index;
            rowEnd=endOfRow(index);
            cancel.setVisibility(View.VISIBLE);
            highlight();
            return;
        }
        TextView target = targets.get(index);
        timer.removeCallbacks(tick);
        // Grid actions rebuild the list, pause stops it, and delete restarts it.
        target.performClick();
    }

    private void clear() {
        safe=false;
        if (targets.isEmpty()) return;
        int end=group() ? endOfRow(index) : index+1;
        for (int i=index;i<end;i++) {
            TextView t=cancelling ? cancel : targets.get(i);
            t.setForeground(null);
            t.setSelected(false);
        }
    }

    private void highlight() {
        if(wheel!=null){
            if(index<wheel.count())wheel.show(index);
            else wheel.action(targets.get(index));
        }
        TextView target = cancelling ? cancel : targets.get(index);
        int end=group() ? endOfRow(index) : index+1;
        for (int i=index;i<end;i++) {
            TextView t=cancelling ? cancel : targets.get(i);
            t.setSelected(true);
            t.setForeground(new Marker(ui.dp(1)));
        }
        CharSequence name=target.getContentDescription();
        if (group()) {
            View line=(View)target.getParent();
            name=line.getContentDescription();
            if (name==null) name=(((ViewGroup)line.getParent()).indexOfChild(line)+1)+"번째 줄";
        }
        if (name==null) name = target.getText();
        Visuals.control(select,"선택");
        select.setContentDescription("선택, " + name);
        if(Boolean.TRUE.equals(target.getTag()))cues.quiet();
        else if (prefs.getBoolean("speak",false)) cues.say(name.toString());
        reveal(target);
        timer.removeCallbacks(tick);
        if (!manual()) timer.postDelayed(tick,prefs.getInt(INTERVAL,1500));
    }

    private void reveal(TextView target) {
        if (target.getParent()==select.getParent() || target.getParent().getParent()!=viewport.getChildAt(0)) return;
        if (!target.isLaidOut()) {
            target.post(() -> {
                if (target.isSelected() && target.isLaidOut()) reveal(target);
            });
            return;
        }
        View row = (View)target.getParent();
        int y = viewport.getScrollY();
        if (row.getTop()<y) viewport.scrollTo(0,row.getTop());
        else if (row.getBottom()>y+viewport.getHeight())
            viewport.scrollTo(0,row.getBottom()-viewport.getHeight());
    }

    static final class Marker extends Drawable {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float d;
        Marker(float unit) { d = unit; }
        @Override public void draw(Canvas canvas) {
            RectF r = new RectF(getBounds());
            r.inset(3*d,3*d);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0xff392d00);
            paint.setStrokeWidth(6*d);
            canvas.drawRoundRect(r,12*d,12*d,paint);
            paint.setColor(0xffffdf00);
            paint.setStrokeWidth(4*d);
            canvas.drawRoundRect(r,12*d,12*d,paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(10*d,10*d,8*d,paint);
            paint.setColor(0xff211900);
            Path arrow = new Path();
            arrow.moveTo(8*d,6*d);
            arrow.lineTo(14*d,10*d);
            arrow.lineTo(8*d,14*d);
            arrow.close();
            canvas.drawPath(arrow,paint);
        }
        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
