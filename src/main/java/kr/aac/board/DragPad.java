package kr.aac.board;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;
import static kr.aac.board.Ui.*;

/** Directions are measured from the first contact, independent of screen position. */
final class DragPad extends LinearLayout {
    private static final int[] ORDER = {7,0,1,6,-1,2,5,4,3};
    private static final String[] ARROW = {"↑","↗","→","↘","↓","↙","←","↖"};
    private static final String[] NAME = {"위","오른쪽 위","오른쪽","오른쪽 아래","아래","왼쪽 아래","왼쪽","왼쪽 위"};
    private final TextView[] keys = new TextView[8];
    private final TextView center;
    private final Ui ui;
    private final int start, threshold;
    private final IntConsumer choose;
    private final String hint;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float x,y,endX,endY,rawX,rawY;
    private final long ready;
    private int active = -1, pointer = -1;

    DragPad(Ui ui,Cards cards,Photos photos,int page,boolean shortMove,boolean compact,
            int height,long ready,IntConsumer choose) {
        super(ui.context);
        this.ui = ui;
        this.ready=ready;
        this.choose = choose;
        start = page*7;
        threshold = Math.max(ViewConfiguration.get(getContext()).getScaledTouchSlop()*2,
                ui.dp(shortMove ? 18 : 36));
        setOrientation(VERTICAL);
        hint = cards.area==null ? "◎" : cards.area.label;
        center = ui.label(hint,compact ? 13 : 15,BLUE);
        center.setGravity(Gravity.CENTER);
        if (cards.area==null) center.setTextSize(23);
        long delay=ready-android.os.SystemClock.uptimeMillis();
        if(delay>0){
            center.setTextSize(13);
            center.setText("준비 중");
            center.postDelayed(()->{if(pointer<0) cancel();},delay);
        }
        center.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.surface(center,TINT);
        LinearLayout row = null;
        for (int i=0;i<9;i++) {
            if (i%3==0) {
                row = new LinearLayout(getContext());
                row.setBaselineAligned(false);
                addView(row,new LayoutParams(-1,0,1));
            }
            int dir = ORDER[i];
            View slot;
            if (dir<0) slot = center;
            else if(dir==2) {
                if(cards.visible().size()>7){
                    TextView next=ui.button("→ 다음",BLUE,WHITE,()->choose.accept(-1));
                    next.setTag("→ 다음");
                    next.setContentDescription("오른쪽으로 밀어 다음 쪽 보기");
                    next.setTextSize(compact?14:18);
                    keys[dir]=next;
                    slot=next;
                }else slot=new Space(getContext());
            }
            else if (index(dir)>=cards.visible().size()) slot = new Space(getContext());
            else {
                Cards.Card card = cards.visible().get(index(dir));
                TextView key = ui.button("",INK,WHITE,() -> choose.accept(index(dir)));
                key.setContentDescription(NAME[dir]+" 방향, "+card.label);
                key.setIncludeFontPadding(false);
                key.setTextSize(compact ? 12 : card.label.length()>=4 ? 13 : 15);
                String label = ARROW[dir]+" "+card.label;
                int size = Math.min(ui.dp(68),height/3-ui.dp(14)-key.getLineHeight());
                String style = photos.style(card);
                photos.show(key,card,style,compact ? Math.min(ui.dp(32),height/3-ui.dp(8)) : Math.max(ui.dp(22),size),label);
                if (compact) {
                    Drawable icon = key.getCompoundDrawables()[1];
                    if (icon!=null) {
                        key.setCompoundDrawables(icon,null,null,null);
                        key.setPadding(ui.dp(10),0,ui.dp(6),0);
                    } else key.setText(card.emoji+" "+label);
                }
                key.setTag(label);
                keys[dir] = key;
                slot = key;
            }
            LayoutParams p = new LayoutParams(0,-1,1);
            int gap = ui.dp(3);
            p.setMargins(gap,gap,gap,gap);
            row.addView(slot,p);
        }
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }

    private int direction(float dx,float dy) {
        if (Math.hypot(dx,dy)<threshold) return -1;
        int dir = (int)Math.round(Math.atan2(dx,-dy)*4/Math.PI)&7;
        return keys[dir]==null ? -1 : dir;
    }

    private void mark(int dir) {
        if (active>=0 && active!=dir) {
            ui.surface(keys[active],WHITE);
            keys[active].setSelected(false);
        }
        if (dir>=0 && active!=dir) {
            ui.surface(keys[dir],0xffffdf42);
            keys[dir].setSelected(true);
        }
        active = dir;
        center.setTextSize(14);
        center.setText(dir<0 ? "취소" : keys[dir].getTag().toString());
        invalidate();
    }

    void cancel() {
        pointer = -1;
        mark(-1);
        center.setTextSize("◎".equals(hint) ? 23 : 14);
        center.setText(hint);
    }

    private int index(int dir){
        return dir==2 ? -1 : start+dir-(dir>2?1:0);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action==MotionEvent.ACTION_DOWN) {
            // During the entrance animation only navigation is safe.
            rawX=e.getRawX();rawY=e.getRawY();
            pointer = e.getPointerId(0);
            x = endX = e.getX();
            y = endY = e.getY();
            mark(-1);
            return true;
        }
        if (pointer<0) return true;
        if (action==MotionEvent.ACTION_CANCEL || e.getPointerCount()!=1 || e.getPointerId(0)!=pointer) {
            cancel();
            return true;
        }
        endX = e.getX();
        endY = e.getY();
        boolean inside = endX>=0 && endY>=0 && endX<getWidth() && endY<getHeight();
        int dir = inside ? direction(e.getRawX()-rawX,e.getRawY()-rawY) : -1;
        if (e.getDownTime()<ready && dir!=2) dir=-1;
        if (action==MotionEvent.ACTION_UP) {
            cancel();
            if (dir>=0 && isShown()) choose.accept(index(dir));
        } else mark(dir);
        return true;
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (pointer<0) return;
        paint.setColor(0xb41664d9);
        paint.setStrokeWidth(ui.dp(3));
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawCircle(x,y,threshold,paint);
        canvas.drawLine(x,y,endX,endY,paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(x,y,ui.dp(5),paint);
    }

    @Override protected void onDetachedFromWindow() {
        cancel();
        super.onDetachedFromWindow();
    }
}
