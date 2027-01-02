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

    private LinearLayout options(Cards.Card card, Runnable updated) {
        Cards.Card sample = card;
        LinearLayout row = new LinearLayout(ui.context);
        row.setBaselineAligned(false);
        String selected = photos.style(sample);
        for (int i=0; i<STYLES.length; i++) {
            String style = STYLES[i];
            boolean active = style.equals(selected);
            String name = LABELS[i];
            TextView key = ui.button("",INK,WHITE,() -> {
                photos.setOverride(card,style);
                updated.run();
            });
            key.setTextSize(15);
            key.setIncludeFontPadding(false);
            key.setPadding(0,ui.dp(9),0,ui.dp(6));
            key.setCompoundDrawablePadding(ui.dp(4));
            photos.show(key,sample,style,ui.dp(46),(active ? "✓ " : "") + name);
            key.setContentDescription(name);
            mark(key,active);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,-2,1);
            params.setMargins(ui.dp(2),0,ui.dp(2),0);
            row.addView(key,params);
        }
        return row;
    }

    private void mark(TextView key, boolean active) {
        key.setSelected(active);
        key.setTextColor(active ? FOREST : INK);
        ui.surface(key,active ? TINT : MIST);
    }

    void areas() {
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
