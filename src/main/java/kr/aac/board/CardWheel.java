package kr.aac.board;

import android.animation.ValueAnimator;
import android.content.SharedPreferences;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.IntConsumer;
import static kr.aac.board.Ui.*;

/** Three reusable buttons. Position in this list, not view identity, determines selection. */
final class CardWheel extends LinearLayout {
    private final Ui ui;
    private final Photos photos;
    private final SharedPreferences prefs;
    private final List<Cards.Card> items;
    private final int pins, height;
    private final String area;
    private final TextView[] tiles=new TextView[3];
    private final TextView status;
    private final IntConsumer choose;
    private final boolean compact;
    private int position=-1, revision;
    private IntConsumer move;
    private float x,y;
    private long down;
    private int began;
    private boolean canceled, moved;
    private final int slop;

    CardWheel(Ui ui, Photos photos, SharedPreferences prefs,List<Cards.Card> items,int pins,
              String area,int height,boolean compact, int initial,IntConsumer choose) {
        super(ui.context);
        this.ui=ui;
        this.photos=photos;
        this.prefs=prefs;
        this.items=items;
        this.pins=pins;
        this.area=area;
        this.height=height;
        this.compact=compact;
        this.choose=choose;
        this.move=this::show;
        slop=ViewConfiguration.get(getContext()).getScaledTouchSlop();
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        setPadding(0,ui.dp(4),0,ui.dp(4));
        LinearLayout strip=new LinearLayout(getContext());
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setBaselineAligned(false);
        strip.setOnTouchListener(this::touch);
        addView(strip,new LayoutParams(-1,0,1));
        status=ui.label("",compact ? 13 : 15,MUTED);
        status.setGravity(Gravity.CENTER);
        status.setIncludeFontPadding(false);
        status.setSingleLine(true);
        if (!compact) {
            status.setPadding(0,ui.dp(6),0,ui.dp(4));
            addView(status,-1,-2);
        }
        for (int i=0;i<3;i++) {
            int delta=i-1;
            TextView t=ui.button("",delta==0 ? INK : MUTED,WHITE,()->{
                if(delta==0 && action!=null)return;
                if (delta==0) choose.accept(position);
                else step(delta);
            });
            tiles[i]=t;
            t.setIncludeFontPadding(false);
            t.setCompoundDrawablePadding(ui.dp(4));
            t.setOnTouchListener(this::touch);
            LayoutParams p=new LayoutParams(0,-1,delta==0 ? 2.25f : 1);
            p.setMargins(ui.dp(3),0,ui.dp(3),0);
            strip.addView(t,p);
        }
        show(Math.min(Math.max(0,initial),items.size()-1));
    }

    TextView center() { return tiles[1]; }
    int count() { return items.size(); }
    int current() { return position; }
    void onMove(IntConsumer change) { move=change; }
    void step(int delta) {
        int next=position+delta;
        if (next>=0 && next<count()) move.accept(next);
    }
    private boolean animateMotion() {
        return Build.VERSION.SDK_INT<26 || ValueAnimator.areAnimatorsEnabled();
    }
    private boolean touch(View target,MotionEvent e) {
        int action=e.getActionMasked();
        if(this.action!=null)return true;
        if (action==MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
            x=e.getRawX(); y=e.getRawY(); down=e.getEventTime();
            began=revision;
            canceled=moved=false;
            return true;
        }
        if (e.getPointerCount()>1 || action==MotionEvent.ACTION_CANCEL || began!=revision) canceled=true;
        float dx=e.getRawX()-x,dy=e.getRawY()-y;
        if (Math.abs(dx)>slop || Math.abs(dy)>slop) moved=true;
        if (canceled) { settle(); return true; }
        if (action==MotionEvent.ACTION_MOVE && moved && Math.abs(dx)>Math.abs(dy) && animateMotion()) {
            boolean edge=dx>0 ? position==0 : position==count()-1;
            float offset=Math.max(-ui.dp(42),Math.min(ui.dp(42),dx*(edge ? .08f : .38f)));
            for (int i=0;i<3;i++) {
                TextView t=tiles[i];
                t.animate().cancel();
                t.setTranslationX(offset);
                float scale=1+(i==1 ? -1 : (i==0)==(dx>0) ? 1 : 0)*Math.abs(offset)/ui.dp(640);
                t.setScaleX(scale); t.setScaleY(scale);
            }
        }
        if (action==MotionEvent.ACTION_UP) {
            if (Math.abs(dx)>=ui.dp(30) && Math.abs(dx)>Math.abs(dy)*1.4f)
                step(dx<0 ? 1 : -1);
            else if (!moved && dx*dx+dy*dy<=slop*slop && (target!=center() || prefs.getBoolean("scan",false)
                    || e.getEventTime()-down>=prefs.getInt("hold",0))) target.performClick();
            if (revision==began) settle();
        }
        return true;
    }

    private void settle() {
        for (TextView t:tiles) if (t.getTranslationX()!=0 || t.getScaleX()!=1)
            t.animate().translationX(0).scaleX(1).scaleY(1).setDuration(100).start();
    }

    private boolean narrowStrip(){return compact && height<ui.dp(86);}

    // In the shortest split layout the picture and enlarged label no longer stack.
    private void beside(TextView tile,String label,String emoji,int width,int size){
        android.graphics.drawable.Drawable icon=tile.getCompoundDrawables()[1];
        tile.setCompoundDrawables(null,null,null,null);
        tile.setPadding(0,0,0,0);
        tile.setMaxLines(1);
        android.text.SpannableString line=new android.text.SpannableString(
                (icon==null?emoji:" ")+"  "+label);
        if(icon!=null)line.setSpan(new android.text.style.ImageSpan(icon,
                Build.VERSION.SDK_INT>=29 ? android.text.style.ImageSpan.ALIGN_CENTER :
                        android.text.style.ImageSpan.ALIGN_BOTTOM),0,1,0);
        float measured=tile.getPaint().measureText(line.toString());
        int available=width-ui.dp(20)-(icon==null?0:size);
        if(measured>available && available>0)tile.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                tile.getTextSize()*available/measured);
        tile.setText(line);
    }

    private TextView action;
    void action(TextView key){
        action=key;
        revision++;
        String name=key.getText().toString().trim().split("\n")[0];
        if(name.contains("/"))name="다음 쪽";
        if(key.getContentDescription()!=null && key.getContentDescription().toString().endsWith("뒤로"))name="뒤로";
        for(TextView tile:tiles){
            tile.animate().cancel();
            tile.setTranslationX(0);
            tile.setScaleX(1);tile.setScaleY(1);
            if(tile!=center())tile.setVisibility(INVISIBLE);
        }
        TextView tile=center();
        tile.setPadding(0,0,0,0);
        tile.setTextSize(compact?17:23);
        tile.setText(name);
        tile.setContentDescription(name);
        Visuals.Symbol icon=new Visuals.Symbol(name,FOREST);
        int size=Math.max(ui.dp(20),Math.min(ui.dp(82),height-tile.getLineHeight()-ui.dp(compact?18:62)));
        if(narrowStrip())size=ui.dp(28);
        icon.setBounds(0,0,size,size);
        tile.setCompoundDrawables(null,icon,null,null);
        if(narrowStrip())beside(tile,name,"",getWidth()/2,size);
        status.setText("키보드 기능");
    }
    void show(int next) {
        if ((position==next && action==null) || next<0 || next>=count()) return;
        action=null;
        int direction=position<0 ? 0 : Integer.compare(next,position);
        position=next;
        revision++;
        int width=getResources().getConfiguration().screenWidthDp-30;
        int room=height-ui.dp(compact ? 10 : 22)-(compact ? 0 : status.getLineHeight());
        String group=position<pins ? "고정한 말" : area==null ? "영역" : area;
        status.setText(group+"   "+(position+1)+" / "+count());
        for (int i=0;i<3;i++) {
            int index=position+i-1;
            TextView tile=tiles[i];
            tile.animate().cancel();
            tile.setTranslationX(0);
            tile.setScaleX(1); tile.setScaleY(1);
            if (index<0 || index>=count()) {
                tile.setVisibility(INVISIBLE);
                continue;
            }
            tile.setVisibility(VISIBLE);
            Cards.Card card=items.get(index);
            boolean main=i==1;
            int w=ui.dp((int)(width*(main ? 2.25f : 1)/4.25f));
            int h=main ? room : Math.min(room,Math.max(ui.dp(88),room*64/100));
            ViewGroup.LayoutParams lp=tile.getLayoutParams();
            lp.height=h;
            tile.setLayoutParams(lp);
            tile.setTag(card.personal);
            String name=card.label;
            if (index<pins) name="★ "+name;
            if (main && compact && area==null && index>=pins) name+=" ›";
            tile.setTextSize(main ? (compact ? 18 : 22) : 15);
            float measured=tile.getPaint().measureText(name);
            int available=w-ui.dp(main ? 18 : 8);
            if (measured>available) tile.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                    tile.getTextSize()*available/measured);
            int size=Math.min(available,h-tile.getLineHeight()-ui.dp(main ? 22 : 14));
            if (!main) size=Math.min(size,room*36/100);
            size=Math.max(ui.dp(20),size);
            int pad=Math.max(0,(h-size-tile.getLineHeight()-ui.dp(4))/2);
            tile.setPadding(0,pad,0,pad);
            if(narrowStrip())size=ui.dp(main?32:24);
            photos.show(tile,card,photos.style(card),size,name);
            if(narrowStrip())beside(tile,name,card.emoji,w,size);
            tile.setContentDescription(main ? group+", "+card.label+
                    (area==null && index>=pins ? " 열기" : " 입력")+", "+(position+1)+"/"+count() :
                    (i==0 ? "이전 " : "다음 ")+card.label+" 보기");
            if (direction!=0 && animateMotion()) {
                tile.setTranslationX(direction*Math.min(w/5,ui.dp(32)));
                tile.setScaleX(main ? .92f : .97f);
                tile.setScaleY(tile.getScaleX());
                tile.animate().translationX(0).scaleX(1).scaleY(1).setDuration(135).start();
            }
        }
    }
}
