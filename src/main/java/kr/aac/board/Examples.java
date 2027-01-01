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
        {"조작 버튼 위치","손이 닿기 편한 쪽에 조작 버튼을 놓아요."},
        {"스위치 두 개","다음으로 움직이고, 선택으로 결정해요."},
        {"줄부터 고르기","줄을 고른 다음 그 안에서 한 장을 골라요."},
        {"카드 크기","그림이 커지면 한 화면에 보이는 수가 줄어요."},
        {"손을 떼면 입력","누른 채 옮기고 원하는 그림에서 떼세요."},
        {"누르고 있을 시간","격자에서 바탕이 파랗게 바뀌면 손을 떼요."},
        {"다음 터치까지 쉬는 시간","잠깐 쉬면 두 번 닿아도 한 번만 입력돼요."},
        {"자주 쓰는 말","자주 쓰는 그림을 위에 두고 바로 골라요."},
        {"한국어 미리듣기","기기에 한국어 음성이 있으면 강조된 이름을 읽어요."},
        {"머무르면 선택","마우스를 멈추고 파란 원이 찰 때까지 기다려요."},
        {"방향키로 고르기","방향키로 옮기고 Enter로 골라요."},
        {"스캔 설정","노란 테두리가 원하는 그림에 오면 선택을 눌러요."},
        {"터치 조절","그림을 누르면 그 말이 입력돼요."},
        {"카드 보기","옆 그림으로 이동하고 가운데 그림을 골라요."},
        {"밀어서 고르기","오른쪽으로 밀어 넘기고, 그림 쪽으로 밀어 떼요."},
        {"지우기","한 번씩 눌러요. 빈칸도 한 글자예요."},
        {"연속 지우기","누르면 계속 지워지고, 손을 떼면 멈춰요."},
        {"그림 찾기","물 한 장을 바로 누르거나 음식부터 찾아요."},
        {"카드 모양","같은 말을 그림, 실사, 이모지로 비교해요."},
        {"다음 키","한 번 누를 때마다 옆 그림으로 옮겨요."},
        {"선택 키","노란 테두리가 있는 그림을 골라요."},
        {"미는 거리","짧게 설정하면 조금만 밀어도 골라져요."},
        {"내 카드","아래에서 담고 위에서 빼요."},
        {"순서 바꾸기","길게 끌거나 앞으로, 뒤로를 눌러 옮겨요."},
        {"카드별 모양","물만 실사로 바꿔도 옆 그림은 그대로예요."},
        {"추천 10장","목록을 추천 순서로 채워요. 적용 전에는 뒤로 갈 수 있어요."},
        {"입력 버튼","보내기는 짧게 한 번 누르면 바로 실행돼요. 여기서는 연습만 해요."},
        {"자동 보내기","빈 칸에서 한 장을 선택하면 바로 보내요."},
        {"머무르기로 보내기","한 번 가리킨 뒤 밖으로 나갔다 다시 가리켜요."},
        {"클릭하면 입력","같은 그림에서 눌렀다 떼요."},
        {"한 장씩 자동 이동","그림이 넘어가면 원하는 말에서 선택을 눌러요."},
        {"한 장씩 두 스위치","다음으로 넘기고 선택을 눌러요."}
    };
    static String title(int i){return DATA[i][0];}
    static String note(int i){return DATA[i][1];}
    static final int DURATION=4800;
    private final int topic;
    private final boolean drag;
    private final String keyName;
    private final Drawable[] photosOnly=new Drawable[6], drawings=new Drawable[6];
    private final Visuals.Symbol send=new Visuals.Symbol("보내기",BLUE);
    private final Ui ui;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable[] images=new Drawable[12];
    private final String[] names=new String[12],emoji=new String[12];
    private final ValueAnimator clock=ValueAnimator.ofFloat(0,6.4f);
    private final TextView play;
    private float time;
    private boolean ended;
    private final boolean reduce;
    private static final int GOLD=0xffffdb32;

    Examples(Ui ui,Photos photos,Cards cards,int topic) {
        super(ui.context);
        this.ui=ui;this.topic=topic;
        android.content.SharedPreferences prefs=new InputMode(ui.context).prefs;
        drag=prefs.getBoolean("drag",false);
        int code=ScanController.code(prefs,topic==20);
        String mapped="Enter";
        for(int j=0;j<ScanController.CODES.length;j++)if(code==ScanController.CODES[j])mapped=ScanController.KEYS[j];
        keyName=mapped;
        java.util.List<Cards.Card> preset=topic==26?Deck.words(cards,Deck.START):null;
        for(int i=0;i<(topic==4?12:topic==26?10:topic==18?12:topic==15?8:6);i++) {
            Cards.Card c=topic==4?cards.areas.get(i):topic==26?preset.get(i):topic==18 && i>=6?cards.areas.get(i-6):cards.areas.get(1).children.get(i);
            TextView t=new TextView(ui.context);
            photos.show(t,c,photos.style(c),ui.dp(104),c.label);
            images[i]=t.getCompoundDrawables()[1];
            names[i]=c.label;emoji[i]=c.emoji;
            if(topic==19 || topic==25){
                photos.show(t,c,Cards.PHOTO,ui.dp(104),c.label);photosOnly[i]=t.getCompoundDrawables()[1];
                photos.show(t,c,Cards.DRAWING,ui.dp(104),c.label);drawings[i]=t.getCompoundDrawables()[1];
            }
        }
        reduce=!motionAllowed(ui.context);
        play=ui.button("",BLUE,TINT,this::toggle);
        clock.setInterpolator(new LinearInterpolator());
        clock.setDuration(topic==16?10400:topic==17||topic==18||topic==15?6800:DURATION);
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
    TextView playButton(){return play;}
    void startDemo(){if(reduce)play.setText("다음 장면");else toggle();}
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
        card(c,i,x,y,w,focus,WHITE);
    }
    private void card(Canvas c,int i,float x,float y,float w,boolean focus,int background) {
        float h=w*1.14f;
        if(focus){
            box(c,x,y,w+8,h+8,17,0xff65501b);
            box(c,x,y,w+6,h+6,16,GOLD);
        }
        box(c,x,y,w,h,13,background);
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
    private void keys(Canvas c,float y,boolean select){
        for(int i=0;i<3;i++){
            int x=62+i*98;
            box(c,x,y,92,44,12,i==0?BLUE:i==1?WHITE:TINT);
            label(c,i==0?"선택":i==1?"지우기":"보내기",i==2?x+10:x,y,15,i==0?WHITE:i==1?INK:BLUE);
        }
        int saved=c.save();c.translate(221,y-9);send.setBounds(0,0,18,18);send.draw(c);c.restoreToCount(saved);
        if(select)pointer(c,85,y+10,0,false);
    }
    private void extra(Canvas c,float t){
        if(topic==30){
            card(c,0,160,120,102,false,t>1.5f && t<2.6f?0xffb6e4ff:WHITE);
            if(t>1.5f && t<2.6f)pointer(c,180,152,0,false);
            if(t>=2.6f)label(c,"✓ 물",160,224,20,BLUE);
            return;
        }else if(topic==31 || topic==32){
            label(c,topic==31?"자동 이동":"다음",160,24,16,BLUE);
            if(topic==32 && t>1 && t<2)pointer(c,181,28,0,false);
            float k=ease(2,.3f);
            for(int i=0;i<3;i++)card(c,i,160+(i-k)*114,115,58+41*Math.max(0,1-Math.abs(i-k)),i==(k<.5?0:1));
            if(t<4.6f)keys(c,223,t>4 && t<4.6f);
            else label(c,"✓ "+names[1],160,225,20,BLUE);
            return;
        }else if(topic==28 || topic==29){
            boolean confirm=topic==29;
            boolean done=t>=4.9f;
            box(c,160,56,268,60,14,WHITE);
            label(c,done?"✓ 보내기 요청":confirm || t>2?"물":"│",160,56,20,BLUE);
            if(!confirm){
                card(c,0,90,169,86,false);
                box(c,226,169,115,52,14,t>2?BLUE:WHITE);
                label(c,"자동 보내기",226,169,16,t>2?WHITE:BLUE);
                if(t<2)pointer(c,103,186,0,false);
            }else{
                box(c,160,166,160,58,14,TINT);
                label(c,t<2||done?"보내기":"다시 가리켜요",160,166,18,BLUE);
                if(!done)pointer(c,203+78*(ease(2,.5f)-ease(2.8f,.5f)),178,t<2?ease(.4f,1.6f):ease(3.3f,1.6f),true);
            }
            return;
        }
        if(topic==18){
            boolean direct=t<2.6f, groups=!direct && t<4.2f;
            boolean result=direct?t>=1.6f:t>=5.5f;
            boolean down=direct?t>1&&t<1.6f:groups?t>3.4f:t>4.9f&&t<5.5f;
            label(c,direct?"한 번에 · 물":groups?"먼저 · 음식":"그다음 · 물",160,26,18,BLUE);
            for(int i=0;i<6;i++)card(c,groups?6+i:i,72+i%3*88,82+i/3*82,63,false);
            if(down)pointer(c,groups?175:87,94,0,false);
            box(c,160,233,260,42,12,WHITE);
            label(c,result?"물  │":"│",160,233,19,BLUE);
        }else if(topic==19 || topic==25){
            int phase=topic==25?(t<2?0:1):Math.min(2,(int)(t/2.1f));
            label(c,topic==25?(phase==0?"그림":"물만 실사로"):Easy.TYPES[phase],160,48,20,BLUE);
            for(int j=0;j<3;j++){
                int i=j==1?4:j==2?2:0;
                boolean change=topic==19||j==0;
                images[i]=!change||phase==0?drawings[i]:phase==1?photosOnly[i]:null;
                float pulse=change?(float)Math.sin(Math.PI*ease(1.7f,.8f)):0;
                if(topic==19)pulse+=(float)Math.sin(Math.PI*ease(3.8f,.8f));
                card(c,i,64+j*96,145,85-18*pulse,false);
            }
            if(topic==25&&t<2)pointer(c,75,180,0,false);
            if(topic==19)for(int i=0;i<3;i++)box(c,137+23*i,232,i==phase?19:7,7,4,i==phase?BLUE:0xffced6e1);
        }else if(topic==20 || topic==21){
            boolean next=topic==20;
            int pos=next?(t<1.7f?0:t<3.9f?1:2):1;
            for(int i=0;i<3;i++)card(c,i,64+i*96,85,82,i==pos);
            boolean down=next?(t>1.1f&&t<1.7f||t>3.3f&&t<3.9f):t>2&&t<2.7f;
            box(c,160,202+(down?5:0),172,54,12,down?BLUE:WHITE);
            label(c,!next&&t>=2.7f?"✓  밥":keyName,160,202+(down?5:0),20,down?WHITE:INK);
        }else if(topic==22){
            boolean shortMove=t>3.1f;
            float k=ease(shortMove?3.6f:.5f,1.6f);
            label(c,shortMove?"짧게":"보통",160,36,18,BLUE);
            card(c,0,160,81,72,false);
            float r=shortMove?32:86;
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(0xff92bdf5);c.drawCircle(160,187,r,p);
            if(t%3.1f<2.6f)pointer(c,160,187-(r+18)*k,0,false);
        }else if(topic==23){
            float k=ease(.9f,1.25f),out=ease(4,1);
            label(c,"내 카드  "+(t>2&&t<4.6f?"2장":"1장"),160,27,16,BLUE);
            card(c,1,108,89,70,false);
            card(c,0,212,205,70,t<2);
            if(out<1)card(c,0,212,mix(205,89,k),70*(1-out),false);
            if(t<2.2f||t>3.4f&&t<4.2f)pointer(c,230,mix(220,110,k),0,false);
        }else if(topic==24){
            float k=ease(1,1.4f)-ease(4.1f,1.2f);
            card(c,1,157-94*k,120,76,false);card(c,2,253,120,76,false);
            card(c,0,63+94*k,120-33*(float)Math.sin(Math.PI*k),76,true);
            label(c,"앞으로        뒤로",160,222,17,BLUE);
            if(t<2.4f)pointer(c,73+94*k,145,0,false);
            if(t>3.65f&&t<4.3f)pointer(c,106,228,0,false);
        }else if(topic==26){
            label(c,"추천 10장",160,39,18,BLUE);
            if(t<1.3f)pointer(c,197,47,0,false);
            for(int i=0;i<10;i++){
                float k=ease(1+i*.31f,.68f);
                if(k>0)card(c,i,44+i%5*58,110+i/5*80+(1-k)*22,52*k,false);
            }
        }else{
            box(c,160,85,268,76,14,WHITE);
            label(c,t<3?"물 마셔요":"✓  보내기 요청",160,85,20,t<3?INK:BLUE);
            if(drag){
                box(c,85,197,142,52,12,WHITE);
                label(c,"지우기",85,197,17,INK);
                box(c,235,197,142,52,12,TINT);
                label(c,"보내기",246,197,17,BLUE);
                send.setBounds(191,187,211,207);send.draw(c);
            }else keys(c,197,false);
            if(t<3)pointer(c,150+111*ease(.5f,1.7f),240-35*ease(.5f,1.7f),0,false);
        }
    }
    @Override protected void onDraw(Canvas c) {
        int save=c.save();
        c.scale(getWidth()/320f,getHeight()/276f);
        box(c,160,138,320,276,24,0xfff2f5f9);
        c.clipRect(3,4,317,272);
        float t=time;
        if(topic>=18){extra(c,t);c.restoreToCount(save);return;}
        float slide=ease(1.1f,1.35f);
        int hit=1;
        float commit=4.3f;
        if(topic==16 || topic==17){
            boolean hold=topic==17;
            boolean whole=hold || t>=3.2f;
            float cycle=hold || !whole?t:t-3.2f;
            boolean pressed=hold?t>=1 && t<4.9f:cycle>=.42f && cycle<2.82f && (cycle-.42f)%.60f<.22f;
            int steps=Math.min(4, Math.max(0, (int)Math.floor((cycle-(hold?1f:.64f))/(hold?1f:.60f))+1));
            String line="선생님 지금 물 더 주세요 ";
            for(int i=0;i<steps;i++)
                line=line.substring(0,whole?line.lastIndexOf(' ',line.length()-2)+1:line.length()-1);
            label(c,hold?(t<1?"한 번 꾹":t<4.9f?"누르는 중":"손을 떼면 멈춰요"):whole?"한 번에 카드 한 장":"한 번에 한 글자",160,44,18,BLUE);
            box(c,160,108,298,72,14,WHITE);
            label(c,line+"│",160,108,17,INK);
            label(c,hold?steps+"장 지움":steps+"번 누름",160,163,14,MUTED);
            box(c,160,208,166,58,15,pressed?BLUE:WHITE);
            label(c,"지우기",160,208,19,pressed?WHITE:INK);
            if(pressed)pointer(c,215,220,0,false);
            c.restoreToCount(save);return;
        }
        if(topic==15){
            boolean first=t<2.6f;
            label(c,first?"1 / 2  ·  오른쪽으로 넘겨요":"2 / 2  ·  위로 밀고 떼요",160,21,16,BLUE);
            if(first){
                int[] x={1,2,2,1,0,0,0},y={0,0,2,2,2,1,0};
                for(int i=0;i<7;i++)card(c,i,160+(x[i]-1)*92,139+(y[i]-1)*74,57,false);
                box(c,252,139,74,54,12,WHITE);
                label(c,"→ 다음",252,139,15,BLUE);
                pointer(c,160+92*ease(.6f,1.6f),139,0,false);
            }else{
                card(c,7,160,65,57,false);
                if(t<5)pointer(c,160,139-74*ease(3.1f,1.55f),0,false);
                else label(c,"✓  고기",160,200,20,BLUE);
            }
            c.restoreToCount(save);return;
        } else if(topic==4) {
            float k=ease(1.1f,1.6f),z=ease(3.6f,1.3f);
            label(c,t<1.9f?"기본 · 12장":t<4.2f?"크게 · 6장":"아주 크게 · 4장",160,24,16,BLUE);
            for(int i=11;i>=0;i--){
                float x=mix(mix(49+74*(i%4),65+95*(i%3),k),93+134*(i%2),z);
                float y=mix(mix(79+74*(i/4),98+108*(i/3),k),98+112*(i/2),z);
                float w=(54+22*k+12*z)*(i>=6?1-k:i>=4?1-z:1);
                if(w>3)card(c,i,x,y,w,false);
            }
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
            keys(c,231,t>2&&t<2.4f||t>4.65f&&t<5.1f);
            hit=5;commit=5.1f;
        } else if(topic==1) {
            float k=ease(1.35f,1.5f);
            for(int i=0;i<3;i++)card(c,i,64+i*96,mix(166,100,k),82,i==1);
            keys(c,mix(48,221,k),false);
        } else if(topic==0 || topic==2 || topic==12 || topic==9 || topic==11){
            float seconds=t*.75f;
            int pos=topic==0 ? (seconds<2?(int)seconds:seconds<4?0:1) :
                    topic==9 ? Math.min(2,(int)(t/2)) : t<1.9f ? 0 : 1;
            for(int i=0;i<3;i++)card(c,i,64+i*96,118,82,i==pos);
            if(topic==0) label(c,seconds<2?"1초마다":"2초마다",160,212,20,BLUE);
            if(topic==9) {
                label(c,names[pos],167,215,21,BLUE);
                for(int j=0;j<3;j++)box(c,123+j*6,215,3,7+11*(float)Math.abs(Math.sin(t*6+j)),2,BLUE);
            }
            if(topic==2 || topic==12) {
                boolean two=topic==2;
                box(c,160,33,145,34,10,WHITE);
                label(c,two?"다음":"멈춤",160,33,14,INK);
                if(two&&t>1.35f&&t<1.9f)pointer(c,199,39,0,false);
                keys(c,216,t>3.55f&&t<4.1f);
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
            boolean hold=topic==10;
            commit=topic==7?2.5f:4.3f;
            for(int i=0;i<3;i++){
                boolean touching=t>1.55f && t<commit && i==(topic==5 && t>=2.7f?1:0);
                if(topic==5 && touching)box(c,64+i*96,123,90,102,17,BLUE);
                int color=!touching || (topic!=5 && topic!=6 && topic!=13)?WHITE:
                        topic==6 && t<3.6f?TINT:0xffb6e4ff;
                card(c,i,64+i*96,123,82,false,color);
            }
            float travel=ease(.45f,1.15f);
            float x=mix(240,75,travel)+(topic==5 ? 96*ease(2,1.4f):0);
            if(t<commit || topic==7 && t>2.98f && t<3.4f)
                pointer(c,x,mix(206,136,travel),hold?ease(1.6f,2.68f):0,topic==10);
            if(topic==7 && t>=commit)label(c,t<3?"첫 터치":"두 번 닿아도 한 번만 입력",160,45,15,MUTED);
        }
        if(t>=commit && topic!=0 && topic!=1 && topic!=4 && topic!=9){
            if(topic==8)box(c,160,203,313,137,0,0xfff2f5f9);
            else if(topic==15)box(c,160,210,313,120,0,0xfff2f5f9);
            else box(c,160,222,312,81,0,0xfff2f5f9);
            float y=topic==3?231:222;
            box(c,160,y,280,52,15,TINT);
            label(c,"✓  "+names[hit],160,y+6*(1-ease(commit,.32f)),20,BLUE);
        }
        c.restoreToCount(save);
    }
}
