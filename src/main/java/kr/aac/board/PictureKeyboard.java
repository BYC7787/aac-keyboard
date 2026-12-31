package kr.aac.board;

import android.content.SharedPreferences;
import android.inputmethodservice.InputMethodService;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.*;
import android.widget.*;
import static kr.aac.board.Ui.*;

public final class PictureKeyboard extends InputMethodService {
    private Cards cards;
    private LinearLayout grid;
    private ScrollView scroll;
    private TextView title;
    private Ui ui;
    private Photos photos;
    private boolean compact;

    // Setup and the IME share a process, including while the practice field is open.
    private final SharedPreferences.OnSharedPreferenceChangeListener styleChanged = (prefs,key) -> {
        if (grid != null && isInputViewShown()) refresh();
    };

    @Override public void onCreate() {
        super.onCreate();
        photos = new Photos(this);
        cards = photos.readCards();
        photos.listen(styleChanged);
    }

    @Override public void onDestroy() {
        photos.stopListening(styleChanged);
        super.onDestroy();
    }

    @Override public boolean onEvaluateFullscreenMode() { return false; }

    private void addKey(LinearLayout row, View key, int height, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ui.dp(height), weight);
        int gap = ui.dp(3);
        p.setMargins(gap,gap,gap,gap);
        row.addView(key,p);
    }

    @Override public View onCreateInputView() {
        ui = new Ui(this);
        compact = getResources().getConfiguration().screenHeightDp < 480;
        LinearLayout board = ui.column();
        board.setBackgroundColor(0xffedf1f6);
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
                int bottom = nav.bottom == 0 ? 0 : Math.max(ui.dp(48),nav.bottom);
                board.setPadding(pad,pad,pad,pad+bottom);
            };
            fit.run();
            board.setOnApplyWindowInsetsListener((v,insets) -> {
                fit.run();
                return insets;
            });
        }
        LinearLayout bar = new LinearLayout(this);
        bar.setBaselineAligned(false);
        board.addView(bar);
        title = ui.button("", BLUE, WHITE, this::home);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        addKey(bar,title,48,2);
        addKey(bar,ui.button("키보드", INK, WHITE,
            () -> getSystemService(InputMethodManager.class).showInputMethodPicker()),48,1);
        addKey(bar,ui.button("지우기", INK, WHITE, this::erase),48,1);
        scroll = new ScrollView(this);
        grid = ui.column();
        scroll.addView(grid);
        int height = getResources().getConfiguration().screenHeightDp;
        int panel = compact ? 138 : Math.min(324, Math.max(246, height * 38 / 100));
        board.addView(scroll,-1,ui.dp(panel));
        home();
        return board;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info,restarting);
        if (title != null) {
            if (restarting) refresh();
            else home();
        }
    }

    private void home() {
        cards.area = null;
        refresh();
    }

    private void refresh() {
        boolean first = cards.area == null;
        title.setText(first ? "영역을 골라요" : "‹  뒤로   " + cards.area.label);
        title.setTextColor(first ? BLUE : WHITE);
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0,0,0,0);
        if (first) {
            title.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
            title.setPadding(ui.dp(8),0,0,0);
            ui.icon(title,true);
        } else {
            title.setCompoundDrawables(null,null,null,null);
        }
        ui.surface(title,first ? 0xffedf1f6 : BLUE);
        title.setClickable(!first);
        title.setFocusable(!first);
        grid.removeAllViews();
        int columns = compact ? 6 : 4;
        int rows = Math.min(compact ? 2 : 3,(cards.visible().size()+columns-1)/columns);
        int height = scroll.getLayoutParams().height / rows - ui.dp(6);
        LinearLayout row = null;
        for (int i=0;i<cards.visible().size();i++) {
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
            String word = card.label;
            key.setTextSize(compact ? 14 : word.length() >= 4 ? 14 : 17);
            int width = (getResources().getConfiguration().screenWidthDp-10)/columns;
            float measured = key.getPaint().measureText(word);
            int available = ui.dp(width-10);
            if (measured > available) {
                key.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                        key.getTextSize()*available/measured);
            }
            int size = Math.min(ui.dp(Math.min(78,width-12)),height - key.getLineHeight() - ui.dp(12));
            key.setPadding(0,ui.dp(5),0,ui.dp(2));
            key.setCompoundDrawablePadding(ui.dp(2));
            photos.show(key,card,photos.style(card),Math.max(ui.dp(20),size),word);
            key.setContentDescription(word + (first ? " 영역" : " 입력"));
            key.setElevation(ui.dp(1));
        }
        scroll.scrollTo(0,0);
    }

    private void choose(int index) {
        String text = cards.tap(index);
        InputConnection editor = getCurrentInputConnection();
        if (text != null && editor != null) editor.commitText(text,1);
        refresh();
    }

    private void erase() {
        InputConnection editor = getCurrentInputConnection();
        if (editor == null) return;
        if (!TextUtils.isEmpty(editor.getSelectedText(0))) editor.commitText("",1);
        else if (!editor.deleteSurroundingTextInCodePoints(1,0))
            sendDownUpKeyEvents(android.view.KeyEvent.KEYCODE_DEL);
    }
}
