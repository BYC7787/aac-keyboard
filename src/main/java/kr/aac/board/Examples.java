package kr.aac.board;


import android.view.*;
import android.widget.*;
import java.util.*;
import static kr.aac.board.Ui.*;

/** Read-only examples. No preferences, speech engine or input connection. */
final class Examples {
    private static final String[][] DATA={
        {"스캔 속도","한 그림에서 기다리는 시간을 비교해 보세요.","빠르게 · 1초","천천히 · 3초"},
        {"조작 버튼 위치","큰 두 버튼을 손이 닿기 쉬운 쪽에 두세요.","위쪽","아래쪽"},
        {"스위치 두 개","두 개일 때는 다음을 눌러야 움직여요.","한 개 · 자동 이동","두 개 · 직접 이동"},
        {"줄부터 고르기","줄을 고른 다음 그 안에서 한 장을 골라요.","한 장씩","한 줄씩"},
        {"카드 크기","크게 보면 한 번에 보이는 그림이 줄어요.","기본 · 한 줄에 네 장","아주 크게 · 두 장"},
        {"떼는 곳에서 선택","누른 채 옮겨서 원하는 그림에서 떼세요.","처음 누른 곳","옮겨서 뗀 곳"},
        {"누르고 있을 시간","정한 시간만큼 누른 뒤 손을 떼세요.","일찍 떼면 취소","기다렸다 떼면 입력"},
        {"다음 터치까지 쉬는 시간","잠깐 쉬면 연달아 닿아도 한 번만 입력돼요.","바로 두 번","쉬는 시간 안에 두 번"},
        {"자주 쓰는 말","미리 고른 말은 영역을 거치지 않고 골라요.","두 번 선택","고정하면 한 번"},
        {"한국어 미리듣기","기기에 한국어 음성이 있으면 강조된 이름을 읽어요.","눈으로만","이름도 듣기"},
        {"머무르면 선택","포인터를 멈추면 선택돼요. 원이 차기 전에 벗어나면 취소돼요.","지나갈 때","머무를 때"},
        {"방향키로 고르기","첫 방향키로 시작하고 화살표로 이동해요.","방향키로 이동","Enter 또는 Space"},
        {"스캔 설정","한 스위치로 시작과 선택을 해요. 멈춘 뒤에는 계속을 누르세요.","시작하기","고르기"},
        {"터치 조절","손가락으로 누르거나 포인터를 멈춰서 골라요.","직접 누르기","머무르기"},
        {"카드 보기","옆 그림으로 이동하고 가운데 그림을 선택해요.","격자로 보기","한 장씩 보기"}
    };
    static int index(String title) {
        for (int i=0;i<DATA.length;i++) if (DATA[i][0].equals(title)) return i;
        return -1;
    }
    static String title(int topic) { return DATA[topic][0]; }
    static String note(int topic) { return DATA[topic][1]; }

    private final Ui ui;
    private final Photos photos;
    private final Cards cards;
    private final int topic;
    private final boolean second;
    private final int width;
    private final ArrayList<TextView> tiles=new ArrayList<>();
    private final LinearLayout panel;


    Examples(Ui ui,Photos photos,Cards cards,int topic,boolean second,int width) {
        this.ui=ui; this.photos=photos; this.cards=cards; this.topic=topic; this.second=second; this.width=width;
        panel=ui.column();
        panel.setPadding(ui.dp(10),ui.dp(12),ui.dp(10),ui.dp(14));
        ui.surface(panel,MIST);
    }
    private TextView label(String text,int size,int color) {
        TextView t=ui.label(text,size,color);
        t.setGravity(Gravity.CENTER);
        return t;
    }
    private void controls() {
        LinearLayout bar=new LinearLayout(ui.context);
        String[] labels=topic==2 && second ? new String[]{"다음","선택"} :
                new String[]{topic==12 && !second ? "시작" : "선택","멈춤"};
        for (String s:labels) {
            boolean blue=s.equals("선택") || s.equals("시작");
            TextView t=label(s,16,blue ? WHITE : INK);
            ui.surface(t,blue ? BLUE : WHITE);
            t.setMinHeight(ui.dp(54));
            bar.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        }
        panel.addView(bar,-1,-2);
    }
    private void pictures(int count) {
        LinearLayout line=new LinearLayout(ui.context);
        line.setBaselineAligned(false);
        int side=Math.min(count==2 ? 76 : 58,(width-20)/count-16);
        for (int j=0;j<count;j++) {
            Cards.Card c=topic==8 && !second && j==0 ? cards.areas.get(1) :
                    cards.areas.get(1).children.get((topic==3 && tiles.size()>=3 ? 3 : 0)+j-(topic==8 && !second ? 1 : 0));
            TextView t=label("",15,INK);
            ui.surface(t,WHITE);
            photos.show(t,c,photos.style(c),ui.dp(side),c.label);
            t.setCompoundDrawablePadding(ui.dp(3));
            t.setMinHeight(ui.dp(side+50));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
            p.setMargins(ui.dp(2),ui.dp(2),ui.dp(2),ui.dp(2));
            line.addView(t,p);
            tiles.add(t);
        }
        panel.addView(line,-1,-2);
    }
    static LinearLayout layoutSample(Ui ui,Photos photos,Cards cards,boolean wheel,int width) {
        LinearLayout result=ui.column();
        for (int r=0;r<(wheel?1:2);r++) {
            LinearLayout line=new LinearLayout(ui.context);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setBaselineAligned(false);
            for (int j=0;j<(wheel?3:4);j++) {
                Cards.Card card=cards.areas.get(1).children.get(4*r+j);
                boolean main=wheel && j==1;
                TextView t=ui.label("",main?17:13,INK);
                t.setGravity(Gravity.CENTER);
                t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                ui.surface(t,main ? TINT : WHITE);
                int side=Math.min(main?92:wheel?46:36,width/(main?2:4)-12);
                photos.show(t,card,photos.style(card),ui.dp(side),card.label);
                t.setMinHeight(ui.dp(side+36));
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,main?2:1);
                int m=ui.dp(2);
                p.setMargins(m,m,m,m);
                line.addView(t,p);
            }
            result.addView(line);
        }
        return result;
    }

    View build() {
        panel.addView(label(DATA[topic][second?3:2],17,INK),-1,-2);
        ui.gap(panel,10);
        boolean buttons=topic==1 || topic==2 || topic==12;
        if (topic==1 && !second) { controls(); ui.gap(panel,5); }
        if (topic==14) {
            LinearLayout sample=layoutSample(ui,photos,cards,second,width-20);
            panel.addView(sample);
        } else pictures(topic==4 ? (second ? 2 : 4) : topic==8 ? (second ? 1 : 2) : 3);
        if (topic==3) pictures(3);
        if (buttons && (topic!=1 || second)) { ui.gap(panel,5); controls(); }
        String s="";
        switch(topic) {
            case 2: s=second ? "다음 → 선택" : "기다리기 → 선택"; break;
            case 5: s=second ? "물 → 밥에서 떼기" : "물에서 떼기"; break;
            case 6: s=second ? "● ● ●   물" : "● ○ ○   취소"; break;
            case 7: s=second ? "물" : "물  물"; break;
            case 8: s=second ? "물" : "음식 → 물"; break;
            case 9: s=second ? "🔊  ‘물’" : "소리 없음"; break;
            case 10: s=second ? "●   물 입력" : "◔   취소"; break;
            case 11: s=second ? "밥 입력" : "물  →  밥"; break;
            case 13: s=second ? "◔ → ●" : "한 번 누르기"; break;
        }
        if (!s.isEmpty()) {
            ui.gap(panel,8);
            TextView hint=label(s,16,BLUE);
            panel.addView(hint,-1,-2);
        }
        panel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        panel.setContentDescription(DATA[topic][second?3:2]+" "+s);
        for(int i=0;i<panel.getChildCount();i++)
            panel.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        draw(0);
        return panel;
    }
    boolean animate() { return topic==0 || topic==2 || topic==3 || topic==5 || topic==6 || topic==10 || topic==11; }
    void draw(int tick) {
        int seconds=tick/10;
        int step=tick%30;
        int index=0;
        if (topic==0) index=(seconds/(second ? 3 : 1))%3;
        if (topic==2 && !second) index=seconds%3;
        if (topic==3) index=second ? (seconds%2)*3 : seconds%6;
        if (topic==5 && second) index=step<10 ? 0 : 1;
        if (topic==11) index=second || step>=10 ? 1 : 0;
        if (topic==10 || topic==6) {
            for (TextView tile:tiles) tile.setForeground(null);
            int at=second || topic==6 ? 0 : Math.min(2,step/5);
            if (second || step<15) {
                BoardAccess.Ring ring=new BoardAccess.Ring(ui.dp(1));
                ring.fraction=second ? Math.min(1,step/15f) : (step%5)/15f;
                if (second || topic!=6 || step<5) tiles.get(at).setForeground(ring);
            }
            return;
        }
        if (topic==12 && !second || topic==4) index=-1;
        if (tick%10!=0) return;
        for (int i=0;i<tiles.size();i++) {
            boolean on=i==index || topic==3 && second && i/3==index/3;
            tiles.get(i).setForeground(on ? new ScanController.Marker(ui.dp(1)) : null);
        }
    }
}
