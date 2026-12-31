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
    private final int[] colors = {0xffe1eeff,0xffffedd7,0xffffe6ee,0xffeae6ff,
                                  0xffdcf6ed,0xfffff4cc,0xffdff4ff,0xffe8eaff};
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
        board.setBackgroundColor(0xfff2f5fa);
        int pad = ui.dp(5);
        board.setPadding(pad,pad,pad,pad);
        LinearLayout bar = new LinearLayout(this);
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
        int panel = compact ? 128 : Math.min(282, Math.max(204, height * 38 / 100));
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
        title.setText(first ? "영역을 골라요" : "‹  " + cards.area.label + "  ·  뒤로");
        title.setClickable(!first);
        title.setFocusable(!first);
        grid.removeAllViews();
        int columns = compact ? 6 : 4;
        int rows = Math.min(compact ? 2 : 3, (cards.visible().size()+columns-1)/columns);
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
            key.setTextSize(compact || word.length() >= 4 ? 14 : 16);
            int width = (getResources().getConfiguration().screenWidthDp-10)/columns;
            int size = Math.min(ui.dp(Math.min(72,width-12)),height - key.getLineHeight() - ui.dp(10));
            key.setPadding(0,ui.dp(5),0,ui.dp(2));
            key.setCompoundDrawablePadding(ui.dp(2));
            photos.show(key,card,photos.style(card),Math.max(ui.dp(20),size),word);
            key.setContentDescription(word + (first ? " 영역" : " 입력"));
            ui.surface(key, first ? colors[i % colors.length] : WHITE);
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
