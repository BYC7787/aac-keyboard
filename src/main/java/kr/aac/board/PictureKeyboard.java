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
    private boolean asking;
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
        for(TextView button:new TextView[]{select,delete,submit}){
            if(button==null)continue;
            button.setTextSize(compact?17:19);
            button.setGravity(android.view.Gravity.CENTER);
            button.setMaxLines(1);
            if(android.os.Build.VERSION.SDK_INT>=26)
                button.setAutoSizeTextTypeUniformWithConfiguration(12,20,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            addKey(primary,button,height,button==select?1.22f:1);
        }
    }
    private long lastAction=-1000;
    private int actionKey=-1, keyRevision;
    private TextView actionKeyView;
    private TextView editorButton(){
        int token=generation,op=operation();
        InputConnection editor=getCurrentInputConnection();
        TextView b=ui.button(caption(op),BLUE,TINT,()->{
            if(asking || token!=generation || !isInputViewShown() || editor==null ||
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
        Visuals.Symbol icon=new Visuals.Symbol(caption(op),BLUE);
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
    private void question(String prompt,TextView no,TextView yes){
        asking=true;
        eraser.stop();touch.cancel();access.end();scan.reset();
        wheel=null;

        if(fixed.isShown())fixed.setVisibility(View.INVISIBLE);
        grid.removeAllViews();
        scroll.scrollTo(0,0);
        int h=scroll.getLayoutParams().height;
        int buttons=Math.min(ui.dp(86),Math.max(ui.dp(48),h/2));
        TextView label=ui.label(prompt,compact?16:21,INK);
        label.setGravity(android.view.Gravity.CENTER);
        label.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        grid.addView(label,-1,h-buttons-ui.dp(5));
        LinearLayout line=new LinearLayout(this);
        line.setBaselineAligned(false);
        grid.addView(line,-1,-2);
        no.setTextSize(19);
        yes.setTextSize(19);
        shortTap(yes);
        int dp=Math.round(buttons/getResources().getDisplayMetrics().density);
        addKey(line,no,dp,1);
        addKey(line,yes,dp,1.35f);
        for(LinearLayout row:new LinearLayout[]{bar,primary}){
            for(int i=0;i<row.getChildCount();i++){
                View item=row.getChildAt(i);
                if(!scan.enabled() || (item!=scan.button() && item!=other))
                    item.setVisibility(View.INVISIBLE);
            }
        }
        scan.add(no);scan.add(yes);scan.protect(yes);scan.start();
    }
    private String unit(){
        InputConnection ic=getCurrentInputConnection();
        if(ic!=null && !TextUtils.isEmpty(ic.getSelectedText(0)))return "선택한 글";
        return byCard() && eraser.known() ? "카드 한 장" : "한 글자";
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
    private LinearLayout bar, board, fixed, primary, controls;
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
        if (asking || access==null || scan.enabled() || options.getBoolean("drag",false)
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
        if(asking && code==KeyEvent.KEYCODE_BACK){held.add(code);refresh();return true;}
        if (scan!=null && scan.enabled() && isInputViewShown() && scan.button().isShown()
                && event.hasNoModifiers() && scan.handles(code)) {
            held.add(code);
            if (event.getRepeatCount()==0) scan.input(code);
            return true;
        }
        if (!asking && access!=null && isInputViewShown() && grid.isShown() && !scan.enabled()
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
        board.setBackgroundColor(0xfff2f4f6);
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
        title = ui.button("", BLUE, WHITE, this::home);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        picker = ui.button("키보드", INK, WHITE,() -> {
            scan.stop();
            getSystemService(InputMethodManager.class).showInputMethodPicker();
        });
        delete = ui.button("지우기", INK, WHITE,() -> {
            if (scan.enabled() && !InputMode.focused(options)) confirmErase();
            else { erase(); if(scan.enabled())refresh(); }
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

    // Keep the primary controls anchored independently of page, row and confirmation actions.
    private void placeControls(boolean scanning) {
        View pair=compact ? controls : primary;
        boolean bottom=scanning && (options.getBoolean("drag",false) || !options.getBoolean("topControls",false));
        int position=bottom ? board.getChildCount()-1 : 1;
        if (board.indexOfChild(pair)!=position) {
            board.removeView(pair);
            board.addView(pair,position);
        }
    }

    private void refresh() {
        asking=false;generation++;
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
        if(scan.enabled() && InputMode.focused(options)) shortTap(delete);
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
        ui.surface(title,BLUE);
        title.setClickable(!first);
        title.setFocusable(!first);
        boolean resume = scan.running();
        scan.reset();
        wheel=null;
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
        if (scanning && fixed.getVisibility()==View.VISIBLE) {
            int h=getResources().getConfiguration().screenHeightDp;
            int limit=compact ? Math.max(60,h-270) : Math.max(222,h-424);
            scroll.getLayoutParams().height=ui.dp(Math.min(panel,limit));
        }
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
        int capacity=rows*columns;
        int count=cards.visible().size();
        boolean paged=!focused && (slide || large || count>96) && count>capacity;
        int pages=(count+capacity-1)/capacity;
        if (!paged || page>=pages) page=0;
        int start=page*capacity;
        int end=paged ? Math.min(start+capacity,count) : count;
        TextView turn=null;
        if (paged) {
            turn=ui.button((scanning ? "" : "다음 ")+(page+1)+"/"+pages+(scanning ? " ›" : ""),BLUE,TINT,()->{
                page=(page+1)%pages;
                refresh();
            });
            turn.setContentDescription((page+1)+"쪽, 전체 "+pages+"쪽, 다음 페이지");
        }
        if (scanning) {
            primary.setVisibility(View.VISIBLE);
            int target=compact ? 68 : getResources().getConfiguration().screenHeightDp<650 ? 68 : 88;
            TextView action=scan.button();
            other=scan.manual() ? ui.button("다음",INK,WHITE,scan::next) : scan.pauseButton();
            action.setTextSize(compact ? 20 : 24);
            other.setTextSize(compact ? 19 : 22);
            core(action,target);
            addKey(bar,other,compact?68:56,1.45f);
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
            if (scanning && compact) item.getLayoutParams().height=ui.dp(68);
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
            int available = ui.dp(width-10);
            if (measured > available) {
                key.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                        key.getTextSize()*available/measured);
            }
            int size = Math.min(ui.dp(Math.min(large ? 96+24*sizeMode : 78,width-12)),height - key.getLineHeight() - ui.dp(scanning && large ? 18 : 12));
            boolean shortKey=compact && height<=ui.dp(52);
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
            if (groups) key.setTextColor(0xff184f9c);
            key.setContentDescription(word + (groups ? " 영역" : " 입력"));

            if (scanning) scan.add(key);
            else if (slide || options.getInt("hold",0)>0 || options.getInt("block",0)>0)
                key.setOnTouchListener(touch);
        }
        scroll.scrollTo(0,0);
        if (scanning) {
            // One permanent action tile, immediately after the last card.
            scan.add(submit);scan.guardAction(submit,focused?delete:null);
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
            int iconSize=compact ? 32 : 35;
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

    private void confirmErase() {
        int revision=confirmation;
        String amount=unit();
        int token=++generation;
        TextView keep=ui.button("취소",BLUE,TINT,this::refresh);
        TextView remove=ui.button(amount+" 지우기",0xffa71d2a,WHITE,()->{
            if(token!=generation || !asking)return;
            if(revision==confirmation && amount.equals(unit()))erase();
            refresh();
        });
        keep.setContentDescription("지우기 취소");
        remove.setContentDescription(amount+" 지우기 확인");
        question(amount+" 지울까요?",keep,remove);
    }

    private void erase() { eraser.erase(false); }
}
