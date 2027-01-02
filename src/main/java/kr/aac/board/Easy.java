package kr.aac.board;

import android.content.*;
import android.os.Bundle;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;
import static kr.aac.board.Ui.*;

/** Isolated draft shared by first launch and repeat visits. */
final class Easy {
    static final String[] STYLES={Cards.DRAWING,Cards.PHOTO,Cards.ORIGINAL};
    static final String[] TYPES={"그림","실사","이모지"};
    static final String[] METHODS={"직접 누르기","자동으로 이동","스위치 두 개","밀어서 고르기"};
    static final String[] VIEWS={"여러 장","크게","아주 크게","한 장씩"};
    final Bundle d;
    final Ui ui;
    final Photos photos;
    final Cards cards;
    final InputMode mode;
    final SharedPreferences p;
    private LinearLayout page;
    private Runnable refresh;
    private int dp(int v){return ui.dp(v);}
    Easy(Ui ui,Photos photos,Cards cards,InputMode mode,Bundle state) {
        this.ui=ui;this.photos=photos;this.cards=cards;this.mode=mode;
        p=mode.prefs;
        d=state==null?new Bundle():state;
    }
    int initial(String key) {
        switch(key) {
            case "method":return mode.current()==2?3:mode.current()==0?0:p.getBoolean("manual",false)?2:1;
            case "path":return Deck.active(p)?0:1;
            case "scanView":return p.getBoolean("scanWheel",false)?3:p.getInt("scanSize",0);
            case "touchView":return p.getBoolean("touchWheel",false)?3:p.getBoolean("extra",false)?2:p.getBoolean("large",false)?1:0;
            case "style":return Math.max(0,Arrays.asList(STYLES).indexOf(photos.base()));
            case "position":return p.getBoolean("topControls",false)?1:0;
            case "speed":return mode.speed();
            case "erase":return p.getBoolean("byCard",false)?1:0;
            case "release":return p.getBoolean("slide",false)?1:0;
            case "repeat":return p.getBoolean("repeatErase",false)?1:0;
            case "drag":return mode.shortMove()?1:0;
            case "dwell":return p.getInt("dwell",0);
            default:return 0;
        }
    }
    int get(String k){return d.getInt(k,initial(k));}
    boolean scan(){return get("method")==1 || get("method")==2;}
    List<String> route(){
        List<String> steps=new ArrayList<>(Arrays.asList("method","path","style"));
        if(scan()){
            steps.add("scanView");
            if(get("method")==1)steps.add("speed");
            steps.add("position");
        }else if(get("method")==0){
            steps.add("touchView");
            if(get("touchView")!=3)steps.add("release");
            steps.add("dwell");
        }else steps.add("drag");
        steps.add("erase");
        if(!scan())steps.add("repeat");
        steps.add("review");
        return steps;
    }
    int count(){
        Bundle deck=d.getBundle("picked");
        return deck==null?Deck.saved(cards,p).size():Deck.words(cards,deck.getString("deckDraft")).size();
    }
    void apply(){
        SharedPreferences.Editor e=p.edit();
        int m=get("method");
        if(d.containsKey("method")){
            e.putBoolean("scan",scan()).putBoolean("drag",m==3);
            if(scan())e.putBoolean("manual",m==2);
        }
        if(d.containsKey("path")) e.putBoolean("singleStep",get("path")==0);
        Bundle deck=d.getBundle("picked");
        if(get("path")==0 && deck!=null)Deck.write(e,deck);
        for(String key:route()){
            if(!d.containsKey(key))continue;
            int v=get(key);
            switch(key){
                case "scanView":e.putBoolean("scanWheel",v==3);if(v!=3)e.putInt("scanSize",v);break;
                case "touchView":e.putBoolean("touchWheel",v==3);if(v!=3)e.putBoolean("large",v>0).putBoolean("extra",v==2);break;
                case "release":e.putBoolean("slide",v==1);break;
                case "erase":e.putBoolean("byCard",v==1);break;
                case "repeat":e.putBoolean("repeatErase",v==1);break;
                case "dwell":e.putInt("dwell",v);break;
                case "drag":e.putBoolean("short_drag",v==1);break;
                case "position":e.putBoolean("topControls",v==1);break;
                case "speed":e.putInt("scan_ms",InputMode.DELAYS[v]);break;
                case "style":photos.setBase(STYLES[v]);break;
            }
        }
        e.apply();
    }
    private void pick(String key,int i){d.putInt(key,i);refresh.run();}
    private void panel(String key,int i,String name,String info,LinearLayout sample){
        boolean selected=get(key)==i;
        LinearLayout box=ui.column();
        int pad=dp(strip==null?14:10);
        box.setPadding(pad,dp(12),pad,dp(12));
        GradientDrawable outline=new GradientDrawable();
        outline.setCornerRadius(dp(18));
        if(selected){
            outline.setOrientation(GradientDrawable.Orientation.TL_BR);
            outline.setColors(new int[]{0xffeff8f1,0xfff9fcfa});
        }else outline.setColor(WHITE);
        outline.setStroke(dp(selected?2:1),selected?FOREST:0xffd5dce5);
        box.setBackground(outline);
        LinearLayout head=new LinearLayout(ui.context);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(ui.label(name,18,selected?FOREST:INK),new LinearLayout.LayoutParams(0,-2,1));
        if(selected)head.addView(ui.label("✓",21,FOREST));
        boolean grid=sample!=null && !key.equals("style");
        LinearLayout copy=grid?ui.column():box;
        if(grid){
            box.setOrientation(LinearLayout.HORIZONTAL);
            box.setGravity(Gravity.CENTER_VERTICAL);
            box.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
            box.addView(new Space(ui.context),dp(10),1);
            box.addView(sample,dp(96),-2);
        }
        copy.addView(head);
        TextView detail=ui.label(info,15,MUTED);
        detail.setTypeface(android.graphics.Typeface.DEFAULT);
        detail.setPadding(0,dp(3),0,0);
        copy.addView(detail);
        if(strip!=null)box.addView(new Space(ui.context),new LinearLayout.LayoutParams(-1,0,1));
        if(sample!=null && !grid){ui.gap(box,10);box.addView(sample);}
        box.setFocusable(true);
        box.setSelected(selected);
        if(selected)box.setTag("easySelected");
        box.setContentDescription(name+", "+info+(!key.equals("style")?"":", 물, 사과, 화장실"));
        box.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo n){
                super.onInitializeAccessibilityNodeInfo(v,n);
                n.setClassName(RadioButton.class.getName());n.setCheckable(true);n.setChecked(selected);
            }
        });
        box.setOnClickListener(v->pick(key,i));
        if(strip!=null){
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
            lp.setMargins(dp(4),0,dp(4),0);
            strip.addView(box,lp);
        }else{
            page.addView(box,-1,-2);
            ui.gap(page,10);
        }
    }
    private String term(String key,int i){
        switch(key){
            case "method":return SelectionTerms.method(i);
            case "release":return i==1?SelectionTerms.RELEASE:"";
            case "dwell":return i>0?SelectionTerms.TIME:"";
            case "path":return scan() && i==1?SelectionTerms.GROUP:"";
            case "scanView":return i!=3 && p.getBoolean("rows",false)?SelectionTerms.MATRIX:"";
            default:return "";
        }
    }
    private void option(String key,int i,String name,String info){
        panel(key,i,name,SelectionTerms.explain(info,term(key,i)),null);
    }
    private LinearLayout strip;
    static final String DIRECT="종류를 기억하기 부담스러울 때 좋아요. 자주 쓰는 말만 담아 한 번에 골라요.";
    static final String GROUP="종류로 찾을 수 있고 다양한 말이 필요할 때 좋아요. 음식 → 물처럼 두 번 눌러 101개 말을 써요.";
    static final String[] COUNTS={"최대 12장","세로 6장 · 가로 3장","세로 4장 · 가로 2장"};
    static String wheelInfo(int method){
        return "여러 그림이 복잡할 때 좋아요. 이전·현재·다음 중 가운데만 크게 보여요. "+
            (method==0?"옆으로 밀고 가운데를 눌러요.":method==1?"자동으로 넘어가면 선택을 눌러요.":"다음 버튼이나 옆으로 밀어서 넘긴 뒤 선택을 눌러요.")+
            " 멀리 있는 말은 더 많이 넘겨야 해요.";
    }
    LinearLayout sizeSample(int i){
        Cards cards=photos.originals();
        LinearLayout frame=ui.column();
        frame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        int cols=4-i,rows=i==0?3:2,side=dp(96/cols);
        for(int r=0;r<rows;r++){
            LinearLayout line=new LinearLayout(ui.context);
            line.setGravity(Gravity.CENTER);
            line.setBaselineAligned(false);
            for(int j=0;j<cols;j++){
                TextView tile=ui.label("",12,INK);
                tile.setGravity(Gravity.CENTER);
                Cards.Card card=cards.areas.get(r*cols+j);
                photos.show(tile,card,photos.style(card),side-dp(3),"");
                line.addView(tile,side,side);
            }
            frame.addView(line);
        }
        return frame;
    }
    private void styles(){
        Cards cards=photos.originals();
        String[] lines={"AI로 간단하게 그렸어요.","AI로 사진처럼 만들었어요.","이모지는 기기마다 모양이 다를 수 있어요."};
        int w=ui.context.getResources().getConfiguration().screenWidthDp;
        if(w>=730){
            strip=new LinearLayout(ui.context);
            strip.setBaselineAligned(false);
            page.addView(strip,-1,-2);
            w=(w-48)/3+30;
        }
        for(int i=0;i<3;i++){
            LinearLayout samples=new LinearLayout(ui.context);
            samples.setBaselineAligned(false);
            for(Cards.Card c:Deck.words(cards,"14,18,44")){
                TextView t=ui.label("",14,INK);
                t.setGravity(Gravity.CENTER);
                t.setCompoundDrawablePadding(dp(3));
                photos.show(t,c,STYLES[i],dp(Math.min(68,(w-92)/3)),c.label);
                samples.addView(t,new LinearLayout.LayoutParams(0,-2,1));
            }
            panel("style",i,TYPES[i],lines[i],samples);
        }
        strip=null;
    }
    String title(String key){
        switch(key){
            case "method":return "어떻게 고르면 편할까요?";
            case "path":return "그림을 바로 고를까요?";
            case "style":return "어떤 카드가 잘 보이나요?";
            case "position":return "어디가 손에 잘 닿나요?";
            case "speed":return "얼마나 기다려 줄까요?";
            case "dwell":return "마우스를 어떻게 쓸까요?";
            case "release":return "어떻게 결정할까요?";
            case "erase":return "한 번에 얼마나 지울까요?";
            case "repeat":return "꾹 누르면 계속 지울까요?";
            case "drag":return "얼마나 밀면 편할까요?";
            case "review":return "이대로 쓸까요?";
            default:return "한 번에 몇 장씩 볼까요?";
        }
    }
    int lesson(String key){
        switch(key){
            case "method":return new int[]{13,12,2,15}[get(key)];
            case "position":return 1;
            case "speed":return -1;
            case "dwell":return 10;
            case "release":return get(key)==0?30:5;
            case "erase":return 16;
            case "repeat":return 17;
            case "path":return 18;
            case "style":return -1;
            case "drag":return 22;
            case "scanView":case "touchView":return get(key)==3?(scan()?(get("method")==1?31:32):14):-1;
            default:return -1;
        }
    }
    String value(String key){
        int i=get(key);
        switch(key){
            case "method":return METHODS[i];
            case "path":return i==0?"바로 고르기 · "+count()+"장":"종류부터 고르기";
            case "style":return TYPES[i];
            case "position":return i==0?"아래쪽":"위쪽";
            case "speed":return InputMode.SPEEDS[i]+"마다";
            case "dwell":return i==0?"누르기 또는 클릭":InputMode.SPEEDS[i/500-1]+" 머무르기";
            case "release":return i==1?"손을 뗀 곳":"클릭한 자리";
            case "erase":return i==1?"카드 한 장씩":"한 글자씩";
            case "repeat":return i==1?"켜짐":"꺼짐";
            case "drag":return i==1?"짧게":"보통";
            default:return VIEWS[i];
        }
    }
    void draw(LinearLayout page,String key,Runnable refresh,Runnable editDeck){
        this.page=page;this.refresh=refresh;
        switch(key){
            case "method":
                option(key,0,METHODS[0],"손가락이나 마우스로 그림을 눌러요.");
                option(key,1,METHODS[1],"노란 테두리가 오면 선택만 눌러요.");
                option(key,2,METHODS[2],"두 스위치로 다음과 선택을 눌러요. 지우기와 보내기도 고를 수 있어요.");
                option(key,3,METHODS[3],"그림 쪽으로 밀고 떼요. 오른쪽은 다음 쪽이에요.");
                break;
            case "path":
                option(key,0,"그림을 바로 골라요",count()+"장 · "+DIRECT);
                if(get(key)==0){
                    page.addView(ui.button("내 카드 고르기  ›",FOREST,TINT,editDeck));
                    ui.gap(page,18);
                }
                option(key,1,"종류부터 골라요",GROUP);
                break;
            case "style":styles();break;
            case "position":
                option(key,0,"아래쪽","휴대폰을 쥔 손 가까이에 둬요.");
                option(key,1,"위쪽","그림 위로 조작 버튼을 옮겨요.");break;
            case "release":
                option(key,0,"클릭하면 입력해요","같은 그림을 눌렀다 떼요. 옆으로 옮기면 취소돼요.");
                option(key,1,"손을 떼면 입력해요","누른 채 옮겨요. 그림 밖에서 떼면 취소돼요.");
                break;
            case "erase":
                option(key,0,"한 글자씩","공백도 한 글자로 지워요.");
                option(key,1,"카드 한 장씩","‘쉬는 시간’과 뒤의 공백을 한 번에 지워요.");
                page.addView(ui.label("이전 글이나 커서를 옮긴 뒤에는 한 글자씩 지워요.",15,MUTED));
                if(scan())page.addView(ui.label("지우기를 고르면 바로 한 번 지워요.",15,MUTED));
                break;
            case "repeat":
                option(key,0,"한 번만 지워요","오래 눌러도 한 번만 지워요.");
                option(key,1,"누르는 동안 계속 지워요","손을 떼거나 버튼에서 벗어나면 멈춰요.");
                break;
            case "drag":
                option(key,0,"보통 거리","방향을 정한 뒤 조금 더 밀어요.");
                option(key,1,"짧은 거리","조금만 움직여도 방향을 골라요.");break;
            case "dwell":
                option(key,0,"손으로 누르거나 클릭해요","손가락만 쓴다면 이걸 고르세요.");
                int ms=get(key)==0?(initial("dwell")==0?1000:initial("dwell")):get(key);
                option(key,ms,"가리키고 기다려요",InputMode.SPEEDS[ms/500-1]+" 동안 멈추면 클릭 없이 골라요.");
                break;
            case "review":
                String[] names={"고르는 방법","그림 찾기","기본 모양","카드 보기","이동 간격","버튼 위치"};
                int n=0;
                for(String k:route()){
                    if(k.equals("review"))break;
                    String label=k.equals("erase")?"지우기":k.equals("repeat")?"연속 지우기":
                            k.equals("release")?"결정 방법":k.equals("dwell")?"마우스":k.equals("drag")?"미는 거리":names[n];
                    if(k.equals("position"))label="버튼 위치";
                    n++;
                    LinearLayout row=new LinearLayout(ui.context);
                    row.setMinimumHeight(dp(58));row.setGravity(Gravity.CENTER_VERTICAL);
                    row.addView(ui.label(label,15,MUTED),new LinearLayout.LayoutParams(0,-2,1));
                    LinearLayout summary=ui.column();
                    summary.setGravity(Gravity.END);
                    TextView v=ui.label(value(k),17,INK);v.setGravity(Gravity.END);
                    summary.addView(v);
                    String caption=term(k,get(k));
                    if(!caption.isEmpty()){
                        TextView termLabel=ui.label(caption,14,MUTED);
                        termLabel.setGravity(Gravity.END);
                        summary.addView(termLabel);
                    }
                    row.addView(summary,new LinearLayout.LayoutParams(0,-2,1.6f));page.addView(row);
                }
                ui.gap(page,18);
                page.addView(ui.label("따로 정한 카드 모양은 그대로예요.",15,MUTED));break;
            default:
                for(int j=0;j<3;j++)panel(key,j,VIEWS[j],COUNTS[j],sizeSample(j));
                option(key,3,VIEWS[3],wheelInfo(get("method"))+(scan() && p.getBoolean("rows",false)?" 줄 선택은 잠시 쉬어요.":""));
        }
    }
}
