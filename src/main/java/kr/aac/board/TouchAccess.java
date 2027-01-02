package kr.aac.board;

import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import android.graphics.Rect;
import android.os.SystemClock;
import static kr.aac.board.Ui.*;

/** One contact owns a gesture. Hold time starts again on entering another key. */
final class TouchAccess implements View.OnTouchListener {
    private final SharedPreferences prefs;
    private final Ui ui;
    private final LinearLayout grid;
    LinearLayout fixed;
    private final Rect bounds = new Rect();
    private TextView candidate;
    private long entered, last = -3000;
    private boolean tracking;
    private android.graphics.drawable.GradientDrawable marker;
    private final Runnable ready = () -> showReady();

    TouchAccess(Ui ui, LinearLayout grid, SharedPreferences prefs) {
        this.ui=ui;
        this.grid=grid;
        this.prefs=prefs;
    }

    private void showReady() {
        if (candidate!=null) ui.surface(candidate,0xffb8d8bc);
    }

    private void clear() {
        if (candidate!=null) {
            candidate.removeCallbacks(ready);
            if(candidate.getForeground()==marker)candidate.setForeground(null);
            ui.surface(candidate,WHITE);
            candidate=null;
        }
    }

    void cancel() { tracking=false; clear(); }

    private TextView hit(int x,int y) {
        for (int i=-1;i<grid.getChildCount();i++) {
            LinearLayout row=i<0 ? fixed : (LinearLayout)grid.getChildAt(i);
            if (row==null || !row.isShown()) continue;
            for (int j=0;j<row.getChildCount();j++) {
                if (!(row.getChildAt(j) instanceof TextView)) continue;
                TextView key=(TextView)row.getChildAt(j);
                if (key.getGlobalVisibleRect(bounds)) {
                    int[] pos=new int[2];
                    key.getRootView().getLocationOnScreen(pos);
                    if (bounds.contains(x-pos[0],y-pos[1])) return key;
                }
            }
        }
        return null;
    }

    @Override public boolean onTouch(View v,MotionEvent e) {
        int action=e.getActionMasked();
        boolean slide=prefs.getBoolean("slide",false);
        int hold=prefs.getInt("hold",0);
        if (action==MotionEvent.ACTION_DOWN) {
            cancel();
            tracking=SystemClock.uptimeMillis()-last>=prefs.getInt("block",0);
            if (slide) v.getParent().requestDisallowInterceptTouchEvent(true);
        }
        if (!tracking) return true;
        if (action==MotionEvent.ACTION_CANCEL || e.getPointerCount()!=1) {
            cancel();
            return true;
        }
        TextView key=hit((int)e.getRawX(),(int)e.getRawY());
        if (!slide && key!=v) { cancel(); return true; }
        if (key!=candidate) {
            clear();
            candidate=key;
            entered=e.getEventTime();
            if (key!=null) {
                ui.surface(key,TINT);
                if(slide){
                    marker=new android.graphics.drawable.GradientDrawable();
                    marker.setCornerRadius(ui.dp(15));
                    marker.setStroke(ui.dp(4),FOREST);
                    key.setForeground(marker);
                }
                if (hold>0) key.postDelayed(ready,hold); else showReady();
            }
        }
        if (action==MotionEvent.ACTION_UP) {
            boolean accept=key!=null && e.getEventTime()-entered>=hold;
            cancel();
            if (accept) {
                last=SystemClock.uptimeMillis();
                key.performClick();
            }
        }
        return true;
    }
}
