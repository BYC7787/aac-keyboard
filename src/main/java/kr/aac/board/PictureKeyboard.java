package kr.aac.board;

import android.content.SharedPreferences;
import android.inputmethodservice.InputMethodService;
import android.text.TextUtils;
import android.view.View;
import android.view.KeyEvent;
import android.view.inputmethod.*;
import android.widget.*;
import static kr.aac.board.Ui.*;

public final class PictureKeyboard extends InputMethodService {
    private Cards cards;
    private final CardErase eraser=new CardErase(this);
    boolean byCard(){return options.getBoolean("byCard",false);}
    private int confirmation, generation;
    private TextView submit,other;
    private static final SendLimit limit=new SendLimit();
    private final android.os.Handler notice=new android.os.Handler(android.os.Looper.getMainLooper());
    private CharSequence originalCaption;
    private final Runnable countdown=new Runnable(){
        public void run(){
            if(submit==null || originalCaption==null)return;
            if(access!=null && access.pendingSend()){notice.postDelayed(this,250);return;}
            int left=limit.seconds(android.os.SystemClock.elapsedRealtime());
            if(left==0 || !options.getBoolean("autoSend",false) || !options.getBoolean("guard",true)){
                submit.setText(originalCaption);
                submit.setContentDescription("입력하기, 보내기");
                originalCaption=null;
                return;
            }
            submit.setMaxLines(2);
            submit.setText("보내기\n자동 쉼 "+left+"초");
            submit.setContentDescription("보내기, 자동 보내기 "+left+"초 동안 쉼");
            notice.postDelayed(this,500);
        }
    };
    private boolean exact(InputConnection editor,String expected){
        ExtractedTextRequest request=new ExtractedTextRequest();
        request.hintMaxChars=128;
        ExtractedText t=editor.getExtractedText(request,0);
        int n=expected.length();
        return t!=null && t.startOffset==0 && t.selectionStart==n && t.selectionEnd==n
                && t.partialStartOffset<0 && TextUtils.equals(t.text,expected)
                && TextUtils.equals(editor.getTextBeforeCursor(n+1,0),expected)
                && TextUtils.equals(editor.getTextAfterCursor(1,0),"");
    }
    private void write(InputConnection editor,Cards.Card card,String word){
        if(!card.ready())return;
        String id=card.id;
        EditorInfo info=getCurrentInputEditorInfo();
        int type=info==null?0:info.inputType & (android.text.InputType.TYPE_MASK_CLASS|android.text.InputType.TYPE_MASK_VARIATION);
        boolean eligible=!card.personal && options.getBoolean("autoSend",false) && !access.dwelling
                && operation()==EditorInfo.IME_ACTION_SEND && isInputViewShown()
                && (type & android.text.InputType.TYPE_MASK_CLASS)==android.text.InputType.TYPE_CLASS_TEXT
                && (type & 0xff0)!=android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                && (type & 0xff0)!=android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                && (type & 0xff0)!=android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                && exact(editor,"");
        if(!eraser.commit(editor,word) || !eligible || editor!=getCurrentInputConnection()
                || info!=getCurrentInputEditorInfo() || !exact(editor,word) || !isInputViewShown())return;
        if(options.getBoolean("guard",true) && !limit.allow(id,android.os.SystemClock.elapsedRealtime(),
                options.getInt("same",3),options.getInt("total",6),options.getInt("pause",30)))return;
        lastAction=android.os.SystemClock.uptimeMillis();
        editor.performEditorAction(EditorInfo.IME_ACTION_SEND);
    }
    private int operation(){
        EditorInfo info=getCurrentInputEditorInfo();
        if(info==null)return 0;
        int code=info.imeOptions & EditorInfo.IME_MASK_ACTION;
        if(code==EditorInfo.IME_ACTION_SEND)return code;
        if((info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION)==0 &&
                code>=EditorInfo.IME_ACTION_GO && code<=EditorInfo.IME_ACTION_PREVIOUS)return code;
        return 0;
    }
    private String caption(int op){
        switch(op){
            case EditorInfo.IME_ACTION_SEND:return "보내기";
            case EditorInfo.IME_ACTION_SEARCH:return "검색";
            case EditorInfo.IME_ACTION_GO:return "이동";
            case EditorInfo.IME_ACTION_NEXT:return "다음 칸";
            case EditorInfo.IME_ACTION_PREVIOUS:return "이전 칸";
            default:return "완료";
        }
    }
    private void core(TextView select,int height){
        primary.setVisibility(View.VISIBLE);
        delete.setCompoundDrawablesRelative(null,null,null,null);
        delete.setPadding(0,0,0,0);
        boolean explicit=select!=null && edge()!=0;
        boolean split=explicit && (edge()==2)==options.getBoolean("topControls",false);
        if(select!=null)primaryButton(primary,select,height,1.22f);
        if(explicit)primaryButton(primary,other,height,1.12f);
        if(!explicit && select!=null && scan.manual())primaryButton(primary,other,height,1);
        else primaryButton(split?commands:primary,delete,height,1);
        primaryButton(split?commands:primary,submit,height,1);
        if(split){
            board.addView(commands,edge()==2?board.getChildCount():0,new LinearLayout.LayoutParams(-1,-2));
        }
    }
    private void primaryButton(LinearLayout host,TextView button,int height,float weight){
        button.setTextSize(compact?17:19);
        button.setGravity(android.view.Gravity.CENTER);
        button.setMaxLines(1);
        if(android.os.Build.VERSION.SDK_INT>=26)
            button.setAutoSizeTextTypeUniformWithConfiguration(12,20,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        addKey(host,button,height,weight);
    }
    private long lastAction=-1000;
    private int actionKey=-1, keyRevision;
    private TextView actionKeyView;
    private TextView editorButton(){
        int token=generation,op=operation();
        InputConnection editor=getCurrentInputConnection();
        TextView b=ui.button(caption(op),FOREST,TINT,()->{
            if(token!=generation || !isInputViewShown() || editor==null ||
                    editor!=getCurrentInputConnection() || op!=operation())return;
            long now=android.os.SystemClock.uptimeMillis();
            if(now-lastAction<800)return;
            lastAction=now;
            scan.stop();
            eraser.reset();
            if(op==0)requestHideSelf(0);
            else editor.performEditorAction(op);
            if(token==generation && isInputViewShown())refresh();
        });
        b.setContentDescription("입력하기, "+caption(op));
        // Keep the symbol and caption together when the row stretches.
        Visuals.Symbol icon=new Visuals.Symbol(caption(op),FOREST);
        int side=ui.dp(getResources().getConfiguration().screenWidthDp<380?16:19);
        icon.setBounds(0,0,side,side);
        android.text.SpannableString label=new android.text.SpannableString("  "+caption(op));
        label.setSpan(new android.text.style.ImageSpan(icon,android.os.Build.VERSION.SDK_INT>=29 ?
                android.text.style.ImageSpan.ALIGN_CENTER:android.text.style.ImageSpan.ALIGN_BOTTOM),
                0,1,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setText(label);
        b.setPadding(ui.dp(5),0,ui.dp(5),0);
        shortTap(b);
        return b;
    }
    private void shortTap(TextView button){
        button.setOnTouchListener(new View.OnTouchListener(){
            boolean inside;
            int revision;
            @Override public boolean onTouch(View v,android.view.MotionEvent e){
                int a=e.getActionMasked();
                if(a==android.view.MotionEvent.ACTION_DOWN){inside=true;revision=confirmation;}
                if(e.getPointerCount()!=1 || a==android.view.MotionEvent.ACTION_CANCEL ||
                        e.getX()<0 || e.getY()<0 || e.getX()>=v.getWidth() || e.getY()>=v.getHeight())inside=false;
                v.setPressed(inside && a!=android.view.MotionEvent.ACTION_UP);
                if(a==android.view.MotionEvent.ACTION_UP && inside && revision==confirmation &&
                        e.getEventTime()-e.getDownTime()<650)v.performClick();
                return true;
            }
        });
    }
    @Override public void onUpdateSelection(int a,int b,int start,int end,int cs,int ce){
        super.onUpdateSelection(a,b,start,end,cs,ce);
        if(a!=start || b!=end){if(access!=null)access.editorChanged();confirmation++;if(scan!=null)scan.invalidatePress();}
        eraser.selection(start,end);
    }
    @Override public void onStartInput(EditorInfo info,boolean restarting){
        generation++;eraser.reset();
        super.onStartInput(info,restarting);
    }
    private LinearLayout grid;
    private ScrollView scroll;
    private TextView title;
    private Ui ui;
    private Photos photos;
    private boolean compact;
    private LinearLayout bar, board, fixed, primary, controls, commands;
    private DragPad padView;
    private int page, areaPage, panel, wheelArea;
    private CardWheel wheel;
    private long lastWheelTouch=-3000;
    private TextView picker, delete;
    private ScanController scan;
    private TouchAccess touch;
    private BoardAccess access;
    private SharedPreferences options;
    private final java.util.HashSet<Integer> held = new java.util.HashSet<>();
    private final SharedPreferences.OnSharedPreferenceChangeListener settingsChanged = (p,k) -> {
        if(Library.KEY.equals(k)){
            cards=photos.readCards();
            areaPage=wheelArea=page=0;
            eraser.reset();
        }
        if (scan!=null && isInputViewShown()) {
            scan.stop();
            home();
        }
    };

    // Setup and the IME share a process, including while the practice field is open.
    private final SharedPreferences.OnSharedPreferenceChangeListener styleChanged = (prefs,key) -> {
        if (grid != null && isInputViewShown()) refresh();
    };

    @Override public void onCreate() {
        super.onCreate();
        photos = new Photos(this);
        cards = photos.readCards();
        photos.listen(styleChanged);
        options = getSharedPreferences("input_mode",MODE_PRIVATE);
        options.registerOnSharedPreferenceChangeListener(settingsChanged);
        if(options.getBoolean("drag",false))photos.prepareDrag(cards,options);
    }

    @Override public void onDestroy() {
        notice.removeCallbacks(countdown);
        eraser.reset();
        generation++;
        if (access!=null) access.end();
        if (scan!=null) scan.close();
        options.unregisterOnSharedPreferenceChangeListener(settingsChanged);
        photos.stopListening(styleChanged);
        super.onDestroy();
    }

    @Override public boolean onEvaluateInputViewShown() {
        return (options!=null && options.getBoolean(ScanController.ENABLED,false))
                || super.onEvaluateInputViewShown();
    }

    @Override public void onFinishInputView(boolean finishing) {
        notice.removeCallbacks(countdown);
        eraser.reset();
        generation++;
        if (access!=null) access.end();
        if (touch!=null) touch.cancel();
        if (padView!=null) padView.cancel();
        if (scan!=null) scan.stop();
        super.onFinishInputView(finishing);
    }

    @Override public void onFinishInput() {
        notice.removeCallbacks(countdown);
        eraser.reset();
        generation++;
        if (access!=null) access.end();
        if (touch!=null) touch.cancel();
        if (padView!=null) padView.cancel();
        if (scan!=null) scan.stop();
        held.clear();
        super.onFinishInput();
    }

    @Override public void onWindowHidden() {
        notice.removeCallbacks(countdown);
        eraser.reset();
        generation++;
        if (access!=null) access.end();
        if (touch!=null) touch.cancel();
        if (padView!=null) padView.cancel();
        if (scan!=null) scan.stop();
        super.onWindowHidden();
    }

    @Override public boolean onTrackballEvent(android.view.MotionEvent e) {
        if (access==null || scan.enabled() || options.getBoolean("drag",false)
                || !isInputViewShown() || !grid.isShown()) return super.onTrackballEvent(e);
        int code=KeyEvent.KEYCODE_DPAD_CENTER;
        if (e.getActionMasked()==android.view.MotionEvent.ACTION_MOVE) {
            float x=e.getX(),y=e.getY();
            if (x==0 && y==0) return true;
            code=Math.abs(x)>Math.abs(y) ? (x>0 ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT)
                    : (y>0 ? KeyEvent.KEYCODE_DPAD_DOWN : KeyEvent.KEYCODE_DPAD_UP);
        } else if (e.getActionMasked()!=android.view.MotionEvent.ACTION_DOWN) return true;
        if (access.handles(code)) access.key(code);
        return true;
    }

    @Override public boolean onKeyDown(int code, KeyEvent event) {
        if (held.contains(code) && event.getRepeatCount()>0){
            if(scan!=null)scan.invalidatePress();
            actionKey=-1;
            return true;
        }
        if (scan!=null && scan.enabled() && isInputViewShown() && scan.button().isShown()
                && event.hasNoModifiers() && scan.handles(code)) {
            held.add(code);
            if (event.getRepeatCount()==0) scan.input(code);
            return true;
        }
        if (access!=null && isInputViewShown() && grid.isShown() && !scan.enabled()
                && !options.getBoolean("drag",false) && event.hasNoModifiers() && access.handles(code)) {
            held.add(code);
            if(event.getRepeatCount()>0)return true;
            if(access.focusedOn(submit) && !(code>=KeyEvent.KEYCODE_DPAD_UP && code<=KeyEvent.KEYCODE_DPAD_RIGHT)){
                actionKey=code;actionKeyView=submit;keyRevision=confirmation;
            }else if (event.getRepeatCount()==0) access.key(code);
            return true;
        }
        if (access!=null && !KeyEvent.isModifierKey(code)) access.contact();
        return super.onKeyDown(code,event);
    }

    @Override public boolean onKeyUp(int code, KeyEvent event) {
        if(scan!=null && held.contains(code))scan.release(code,!event.isCanceled() && event.getEventTime()-event.getDownTime()<650);
        if(code==actionKey){
            actionKey=-1;
            if(actionKeyView==submit && access.focusedOn(submit) && confirmation==keyRevision &&
                !event.isCanceled() && event.getEventTime()-event.getDownTime()<650)submit.performClick();
        }
        return held.remove(code) || super.onKeyUp(code,event);
    }

    @Override public boolean onEvaluateFullscreenMode() { return false; }

    private void addKey(LinearLayout row, View key, int height, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ui.dp(height), weight);
        int gap = ui.dp(2);
        p.setMargins(gap,gap,gap,gap);
        row.addView(key,p);
    }

    @Override public View onCreateInputView() {
        generation++;
        if (access!=null) access.end();
        if (scan!=null) scan.close();
        ui = new Ui(this);
        compact = getResources().getConfiguration().screenHeightDp < 480;
        access=new BoardAccess(ui,options);
        board=new LinearLayout(this) {
            @Override public boolean dispatchHoverEvent(android.view.MotionEvent e) {
                boolean handled=super.dispatchHoverEvent(e);
                if (!scan.enabled() && !options.getBoolean("drag",false)) access.afterHover(e);
                return handled;
            }
            @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
                if (e.getActionMasked()==android.view.MotionEvent.ACTION_DOWN) access.contact();
                return super.dispatchTouchEvent(e);
            }
        };
        board.setOrientation(LinearLayout.VERTICAL);
        padView = null;
        board.setBackgroundColor(0xfff1f5f2);
        int pad = ui.dp(5);
        board.setPadding(pad,pad,pad,pad);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            // The IME host may consume navigation insets before the input view sees them.
            // Query display metrics again for a replacement view after rotation.
            Runnable fit = () -> {
                android.view.WindowInsets insets = getSystemService(android.view.WindowManager.class)
                        .getCurrentWindowMetrics().getWindowInsets();
                android.graphics.Insets nav = insets.getInsetsIgnoringVisibility(
                        android.view.WindowInsets.Type.navigationBars()
                                | android.view.WindowInsets.Type.displayCutout());
                // Gesture navigation can reserve a larger IME dismissal target than its visible bar.
                int bottom = nav.bottom == 0 ? 0 : Math.max(ui.dp(compact && scan!=null && scan.enabled() ? 40 : 48),nav.bottom);
                board.setPadding(pad,pad,pad,pad+bottom);
            };
            fit.run();
            board.setOnApplyWindowInsetsListener((v,insets) -> {
                fit.run();
                return insets;
            });
        }
        commands=new LinearLayout(this);
        commands.setBaselineAligned(false);
        fixed=new LinearLayout(this);
        fixed.setBaselineAligned(false);
        board.addView(fixed);
        bar = new LinearLayout(this);
        bar.setBaselineAligned(false);
        controls=new LinearLayout(this);
        controls.setOrientation(compact ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        controls.setBaselineAligned(false);
        primary=new LinearLayout(this);
        primary.setBaselineAligned(false);
        if (compact) {
            controls.addView(primary,new LinearLayout.LayoutParams(0,-2,1));
            controls.addView(bar,new LinearLayout.LayoutParams(0,-2,1));
        } else {
            board.addView(primary,-1,-2);
            controls.addView(bar,-1,-2);
        }
        board.addView(controls);
        title = ui.button("", FOREST, WHITE, this::home);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        picker = ui.button("키보드", INK, WHITE,() -> {
            scan.stop();
            getSystemService(InputMethodManager.class).showInputMethodPicker();
        });
        delete = ui.button("지우기", INK, WHITE,() -> {
            erase(); if(scan.enabled())refresh();
        });
        Visuals.decorate(picker);
        Visuals.decorate(delete);
        Visuals.decorate(title);
        picker.setContentDescription("키보드 바꾸기");
        delete.setContentDescription("한 글자 지우기");
        scroll = new ScrollView(this);
        scan = new ScanController(ui,options,scroll,bar);
        grid = ui.column();
        touch = new TouchAccess(ui,grid,options);
        touch.fixed=fixed;
        scroll.addView(grid);
        int height = getResources().getConfiguration().screenHeightDp;
        panel = compact ? Math.max(94,Math.min(138,height-218)) : Math.min(324, Math.max(246, height * 38 / 100));
        board.addView(scroll,-1,ui.dp(panel));
        // onStartInputView binds the drag pad to the current editor before the first draw.
        if(!options.getBoolean("drag",false))home();
        return board;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info,restarting);
        if (title != null) {
            if (restarting) refresh();
            else { scan.stop(); wheelArea=0; home(); }
        }
    }

    private void home() {
        page = cards.area==null ? 0 : areaPage;
        cards.area = null;
        refresh();
    }

    // No preference means the exact historical layout, including manual scan's split actions.
    private int edge(){return options.getInt("actionEdge",0);}
    private void placeControls(boolean scanning) {
        boolean drag=options.getBoolean("drag",false);
        boolean bottom=scanning && (drag || !options.getBoolean("topControls",false));
        if(edge()!=0 && (drag || !scanning))bottom=edge()==2;
        View pair=compact || !scanning ? controls : primary;
        int position=bottom ? board.getChildCount()-1 : edge()==1 ? 0 : 1;
        if(board.indexOfChild(pair)!=position){
            board.removeView(pair);
            board.addView(pair,position);
        }
    }

    private void refresh() {
        generation++;
        for(TextView v:new TextView[]{delete,title,picker})v.setVisibility(View.VISIBLE);
        eraser.stop();
        notice.removeCallbacks(countdown);
        originalCaption=null;
        submit=editorButton();
        if(operation()==EditorInfo.IME_ACTION_SEND && limit.seconds(android.os.SystemClock.elapsedRealtime())>0){
            originalCaption=submit.getText();
            notice.post(countdown);
        }
        delete.setOnTouchListener(!scan.enabled() && options.getBoolean("repeatErase",false)?eraser:null);
        if(scan.enabled()) shortTap(delete);
        delete.setContentDescription(byCard()?"카드 지우기, 이전 글은 한 글자씩":"한 글자 지우기");
        touch.cancel();
        access.reset();
        cards.deck=Deck.active(options) ? Deck.saved(cards,options) : null;
        if (cards.deck!=null && cards.deck.isEmpty())cards.deck=null;
        if (cards.deck!=null) cards.area=null;
        boolean first = cards.area == null;
        boolean groups=first && cards.deck==null;
        title.setText(first ? "" : cards.area.label);
        title.setTextColor(WHITE);
        ui.surface(title,FOREST);
        title.setClickable(!first);
        title.setFocusable(!first);
        boolean resume = scan.running();
        scan.reset();
        wheel=null;
        // Return pins to their normal slot before deciding the next page's layout.
        if(fixed.getParent()==commands){
            commands.removeView(fixed);
            board.addView(fixed,0,new LinearLayout.LayoutParams(-1,-2));
        }
        board.removeView(commands);
        commands.removeAllViews();
        bar.removeAllViews();
        primary.removeAllViews();
        primary.setVisibility(View.GONE);
        if (padView!=null) {
            padView.cancel();
            board.removeView(padView);
            padView = null;
        }
        placeControls(scan.enabled() || options.getBoolean("drag",false));
        scroll.setVisibility(View.VISIBLE);
        scroll.getLayoutParams().height=ui.dp(panel);
        fixed.removeAllViews();
        fixed.setVisibility(View.GONE);
        if (options.getBoolean("drag",false)) {
            showDirections(first);
            return;
        }
        boolean scanning = scan.enabled();
        boolean focused=InputMode.focused(options);
        if (!focused && cards.deck==null) showFixed(scanning);
        int room=getResources().getConfiguration().screenHeightDp;
        boolean pins=fixed.getVisibility()==View.VISIBLE;
        boolean split=scanning && edge()!=0 && (edge()==2)==options.getBoolean("topControls",false);
        // Leave room for the host's heading and draft even with display zoom.
        boolean tight=compact && (pins || split) && room<390;
        int target=compact ? (tight?52:68) : room<650 ? 68 : 88;
        boolean sharePins=compact && split && pins;
        int available=panel;
        if(compact && (pins || split)){
            int bars=(scanning?target:48)+4+(split?target+4:0)+(pins && !sharePins?52:0);
            available=Math.min(panel,Math.max(52,room-146-bars));
        }else if(scanning && (pins || split)){
            int bars=target+4+(split?target+4:0)+(edge()==0?60:52)+(pins?68:0);
            available=Math.min(panel,Math.max(120,room-200-bars));
        }
        scroll.getLayoutParams().height=ui.dp(available);
        int sizeMode=InputMode.size(options);
        boolean large=sizeMode>0;
        int columns=sizeMode==2 ? 2 : large ? 3 : compact ? 6 : 4;
        int rows=large ? (compact ? 1 : 2) : compact ? 2 : 3;
        boolean slide=!scanning && options.getBoolean("slide",false);
        if (cards.deck!=null && !large && cards.deck.size()<=6) {
            columns=Math.min(cards.deck.size(),compact ? 6 : cards.deck.size()<=4 ? 2 : 3);
            rows=(cards.deck.size()+columns-1)/columns;
            large=true;
        }
        boolean fewerRows=(pins || split) && !focused && rows>1 && available/rows<52;
        if(fewerRows)rows=Math.max(1,available/52);
        int capacity=rows*columns;
        int count=cards.visible().size();
        boolean paged=!focused && (slide || large || fewerRows || count>96) && count>capacity;
        int pages=(count+capacity-1)/capacity;
        if (!paged || page>=pages) page=0;
        int start=page*capacity;
        int end=paged ? Math.min(start+capacity,count) : count;
        TextView turn=null;
        if (paged) {
            turn=ui.button((scanning ? "" : "다음 ")+(page+1)+"/"+pages+(scanning ? " ›" : ""),FOREST,TINT,()->{
                page=(page+1)%pages;
                refresh();
            });
            turn.setContentDescription((page+1)+"쪽, 전체 "+pages+"쪽, 다음 페이지");
        }
        if (scanning) {
            primary.setVisibility(View.VISIBLE);

            TextView action=scan.button();
            other=scan.manual() ? ui.button("다음",INK,WHITE,scan::next) : scan.pauseButton();
            action.setTextSize(compact ? 20 : 24);
            other.setTextSize(compact ? 19 : 22);
            core(action,target);
            if(edge()==0)addKey(bar,scan.manual()?delete:other,compact?target:56,1.45f);
            if(sharePins){
                // Keep each pin in the same scan group. Its strip shares the action row.
                board.removeView(fixed);
                commands.addView(fixed,0,new LinearLayout.LayoutParams(0,-2,3.5f));
            }
            if (!first) {
                title.setText("뒤로");
                title.setContentDescription(cards.area.label + "에서 뒤로");
                addKey(bar,title,48,1);
            }
            if (paged) addKey(bar,turn,48,1);
            if (scan.rows()) addKey(bar,scan.cancelButton(),48,1);

        } else {
            title.setContentDescription(first ? null : cards.area.label+"에서 뒤로");
            if (!first) {
                if (paged) title.setText("뒤로");
                addKey(bar,title,48,1.2f);
            }
            if (paged) addKey(bar,turn,48,1.65f);
        }
        addKey(bar,picker,48,1.15f);
        if(!scanning){
            Visuals.decorate(delete);
            addKey(bar,delete,48,1.15f);
            addKey(bar,submit,48,1.2f);
        }
        for (int i=0;i<bar.getChildCount();i++) {
            TextView item = (TextView)bar.getChildAt(i);
            if (scanning && compact) item.getLayoutParams().height=ui.dp(target);
            if(!scanning && android.os.Build.VERSION.SDK_INT>=26){
                item.setMaxLines(1);
                item.setAutoSizeTextTypeUniformWithConfiguration(10,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            }
            item.setTextSize(scanning ? 15 : 16);
            if (scanning) {
                float width = ui.dp((getResources().getConfiguration().screenWidthDp-10)/(compact ? 2 : 1)/bar.getChildCount()-8);
                float measured = item.getPaint().measureText(item.getText().toString());
                if (measured>width) item.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                        item.getTextSize()*width/measured);
            }
        }
        grid.removeAllViews();
        if (focused) {
            showWheel(first,scanning);
            end=start;
        }
        // Keep the same hit boxes when a group has fewer words than the home grid.
        int height = scroll.getLayoutParams().height / rows - ui.dp(4);
        LinearLayout row = null;
        for (int i=start;i<end;i++) {
            if (i % columns == 0) {
                row = new LinearLayout(this);
                row.setWeightSum(columns);
                row.setBaselineAligned(false);
                grid.addView(row);
            }
            int index = i;
            TextView key = ui.button("",INK,WHITE,() -> choose(index));
            key.setIncludeFontPadding(false);
            key.setMaxLines(2);
            addKey(row,key,Math.round(height/ui.context.getResources().getDisplayMetrics().density),1);
            Cards.Card card = cards.visible().get(i);
            key.setTag(card.personal);
            String word = card.label;
            key.setTextSize(large ? 16+sizeMode : compact ? 14 : word.length() >= 4 ? 14 : 17);
            int width = (getResources().getConfiguration().screenWidthDp-10)/columns;
            float measured = key.getPaint().measureText(groups ? word+" ›" : word);
            int labelWidth = ui.dp(width-10);
            if (measured > labelWidth) {
                key.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                        key.getTextSize()*labelWidth/measured);
            }
            int size = Math.min(ui.dp(Math.min(large ? 96+24*sizeMode : 78,width-12)),height - key.getLineHeight() - ui.dp(scanning && large ? 18 : 12));
            boolean shortKey=height<=ui.dp(56);
            key.setPadding(0,ui.dp(shortKey ? 1 : 5),0,ui.dp(shortKey ? 1 : scanning && large ? 5 : 2));
            if (!shortKey && cards.deck!=null && cards.deck.size()<=6) {
                size=Math.min(ui.dp(Math.min(180,width-16)),height-key.getLineHeight()-ui.dp(26));
                int inset=Math.max(0,(height-size-key.getLineHeight()-ui.dp(8))/2);
                key.setPadding(0,inset,0,inset);
            }
            key.setCompoundDrawablePadding(ui.dp(2));
            String caption=groups ? word+" ›" : word;
            photos.show(key,card,photos.style(card),Math.max(ui.dp(20),size),caption);
            if (shortKey) inline(key,card,caption,width,20);
            if (groups) key.setTextColor(0xff245940);
            key.setContentDescription(word + (groups ? " 영역" : " 입력"));

            if (scanning) scan.add(key);
            else if (slide || options.getInt("hold",0)>0 || options.getInt("block",0)>0)
                key.setOnTouchListener(touch);
        }
        scroll.scrollTo(0,0);
        if (scanning) {
            // One permanent action tile, immediately after the last card.
            scan.add(submit);scan.guardAction(submit,delete);
            if (paged) scan.add(turn);
            if (!first) scan.add(title);
            if (!scan.manual()) scan.add(scan.pauseButton());
            scan.add(delete);
            scan.add(picker);
            if (resume || scan.manual()) scan.start();
        } else if (focused) access.bindWheel(bar,wheel);
        else access.bind(fixed,bar,grid);
        if(!scanning)access.actions(delete,operation()==EditorInfo.IME_ACTION_SEND?submit:null);
    }

    private void showWheel(boolean first,boolean scanning) {
        java.util.ArrayList<Cards.Card> list=new java.util.ArrayList<>();
        if (first && cards.deck==null) {
            Shortcuts shortcuts=new Shortcuts(cards,options);
            for (int i=0;i<Shortcuts.SIZE;i++) {
                Cards.Card pin=shortcuts.get(i);
                if (pin!=null) list.add(pin);
            }
        }
        int pins=list.size();
        list.addAll(cards.visible());
        int height=scroll.getLayoutParams().height;
        int initial=first && !scanning ? wheelArea : 0;
        wheel=new CardWheel(ui,photos,options,list,pins,cards.deck!=null ? "내 카드" : first ? null : cards.area.label,
                height,compact,initial,index->{
            if (!scanning) {
                long now=android.os.SystemClock.uptimeMillis();
                if (!access.usingKeys() && now-lastWheelTouch<options.getInt("block",0)) return;
                lastWheelTouch=now;
            }
            if (first) wheelArea=index;
            if (index<pins) {
                InputConnection editor=getCurrentInputConnection();
                if (editor!=null) write(editor,list.get(index),list.get(index).phrase+" ");
                refresh();
            } else choose(index-pins);
        });
        grid.addView(wheel,-1,height);
        if (scanning) scan.bindWheel(wheel);
    }

    private void showFixed(boolean scanning) {
        Shortcuts pins=new Shortcuts(cards,options);
        if (pins.count()==0) return;
        fixed.setVisibility(View.VISIBLE);
        fixed.setContentDescription("자주 쓰는 말");
        for (int i=0;i<Shortcuts.SIZE;i++) {
            Cards.Card word=pins.get(i);
            if (word==null) {
                addKey(fixed,new Space(this),48,1);
                continue;
            }
            TextView key=ui.button("",INK,WHITE,()->{
                InputConnection editor=getCurrentInputConnection();
                if (editor!=null) write(editor,word,word.phrase+" ");
                cards.area=null;
                page=0;
                refresh();
            });
            key.setTag(word.personal);
            key.setContentDescription("고정한 말, "+word.label+" 입력");
            key.setTextSize(14);
            key.setIncludeFontPadding(false);
            int width=(getResources().getConfiguration().screenWidthDp-10)/4;
            float measured=key.getPaint().measureText(word.label);
            if (measured>ui.dp(width-8)) key.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                    key.getTextSize()*ui.dp(width-8)/measured);
            boolean shared=compact && scanning && edge()!=0 &&
                    (edge()==2)==options.getBoolean("topControls",false);
            if(shared)width=width*7/11;
            int iconSize=shared?22:compact ? 32 : 35;
            if (scanning && !compact) iconSize=Math.min(iconSize,Math.max(20,52-Math.round(
                    key.getLineHeight()/getResources().getDisplayMetrics().density)));
            photos.show(key,word,photos.style(word),ui.dp(iconSize),word.label);
            if (compact) {
                inline(key,word,word.label,width,iconSize);
            }
            if (scanning) scan.add(key);
            else key.setOnTouchListener(touch);
            addKey(fixed,key,compact ? 48 : 64,1);
        }
    }

    private void inline(TextView key,Cards.Card word,String caption,int width,int iconSize) {
        // In a short window the marker needs clear space above and below the label.
        android.graphics.drawable.Drawable icon=key.getCompoundDrawables()[1];
        android.text.SpannableString label=new android.text.SpannableString(
                (icon==null ? word.emoji : " ")+"  "+caption);
        if (icon!=null) {
            key.setCompoundDrawables(null,null,null,null);
            label.setSpan(new android.text.style.ImageSpan(icon,android.os.Build.VERSION.SDK_INT>=29
                    ? android.text.style.ImageSpan.ALIGN_CENTER : android.text.style.ImageSpan.ALIGN_BOTTOM),
                    0,1,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        int available=ui.dp(width-20)-(icon==null ? 0 : ui.dp(iconSize));
        float text=key.getPaint().measureText(label.toString());
        if (text>available) key.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                key.getTextSize()*available/text);
        key.setText(label);
    }

    private void showDirections(boolean first) {
        scroll.setVisibility(View.GONE);
        int pages = (cards.visible().size()+6)/7;
        if (page>=pages) page = 0;
        title.setText(first ? "영역" : "뒤로");
        title.setContentDescription(first ? "영역 선택" : "영역으로 돌아가기");
        title.setCompoundDrawablesRelative(null,null,null,null);
        title.setPadding(0,0,0,0);
        title.setGravity(android.view.Gravity.CENTER);
        if (!first) addKey(bar,title,48,1);
        TextView count=ui.label((page+1)+" / "+pages,15,INK);
        count.setGravity(android.view.Gravity.CENTER);
        count.setContentDescription((page+1)+"쪽, 전체 "+pages+"쪽");
        count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        addKey(bar,count,48,1);
        addKey(bar,picker,48,1.1f);
        core(null,compact?68:80);
        for (int i=0;i<bar.getChildCount();i++) ((TextView)bar.getChildAt(i)).setTextSize(14);
        int height = compact ? ui.dp(Math.max(102,Math.min(162,getResources().getConfiguration().screenHeightDp-216))) : scroll.getLayoutParams().height;
        padView = new DragPad(ui,cards,photos,page,options.getBoolean("short_drag",false),
                compact,height,index->{
                    if(index<0){page=(page+1)%pages; refresh();}
                    else choose(index);
                });
        board.addView(padView,-1,height);
        placeControls(true);
    }

    private void choose(int index) {
        if (cards.deck==null) {
            if (cards.area==null) areaPage = page;
            page = 0;
        }
        Cards.Card selected=cards.visible().get(index);
        String text = cards.tap(index);
        InputConnection editor = getCurrentInputConnection();
        if (text != null && editor != null) write(editor,selected,text);
        refresh();
    }

    private void erase() { eraser.erase(false); }
}
