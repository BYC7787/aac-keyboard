package kr.aac.board;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import static kr.aac.board.Ui.*;

public final class Setup extends Activity {
    private TextView action, status;
    private InputMethodManager keyboard;
    private boolean enabled;
    private Ui ui;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ui = new Ui(this);
        keyboard = getSystemService(InputMethodManager.class);
        FrameLayout viewport = new FrameLayout(this);
        viewport.setBackgroundColor(MIST);
        ScrollView scroll = new ScrollView(this);
        viewport.addView(scroll);
        LinearLayout page = ui.column();
        int pad = ui.dp(16);
        page.setPadding(pad,pad,pad,pad);
        scroll.addView(page);
        TextView heading = ui.label("그림키보드",27,INK);
        heading.setPadding(ui.dp(5),ui.dp(6),0,ui.dp(8));
        page.addView(heading);

        LinearLayout start = ui.section(page);
        status = ui.label("",18,INK);
        start.addView(status);
        ui.gap(start,12);
        action = ui.button("",WHITE,BLUE,() -> {
            if (enabled) keyboard.showInputMethodPicker();
            else startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
        });
        start.addView(action,-1,-2);

        LinearLayout tryIt = ui.section(page);
        tryIt.addView(ui.sectionTitle("직접 써 보기",false));
        tryIt.addView(ui.note("아래 칸을 누르고 음식 → 물을 골라 보세요."));
        EditText practice = new EditText(this);
        practice.setId(android.R.id.edit);
        practice.setHint("여기를 눌러 보세요");
        practice.setHintTextColor(MUTED);
        practice.setTextColor(INK);
        practice.setTextSize(19);
        practice.setPadding(pad,ui.dp(12),pad,ui.dp(12));
        practice.setMinHeight(ui.dp(56));
        practice.setMaxLines(3);
        practice.setGravity(Gravity.CENTER_VERTICAL);
        practice.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        ui.surface(practice,MIST);
        tryIt.addView(practice,-1,-2);
        new InputMode(ui).addTo(ui.section(page));
        new StylePicker(ui).addTo(ui.section(page));
        TextView help = ui.note("일반 자판으로 바꾸려면 그림 위의 ‘키보드’를 누르세요.");
        help.setPadding(pad,pad,pad,pad);
        page.addView(help);

        // Shrink the actual scrolling viewport, so focus scrolling sees the keyboard.
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            viewport.setOnApplyWindowInsetsListener((v,insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(safe.left,safe.top,safe.right,safe.bottom);
                return insets;
            });
        }
        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            if (practice.hasFocus() && b-t != ob-ot) {
                scroll.post(() -> {
                    if (!practice.hasFocus()) return;
                    int y = tryIt.getTop() + practice.getTop();
                    scroll.scrollTo(0,Math.max(0,y-(scroll.getHeight()-practice.getHeight())/2));
                });
            }
        });
        page.setFocusableInTouchMode(true);
        setContentView(viewport);
        page.requestFocus();
    }

    @Override protected void onResume() {
        super.onResume();
        updateStatus();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) updateStatus();
    }

    private void updateStatus() {
        enabled = false;
        String current = Settings.Secure.getString(getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);
        boolean active = false;
        for (InputMethodInfo method : keyboard.getEnabledInputMethodList()) {
            if (method.getPackageName().equals(getPackageName())) {
                enabled = true;
                active = method.getId().equals(current);
            }
        }
        status.setText(active ? "✓  그림키보드를 쓰고 있어요" :
                enabled ? "2단계   사용할 키보드를 골라요" : "1단계   그림키보드를 켜요");
        status.setTextColor(active ? BLUE : INK);
        action.setText(active ? "다른 키보드 선택하기" :
                enabled ? "그림키보드 선택하기" : "설정에서 그림키보드 켜기");
        action.setTextColor(active ? BLUE : WHITE);
        ui.surface(action,active ? TINT : BLUE);
    }
}
