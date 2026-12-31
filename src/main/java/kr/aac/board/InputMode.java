package kr.aac.board;

import android.content.*;

final class InputMode {
    static final String[] NAMES = {"직접 누르기","순차 스캐닝","드래그"};
    static final String[] INFO = {"원하는 그림을 손으로 눌러요.","노란 테두리가 오면 버튼 하나로 골라요.","원하는 방향으로 밀고 손을 떼요."};
    static final int[] DELAYS = {1000,1500,2000,3000};
    static final String[] SPEEDS = {"1초","1.5초","2초","3초"};
    private final SharedPreferences prefs;

    InputMode(Context context) {
        prefs = context.getSharedPreferences("input_mode",Context.MODE_PRIVATE);
    }

    int current() {
        return prefs.getBoolean("drag",false) ? 2 : prefs.getBoolean(ScanController.ENABLED,false) ? 1 : 0;
    }

    void set(int value) {
        prefs.edit().putBoolean(ScanController.ENABLED,value==1).putBoolean("drag",value==2).apply();
    }

    int speed() {
        int ms = prefs.getInt(ScanController.INTERVAL,1500);
        for (int i=0;i<DELAYS.length;i++) if (ms==DELAYS[i]) return i;
        return 1;
    }

    void speed(int i) { prefs.edit().putInt(ScanController.INTERVAL,DELAYS[i]).apply(); }
    boolean shortMove() { return prefs.getBoolean("short_drag",false); }
    void shortMove(boolean value) { prefs.edit().putBoolean("short_drag",value).apply(); }
}
