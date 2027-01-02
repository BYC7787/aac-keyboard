package kr.aac.board;

import android.content.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;
import static kr.aac.board.Ui.*;

/** Ordered word IDs only. Editing is local until the teacher chooses Apply. */
final class Deck {
    static final String START="1,2,14,52,44,6,3,4,57,77";
    static boolean active(SharedPreferences p) { return p.getBoolean("singleStep",false); }
    static ArrayList<Cards.Card> words(Cards data,String ids) {
        Map<String,Cards.Card> all=new HashMap<>();
        for (Cards.Card area:data.areas) for (Cards.Card word:area.children) all.put(word.id,word);
        ArrayList<Cards.Card> result=new ArrayList<>();
        for (String id:ids.split(",")) {
            Cards.Card c=all.remove(id);
            if (c!=null) result.add(c);
        }
        return result;
    }
    static ArrayList<Cards.Card> saved(Cards data,SharedPreferences p) {
        ArrayList<Cards.Card> result=words(data,p.getString("deck",START));
        if(!result.isEmpty())return result;
        return recommended(data);
    }
    static ArrayList<Cards.Card> recommended(Cards data){
        ArrayList<Cards.Card> result=words(data,START);
        // Hidden recommendations must never cause a private word to be picked for the student.
        if(result.isEmpty()){
            for(Cards.Card group:data.areas)for(Cards.Card c:group.children){
                if(!c.personal){result.add(c);return result;}
            }
        }
        return result;
    }

    private final Ui ui;
    private final Photos photos;
    private final Cards data;
    private final SharedPreferences prefs;
    private final ArrayList<Cards.Card> list;
    private final Bundle styles;
    private final LinearLayout root,selected,catalog,actions;
    private final ScrollView picked,library;
    private final TextView count,edit,apply;
    private final Map<Cards.Card,TextView> stock=new HashMap<>();
    private final int columns;
    static void write(SharedPreferences.Editor changes,Bundle state){
        Bundle styles=state.getBundle("deckStyles");
        for(String key:styles.keySet()) changes.putString("face_"+key,styles.getString(key));
        changes.putString("deck",state.getString("deckDraft")).putBoolean("singleStep",true);
    }
    private int current=-1;
    private boolean staging;
    private int drag=-1;
    int total(){return list.size();}
    private String ids() {
        ArrayList<String> ids=new ArrayList<>();
        for (Cards.Card c:list) ids.add(c.id);
        return android.text.TextUtils.join(",",ids);
    }

    void saveState(Bundle b) {
        b.putString("deckDraft",ids());
        b.putBundle("deckStyles",styles);
        b.putInt("deckEdit",current);
    }
    private int dp(int n) {return ui.dp(n);}
    private LinearLayout line() {
        LinearLayout l=new LinearLayout(ui.context);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setBaselineAligned(false);
        return l;
    }
    private void add(LinearLayout l,View v,float weight) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,weight);
        int m=dp(2);
        p.setMargins(m,m,m,m);
        l.addView(v,p);
    }
    private TextView button(String name,Runnable click) {
        TextView b=ui.button(name,FOREST,WHITE,click);
        b.setTextSize(15);
        return b;
    }

    Deck(Ui ui,Photos photos,Cards data,SharedPreferences prefs,FrameLayout frame,Bundle state,Runnable back,Runnable done,boolean staging,Runnable lessons) {
        this.staging=staging;this.ui=ui; this.photos=photos; this.data=data; this.prefs=prefs;
        boolean restore=state!=null && state.containsKey("deckDraft");
        list=restore ? words(data,state.getString("deckDraft")) : saved(data,prefs);
        styles=restore ? new Bundle(state.getBundle("deckStyles")) : new Bundle();
        if (restore) current=state.getInt("deckEdit",-1);
        else for (Cards.Card area:data.areas) for (Cards.Card c:area.children)
            if (prefs.contains("face_"+c.id)) styles.putString(c.id,prefs.getString("face_"+c.id,null));
        android.content.res.Configuration cfg=ui.context.getResources().getConfiguration();
        boolean wide=cfg.screenWidthDp>600 && cfg.screenHeightDp<540;
        int width=cfg.screenWidthDp/(wide?2:1)-32;
        columns=Math.max(2,Math.min(6,(int)(width/(64*Math.min(1.4f,cfg.fontScale)))));
        root=ui.column();
        root.setPadding(dp(14),0,dp(14),dp(8));
        frame.addView(root,-1,-1);
        LinearLayout header=line();
        TextView prev=button("‹",back);
        prev.setTextSize(32);
        prev.setContentDescription("저장하지 않고 뒤로");
        header.addView(prev,dp(48),-2);
        count=ui.label("",19,INK);
        count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(header,count,1);
        edit=button("",()->{current=current>=0 ? -1 : 0; render();});
        TextView guide=button("예시",lessons);
        guide.setContentDescription("내 카드 편집 예시 보기");
        header.addView(guide,dp(52),-2);
        header.addView(edit);
        root.addView(header);
        if (!wide) {
            TextView hint=ui.label("위에서 빼고 아래에서 담아요. 길게 눌러 옮겨요.",13,MUTED);
            hint.setTypeface(android.graphics.Typeface.DEFAULT);
            hint.setPadding(dp(4),0,0,dp(8));
            root.addView(hint);
        }
        LinearLayout body=wide ? line() : ui.column();
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout top=ui.column();
        LinearLayout lower=ui.column();
        body.addView(top,wide ? new LinearLayout.LayoutParams(0,-1,1) : new LinearLayout.LayoutParams(-1,0,0.35f));
        body.addView(lower,wide ? new LinearLayout.LayoutParams(0,-1,1) : new LinearLayout.LayoutParams(-1,0,0.65f));
        picked=new ScrollView(ui.context);
        selected=ui.column();
        picked.addView(selected);
        top.addView(picked,new LinearLayout.LayoutParams(-1,0,1));
        actions=line();
        top.addView(actions);
        LinearLayout heading=line();
        add(heading,ui.label("전체 카드",17,INK),1);
        heading.addView(button("추천 카드",()->{
            list.clear();list.addAll(recommended(data));current=-1;render();picked.scrollTo(0,0);
        }));
        lower.addView(heading);
        library=new ScrollView(ui.context);
        catalog=ui.column();
        library.addView(catalog);
        lower.addView(library,new LinearLayout.LayoutParams(-1,0,1));
        for (Cards.Card area:data.areas) {
            TextView name=ui.label(area.label,14,MUTED);
            name.setPadding(dp(4),dp(10),0,dp(6));
            catalog.addView(name);
            LinearLayout row=null;
            for (int i=0;i<area.children.size();i++) {
                if (i%columns==0) {
                    row=line(); row.setWeightSum(columns);catalog.addView(row);
                }
                Cards.Card c=area.children.get(i);
                TextView tile=button("",()->toggle(c));
                stock.put(c,tile);
                add(row,tile,1);
            }
        }
        apply=ui.button("",WHITE,FOREST,()->{
            if (list.isEmpty()) return;
            if(!staging){
                Bundle stateToSave=new Bundle();
                saveState(stateToSave);
                SharedPreferences.Editor changes=prefs.edit();
                write(changes,stateToSave);
                changes.apply();
            }
            done.run();
        });
        apply.setMinHeight(dp(54));
        root.addView(apply,-1,-2);
        render();
    }
    private void toggle(Cards.Card c) {
        boolean adding=!list.remove(c);
        if (adding) list.add(c);
        current=-1;
        render();
        if (adding) picked.post(()->picked.scrollTo(0,selected.getHeight()));
    }

    private void face(TextView t,Cards.Card c,boolean inDeck,int index) {
        String style=styles.getString(c.id,photos.override(c));
        if (style==null) style=photos.base();
        String label=(!inDeck && index>=0 ? "✓ " : "")+c.label;
        t.setTextSize(13);
        t.setTextColor(index>=0 ? FOREST : INK);
        t.setPadding(0,dp(6),0,dp(6));
        t.setCompoundDrawablePadding(dp(4));
        photos.show(t,c,style,dp(inDeck?42:46),label);
        if (!Cards.ORIGINAL.equals(style)) t.setMaxLines(2);
        t.setContentDescription((inDeck ? (index+1)+"번째 " : "")+c.label+
                (inDeck && current>=0 ? " 편집" : index>=0 ? " 빼기" : " 담기"));
        t.setSelected(index>=0);
        ui.surface(t,index>=0?TINT:MIST);
        if (inDeck && current==index) {
            android.graphics.drawable.GradientDrawable outline=new android.graphics.drawable.GradientDrawable();
            outline.setCornerRadius(dp(12));
            outline.setStroke(dp(3),FOREST);
            t.setForeground(outline);
        }
    }
    private void move(int src,int dst) {
        if (src==dst || src<0 || dst<0 || dst>=list.size()) return;
        list.add(dst,list.remove(src));
        current=dst;
        render();
        picked.post(()->{
            LinearLayout row=(LinearLayout)selected.getChildAt(dst/columns);
            if (row!=null) row.requestRectangleOnScreen(new android.graphics.Rect(0,0,row.getWidth(),row.getHeight()));
        });
    }
    private void render() {
        selected.removeAllViews();actions.removeAllViews();
        if (list.isEmpty()) current=-1;
        count.setText("내 카드  "+list.size()+"장");
        edit.setText(current<0 ? "순서·모양" : "편집 끝");
        edit.setEnabled(!list.isEmpty());
        apply.setText(list.isEmpty() ? "카드를 한 장 이상 골라 주세요" : list.size()+(staging?"장 선택하기":"장으로 시작하기"));
        apply.setEnabled(!list.isEmpty());
        apply.setAlpha(list.isEmpty()?.45f:1f);
        if (list.isEmpty()) selected.addView(ui.label("아래에서 쓸 그림을 눌러 보세요.",15,MUTED));
        LinearLayout row=null;
        for (int i=0;i<list.size();i++) {
            if (i%columns==0) { row=line();row.setWeightSum(columns);selected.addView(row); }
            int pos=i;
            Cards.Card c=list.get(i);
            TextView t=button("",()->{
                if (current>=0) {current=pos;render();} else toggle(c);
            });
            face(t,c,true,pos);
            t.setOnLongClickListener(v->{
                drag=pos;
                return v.startDragAndDrop(ClipData.newPlainText("card",c.id),new View.DragShadowBuilder(v),this,0);
            });
            t.setOnDragListener((v,e)->{
                if (e.getLocalState()!=this) return false;
                if (e.getAction()==DragEvent.ACTION_DROP) move(drag,pos);
                return true;
            });
            add(row,t,1);
        }
        Map<Cards.Card,Integer> positions=new HashMap<>();
        for(int i=0;i<list.size();i++)positions.put(list.get(i),i);
        for (Map.Entry<Cards.Card,TextView> e:stock.entrySet()) {
            int index=positions.getOrDefault(e.getKey(),-1);
            TextView t=e.getValue();
            if (t.getTag()==null || t.isSelected()!=(index>=0) || styles.containsKey(e.getKey().id))
                face(t,e.getKey(),false,index);
            t.setTag(Boolean.TRUE);
        }
        if (current>=0) {
            Cards.Card c=list.get(current);
            TextView left=button("앞으로",()->move(current,current-1));
            TextView right=button("뒤로",()->move(current,current+1));
            left.setEnabled(current>0);right.setEnabled(current+1<list.size());
            if (!left.isEnabled()) left.setAlpha(.35f);
            if (!right.isEnabled()) right.setAlpha(.35f);
            add(actions,left,1);add(actions,right,1);
            add(actions,button("모양 바꾸기",()->{
                String value=styles.getString(c.id,photos.override(c));
                String style=value==null ? photos.base() : value;
                String next=style.equals(Cards.DRAWING)?Cards.PHOTO:style.equals(Cards.PHOTO)?Cards.ORIGINAL:Cards.DRAWING;
                String base=photos.override(c)==null ? photos.base() : photos.override(c);
                styles.putString(c.id,next.equals(base)?null:next);
                render();
            }),1.6f);
        }
    }
}
