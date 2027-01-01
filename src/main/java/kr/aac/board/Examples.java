package kr.aac.board;

import android.animation.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.*;
import android.view.animation.LinearInterpolator;
import android.widget.*;
import static kr.aac.board.Ui.*;

/** A single reversible, read-only lesson. Its clock never touches IME preferences. */
final class Examples extends View {
    private static final String[][] DATA={
        {"스캔 속도","1초 간격이 2초로 바뀌면 한 그림에 더 오래 머물러요."},
        {"조작 버튼 위치","손이 닿기 편한 쪽에 선택과 멈춤을 놓아요."},
        {"스위치 두 개","다음으로 움직이고, 선택으로 결정해요."},
        {"줄부터 고르기","줄을 고른 다음 그 안에서 한 장을 골라요."},
        {"카드 크기","그림이 커지면 한 화면에 보이는 수가 줄어요."},
        {"떼는 곳에서 선택","누른 채 옮기고 원하는 그림에서 떼세요."},
        {"누르고 있을 시간","원이 찰 때까지 누른 뒤 손을 떼세요."},
        {"다음 터치까지 쉬는 시간","잠깐 쉬면 두 번 닿아도 한 번만 입력돼요."},
        {"자주 쓰는 말","자주 쓰는 그림을 위에 두고 바로 골라요."},
        {"한국어 미리듣기","기기에 한국어 음성이 있으면 강조된 이름을 읽어요."},
        {"머무르면 선택","마우스를 멈추고 파란 원이 찰 때까지 기다려요."},
        {"방향키로 고르기","방향키로 옮기고 Enter로 골라요."},
        {"스캔 설정","노란 테두리가 원하는 그림에 오면 선택을 눌러요."},
        {"터치 조절","그림을 누르면 그 말이 입력돼요."},
        {"카드 보기","옆 그림으로 이동하고 가운데 그림을 골라요."},
        {"밀어서 고르기","가운데에서 그림 쪽으로 밀고 떼면 골라요."},
        {"지우기","같은 말을 한 글자씩, 카드 한 장씩 지워 봐요."},
        {"연속 지우기","누르면 계속 지워지고, 손을 떼면 멈춰요."}
    };
    static String title(int i){return DATA[i][0];}
    static String note(int i){return DATA[i][1];}
    private final int topic;
    private final Ui ui;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable[] images=new Drawable[6];
    private final String[] names=new String[6],emoji=new String[6];
    private final ValueAnimator clock=ValueAnimator.ofFloat(0,6.4f);
    private final TextView play;
    private float time;
    private boolean ended;
    private final boolean reduce;
    private static final int GOLD=0xffffdb32;

    Examples(Ui ui,Photos photos,Cards cards,int topic) {
        super(ui.context);
        this.ui=ui;this.topic=topic;
        for(int i=0;i<6;i++) {
            Cards.Card c=cards.areas.get(1).children.get(i);
            TextView t=new TextView(ui.context);
            photos.show(t,c,photos.style(c),ui.dp(104),c.label);
            images[i]=t.getCompoundDrawables()[1];
            names[i]=c.label;emoji[i]=c.emoji;
        }
        reduce=!motionAllowed(ui.context);
        play=ui.button("",BLUE,TINT,this::toggle);
        clock.setInterpolator(new LinearInterpolator());
        clock.setDuration(6400);
        clock.addUpdateListener(a->{time=(float)a.getAnimatedValue();invalidate();});
        clock.addListener(new AnimatorListenerAdapter(){
            public void onAnimationEnd(Animator a){ended=true;play.setText("다시 보기");}
        });
        setContentDescription(note(topic));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    static boolean motionAllowed(android.content.Context c) {
        return Build.VERSION.SDK_INT>=26 ? ValueAnimator.areAnimatorsEnabled() :
                android.provider.Settings.Global.getFloat(c.getContentResolver(),"animator_duration_scale",1)!=0;
    }
    void attach(LinearLayout page) {
        int width=Math.min(420,getResources().getConfiguration().screenWidthDp-48);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ui.dp(width),ui.dp(width*86/100));
        lp.gravity=Gravity.CENTER_HORIZONTAL;
        page.addView(this,lp);
        ui.gap(page,14);
        page.addView(play,-1,ui.dp(54));
        if(reduce){time=0;play.setText("다음 장면");}
        else toggle();
    }
    void toggle() {
        if(reduce){
            time=time>=6 ? 0 : time+1.5f;
            play.setText(time>=6?"처음부터 보기":"다음 장면");
            invalidate();
        } else if(clock.isPaused()){clock.resume();play.setText("일시정지");}
        else if(clock.isRunning()) pause();
        else {ended=false;play.setText("일시정지");clock.start();}
    }
    void pause(){
        if(!ended && clock.isRunning() && !clock.isPaused()){clock.pause();play.setText("계속 보기");}
    }
    void close(){clock.cancel();}
    @Override protected void onDetachedFromWindow(){close();super.onDetachedFromWindow();}
    private float ease(float start,float length){
        float t=Math.min(1,Math.max(0,(time-start)/length));
        return t*t*(3-2*t);
    }
    private float mix(float a,float b,float t){return a+(b-a)*t;}
    private void box(Canvas c,float x,float y,float w,float h,float r,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(color);
        c.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,p);
    }
    private void label(Canvas c,String s,float x,float y,float size,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(color);
        p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);
        c.drawText(s,x,y-(p.ascent()+p.descent())/2,p);
    }
    private void card(Canvas c,int i,float x,float y,float w,boolean focus){
        float h=w*1.14f;
        if(focus){
            box(c,x,y,w+8,h+8,17,0xff65501b);
            box(c,x,y,w+6,h+6,16,GOLD);
        }
        box(c,x,y,w,h,13,WHITE);
        float size=w*.72f;
        Drawable image=images[i];
        if(image!=null){
            image.setBounds(Math.round(x-size/2),Math.round(y-h/2+6),Math.round(x+size/2),Math.round(y-h/2+6+size));
            image.draw(c);
        }else label(c,emoji[i],x,y-w*.11f,size*.82f,INK);
        label(c,names[i],x,y+h*.32f,Math.min(16,w*.21f),INK);
        if(focus){
            p.setColor(GOLD);c.drawCircle(x-w/2+5,y-h/2+6,8,p);
            label(c,"›",x-w/2+5,y-h/2+4,15,INK);
        }
    }
    private void pointer(Canvas c,float x,float y,float progress,boolean mouse) {
        p.setColor(0x281b64da);c.drawCircle(x,y,21,p);
        p.setColor(WHITE);c.drawCircle(x,y,14,p);
        p.setColor(BLUE);c.drawCircle(x,y,10,p);
        if(progress>0){
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4);
            c.drawArc(x-20,y-20,x+20,y+20,-90,progress*360,false,p);
            p.setStyle(Paint.Style.FILL);
        }
        if(mouse){
            Path path=new Path();
            path.moveTo(x+2,y+1);path.lineTo(x+9,y+28);path.lineTo(x+15,y+19);
            path.lineTo(x+25,y+17);path.close();
            p.setColor(WHITE);p.setStrokeWidth(4);p.setStyle(Paint.Style.STROKE);c.drawPath(path,p);
            p.setColor(INK);p.setStyle(Paint.Style.FILL);c.drawPath(path,p);
        }
    }
    private void controls(Canvas c,float y,String left,String right,int pressed) {
        for(int i=0;i<2;i++){
            boolean blue=i==0 && topic!=2 || i==1 && topic==2;
            float x=i==0?91:229;
            box(c,x,y,132,46,13,blue?BLUE:WHITE);
            label(c,i==0?left:right,x,y,16,blue?WHITE:INK);
            if(i==pressed) pointer(c,x+40,y+11,0,false);
        }
    }
    @Override protected void onDraw(Canvas c) {
        int save=c.save();
        c.scale(getWidth()/320f,getHeight()/276f);
        box(c,160,138,320,276,24,0xfff2f5f9);
        c.clipRect(3,4,317,272);
        float t=time;
        float slide=ease(1.1f,1.35f);
        int hit=1;
        float commit=4.3f;
        if(topic==16 || topic==17){
            boolean hold=topic==17;
            boolean whole=hold || t>=3.1f;
            float cycle=hold?t:t%3.1f;
            label(c,hold?(t<4.6f?"꾹 누르기":"손 떼기"):whole?"카드 한 장씩":"한 글자씩",160,44,18,BLUE);
            String line=hold?(t<1.8f?"물   마셔요   쉬는 시간":t<3?"물   마셔요":"물"):
                    cycle<1.5f?"물   쉬는 시간":whole?"물":cycle<2.1f?"물   쉬는 시간":"물   쉬는 시";
            box(c,160,108,286,72,14,WHITE);
            label(c,line+"│",160,108,21,INK);
            boolean pressed=hold?t>1&&t<4.6f:cycle>1.1&&cycle<1.5 || !whole&&cycle>1.8&&cycle<2.1;
            box(c,160,208,166,58,15,pressed?BLUE:WHITE);
            label(c,"지우기",160,208,19,pressed?WHITE:INK);
            if(pressed)pointer(c,215,220,0,false);
            c.restoreToCount(save);return;
        }
        if(topic==15){
            float k=ease(1.1f,1.7f);
            for(int i=0;i<3;i++)card(c,i,66+94*i,78,72,k>.45f&&i==1);
            box(c,160,192,72,72,16,TINT);
            label(c,"↑",160,192,26,BLUE);
            if(t<3.6f)pointer(c,160,mix(195,94,k),0,false);
            commit=3.6f;
        } else if(topic==4) {
            float k=ease(1.2f,1.4f);
            for(int i=0;i<3;i++) card(c,i,mix(65+95*i,86+148*i,k),140,82+50*k,false);
        } else if(topic==14){
            float k=ease(1.1f,1.1f),swipe=ease(2.7f,.85f);
            for(int i=0;i<4;i++){
                float d=i-1-swipe;
                float w=mix(68,67+65*Math.max(0,1-Math.abs(d)),k);
                card(c,i,mix(42+79*i,160+108*d,k),126,w,false);
            }
            if(t>2.42f && t<3.85f)pointer(c,244-155*swipe,145,0,false);
            if(t>4 && t<4.55f)pointer(c,174,140,0,false);
            hit=2;commit=4.55f;
        } else if(topic==3) {
            int selected=t<1.35f?0:t<2.8f?3:t<4?4:5;
            for(int i=0;i<6;i++)card(c,i,70+90*(i%3),62+87*(i/3),66,t<2.4f?i/3==selected/3:i==selected);
            controls(c,231,"선택","멈춤",t>2&&t<2.4f||t>4.65f&&t<5.1f?0:-1);
            hit=5;commit=5.1f;
        } else if(topic==1) {
            float k=ease(1.35f,1.5f);
            for(int i=0;i<3;i++)card(c,i,64+i*96,mix(166,100,k),82,i==1);
            controls(c,mix(48,221,k),"선택","멈춤",-1);
        } else if(topic==0 || topic==2 || topic==12 || topic==9 || topic==11){
            int pos=topic==0 ? (t<3?(int)t:t<5?0:1) :
                    topic==9 ? Math.min(2,(int)(t/2)) : t<1.9f ? 0 : 1;
            for(int i=0;i<3;i++)card(c,i,64+i*96,118,82,i==pos);
            if(topic==0) label(c,t<3?"1초마다":"2초마다",160,212,20,BLUE);
            if(topic==9) {
                label(c,names[pos],167,215,21,BLUE);
                for(int j=0;j<3;j++)box(c,123+j*6,215,3,7+11*(float)Math.abs(Math.sin(t*6+j)),2,BLUE);
            }
            if(topic==2 || topic==12) {
                boolean two=topic==2;
                controls(c,216,two?"다음":t<.95f?"시작":"선택",two?"선택":"멈춤",
                    t>3.55f&&t<4.1f?(two?1:0):two?t>1.35f&&t<1.9f?0:-1:t>.45f&&t<.95f?0:-1);
                commit=4.1f;
            }
            if(topic==11) {
                label(c,t<2.9f?"→":"Enter",160,215,23,BLUE);
                commit=3.85f;
            }
        } else if(topic==8) {
            for(int i=1;i<4;i++)card(c,i,65+(i-1)*95,151+slide*27,73,false);
            card(c,0,160-95*slide,150-88*slide,80-12*slide,true);
            if(t>3.2f && t<3.85f)pointer(c,76,68,0,false);
            hit=0;commit=3.85f;
        } else {
            hit=topic==5 ? 1:0;
            boolean hold=topic==10 || topic==6;
            commit=topic==7?2.5f:4.3f;
            for(int i=0;i<3;i++)card(c,i,64+i*96,123,82,topic==5 && t>1.55f && t<commit && i==(t<2.7f?0:1));
            float travel=ease(.45f,1.15f);
            float x=mix(240,75,travel)+(topic==5 ? 96*ease(2,1.4f):0);
            if(t<commit || topic==7 && t>2.98f && t<3.4f)
                pointer(c,x,mix(206,136,travel),hold?ease(1.6f,2.68f):0,topic==10);
            if(topic==7 && t>=commit)label(c,"한 번만 입력",160,45,15,MUTED);
        }
        if(t>=commit && topic!=0 && topic!=1 && topic!=4 && topic!=9){
            float y=topic==3?231:222;
            box(c,160,y,280,52,15,TINT);
            label(c,"✓  "+names[hit],160,y+6*(1-ease(commit,.32f)),20,BLUE);
        }
        c.restoreToCount(save);
    }
}
