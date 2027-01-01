package kr.aac.board;

import android.content.*;

final class InputMode {
    static final String[] NAMES = {"직접 누르기","순차 스캐닝","드래그"};
    static final String[] INFO = {"그림을 바로 눌러요.","노란 테두리가 오면 선택해요.","화살표 방향으로 밀고 떼요."};
    static final int[] DELAYS = {500,1000,1500,2000,2500,3000,3500,4000,4500,5000,5500,6000};
    static final String[] SPEEDS = {"0.5초","1초","1.5초","2초","2.5초","3초","3.5초","4초","4.5초","5초","5.5초","6초"};
    final SharedPreferences prefs;

    InputMode(Context context) {
        prefs = context.getSharedPreferences("input_mode",Context.MODE_PRIVATE);
    }

    static final String[] SIZES={"기본","크게","아주 크게"};

    static int size(SharedPreferences prefs) {
        if (prefs.getBoolean("scan",false)) return prefs.getInt("scanSize",0);
        return prefs.getBoolean("extra",false) ? 2 : prefs.getBoolean("large",false) ? 1 : 0;
    }

    void size(int value) {
        SharedPreferences.Editor edit=prefs.edit();
        if (current()==1) edit.putInt("scanSize",value);
        else edit.putBoolean("large",value>0).putBoolean("extra",value==2);
        edit.apply();
    }

    static boolean focused(SharedPreferences prefs) {
        return !prefs.getBoolean("drag",false) && prefs.getBoolean(
                prefs.getBoolean("scan",false) ? "scanWheel" : "touchWheel",false);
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
        return 2;
    }

    void speed(int i) { prefs.edit().putInt(ScanController.INTERVAL,DELAYS[i]).apply(); }
    boolean shortMove() { return prefs.getBoolean("short_drag",false); }
    void shortMove(boolean value) { prefs.edit().putBoolean("short_drag",value).apply(); }
}
