package kr.aac.board;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import static kr.aac.board.Ui.*;

public final class Setup extends Activity {
    private static final int HOME=0, INTRO=1, MODE=2, STYLE=3, CONNECT=4, TRY=5, DETAIL=6, FIXED=7, SIZE=8, SPEED=9, CHOICE=11, LAYOUT=12, STEPS=13, DECK=14, SETTINGS=15, ADVANCED=16, DEMOS=17;
    private static final String[] STYLES={Cards.DRAWING,Cards.PHOTO,Cards.ORIGINAL};
    private static final String[] NAMES={"그림","실사","이모지"};
    private static final int EASY=18, EDIT_OPTION=19, SEND_OPTIONS=20;
    private Easy easy;
    private int screen, speedParent, draftEdge;
    private static final String EDGE="actionEdge";
    private static final String[] EDGES={"기존 위치","위쪽","아래쪽"};
    private ScrollView scroller;
    private Deck editor;
    private Bundle restored;
    private int deckParent=STEPS, detailParent=MODE;
    private LinearLayout homeLinks;
    private Examples movie;
    private android.app.Dialog sheet;
    private String choice;
    private Runnable preview;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private boolean tour, enabled, active;
    private Ui ui;
    private Photos photos;
    private Cards cards, samples;
    private InputMode mode;
    private InputMethodManager keyboard;
    private SharedPreferences guide;
    private LinearLayout page;
    private EditText practice;
    private boolean keyboardWasVisible;
    private Runnable finishPractice;
    private String draft="";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ui=new Ui(this);
        keyboard=getSystemService(InputMethodManager.class);
        mode=new InputMode(this);
        photos=new Photos(this);
        cards=photos.readCards();
        samples=photos.originals();
        guide=getSharedPreferences("guide",MODE_PRIVATE);
        easy=new Easy(ui,photos,cards,mode,state==null?null:state.getBundle("easy"));
        status();
        boolean existing=enabled || !getSharedPreferences("input_mode",0).getAll().isEmpty()
                || !getSharedPreferences("card_style",0).getAll().isEmpty();
        tour=state==null ? !guide.getBoolean("seen",existing) : state.getBoolean("tour");
        if (!tour && !guide.contains("seen")) guide.edit().putBoolean("seen",true).apply();
        if (state!=null) {
            deckParent=state.getInt("deckParent",STEPS);
            draftEdge=state.getInt(EDGE);
            detailParent=state.getInt("detailParent",MODE);
            restored=state;
            choice=state.getString("choice");
        }
        if (state!=null) speedParent=state.getInt("speedParent");
        Object retained=getLastNonConfigurationInstance();
        if(retained instanceof String)draft=(String)retained;
        show(state==null ? (tour ? INTRO : HOME) : state.getInt("screen"));
    }

    // Keep rehearsal text in memory across rotation only, never in saved state.
    @Override public Object onRetainNonConfigurationInstance(){
        return practice==null?draft:practice.getText().toString();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBundle("easy",easy.d);
        if (editor!=null) editor.saveState(b);
        b.putInt(EDGE,draftEdge);
        b.putInt("deckParent",deckParent);
        b.putInt("detailParent",detailParent);
        b.putString("choice",choice);
        b.putInt("screen",screen);
        b.putInt("speedParent",speedParent);
        b.putBoolean("tour",tour);

    }

    private int dp(int n) { return ui.dp(n); }
    private void space(int n) { ui.gap(page,n); }

    private TextView text(String s,int size,int color,boolean bold) {
        TextView t=ui.label(s,size,color);
        if (!bold) t.setTypeface(Typeface.DEFAULT);
        t.setLineSpacing(dp(3),1);
        t.setLetterSpacing(-0.025f);
        t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE);
        return t;
    }

    private void heading(String s) {
        TextView t=text(s,27,INK,true);
        if (Build.VERSION.SDK_INT>=28) { t.setAccessibilityHeading(true); page.setAccessibilityPaneTitle(s); }
        page.addView(t);
        space(14);
    }

    private void note(String s) { page.addView(text(s,16,MUTED,false)); space(18); }

    private void row(String title,String detail,String value,boolean selected,Runnable click) {
        row(title,detail,value,selected,click,null);
    }

    private void row(String title,String detail,String value,boolean selected,Runnable click,Cards.Card pin) {
        LinearLayout line=new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setMinimumHeight(dp(detail==null ? 66 : 86));
        line.setPadding(0,dp(10),0,dp(10));
        if (screen==MODE && value==null) {
            int index=java.util.Arrays.asList(InputMode.NAMES).indexOf(title);
            int width=Math.min(76,getResources().getConfiguration().screenWidthDp/5);
            line.addView(new Visuals.Example(this,index),dp(width),dp(width*60/76));
            line.addView(new Space(this),dp(16),1);
            line.setMinimumHeight(dp(105));
        }
        if (screen==FIXED) {
            TextView sample=text("",16,MUTED,false);
            sample.setGravity(Gravity.CENTER);
            sample.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            if (pin!=null) {
                if (Cards.ORIGINAL.equals(photos.style(pin))) {
                    sample.setText(pin.emoji);
                    sample.setTextSize(26);
                } else photos.show(sample,pin,photos.style(pin),dp(42),"");
            } else {
                ui.surface(sample,MIST);
                sample.setText("+");
                sample.setTextSize(22);
            }
            line.addView(sample,dp(42),dp(42));
            line.addView(new Space(this),dp(14),1);
        }
        if (screen==SIZE && value==null) {
            int i=java.util.Arrays.asList(InputMode.SIZES).indexOf(title);
            line.addView(easy.sizeSample(i),dp(96),-2);
            line.addView(new Space(this),dp(14),1);
        }
        LinearLayout copy=ui.column();
        copy.addView(text(title,18,selected ? FOREST : INK,true));
        if (detail!=null) {
            ui.gap(copy,4);
            copy.addView(text(detail,14,MUTED,false));
        }
        line.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        TextView end=text(value==null ? (selected ? "✓" : "") : value+"  ›",
                value==null ? 24 : 16,selected ? FOREST : MUTED,selected);
        end.setPadding(dp(8),0,0,0);
        line.addView(end);
        line.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(v,info);
                info.setClassName(value==null ? RadioButton.class.getName() : Button.class.getName());
                info.setCheckable(value==null);
                info.setChecked(selected);
            }
        });
        line.setSelected(selected);
        line.setContentDescription(title+(detail==null ? "" : ", "+detail)+(value==null ? "" : ", "+value));
        line.setFocusable(true);
        ui.surface(line,WHITE);
        line.setOnClickListener(v -> click.run());
        page.addView(line,-1,-2);
    }

    private void section(String label) {
        space(22);
        TextView name=text(label,14,MUTED,true);
        if (Build.VERSION.SDK_INT>=28) name.setAccessibilityHeading(true);
        page.addView(name);
    }
    private void openDeck(int parent) { deckParent=parent; show(DECK); }
    private void openDetails(int parent) {detailParent=parent;show(DETAIL);}
    private void playLink() {
        TextView link=ui.button("사용법 보기  ›",FOREST,WHITE,()->show(DEMOS));
        link.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        page.addView(link);
    }

    private void button(String label,Runnable action) {
        if (screen!=HOME) page.addView(new Space(this),new LinearLayout.LayoutParams(-1,0,1));
        space(22);
        TextView b=ui.button(label,WHITE,FOREST,action);
        b.setMinHeight(dp(56));
        b.setTextSize(17);
        page.addView(b,-1,-2);
    }

    private void show(int next) {
        if(sheet!=null)sheet.dismiss();
        if (practice!=null) {
            draft=practice.getText().toString();
            keyboard.hideSoftInputFromWindow(practice.getWindowToken(),0);
            practice=null;
        }
        keyboardWasVisible=false;
        finishPractice=null;
        if (preview!=null) timer.removeCallbacks(preview);
        preview=null;
        if (movie!=null) movie.close();
        movie=null;
        editor=null;
        homeLinks=null;
        screen=next;
        FrameLayout frame=new FrameLayout(this);
        frame.setBackgroundColor(WHITE);
        if (Build.VERSION.SDK_INT>=30) {
            getWindow().setDecorFitsSystemWindows(false);
            frame.setOnApplyWindowInsetsListener((v,i)->{
                Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(a.left,a.top,a.right,a.bottom);
                boolean visible=i.isVisible(WindowInsets.Type.ime());
                if (keyboardWasVisible && !visible && finishPractice!=null)
                    v.post(finishPractice);
                keyboardWasVisible=visible;
                return i;
            });
        }
        if (next==DECK) {
            boolean staging=deckParent==EASY;
            Bundle initial=restored!=null && restored.containsKey("deckDraft") ? restored :
                    staging ? easy.d.getBundle("picked") : null;
            editor=new Deck(ui,photos,cards,mode.prefs,frame,initial,()->show(deckParent),()->{
                if(staging){
                    Bundle picked=new Bundle();
                    editor.saveState(picked);
                    easy.d.putBundle("picked",picked);
                    show(EASY);
                }else show(HOME);
            },staging,this::deckExamples);
            restored=null;
            setContentView(frame);
            return;
        }
        ScrollView scroll=new ScrollView(this);
        scroller=scroll;
        scroll.setFillViewport(true);
        frame.addView(scroll);
        page=ui.column();
        scroll.addView(page);
        page.setPadding(dp(24),dp(8),dp(24),dp(18));
        if (next!=HOME) {
            LinearLayout nav=new LinearLayout(this);
            if (next!=INTRO) {
                TextView back=ui.button("‹",INK,WHITE,this::onBackPressed);
                back.setContentDescription("뒤로");
                back.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
                back.setTextSize(34);
                nav.addView(back,dp(52),-2);
            }
            if(next==EASY){
                nav.setGravity(Gravity.CENTER_VERTICAL);
                addProgress(nav);
                TextView cancel=ui.button("취소",MUTED,WHITE,this::cancelEasy);
                cancel.setMinWidth(dp(58));nav.addView(cancel);
            }else nav.addView(new Space(this),new LinearLayout.LayoutParams(0,1,1));
            if (tour && (next==INTRO || next==STEPS || next==MODE || next==STYLE || next==CONNECT)) nav.addView(ui.button("건너뛰기",MUTED,WHITE,this::done));
            page.addView(nav);
        }
        boolean wideStyle=(next==EASY || next==STYLE) && getResources().getConfiguration().screenWidthDp>=730;
        space(next==HOME ? 32 : wideStyle ? 0 : 18);
        switch (next) {
            case INTRO:
                heading("어떤 동작이 편한가요?");
                note("먼저 골라 보세요. 마지막에 확인한 뒤 적용해요.");
                preset("그림을 직접 눌러요","자주 쓰는 10장부터 한 번에 골라요.",0,0,"14,52,44");
                preset("종류부터 찾아요","음식을 고른 뒤 물을 눌러요.",0,1,"15,14");
                preset("버튼 하나를 눌러요","큰 그림에 노란 테두리가 오면 선택해요.",1,0,"14,52");
                preset("손을 밀어요","그림 쪽으로 밀고 손을 떼요.",3,0,"14,52");
                preset("마우스를 움직여요","그림 위에 1초 머무르면 골라요.",0,0,"14");
                button("하나씩 직접 설정하기",this::beginEasy);
                break;
            case EASY:
                guided(false);
                break;
            case STEPS:
                heading("그림을 바로 고를까요?");
                exampleLink(18);
                space(12);
                pathChoice(true);
                space(24);
                pathChoice(false);
                break;
            case SEND_OPTIONS:
                sendOptions();
                break;
            case SETTINGS:
                heading("키보드 상세 설정");
                section("입력");
                row("그림 고르기",mode.current()==1 && !Deck.active(mode.prefs)?SelectionTerms.GROUP:null,Deck.active(mode.prefs) ? "한 단계" : "두 단계",false,()->show(STEPS));
                row("입력 방식",SelectionTerms.method(easy.initial("method")),InputMode.NAMES[mode.current()],false,()->show(MODE));
                row(new String[]{"터치 조절","스캔 설정","미는 거리"}[mode.current()],null,
                        mode.current()==2 ? detail() : InputMode.focused(mode.prefs) ? "한 장씩" : "격자",false,()->openDetails(SETTINGS));
                if(mode.current()==1 && !mode.prefs.getBoolean("manual",false))speedRow();
                section("지우기와 보내기");
                row("버튼 위치",null,EDGES[mode.prefs.getInt(EDGE,0)],false,()->{
                    draftEdge=mode.prefs.getInt(EDGE,0);
                    chooseSetting(EDGE);
                });
                optionLink("erase","지우기");
                if(mode.current()!=1)optionLink("repeat","연속 지우기");
                row("자동 보내기",null,mode.prefs.getBoolean("autoSend",false)?"켜짐":"꺼짐",false,()->show(SEND_OPTIONS));
                section("그림카드");
                row("카드 모양",null,NAMES[java.util.Arrays.asList(STYLES).indexOf(photos.base())],false,()->{
                    easy.d.clear();show(STYLE);
                });

                if (Deck.active(mode.prefs)) row("내 카드",null,Deck.saved(cards,mode.prefs).size()+"장",false,()->openDeck(SETTINGS));
                else if (mode.current()!=2) {
                    int n=new Shortcuts(cards,mode.prefs).count();
                    row("자주 쓰는 말",null,n==0 ? "고정하기" : n+"개",false,()->show(FIXED));
                }
                if (!Deck.active(mode.prefs)){row("카드별 모양",null,"",false,()->new StylePicker(ui).areas());assist(25);}
                row("입력 버튼 사용법",null,"예시 보기",false,()->explain(27));
                if (active) row("키보드 전환",null,"",false,keyboard::showInputMethodPicker);
                break;
            case ADVANCED:
                heading(mode.current()==0 ? "마우스와 방향키" : "스위치 연결");
                if (mode.current()==0) {
                    duration("머무르면 선택",SelectionTerms.TIME,"dwell");
                    row("방향키로 고르기",null,"예시 보기",false,()->explain(11));

                } else {
                    toggle("스위치 두 개",SelectionTerms.explain("다음과 선택을 각각 눌러요. 지우기와 보내기도 스캔할 수 있어요.",SelectionTerms.STEP),"manual");
                    if (mode.prefs.getBoolean("manual",false)) {keyOption(true);keyOption(false);}

                }
                break;
            case DEMOS:
                heading("어떻게 쓰나요?");
                int[] topics=mode.current()==0 ? new int[]{13,14,5,6,7,10,11,8} :
                        new int[]{12,2,3,1,9,14,8};
                for (int t:topics) if (t!=8 || !Deck.active(mode.prefs))
                    row(Examples.title(t),null,"보기",false,()->explain(t));
                break;
            case MODE:
                heading("어떻게 입력할래요?");
                for (int i=0;i<3;i++) {
                    int j=i;
                    boolean step=mode.prefs.getBoolean("manual",false);
                    String term=i==1?SelectionTerms.INDIRECT:SelectionTerms.method(i==0?0:3);
                    String info=i==1 && step?"다음으로 옮기고 선택을 눌러요.":InputMode.INFO[i];
                    row(InputMode.NAMES[i],SelectionTerms.explain(info,term),null,mode.current()==i,()->{
                        mode.set(j);
                        show(MODE);
                    });
                    assist(new int[]{13,step?2:12,15}[i]);
                }
                button(tour ? "다음" : "확인",()->show(tour ? STYLE : SETTINGS));
                break;

            case CHOICE:
                choiceScreen();
                break;
            case SPEED:
                speedScreen();
                break;
            case LAYOUT:
                heading("그림을 어떻게 볼까요?");
                row("격자로 보기","여러 그림을 한눈에 봐요.",null,!InputMode.focused(mode.prefs),()->setLayout(false));
                row("한 장씩 보기",Easy.wheelInfo(easy.initial("method")),null,InputMode.focused(mode.prefs),()->setLayout(true));
                exampleLink(mode.current()==1?(mode.prefs.getBoolean("manual",false)?32:31):14);
                break;
            case SIZE:
                heading("얼마나 크게 볼까요?");
                note(InputMode.NAMES[mode.current()]+"에서 영역과 낱말 크기를 바꿔요. 가로에서도 높이가 충분하면 세로와 같은 수로 보여요.");
                String[] counts=Easy.COUNTS;
                for (int i=0;i<3;i++) {
                    int value=i;
                    row(InputMode.SIZES[i],counts[i],null,InputMode.size(mode.prefs)==i,()->{
                        mode.size(value);
                        show(SIZE);
                    });
                }
                button("확인",()->show(DETAIL));
                break;
            case DETAIL:
                if (mode.current()==0) {
                    heading("터치 조절");
                    sizeOption();
                    section("누르기");
                    if (!InputMode.focused(mode.prefs)) optionLink("release","어떻게 결정할까요?");
                    duration("누르고 있을 시간",null,"hold");
                    duration("다음 터치까지 쉬는 시간",null,"block");
                    row("마우스와 방향키",null,"",false,()->show(ADVANCED));
                    playLink();
                    break;
                }
                if (mode.current()==1) {
                    heading("스캔 설정");
                    boolean manual=mode.prefs.getBoolean("manual",false);

                    if (!InputMode.focused(mode.prefs)) toggle("줄부터 고르기",SelectionTerms.MATRIX,"rows");
                    toggle("한국어 미리듣기",null,"speak");
                    row("스위치 연결",manual?SelectionTerms.STEP:SelectionTerms.AUTO,manual?"두 개":"한 개",false,()->show(ADVANCED));
                    section("화면");
                    sizeOption();
                    row("스캔 선택 버튼 위치",null,mode.prefs.getBoolean("topControls",false) ? "위쪽" : "아래쪽",false,()->chooseSetting("topControls"));
                    playLink();
                    break;
                }
                heading("얼마나 밀까요?");
                exampleLink(22);
                note(SelectionTerms.explain("그림 쪽으로 밀고 떼면 골라요. 오른쪽 → 은 다음 쪽이에요.",SelectionTerms.RELEASE));
                String[] labels={"보통 거리","짧게 밀기"};
                for (int i=0;i<labels.length;i++) {
                    int j=i;
                    row(labels[i],null,null,mode.shortMove()==(i==1),()->{
                        mode.shortMove(j==1);
                        show(detailParent);
                    });
                }
                break;
            case FIXED:
                heading("어떤 말을 고정할까요?");
                exampleLink(8);
                note(InputMode.focused(mode.prefs) ? "한 장씩 볼 때는 고정한 말이 영역보다 먼저 나와요." :
                        "직접 누르기와 스캐닝에서 함께 써요. 스캔은 빈자리를 건너뛰어요.");
                Shortcuts list=new Shortcuts(cards,mode.prefs);
                for (int i=0;i<Shortcuts.SIZE;i++) {
                    int pos=i;
                    Cards.Card word=list.get(i);
                    row((i+1)+"번 자리",null,word==null ? "말 고르기" : word.label,false,
                            ()->list.edit(this,pos,()->show(FIXED)),word);
                }
                button("완료",()->show(SETTINGS));
                break;
            case EDIT_OPTION:
            case STYLE:
                guided(true);
                break;
            case CONNECT:
                heading(enabled ? "그림키보드로 바꿀까요?" : "키보드를 켜 볼까요?");
                note(enabled ? "목록에서 그림키보드를 골라 주세요." : "설정에서 그림키보드를 켠 다음\n이 화면으로 돌아오세요.");
                button(enabled ? "그림키보드 선택하기" : "설정 열기",this::connect);
                break;
            case TRY:
                heading("한번 써 볼까요?");
                if (Deck.active(mode.prefs)) note("내 카드에서 원하는 말을 골라 보세요.");
                else if(mode.current()==1 && mode.prefs.getBoolean("manual",false))
                    note("다음으로 옮기고 선택을 눌러 보세요.");
                else if(mode.prefs.contains(Library.KEY))note("종류를 고르고 그 안에서 그림을 골라 보세요.");
                else note(new String[]{"음식을 누르고 물을 눌러 보세요.","시작을 누르고 음식과 물에 노란 테두리가 오면 선택을 누르세요.","오른쪽 위로 밀어 음식을 고른 다음 위로 밀어 물을 골라요."}[mode.current()]);
                field(scroll);
                button("완료",this::done);
                break;
            default:
                heading("그림키보드");
                TextView easyStart=ui.button("쉬운 설정으로 시작하기",WHITE,FOREST,this::beginEasy);
                easyStart.setMinHeight(dp(64));easyStart.setTextSize(19);
                page.addView(easyStart,-1,-2);
                space(12);
                practiceBlock(scroll,easyStart);
                LinearLayout outer=page;
                homeLinks=ui.column();
                page.addView(homeLinks,-1,-2);
                page=homeLinks;
                space(24);
                homeCard("설정","키보드 상세 설정",InputMode.NAMES[mode.current()]+(Deck.active(mode.prefs) ? " · 한 단계" : " · 두 단계"),()->show(SETTINGS));
                homeCard("그림","카드와 분류 만들기",null,()->startActivityForResult(new Intent(this,LibraryEditor.class),81));
                if(Deck.active(mode.prefs))homeCard("내 카드","내 카드",Deck.saved(cards,mode.prefs).size()+"장",()->openDeck(HOME));
                page=outer;
        }
        page.setFocusableInTouchMode(true);
        setContentView(frame);
        page.requestFocus();

    }

    private void homeCard(String icon,String title,String summary,Runnable click){
        LinearLayout box=new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(18),dp(17),dp(16),dp(17));
        box.setMinimumHeight(dp(76));
        ui.surface(box,MIST);
        ImageView symbol=new ImageView(this);
        symbol.setImageDrawable(new Visuals.Symbol(icon,FOREST));
        box.addView(symbol,dp(26),dp(26));
        box.addView(new Space(this),dp(16),1);
        LinearLayout labels=ui.column();
        labels.addView(text(title,18,INK,true));
        if(summary!=null){ui.gap(labels,3);labels.addView(text(summary,15,MUTED,false));}
        box.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        box.addView(text("›",25,MUTED,false));
        box.setFocusable(true);
        box.setContentDescription(title+(summary==null?"":", "+summary));
        box.setOnClickListener(v->click.run());
        page.addView(box,-1,-2);space(12);
    }
    private void preset(String title,String info,int method,int path,String ids){
        info=SelectionTerms.explain(info,ids.equals("14")?SelectionTerms.TIME:SelectionTerms.method(method));
        LinearLayout box=ui.column();
        ui.surface(box,MIST);
        box.setPadding(dp(16),dp(12),dp(16),dp(12));
        box.addView(text(title,19,INK,true));
        box.addView(text(info,15,MUTED,false));
        LinearLayout line=new LinearLayout(this);
        line.setGravity(Gravity.CENTER);
        for(Cards.Card c:Deck.words(samples,ids)){
            TextView t=text("",14,INK,true);
            t.setGravity(Gravity.CENTER);
            photos.show(t,c,photos.style(c),dp(50),c.label);
            line.addView(t,dp(78),-2);
        }
        if(method==1)line.getChildAt(0).setForeground(new ScanController.Marker(dp(1)));
        box.addView(line);
        box.setFocusable(true);
        box.setContentDescription(title+", "+info);
        box.setOnClickListener(v->{
            easy.d.clear();
            easy.d.putInt("origin",INTRO);
            easy.d.putInt("method",method);
            easy.d.putInt("path",path);
            if(method==1)easy.d.putInt("scanView",1);
            if(method==0)easy.d.putInt("dwell",ids.equals("14")?1000:0);
            easy.d.putInt("step",1);
            easy.d.putBoolean("presetStart",true);
            show(EASY);
        });
        page.addView(box);space(12);
    }
    private void beginEasy(){
        easy.d.clear();
        easy.d.putInt("origin",screen);
        show(EASY);
    }
    private void cancelEasy(){
        int parent=easy.d.getInt("origin",HOME);
        easy.d.clear();
        show(parent);
    }
    private void optionLink(String k,String title){
        String summary=k.equals("release")?easy.value(k):k.equals("erase")?(easy.initial(k)==1?"카드 한 장씩":"한 글자씩"):(easy.initial(k)==1?"켜짐":"꺼짐");
        row(title,null,summary,false,()->{easy.d.clear();choice=k;show(EDIT_OPTION);});
    }
    private void addProgress(LinearLayout nav){
        // Presets start at the path question. Back to method restores the full route.
        int offset=easy.d.getBoolean("presetStart")?1:0;
        int current=easy.d.getInt("step")+1-offset;
        int total=easy.route().size()-offset;
        View track=new View(this){
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas){
                float radius=getHeight()/2f;
                paint.setColor(TINT);
                canvas.drawRoundRect(0,0,getWidth(),getHeight(),radius,radius,paint);
                paint.setColor(FOREST);
                canvas.drawRoundRect(0,0,getWidth()*current/(float)total,getHeight(),radius,radius,paint);
            }
        };
        track.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        nav.addView(track,new LinearLayout.LayoutParams(0,dp(5),1));
        TextView count=ui.label(current+"/"+total+" 단계",14,FOREST);
        count.setPadding(dp(12),0,dp(8),0);
        count.setContentDescription("쉬운 설정, 전체 "+total+"단계 중 "+current+"단계"
                +(current==total?", 마지막 확인":""));
        count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        nav.addView(count);
    }

    private void guided(boolean styleOnly){
        java.util.List<String> steps=easy.route();
        int i=easy.d.getInt("step");
        String key=screen==EDIT_OPTION?choice:styleOnly?"style":steps.get(i);
        boolean review=key.equals("review");
        heading(easy.title(key));
        int lesson=easy.lesson(key);
        if(lesson>=0){
            String demo=key.equals("method") ? Easy.METHODS[easy.get(key)] : Examples.title(lesson);
            TextView link=ui.button("▷  "+demo+" 예시 보기",FOREST,TINT,()->explain(lesson,easy.value(key)));
            link.setTag("demo"+lesson);page.addView(link);
            space(16);
        }
        if(key.equals("path") && !mode.prefs.contains("deck") && !easy.d.containsKey("picked"))
            note("처음엔 추천 10장으로 바로 골라 보세요.");
        if(key.equals("speed"))speedPanel();
        else easy.draw(page,key,()->{
            int y=scroller.getScrollY();
            boolean focus=!page.isInTouchMode();
            show(screen);
            if(focus){
                View selected=page.findViewWithTag("easySelected");
                if(selected!=null)selected.requestFocus();
            }
            ScrollView target=scroller;
            target.post(()->target.scrollTo(0,y));
        },()->openDeck(EASY));
        page.addView(new Space(this),new LinearLayout.LayoutParams(-1,0,1));
        space(12);
        LinearLayout actions=new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        if(!review && !styleOnly){
            TextView skip=ui.button("건너뛰기",MUTED,WHITE,()->{
                easy.d.remove(key);
                if(key.equals("path"))easy.d.remove("picked");
                easy.d.putInt("step",i+1);show(EASY);
            });
            skip.setContentDescription("이 질문 건너뛰기, 기존 값 유지");
            actions.addView(skip,new LinearLayout.LayoutParams(0,-2,1));
            actions.addView(new Space(this),dp(10),1);
        }
        TextView next=ui.button(styleOnly?"확인":review?"적용하기":"다음",WHITE,FOREST,()->{
            if(screen==EDIT_OPTION){
                easy.apply();
                easy.d.clear();
                show(key.equals("release")?DETAIL:SETTINGS);
            }else if(styleOnly){
                photos.setBase(Easy.STYLES[easy.get("style")]);
                easy.d.clear();show(SETTINGS);
            }else if(!review){
                easy.d.putInt("step",i+1);show(EASY);
            }else{
                if(easy.get("path")==0 && easy.count()==0){
                    Toast.makeText(this,"한 단계에서 쓸 그림을 직접 골라 주세요.",Toast.LENGTH_SHORT).show();
                    openDeck(EASY);return;
                }
                easy.apply();
                easy.d.clear();
                if(tour)guide.edit().putBoolean("seen",true).apply();
                show(tour?(active?TRY:CONNECT):HOME);
            }
        });
        next.setMinHeight(dp(56));
        actions.addView(next,new LinearLayout.LayoutParams(0,-2,1.65f));
        page.addView(actions);
    }

    private void pathChoice(boolean single) {
        Runnable go=()->{
            if (single) openDeck(STEPS);
            else {
                mode.prefs.edit().putBoolean("singleStep",false).apply();
                show(tour?MODE:SETTINGS);
            }
        };
        LinearLayout box=ui.column();
        box.setFocusable(true);
        ui.surface(box,MIST);
        box.setPadding(dp(18),dp(14),dp(18),dp(14));
        String label=single?"그림을 바로 골라요":"종류부터 골라요";
        String sub=single?Easy.DIRECT:SelectionTerms.explain(Easy.GROUP,mode.current()==1?SelectionTerms.GROUP:"");
        box.addView(text(label,20,INK,true));
        box.addView(text(sub,15,MUTED,false));
        ui.gap(box,12);
        LinearLayout line=new LinearLayout(this);
        line.setGravity(Gravity.CENTER);
        Cards.Card water=sampleCard();
        for (int i=0;i<2;i++) {
            if (i==0 && single) continue;
            if (i==1 && !single) line.addView(text("   →   ",18,FOREST,true));
            Cards.Card c=i==0?samples.areas.get(1):water;
            TextView t=text("",14,INK,true);
            t.setGravity(Gravity.CENTER);
            photos.show(t,c,photos.style(c),dp(54),c.label);
            line.addView(t,dp(80),-2);
        }
        line.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        box.addView(line,-1,-2);
        box.setContentDescription(label+", "+sub);
        box.setOnClickListener(v->go.run());
        page.addView(box,-1,-2);
    }

    private void setLayout(boolean wheel) {
        mode.prefs.edit().putBoolean(mode.current()==1 ? "scanWheel" : "touchWheel",wheel).apply();
        show(DETAIL);
    }

    private void threshold(String title,String key,int[] choices,String unit){
        int now=mode.prefs.getInt(key,choices[0]);
        row(title,null,now+unit,false,()->{
            String[] labels=new String[choices.length];
            for(int i=0;i<labels.length;i++)labels[i]=choices[i]+unit;
            new android.app.AlertDialog.Builder(this).setTitle(title)
                .setItems(labels,(d,i)->{
                    mode.prefs.edit().putInt(key,choices[i]).apply();
                    show(SEND_OPTIONS);
                }).setNegativeButton("취소",null).show();
        });
    }
    private void sendOptions(){
        heading("한 단어를 고르면 바로 보낼까요?");
        boolean auto=mode.prefs.getBoolean("autoSend",false);
        boolean guard=mode.prefs.getBoolean("guard",true);
        note("켜면 빈 칸에 고른 카드 한 장이 확인 없이 전송돼요. 잘못 누르거나 연달아 누르면 같은 말이 여러 번 갈 수 있어요.");
        exampleLink(28);
        row("자동 보내기","보내기 지원 앱에서만 작동해요. 보호된 카드와 머무르기로 고른 말은 직접 보내요.",auto?"켬":"끔",auto,()->{
            mode.prefs.edit().putBoolean("autoSend",!auto).apply();show(SEND_OPTIONS);
        });
        section("반복 전송 줄이기");
        row("도배 방지",guard?"기준에 닿은 시도부터 자동 보내기만 쉬어요.":"반복해서 바로 전송될 수 있어요.",guard?"켬":"끔",guard,()->{
            mode.prefs.edit().putBoolean("guard",!guard).apply();show(SEND_OPTIONS);
        });
        if(guard){
            threshold("같은 카드 연속","same",new int[]{3,2,4,5},"회");
            threshold("또는 10초 안에","total",new int[]{6,4,5,8,10},"회");
            threshold("쉬는 시간","pause",new int[]{30,10,20,60},"초");
            note("쉬는 동안에도 쓰기, 지우기, 직접 보내기는 할 수 있어요. 남은 말은 나중에 자동으로 보내지 않아요.");
        }
        button("완료",()->show(SETTINGS));
    }

    private void speedRow() {
        row("스캔 속도",null,InputMode.SPEEDS[mode.speed()]+"마다",false,()->{
            easy.d.clear();speedParent=screen;
            show(SPEED);
        });
    }

    private void speedScreen() {
        heading("얼마나 천천히 넘어갈까요?");
        speedPanel();
        button("적용하기",()->{mode.speed(easy.get("speed")); easy.d.clear(); show(speedParent);});
    }

    private void speedPanel(){
        note("시간이 길수록 한 그림에 오래 머물러요.");
        LinearLayout samples=new LinearLayout(this);
        samples.setBaselineAligned(false);
        for (int i=0;i<3;i++) {
            Cards.Card card=this.samples.areas.get(i);
            TextView tile=text("",15,INK,true);
            tile.setGravity(Gravity.CENTER);
            tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            photos.show(tile,card,photos.style(card),dp(54),card.label);
            samples.addView(tile,new LinearLayout.LayoutParams(0,dp(116),1));
        }
        samples.setContentDescription("노란 테두리로 보는 스캔 속도 예시");
        page.addView(samples,-1,-2);
        TextView control=ui.button("미리보기 멈춤",FOREST,WHITE,()->{});
        control.setOnClickListener(v->{
            if (control.isSelected()) {
                control.setSelected(false);
                control.setText("미리보기 멈춤");
                preview.run();
            } else {
                control.setSelected(true);
                control.setText("미리보기 재생");
                timer.removeCallbacks(preview);
            }
        });
        if(!Examples.motionAllowed(this)){
            control.setText("다음 그림 보기");
            control.setOnClickListener(v->preview.run());
        }
        page.addView(control,-1,-2);
        space(26);
        TextView value=text("",32,FOREST,true);
        value.setGravity(Gravity.CENTER);
        value.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        page.addView(value,-1,-2);
        space(16);
        LinearLayout keys=new LinearLayout(this);
        TextView faster=ui.button("−  더 빠르게",FOREST,TINT,()->{});
        TextView slower=ui.button("＋  더 천천히",FOREST,TINT,()->{});
        keys.addView(faster,new LinearLayout.LayoutParams(0,dp(64),1));
        keys.addView(new Space(this),dp(10),1);
        keys.addView(slower,new LinearLayout.LayoutParams(0,dp(64),1));
        page.addView(keys,-1,-2);
        space(18);
        note("0.5초부터 6초까지 0.5초씩 바꿀 수 있어요.");
        preview=new Runnable() {
            int pos;
            public void run() {
                for (int i=0;i<3;i++) samples.getChildAt(i).setForeground(
                        i==pos ? new ScanController.Marker(dp(1)) : null);
                pos=(pos+1)%3;
                if (Examples.motionAllowed(Setup.this) && !control.isSelected()) timer.postDelayed(this,InputMode.DELAYS[easy.get("speed")]);
            }
        };
        Runnable refresh=()->{
            int i=easy.get("speed");
            value.setText(InputMode.SPEEDS[i]);
            faster.setEnabled(i>0);
            slower.setEnabled(i<InputMode.DELAYS.length-1);
            faster.setAlpha(faster.isEnabled()?1f:0.45f);
            slower.setAlpha(slower.isEnabled()?1f:0.45f);
            timer.removeCallbacks(preview);
            preview.run();
        };
        faster.setOnClickListener(v->{ easy.d.putInt("speed",easy.get("speed")-1); refresh.run(); });
        slower.setOnClickListener(v->{ easy.d.putInt("speed",easy.get("speed")+1); refresh.run(); });
        refresh.run();
    }

    @Override protected void onPause() {
        if (preview!=null) timer.removeCallbacks(preview);
        if (movie!=null) movie.pause();
        super.onPause();
    }

    private void sizeOption() {
        boolean focused=InputMode.focused(mode.prefs);
        row("카드 보기",focused && mode.current()==1 ? "줄 선택은 격자에서만 써요." : null,
                focused ? "한 장씩" : "격자",false,()->show(LAYOUT));
        if (!focused) row("카드 크기",null,InputMode.SIZES[InputMode.size(mode.prefs)],false,()->show(SIZE));
    }

    private void keyOption(boolean move) {
        String title=move ? "다음 키" : "선택 키";
        int code=ScanController.code(mode.prefs,move);
        int i=0;
        while (i<ScanController.CODES.length && code!=ScanController.CODES[i]) i++;
        row(title,null,ScanController.KEYS[i],false,()->{
            new android.app.AlertDialog.Builder(this).setTitle(title)
                .setItems(ScanController.KEYS,(d,index)->{
                    int newCode=ScanController.CODES[index];
                    SharedPreferences.Editor settings=mode.prefs.edit();
                    if (newCode==ScanController.code(mode.prefs,!move))
                        settings.putInt(move ? "pickKey" : "moveKey",code);
                    settings.putInt(move ? "moveKey" : "pickKey",newCode).apply();
                    show(ADVANCED);
                }).setNegativeButton("취소",null).show();
        });
        assist(move?20:21);
    }

    private void toggle(String title,String desc,String key) {
        boolean on=mode.prefs.getBoolean(key,false);
        row(title,desc,on ? "켬" : "끔",on,()->{
            mode.prefs.edit().putBoolean(key,!on).apply();
            show(screen);
        });
        assist(key.equals("rows")?3:key.equals("speak")?9:2);
    }

    private void duration(String title,String desc,String key) {
        boolean dwell=key.equals("dwell");
        int[] ms=dwell ? new int[]{0,500,1000,1500,2000,3000} : new int[]{0,300,500,1000,1500};
        String[] labels=dwell ? new String[]{"끔","0.5초","1초","1.5초","2초","3초"}
                : new String[]{"없음","0.3초","0.5초","1초","1.5초"};
        int index=java.util.Arrays.binarySearch(ms,mode.prefs.getInt(key,0));
        row(title,desc,labels[Math.max(0,index)],false,()->chooseSetting(key));
        assist(dwell?10:key.equals("hold")?6:7);
    }

    private void chooseSetting(String key) { choice=key; show(CHOICE); }

    private void actionPlacement(){
        heading("지우기와 보내기를 어디에 둘까요?");
        note("모든 입력 방식에 함께 적용돼요.");
        for(int n=1;n<=2;n++){
            final int edge=n;
            LinearLayout panel=ui.column();
            boolean selected=draftEdge==n;
            ui.surface(panel,selected?TINT:MIST);
            panel.setPadding(dp(15),dp(10),dp(15),dp(12));
            panel.addView(text(EDGES[n]+(selected?"  ✓":""),17,selected?FOREST:INK,true));
            ui.gap(panel,6);
            LinearLayout pictures=new LinearLayout(this);
            for(Cards.Card card:Deck.words(samples,"14,52,15")){
                TextView t=text("",13,INK,true);t.setGravity(Gravity.CENTER);
                photos.show(t,card,photos.base(),dp(40),card.label);
                pictures.addView(t,new LinearLayout.LayoutParams(0,-2,1));
            }
            LinearLayout actions=new LinearLayout(this);
            for(String label:new String[]{"지우기","보내기"}){
                TextView t=text(label,15,FOREST,true);t.setGravity(Gravity.CENTER);
                ui.surface(t,WHITE);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
                t.setMinHeight(dp(36));lp.setMargins(dp(3),0,dp(3),0);actions.addView(t,lp);
            }
            panel.addView(n==1?actions:pictures);ui.gap(panel,6);panel.addView(n==1?pictures:actions);
            panel.setFocusable(true);panel.setSelected(selected);
            panel.setContentDescription("그림 "+EDGES[n]+(selected?", 선택됨":""));
            panel.setOnClickListener(v->{draftEdge=edge;show(CHOICE);});
            page.addView(panel,-1,-2);space(10);
        }
        row("기존 위치","입력 방식별 원래 배치를 사용해요.",null,draftEdge==0,()->{draftEdge=0;show(CHOICE);});
        button("적용하기",()->{mode.prefs.edit().putInt(EDGE,draftEdge).apply();show(SETTINGS);});
    }
    private void choiceScreen() {
        if(EDGE.equals(choice)){actionPlacement();return;}
        boolean place="topControls".equals(choice);
        boolean dwell="dwell".equals(choice);
        heading(place ? "스캔 선택 버튼을 어디에 둘까요?" : dwell ? "얼마나 머무를까요?" :
                choice.equals("hold") ? "얼마나 누를까요?" : "얼마나 쉬어 갈까요?");
        exampleLink(place?1:dwell?10:choice.equals("hold")?6:7);
        if (dwell) {
            note("지우기는 한 번 머물러요. 보내기는 한 번 머물고 아래 그림 쪽으로 살짝 나갔다 5초 안에 다시 머물러요. 기기 자동 클릭이 켜지면 기기 설정을 따라요.");
            exampleLink(29);
        }
        int[] times=place ? new int[]{0,1} : dwell ? new int[]{0,500,1000,1500,2000,3000} : new int[]{0,300,500,1000,1500};
        int current=place ? (mode.prefs.getBoolean(choice,false)?1:0) : mode.prefs.getInt(choice,0);
        for (int time:times) {
            String name=place ? (time==0 ? "아래쪽" : "위쪽") : time==0 ? "끔" :
                    (time%1000==0 ? String.valueOf(time/1000) : String.valueOf(time/1000f))+"초";
            row(name,null,null,time==current,()->{
                if (place) mode.prefs.edit().putBoolean(choice,time==1).apply();
                else mode.prefs.edit().putInt(choice,time).apply();
                show(dwell?ADVANCED:DETAIL);
            });
        }
    }

    private void assist(int topic){
        int last=page.getChildCount()-1;
        View option=page.getChildAt(last);
        page.removeViewAt(last);
        LinearLayout pair=new LinearLayout(this);
        pair.setGravity(Gravity.CENTER_VERTICAL);
        pair.addView(option,new LinearLayout.LayoutParams(0,-2,1));
        TextView link=ui.button("예시",FOREST,WHITE,()->explain(topic));
        link.setTextSize(15);
        link.setContentDescription(Examples.title(topic)+" 예시 보기");
        link.setTag("demo"+topic);
        pair.addView(link,dp(52),-2);
        page.addView(pair);
    }
    private void exampleLink(int topic){
        TextView link=ui.button("▷  예시 보기",FOREST,TINT,()->explain(topic));
        link.setTag("demo"+topic);
        page.addView(link);
        space(12);
    }
    private void deckExamples(){
        int[] ids={23,24,25,26};
        String[] items={"그림 담기와 빼기","순서 바꾸기","한 장만 모양 바꾸기","추천 10장"};
        android.app.AlertDialog d=new android.app.AlertDialog.Builder(this).setTitle("어떤 예시를 볼까요?")
                .setItems(items,(dialog,i)->explain(ids[i])).setNegativeButton("닫기",null).create();
        d.show();d.getWindow().setDimAmount(.16f);
    }
    private String current(int id){
        switch(id){
            case 0:return easy.value("speed");
            case 1:return easy.value("position");
            case 2:case 3:case 9:return mode.prefs.getBoolean(id==2?"manual":id==3?"rows":"speak",false)?"켬":"끔";
            case 4:return InputMode.SIZES[InputMode.size(mode.prefs)];
            case 28:return mode.prefs.getBoolean("autoSend",false)?"켬":"끔";
            case 29:return easy.value("dwell");
            case 30:case 5:return easy.value("release");
            case 6:case 7:
                int ms=mode.prefs.getInt(id==6?"hold":"block",0);
                return ms==0?"없음":ms/1000f+"초";
            case 8:return new Shortcuts(cards,mode.prefs).count()+"개 고정";
            case 10:return easy.value("dwell");
            case 12:case 13:case 15:return easy.value("method");
            case 31:case 32:case 14:return InputMode.focused(mode.prefs)?"한 장씩":"격자";
            case 16:return easy.value("erase");
            case 17:return easy.value("repeat");
            case 18:return easy.value("path");
            case 19:return easy.value("style");
            case 20:case 21:
                int code=ScanController.code(mode.prefs,id==20);
                for(int i=0;i<ScanController.CODES.length;i++)if(ScanController.CODES[i]==code)return ScanController.KEYS[i];
                return "";
            case 22:return easy.value("drag");
            case 23:case 24:case 26:return editor==null?"":editor.total()+"장";
            default:return "";
        }
    }
    private void explain(int id){explain(id,current(id));}
    private void explain(int id,String value){
        if(sheet!=null && sheet.isShowing())return;
        if(preview!=null)timer.removeCallbacks(preview);
        android.content.res.Configuration cfg=getResources().getConfiguration();
        boolean wide=cfg.screenWidthDp>=580 && cfg.screenHeightDp<520;
        int width=Math.min(wide?710:424,cfg.screenWidthDp-24);
        int side=wide?Math.min(284,Math.min(width*42/100,cfg.screenHeightDp-70)):Math.min(width-36,342);
        android.app.Dialog modal=new android.app.Dialog(this);
        sheet=modal;
        modal.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView viewport=new ScrollView(this);
        LinearLayout content=ui.column();
        if(wide)content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(18),dp(18),dp(18),dp(18));
        LinearLayout words=wide?ui.column():content;
        TextView title=text(Examples.title(id),22,INK,true);
        if(Build.VERSION.SDK_INT>=28)title.setAccessibilityHeading(true);
        words.addView(title);
        ui.gap(words,6);
        words.addView(text(SelectionTerms.explain(Examples.note(id),SelectionTerms.example(id)),15,MUTED,false));
        if(!value.isEmpty()){
            ui.gap(words,8);words.addView(text("현재 선택  "+value,14,FOREST,true));
        }
        ui.gap(words,16);
        Examples scene=new Examples(ui,photos,samples,id);
        movie=scene;
        content.addView(scene,dp(side),dp(side*(scene.paired()?105:86)/100));
        if(wide){
            content.addView(new Space(this),dp(20),1);
            content.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        }else ui.gap(content,16);
        LinearLayout buttons=new LinearLayout(this);
        buttons.addView(scene.playButton(),new LinearLayout.LayoutParams(0,-2,1.25f));
        buttons.addView(new Space(this),dp(8),1);
        buttons.addView(ui.button("닫기",WHITE,FOREST,modal::dismiss),new LinearLayout.LayoutParams(0,-2,1));
        words.addView(buttons);
        viewport.addView(content);
        modal.setContentView(viewport);
        Window window=modal.getWindow();
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
        bg.setColor(WHITE);bg.setCornerRadius(dp(23));window.setBackgroundDrawable(bg);
        window.setDimAmount(.19f);
        modal.setOnDismissListener(d->{
            scene.close();
            if(sheet==modal){sheet=null;movie=null;}
            if(preview!=null && !isFinishing() && !isDestroyed())preview.run();
        });
        modal.show();
        window.setLayout(dp(width),-2);
        scene.startDemo();
    }
    @Override protected void onDestroy(){
        if(sheet!=null)sheet.dismiss();
        timer.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private String detail() {
        return mode.current()==1 ? InputMode.SPEEDS[mode.speed()] : mode.shortMove() ? "짧게 밀기" : "보통 거리";
    }

    private Cards.Card sampleCard() {
        for (Cards.Card group:this.samples.areas)
            for (Cards.Card c:group.children) if (c.id.equals("14")) return c;
        return cards.areas.get(0).children.get(0);
    }

    private void practiceBlock(ScrollView scroll,TextView easyStart) {
        TextView open=ui.button("AAC 키보드 테스트하기",FOREST,TINT,()->{
            if(!active){show(CONNECT);return;}
            practice.setVisibility(View.VISIBLE);
            practice.requestFocus();
            practice.post(()->keyboard.showSoftInput(practice,InputMethodManager.SHOW_IMPLICIT));
        });
        open.setMinHeight(dp(60));
        open.setTextSize(18);
        page.addView(open,-1,-2);
        if(!active)return;
        field(scroll);
        practice.setVisibility(View.GONE);
        EditText editor=practice;
        finishPractice=()->{
            if (editor!=practice || keyboardWasVisible) return;
            editor.clearFocus();
            editor.setVisibility(View.GONE);
            open.setText("AAC 키보드 테스트하기");
            scroll.scrollTo(0,0);
        };
        practice.setOnFocusChangeListener((v,focused)->{
            if (homeLinks!=null) homeLinks.setVisibility(focused ? View.GONE : View.VISIBLE);
            open.setVisibility(focused ? View.GONE : View.VISIBLE);
            easyStart.setVisibility(focused ? View.GONE : View.VISIBLE);
        });

    }

    private void samples(String style) {
        LinearLayout strip=new LinearLayout(this);
        strip.setBaselineAligned(false);
        Cards.Card food=cards.areas.get(0);
        for (Cards.Card group:this.samples.areas) if ("13".equals(group.id)) food=group;
        for (Cards.Card item:food.children.subList(0,Math.min(3,food.children.size()))) {
            TextView t=text("",16,INK,true);
            t.setGravity(Gravity.CENTER);
            t.setCompoundDrawablePadding(dp(10));
            photos.show(t,item,style,dp(Math.min(88,(getResources().getConfiguration().screenWidthDp-64)/3)),item.label);
            strip.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        }
        page.addView(strip);
    }

    private void field(ScrollView scroll) {
        EditText e=new EditText(this);
        practice=e;
        e.setId(android.R.id.edit);
        e.setSaveEnabled(false);
        if(Build.VERSION.SDK_INT>=26)e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setText(draft);
        e.setSelection(draft.length());
        e.setHint("고른 말이 여기에 보여요");
        e.setHintTextColor(MUTED);
        e.setTextColor(INK);
        e.setTextSize(18);
        e.setPadding(dp(18),dp(18),dp(18),dp(18));
        e.setMaxLines(3);
        e.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_ACTION_SEND);
        e.setOnEditorActionListener((v,action,event)->{
            if(action!=EditorInfo.IME_ACTION_SEND)return false;
            if(e.length()>0){
                e.setText("");
                e.setHint("보내기 연습 완료 · 실제 전송은 없어요");
                e.announceForAccessibility(e.getHint());
            }
            return true;
        });
        ui.surface(e,MIST);
        page.addView(e,-1,-2);
        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if (e.hasFocus() && b-t!=ob-ot)
                scroll.post(()->scroll.scrollTo(0,Math.max(0,e.getTop()-(scroll.getHeight()-e.getHeight())/2)));
        });
    }

    private void done() {
        easy.d.clear();
        guide.edit().putBoolean("seen",true).apply();
        tour=false;
        show(HOME);
    }

    private void connect() {
        if (enabled) keyboard.showInputMethodPicker();
        else startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
    }

    private void status() {
        boolean wasEnabled=enabled, wasActive=active;
        enabled=active=false;
        String current=Settings.Secure.getString(getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);
        for (InputMethodInfo method:keyboard.getEnabledInputMethodList()) {
            if (method.getPackageName().equals(getPackageName())) {
                enabled=true;
                active=method.getId().equals(current);
            }
        }
        if (page!=null && (enabled!=wasEnabled || active!=wasActive)) {
            if (screen==CONNECT && active) show(TRY);
            else if (screen==CONNECT || screen==HOME) show(screen);
        }
    }

    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==81 && result==RESULT_OK){
            cards=photos.readCards();
            easy=new Easy(ui,photos,cards,mode,null);
            show(screen);
        }
    }

    @Override protected void onResume() { super.onResume(); status();
        if (preview!=null && sheet==null) { timer.removeCallbacks(preview); preview.run(); } }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) status();
    }

    @Override public void onBackPressed() {
        if (screen==HOME || screen==INTRO) { super.onBackPressed(); return; }
        if(screen==EASY){
            int i=easy.d.getInt("step");
            if(i==0)cancelEasy();
            else {
                if(i==1)easy.d.remove("presetStart");
                easy.d.putInt("step",i-1);show(EASY);
            }
        }
        else if(tour && (screen==TRY || screen==CONNECT))done();
        else if(screen==STYLE){easy.d.clear();show(SETTINGS);}
        else if(screen==EDIT_OPTION){easy.d.clear();show("release".equals(choice)?DETAIL:SETTINGS);}

        else if (screen==DECK) show(deckParent);
        else if (screen==CHOICE) show(EDGE.equals(choice)?SETTINGS:"dwell".equals(choice)?ADVANCED:DETAIL);
        else if (screen==SPEED) { easy.d.clear(); show(speedParent); }
        else if (screen==SIZE || screen==LAYOUT || screen==ADVANCED || screen==DEMOS) show(DETAIL);
        else if (screen==DETAIL) show(detailParent);
        else if (screen==SETTINGS || !tour && screen==CONNECT) show(HOME);
        else if (!tour) show(SETTINGS);
        else if (screen==STEPS) show(INTRO);
        else if (screen==MODE) show(Deck.active(mode.prefs)?DECK:STEPS);
        else show(screen==TRY ? STYLE : screen-1);
    }
}
