package kr.aac.board;

import android.app.AlertDialog;
import android.view.*;
import android.widget.*;
import java.util.*;
import static kr.aac.board.Ui.*;

final class StylePicker {
    private static final String[] STYLES = {Cards.DRAWING,Cards.PHOTO,Cards.ORIGINAL};
    private static final String[] LABELS = {"그림","실사","이모지"};
    private final Ui ui;
    private final Photos photos;
    private final Cards cards;

    StylePicker(Ui ui) {
        this.ui = ui;
        photos = new Photos(ui.context);
        cards = photos.readCards();
    }

    void addTo(LinearLayout page) {
        page.addView(ui.label("카드는 어떻게 볼까요?",20,INK));
        TextView note = ui.label("기본 모양을 고르세요. 실사는 AI로 만든 이미지예요.",14,0xff51617a);
        note.setPadding(0,ui.dp(6),0,ui.dp(12));
        page.addView(note);
        page.addView(options(null,null));
        page.addView(new Space(ui.context),-1,ui.dp(8));
        page.addView(ui.button("카드마다 다르게 고르기  ›",BLUE,WHITE,this::areas),-1,ui.dp(48));
    }

    private LinearLayout options(Cards.Card card, Runnable updated) {
        boolean global = card == null;
        Cards.Card sample = global ? cards.areas.get(1).children.get(0) : card;
        LinearLayout row = new LinearLayout(ui.context);
        row.setBaselineAligned(false);
        String selected = global ? photos.base() : photos.style(sample);
        for (int i=0; i<STYLES.length; i++) {
            String style = STYLES[i];
            boolean active = style.equals(selected);
            String name = LABELS[i];
            TextView key = ui.button("",INK,WHITE,() -> {
                if (global) {
                    photos.setBase(style);
                    for (int j=0; j<row.getChildCount(); j++) {
                        TextView option = (TextView) row.getChildAt(j);
                        boolean chosen = style.equals(STYLES[j]);
                        mark(option,chosen);
                        photos.show(option,sample,STYLES[j],ui.dp(58),(chosen ? "✓ " : "") + LABELS[j]);
                    }
                } else {
                    photos.setOverride(card,style);
                    updated.run();
                }
            });
            key.setTextSize(15);
            key.setIncludeFontPadding(false);
            key.setPadding(0,ui.dp(9),0,ui.dp(6));
            key.setCompoundDrawablePadding(ui.dp(4));
            photos.show(key,sample,style,ui.dp(58),(active ? "✓ " : "") + name);
            key.setContentDescription(name);
            mark(key,active);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,ui.dp(106),1);
            params.setMargins(ui.dp(2),0,ui.dp(2),0);
            row.addView(key,params);
        }
        return row;
    }

    private void mark(TextView key, boolean active) {
        key.setSelected(active);
        key.setTextColor(active ? WHITE : INK);
        ui.surface(key,active ? BLUE : WHITE);
    }

    private void areas() {
        String[] titles = new String[cards.areas.size()];
        for (int i=0;i<titles.length;i++) titles[i] = cards.areas.get(i).label;
        new AlertDialog.Builder(ui.context).setTitle("영역을 고르세요")
            .setItems(titles,(dialog,i) -> showGroup(cards.areas.get(i)))
            .setNegativeButton("닫기",null).show();
    }

    private void showGroup(Cards.Card group) {
        List<Cards.Card> items = new ArrayList<>();
        items.add(group);
        items.addAll(group.children);
        String[] names = new String[items.size()];
        for (int i=0;i<names.length;i++) {
            Cards.Card item = items.get(i);
            String style = photos.override(item);
            String label = style == null ? "기본값" : LABELS[Arrays.asList(STYLES).indexOf(style)];
            names[i] = item.label + (i==0 ? " (영역 버튼)" : "") + "   ·   " + label;
        }
        new AlertDialog.Builder(ui.context).setTitle(group.label)
            .setItems(names,(dialog,i) -> customize(items.get(i),group))
            .setNeutralButton("다른 영역",(dialog,i) -> areas())
            .setNegativeButton("닫기",null).show();
    }

    private void customize(Cards.Card card, Cards.Card group) {
        AlertDialog dialog = new AlertDialog.Builder(ui.context).setTitle(card.label)
            .setNegativeButton("취소",null)
            .setNeutralButton("기본값 따르기",(d,i) -> {
                photos.setOverride(card,null);
                showGroup(group);
            }).create();
        dialog.setView(options(card, () -> {
            dialog.dismiss();
            showGroup(group);
        }));
        dialog.show();
    }
}
