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
    private static final int HOME=0, INTRO=1, MODE=2, STYLE=3, CONNECT=4, TRY=5, DETAIL=6, FIXED=7, SIZE=8, SPEED=9, HELP=10, CHOICE=11, LAYOUT=12;
    private static final String[] STYLES={Cards.DRAWING,Cards.PHOTO,Cards.ORIGINAL};
    private static final String[] NAMES={"그림","실사","이모지"};
    private int screen, speedParent, topic, fromScreen, fromY;
    private ScrollView scroller;
    private String choice;
    private Runnable preview;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private boolean tour, enabled, active;
    private Ui ui;
    private Photos photos;
    private Cards cards;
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
        guide=getSharedPreferences("guide",MODE_PRIVATE);
        status();
        boolean existing=enabled || !getSharedPreferences("input_mode",0).getAll().isEmpty()
                || !getSharedPreferences("card_style",0).getAll().isEmpty();
        tour=state==null ? !guide.getBoolean("seen",existing) : state.getBoolean("tour");
        if (!tour && !guide.contains("seen")) guide.edit().putBoolean("seen",true).apply();
        if (state!=null) {
            topic=state.getInt("topic");
            fromScreen=state.getInt("fromScreen");
            fromY=state.getInt("fromY");
            choice=state.getString("choice");
        }
        if (state!=null) speedParent=state.getInt("speedParent");
        if (state!=null) draft=state.getString("draft","");
        show(state==null ? (tour ? INTRO : HOME) : state.getInt("screen"));
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("topic",topic);
        b.putInt("fromScreen",fromScreen);
        b.putInt("fromY",fromY);
        b.putString("choice",choice);
        b.putInt("screen",screen);
        b.putInt("speedParent",speedParent);
        b.putBoolean("tour",tour);
        b.putString("draft",practice==null ? draft : practice.getText().toString());
    }

    private int dp(int n) { return ui.dp(n); }
    private void space(int n) { ui.gap(page,n); }

    private TextView text(String s,int size,int color,boolean bold) {
        TextView t=ui.label(s,size,color);
        if (!bold) t.setTypeface(Typeface.DEFAULT);
        t.setLineSpacing(dp(3),1);
        t.setLetterSpacing(-0.025f);
        t.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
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
            TextView sample=text("",14,INK,false);
            sample.setGravity(Gravity.CENTER);
            sample.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            photos.show(sample,sampleCard(),photos.style(sampleCard()),dp(34+16*i),"");
            line.addView(sample,dp(76),dp(80));
            line.addView(new Space(this),dp(14),1);
        }
        if (screen==STYLE && value==null) {
            int index=java.util.Arrays.asList(NAMES).indexOf(title);
            TextView sample=text("",15,INK,false);
            sample.setGravity(Gravity.CENTER);
            sample.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            photos.show(sample,sampleCard(),STYLES[index],dp(50),"");
            if (index==2) {
                sample.setText(sampleCard().emoji);
                sample.setTextSize(34);
            }
            line.addView(sample,dp(64),dp(60));
            line.addView(new Space(this),dp(14),1);
        }
        LinearLayout copy=ui.column();
        copy.addView(text(title,18,selected ? BLUE : INK,true));
        if (detail!=null) {
            ui.gap(copy,4);
            copy.addView(text(detail,14,MUTED,false));
        }
        line.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        TextView end=text(value==null ? (selected ? "✓" : "") : value+"  ›",
                value==null ? 24 : 16,selected ? BLUE : MUTED,selected);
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
        int help=Examples.index(title);
        if (help<0 || value==null || screen==CHOICE) {
            page.addView(line,-1,-2);
            return;
        }
        LinearLayout pair=new LinearLayout(this);
        pair.setGravity(Gravity.CENTER_VERTICAL);
        pair.addView(line,new LinearLayout.LayoutParams(0,-2,1));
        TextView info=ui.button("?",BLUE,WHITE,()->explain(help));
        info.setContentDescription(title+" 비교 도움말");
        info.setTextSize(18);
        android.graphics.drawable.GradientDrawable circle=new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circle.setColor(TINT);
        info.setBackground(new android.graphics.drawable.InsetDrawable(circle,dp(10)));
        pair.addView(info,dp(48),dp(48));
        page.addView(pair,-1,-2);
    }

    private void button(String label,Runnable action) {
        if (screen!=HOME) page.addView(new Space(this),new LinearLayout.LayoutParams(-1,0,1));
        space(22);
        TextView b=ui.button(label,WHITE,BLUE,action);
        b.setMinHeight(dp(56));
        b.setTextSize(17);
        page.addView(b,-1,-2);
    }

    private void show(int next) {
        if (practice!=null) {
            draft=practice.getText().toString();
            keyboard.hideSoftInputFromWindow(practice.getWindowToken(),0);
            practice=null;
        }
        keyboardWasVisible=false;
        finishPractice=null;
        if (preview!=null) timer.removeCallbacks(preview);
        preview=null;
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
            nav.addView(new Space(this),new LinearLayout.LayoutParams(0,1,1));
            if (tour && next!=TRY && next!=HELP && next!=CHOICE) nav.addView(ui.button("건너뛰기",MUTED,WHITE,this::done));
            page.addView(nav);
        }
        space(next==HOME ? 32 : 18);
        switch (next) {
            case INTRO:
                heading("처음 오셨나요?");
                note("그림을 고르면 글자가 돼요.\n나에게 편한 키보드를 같이 만들어 봐요.");
                space(60);
                samples(photos.base());
                space(30);
                button("시작하기",()->show(MODE));
                break;
            case MODE:
                heading("어떻게 입력할래요?");
                for (int i=0;i<3;i++) {
                    int j=i;
                    row(InputMode.NAMES[i],InputMode.INFO[i],null,mode.current()==i,()->{
                        mode.set(j);
                        show(MODE);
                    });
                }
                {
                    space(16);
                    row(new String[]{"터치 조절","스캔 설정","미는 거리"}[mode.current()],null,mode.current()==2 ? detail() : "",false,()->show(DETAIL));
                }
                button(tour ? "다음" : "확인",()->show(tour ? STYLE : HOME));
                break;
            case HELP:
                helpScreen();
                break;
            case CHOICE:
                choiceScreen();
                break;
            case SPEED:
                speedScreen();
                break;
            case LAYOUT:
                heading("그림을 어떻게 볼까요?");
                note(mode.current()==1 ? "한 장씩 볼 때는 줄 선택 없이 가운데 그림만 강조해요." :
                        "옆으로 밀거나 양옆을 눌러 이동해요. 가운데를 누르면 선택돼요.");
                for (int i=0;i<2;i++) {
                    boolean wheel=i==1;
                    Runnable apply=()->{
                        mode.prefs.edit().putBoolean(mode.current()==1 ? "scanWheel" : "touchWheel",wheel).apply();
                        show(DETAIL);
                    };
                    row(wheel ? "한 장씩 보기" : "격자로 보기",null,null,InputMode.focused(mode.prefs)==wheel,apply);
                    LinearLayout preview=Examples.layoutSample(ui,photos,cards,wheel,getResources().getConfiguration().screenWidthDp-64);
                    ui.surface(preview,MIST);
                    preview.setPadding(dp(6),dp(6),dp(6),dp(6));
                    preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                    preview.setOnClickListener(v->apply.run());
                    page.addView(preview,-1,-2);
                }
                break;
            case SIZE:
                heading("얼마나 크게 볼까요?");
                note(InputMode.NAMES[mode.current()]+"에서 영역과 낱말 크기를 바꿔요. 가로에서도 높이가 충분하면 세로와 같은 수로 보여요.");
                String[] counts={"한 화면에 12장","세로 6장 · 가로 3장","세로 4장 · 가로 2장"};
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
                    heading("터치를 어떻게 할까요?");
                    duration("머무르면 선택","마우스를 그림 위에 멈추면 골라요.","dwell");
                    row("방향키로 고르기",null,"보기",false,()->explain(Examples.index("방향키로 고르기")));
                    if (!InputMode.focused(mode.prefs)) toggle("떼는 곳에서 선택",null,"slide");
                    duration("누르고 있을 시간",null,"hold");
                    duration("다음 터치까지 쉬는 시간",null,"block");
                    sizeOption();
                    button("확인",()->show(MODE));
                    break;
                }
                if (mode.current()==1) {
                    heading("어떻게 이동할까요?");
                    boolean manual=mode.prefs.getBoolean("manual",false);
                    if (!manual) speedRow();
                    toggle("스위치 두 개","켜면 다음을 눌러야 움직여요.","manual");
                    if (!InputMode.focused(mode.prefs)) toggle("줄부터 고르기",null,"rows");
                    if (manual) {
                        keyOption(true);
                        keyOption(false);
                    }
                    sizeOption();
                    row("조작 버튼 위치",null,mode.prefs.getBoolean("topControls",false) ? "위쪽" : "아래쪽",false,()->chooseSetting("topControls"));
                    toggle("한국어 미리듣기",null,"speak");
                    button("확인",()->show(MODE));
                    break;
                }
                heading("얼마나 밀까요?");
                note("손을 조금만 움직이려면 짧게 밀기를 골라요.");
                String[] labels={"보통 거리","짧게 밀기"};
                for (int i=0;i<labels.length;i++) {
                    int j=i;
                    row(labels[i],null,null,mode.shortMove()==(i==1),()->{
                        mode.shortMove(j==1);
                        show(MODE);
                    });
                }
                break;
            case FIXED:
                heading("어떤 말을 고정할까요?");
                note(InputMode.focused(mode.prefs) ? "한 장씩 볼 때는 고정한 말이 영역보다 먼저 나와요." :
                        "직접 누르기와 스캐닝에서 함께 써요. 스캔은 빈자리를 건너뛰어요.");
                Shortcuts list=new Shortcuts(cards,mode.prefs);
                for (int i=0;i<Shortcuts.SIZE;i++) {
                    int pos=i;
                    Cards.Card word=list.get(i);
                    row((i+1)+"번 자리",null,word==null ? "말 고르기" : word.label,false,
                            ()->list.edit(this,pos,()->show(FIXED)),word);
                }
                button("완료",()->show(HOME));
                break;
            case STYLE:
                heading("어떤 카드를 쓸래요?");
                note("같은 말도 이렇게 다르게 보여요.");
                for (int i=0;i<3;i++) {
                    int j=i;
                    row(NAMES[i],i==1 ? "AI로 만든 사진이에요." : null,null,photos.base().equals(STYLES[i]),()->{
                        photos.setBase(STYLES[j]);
                        show(STYLE);
                    });
                }
                button(tour ? "다음" : "확인",()->show(tour ? (active ? TRY : CONNECT) : HOME));
                break;
            case CONNECT:
                heading(enabled ? "그림키보드로 바꿀까요?" : "키보드를 켜 볼까요?");
                note(enabled ? "목록에서 그림키보드를 골라 주세요." : "설정에서 그림키보드를 켠 다음\n이 화면으로 돌아오세요.");
                button(enabled ? "그림키보드 선택하기" : "설정 열기",this::connect);
                break;
            case TRY:
                heading("‘물’을 써 볼까요?");
                note(new String[]{"음식을 누르고 물을 눌러 보세요.","시작을 누르고 음식과 물에 노란 테두리가 오면 선택을 누르세요.","오른쪽 위로 밀어 음식을 고른 다음 위로 밀어 물을 골라요."}[mode.current()]);
                field(scroll);
                button("완료",this::done);
                break;
            default:
                heading("그림키보드");
                if (!active) {
                    note(enabled ? "그림키보드를 선택하면 바로 쓸 수 있어요." : "먼저 설정에서 그림키보드를 켜 주세요.");
                    button(enabled ? "그림키보드 선택하기" : "설정 열기",this::connect);
                } else {
                    space(6);
                    practiceBlock(scroll);
                }
                space(24);
                row("입력 방식",null,InputMode.NAMES[mode.current()],false,()->show(MODE));
                if (mode.current()==1 && !mode.prefs.getBoolean("manual",false)) speedRow();
                row("카드 모양",null,NAMES[java.util.Arrays.asList(STYLES).indexOf(photos.base())],false,()->show(STYLE));
                if (mode.current()!=2) {
                    int n=new Shortcuts(cards,mode.prefs).count();
                    row("자주 쓰는 말",null,n==0 ? "고정하기" : n+"개",false,()->show(FIXED));
                }
                row("카드별로 모양 바꾸기",null,"",false,()->new StylePicker(ui).areas());
                if (active) {
                    row("키보드 전환",null,"",false,keyboard::showInputMethodPicker);
                }
        }
        page.setFocusableInTouchMode(true);
        setContentView(frame);
        page.requestFocus();

    }

    private void speedRow() {
        row("스캔 속도",null,InputMode.SPEEDS[mode.speed()]+"마다",false,()->{
            speedParent=screen;
            show(SPEED);
        });
    }

    private void speedScreen() {
        heading("얼마나 천천히 넘어갈까요?");
        note("시간이 길수록 한 그림에 오래 머물러요.");
        LinearLayout samples=new LinearLayout(this);
        samples.setBaselineAligned(false);
        for (int i=0;i<3;i++) {
            Cards.Card card=cards.areas.get(i);
            TextView tile=text("",15,INK,true);
            tile.setGravity(Gravity.CENTER);
            tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            photos.show(tile,card,photos.style(card),dp(54),card.label);
            samples.addView(tile,new LinearLayout.LayoutParams(0,dp(116),1));
        }
        samples.setContentDescription("노란 테두리로 보는 스캔 속도 예시");
        page.addView(samples,-1,-2);
        space(26);
        TextView value=text("",32,BLUE,true);
        value.setGravity(Gravity.CENTER);
        value.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        page.addView(value,-1,-2);
        space(16);
        LinearLayout keys=new LinearLayout(this);
        TextView faster=ui.button("−  더 빠르게",BLUE,TINT,()->{});
        TextView slower=ui.button("＋  더 천천히",BLUE,TINT,()->{});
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
                timer.postDelayed(this,InputMode.DELAYS[mode.speed()]);
            }
        };
        Runnable refresh=()->{
            int i=mode.speed();
            value.setText(InputMode.SPEEDS[i]);
            faster.setEnabled(i>0);
            slower.setEnabled(i<InputMode.DELAYS.length-1);
            faster.setAlpha(faster.isEnabled()?1f:0.45f);
            slower.setAlpha(slower.isEnabled()?1f:0.45f);
            timer.removeCallbacks(preview);
            preview.run();
        };
        faster.setOnClickListener(v->{ mode.speed(mode.speed()-1); refresh.run(); });
        slower.setOnClickListener(v->{ mode.speed(mode.speed()+1); refresh.run(); });
        refresh.run();
        button("완료",()->show(speedParent));
    }

    @Override protected void onPause() {
        if (preview!=null) timer.removeCallbacks(preview);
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
                    show(DETAIL);
                }).setNegativeButton("취소",null).show();
        });
    }

    private void toggle(String title,String desc,String key) {
        boolean on=mode.prefs.getBoolean(key,false);
        row(title,desc,on ? "켬" : "끔",on,()->{
            mode.prefs.edit().putBoolean(key,!on).apply();
            show(DETAIL);
        });
    }

    private void duration(String title,String desc,String key) {
        boolean dwell=key.equals("dwell");
        int[] ms=dwell ? new int[]{0,500,1000,1500,2000,3000} : new int[]{0,300,500,1000,1500};
        String[] labels=dwell ? new String[]{"끔","0.5초","1초","1.5초","2초","3초"}
                : new String[]{"없음","0.3초","0.5초","1초","1.5초"};
        int index=java.util.Arrays.binarySearch(ms,mode.prefs.getInt(key,0));
        row(title,desc,labels[Math.max(0,index)],false,()->chooseSetting(key));
    }

    private void chooseSetting(String key) { choice=key; show(CHOICE); }

    private void choiceScreen() {
        boolean place="topControls".equals(choice);
        boolean dwell="dwell".equals(choice);
        heading(place ? "버튼을 어디에 둘까요?" : dwell ? "얼마나 머무를까요?" :
                choice.equals("hold") ? "얼마나 누를까요?" : "얼마나 쉬어 갈까요?");
        if (dwell) note("마우스로 그림 위에 머물러 보세요. 기기의 자동 클릭이 켜져 있으면 기기 설정을 따라요.");
        int[] times=place ? new int[]{0,1} : dwell ? new int[]{0,500,1000,1500,2000,3000} : new int[]{0,300,500,1000,1500};
        int current=place ? (mode.prefs.getBoolean(choice,false)?1:0) : mode.prefs.getInt(choice,0);
        for (int time:times) {
            String name=place ? (time==0 ? "아래쪽" : "위쪽") : time==0 ? "끔" :
                    (time%1000==0 ? String.valueOf(time/1000) : String.valueOf(time/1000f))+"초";
            row(name,null,null,time==current,()->{
                if (place) mode.prefs.edit().putBoolean(choice,time==1).apply();
                else mode.prefs.edit().putInt(choice,time).apply();
                show(DETAIL);
            });
        }
    }

    private void explain(int index) {
        fromScreen=screen;
        fromY=scroller.getScrollY();
        topic=index;
        show(HELP);
    }

    private void closeHelp() {
        show(fromScreen);
        ScrollView target=scroller;
        target.post(()->target.scrollTo(0,fromY));
    }

    private void helpScreen() {
        heading(Examples.title(topic));
        note(Examples.note(topic));
        int width=getResources().getConfiguration().screenWidthDp-48;
        boolean side=width>=560*getResources().getConfiguration().fontScale;
        int w=side ? (width-12)/2 : width;
        Examples left=new Examples(ui,photos,cards,topic,false,w);
        Examples right=new Examples(ui,photos,cards,topic,true,w);
        LinearLayout pair=new LinearLayout(this);
        pair.setOrientation(side ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        pair.setBaselineAligned(false);
        for (Examples example:new Examples[]{left,right}) {
            if (example==right) pair.addView(new Space(this),dp(12),dp(12));
            if (side) pair.addView(example.build(),new LinearLayout.LayoutParams(0,-2,1));
            else pair.addView(example.build(),-1,-2);
        }
        page.addView(pair,-1,-2);
        if (left.animate()) {
            preview=new Runnable() {
                int tick;
                public void run() {
                    left.draw(tick);
                    right.draw(tick++);
                    timer.postDelayed(this,100);
                }
            };
            preview.run();
        }
        button("닫기",this::closeHelp);
    }

    private String detail() {
        return mode.current()==1 ? InputMode.SPEEDS[mode.speed()] : mode.shortMove() ? "짧게 밀기" : "보통 거리";
    }

    private Cards.Card sampleCard() {
        for (Cards.Card group:cards.areas)
            for (Cards.Card c:group.children) if (c.id.equals("14")) return c;
        return cards.areas.get(0).children.get(0);
    }

    private void practiceBlock(ScrollView scroll) {
        LinearLayout example=new LinearLayout(this);
        example.setGravity(Gravity.CENTER_VERTICAL);
        example.setBaselineAligned(false);
        for (Cards.Card group:cards.areas) for (Cards.Card c:group.children) {
            if (!c.id.equals("14") && !c.id.equals("52")) continue;
            TextView v=text("",15,INK,true);
            v.setGravity(Gravity.CENTER);
            photos.show(v,c,photos.style(c),dp(70),c.label);
            v.setCompoundDrawablePadding(dp(4));
            example.addView(v,dp(92),-2);
        }
        example.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        example.setGravity(Gravity.CENTER);
        page.addView(example,-1,-2);
        space(20);
        TextView open=ui.button("그림으로 말해 보기",WHITE,BLUE,()->{
            practice.setVisibility(View.VISIBLE);
            practice.requestFocus();
            practice.post(()->keyboard.showSoftInput(practice,InputMethodManager.SHOW_IMPLICIT));
        });
        open.setMinHeight(dp(56));
        open.setTextSize(18);
        page.addView(open,-1,-2);
        field(scroll);
        practice.setVisibility(View.GONE);
        EditText editor=practice;
        finishPractice=()->{
            if (editor!=practice || keyboardWasVisible) return;
            editor.clearFocus();
            editor.setVisibility(View.GONE);
            open.setText(editor.length()==0 ? "그림으로 말해 보기" : "다시 연습하기");
            scroll.scrollTo(0,0);
        };
        practice.setOnFocusChangeListener((v,focused)->{
            open.setVisibility(focused ? View.GONE : View.VISIBLE);
            example.setVisibility(focused ? View.GONE : View.VISIBLE);
        });
        example.setOnClickListener(v->open.performClick());
        example.setFocusable(false);
    }

    private void samples(String style) {
        LinearLayout strip=new LinearLayout(this);
        strip.setBaselineAligned(false);
        Cards.Card food=cards.areas.get(0);
        for (Cards.Card group:cards.areas) if ("13".equals(group.id)) food=group;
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
        e.setText(draft);
        e.setSelection(draft.length());
        e.setHint("고른 말이 여기에 보여요");
        e.setHintTextColor(MUTED);
        e.setTextColor(INK);
        e.setTextSize(18);
        e.setPadding(dp(18),dp(18),dp(18),dp(18));
        e.setMaxLines(3);
        e.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        ui.surface(e,MIST);
        page.addView(e,-1,-2);
        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if (e.hasFocus() && b-t!=ob-ot)
                scroll.post(()->scroll.scrollTo(0,Math.max(0,e.getTop()-(scroll.getHeight()-e.getHeight())/2)));
        });
    }

    private void done() {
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

    @Override protected void onResume() { super.onResume(); status();
        if (preview!=null) { timer.removeCallbacks(preview); preview.run(); } }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) status();
    }

    @Override public void onBackPressed() {
        if (screen==HOME || screen==INTRO) { super.onBackPressed(); return; }
        if (screen==HELP) closeHelp();
        else if (screen==CHOICE) show(DETAIL);
        else if (screen==SPEED) show(speedParent);
        else if (screen==SIZE || screen==LAYOUT) show(DETAIL);
        else if (screen==DETAIL) show(MODE);
        else if (!tour) show(HOME);
        else show(screen==TRY ? STYLE : screen-1);
    }
}
