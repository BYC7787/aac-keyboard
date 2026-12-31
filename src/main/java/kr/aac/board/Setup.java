package kr.aac.board;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import static kr.aac.board.Ui.*;

public final class Setup extends Activity {
    private TextView enable, select;
    private InputMethodManager keyboard;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Ui ui = new Ui(this);
        keyboard = getSystemService(InputMethodManager.class);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xfff4f7fc);
        scroll.setOnApplyWindowInsetsListener((v,insets) -> {
            v.setPadding(0,insets.getSystemWindowInsetTop(),0,insets.getSystemWindowInsetBottom());
            return insets;
        });
        LinearLayout page = ui.column();
        int pad = ui.dp(22);
        page.setPadding(pad,pad,pad,pad);
        scroll.addView(page);
        page.addView(ui.label("그림키보드",16,BLUE));
        page.addView(ui.label("그림으로 말해 볼까요?",27,INK),-1,ui.dp(68));
        TextView intro = ui.label("처음 한 번만 설정하면 다른 앱에서도\n입력창을 눌러 그림을 고를 수 있어요.",16,0xff53647d);
        intro.setLineSpacing(ui.dp(3),1);
        page.addView(intro);
        page.addView(new Space(this),-1,pad);
        enable = ui.button("", BLUE, WHITE, () ->
            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        select = ui.button("2   그림키보드 선택하기", WHITE, BLUE, keyboard::showInputMethodPicker);
        page.addView(enable,-1,ui.dp(60));
        page.addView(new Space(this),-1,ui.dp(10));
        page.addView(select,-1,ui.dp(60));
        page.addView(new Space(this),-1,ui.dp(36));
        new StylePicker(ui).addTo(page);
        page.addView(new Space(this),-1,ui.dp(26));
        page.addView(ui.label("직접 해 보기",21,INK));
        page.addView(ui.label("아래를 누르고  음식 → 물  순서로 골라 보세요.",15,0xff52637c),-1,ui.dp(56));
        EditText practice = new EditText(this);
        practice.setHint("여기를 눌러 보세요");
        practice.setHintTextColor(0xff697990);
        practice.setTextColor(INK);
        practice.setTextSize(20);
        practice.setPadding(pad,pad,pad,pad);
        practice.setMinLines(2);
        practice.setGravity(Gravity.TOP);
        ui.surface(practice,WHITE);
        page.addView(practice);
        page.addView(new Space(this),-1,pad);
        page.addView(ui.label("원래 자판으로 돌아가려면 그림 위의 ‘키보드’를 누르세요.",14,0xff53647d));
        page.setFocusableInTouchMode(true);
        setContentView(scroll);
        page.requestFocus();
    }

    @Override protected void onResume() {
        super.onResume();
        boolean enabled = false;
        for (InputMethodInfo method : keyboard.getEnabledInputMethodList())
            if (method.getPackageName().equals(getPackageName())) enabled = true;
        enable.setText(enabled ? "✓   그림키보드가 켜져 있어요" : "1   설정에서 그림키보드 켜기");
        select.setEnabled(enabled);
        select.setAlpha(enabled ? 1 : 0.55f);
    }
}
