package kr.aac.board;

import android.app.AlertDialog;
import android.content.*;
import java.util.*;

final class Shortcuts {
    static final int SIZE=4;
    private final Cards cards;
    private final SharedPreferences prefs;
    Shortcuts(Cards cards,SharedPreferences prefs) {
        this.cards=cards;
        this.prefs=prefs;
    }

    Cards.Card get(int pos) {
        String id=prefs.getString("fixed_"+pos,"");
        for (Cards.Card group:cards.areas)
            for (Cards.Card word:group.children) if (word.id.equals(id)) return word;
        return null;
    }

    int count() {
        int n=0;
        for (int i=0;i<SIZE;i++) if (get(i)!=null) n++;
        return n;
    }

    void edit(Context context,int pos,Runnable refresh) {
        AlertDialog.Builder dialog=new AlertDialog.Builder(context)
                .setTitle((pos+1)+"번 자리에 놓을 말")
                .setItems(names(cards.areas),(d,i)->{
                    List<Cards.Card> words=cards.areas.get(i).children;
                    new AlertDialog.Builder(context).setTitle(cards.areas.get(i).label)
                            .setItems(names(words),(a,j)->{
                                prefs.edit().putString("fixed_"+pos,words.get(j).id).apply();
                                refresh.run();
                            }).setNegativeButton("취소",null).show();
                }).setNegativeButton("취소",null);
        if (get(pos)!=null) dialog.setNeutralButton("이 자리 비우기",(d,k)->{
            prefs.edit().remove("fixed_"+pos).apply();
            refresh.run();
        });
        dialog.show();
    }

    private static String[] names(List<Cards.Card> items) {
        String[] labels=new String[items.size()];
        for (int i=0;i<labels.length;i++) labels[i]=items.get(i).label;
        return labels;
    }
}
