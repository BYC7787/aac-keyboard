package kr.aac.board;

import android.content.*;
import android.widget.*;
import android.view.View;
import static kr.aac.board.Ui.*;

final class InputMode {
    private final Ui ui;
    private final SharedPreferences prefs;
    private final int[] delays = {1000,1500,2000,3000};
    private final TextView[] speeds = new TextView[delays.length];
    private TextView touch, scan, drag, normal, shortMove;
    private LinearLayout details, dragDetails;

    InputMode(Ui ui) {
        this.ui = ui;
        prefs = ui.context.getSharedPreferences("input_mode",Context.MODE_PRIVATE);
    }

    void addTo(LinearLayout box) {
        box.addView(ui.sectionTitle("입력 방식",true));
        ui.gap(box,10);
        LinearLayout row = new LinearLayout(ui.context);
        touch = option(row,"직접 누르기",() -> set(0));
        scan = option(row,"순차 스캐닝",() -> set(1));
        drag = option(row,"드래그",() -> set(2));
        box.addView(row);
        dragDetails = ui.column();
        box.addView(dragDetails);
        dragDetails.addView(ui.note("그림판 어디서든 원하는 화살표 방향으로 밀고 떼세요. 영역을 고른 뒤 그림도 같은 방법으로 골라요. 처음 누른 곳으로 돌아오면 취소돼요."));
        LinearLayout distance = new LinearLayout(ui.context);
        normal = option(distance,"보통 거리",() -> distance(false));
        shortMove = option(distance,"짧게 밀기",() -> distance(true));
        dragDetails.addView(distance);
        dragDetails.addView(ui.note("그림이 더 있으면 위쪽의 다음 버튼을 누르세요."));
        details = ui.column();
        box.addView(details);
        details.addView(ui.note("시작을 누르면 노란 테두리가 움직여요. 원하는 그림에서 선택을 누르세요. Enter나 스페이스 키로도 할 수 있어요."));
        details.addView(ui.label("다음 그림으로 넘어가는 시간",15,INK));
        ui.gap(details,8);
        LinearLayout speed = new LinearLayout(ui.context);
        String[] names = {"1초","1.5초","2초","3초"};
        for (int i=0;i<delays.length;i++) {
            int ms = delays[i];
            speeds[i] = option(speed,names[i],() -> {
                prefs.edit().putInt(ScanController.INTERVAL,ms).apply();
                update();
            });
        }
        details.addView(speed);
        details.addView(ui.note("천천히 고르려면 3초를 써 보세요. 그림 다음에는 뒤로, 멈춤, 지우기, 키보드도 고를 수 있어요."));
        update();
    }

    private TextView option(LinearLayout row,String name,Runnable action) {
        TextView button = ui.button(name,INK,MIST,action);
        button.setTextSize(15);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,-2,1);
        p.setMargins(ui.dp(2),0,ui.dp(2),0);
        row.addView(button,p);
        return button;
    }

    private void distance(boolean value) {
        prefs.edit().putBoolean("short_drag",value).apply();
        update();
    }

    private void set(int value) {
        prefs.edit().putBoolean(ScanController.ENABLED,value==1).putBoolean("drag",value==2).apply();
        update();
    }

    private void mark(TextView v,boolean selected) {
        v.setSelected(selected);
        ui.surface(v,selected ? BLUE : MIST);
        v.setTextColor(selected ? WHITE : INK);
    }

    private void update() {
        boolean active = prefs.getBoolean(ScanController.ENABLED,false);
        mark(scan,active);
        boolean sliding = prefs.getBoolean("drag",false);
        boolean easy = prefs.getBoolean("short_drag",false);
        mark(touch,!active && !sliding);
        mark(drag,sliding);
        mark(normal,!easy);
        mark(shortMove,easy);
        dragDetails.setVisibility(sliding ? View.VISIBLE : View.GONE);
        details.setVisibility(active ? View.VISIBLE : View.GONE);
        for (int i=0;i<speeds.length;i++)
            mark(speeds[i],prefs.getInt(ScanController.INTERVAL,1500)==delays[i]);
    }
}
