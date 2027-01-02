package kr.aac.board;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.List;
import static kr.aac.board.Ui.*;

public final class LibraryEditor extends Activity {
    private static final String[] PERSONAL={"내 이름","집 주소","내 전화번호","보호자 이름","보호자 전화번호",
            "비상 연락처","학교 이름","학교 주소","우리 반","생년월일"};
    private static final String[] SYMBOLS={"👤","🏠","📱","👪","☎️","🆘","🏫","📍","🚪","🎂"};
    private Ui ui;
    private Photos photos;
    private SharedPreferences prefs;
    private Draft d;
    private LinearLayout root,page;
    private ScrollView scroll;
    private EditText name,phrase;
    private TextView preview;
    private boolean busy;
    private static final class Draft {
        Cards all;
        Cards.Card group,target,form;
        boolean groupForm,dirty,bin,include;
        int offset;
        final LinkedHashSet<String> deck=new LinkedHashSet<>();
        final Set<String> unpinned=new HashSet<>();
        final Set<String> created=new HashSet<>(),removed=new HashSet<>();
        final Map<String,String> before=new HashMap<>();
    }
    private int dp(int n){return ui.dp(n);}
    private void tell(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        if(Build.VERSION.SDK_INT>=33)setRecentsScreenshotEnabled(false);
        ui=new Ui(this);photos=new Photos(this);prefs=getSharedPreferences("input_mode",0);
        d=(Draft)getLastNonConfigurationInstance();
        if(d==null){
            if(state!=null){tell("저장한 카드로 돌아갑니다.");finish();return;}
            d=new Draft();
            try{d.all=Library.read(photos,prefs,true);}
            catch(IllegalStateException e){tell("카드를 불러오지 못했어요. 기존 자료는 그대로예요.");finish();return;}
            d.deck.addAll(Arrays.asList(prefs.getString("deck",Deck.START).split(",")));
            for(Cards.Card c:d.all.bank.children)d.before.put(c.id,c.photo);
            for(Cards.Card g:d.all.areas){
                d.before.put(g.id,g.photo);
                for(Cards.Card c:g.children)d.before.put(c.id,c.photo);
            }
        }
        if(d.form!=null)form();else browse();
    }
    @Override public Object onRetainNonConfigurationInstance(){
        if(d!=null && d.form!=null)capture();
        return d;
    }
    private LinearLayout row(){
        LinearLayout bar=new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);bar.setBaselineAligned(false);
        return bar;
    }
    private void add(LinearLayout line,View v){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
        p.setMargins(dp(3),dp(3),dp(3),dp(3));line.addView(v,p);
    }
    private TextView button(String s,Runnable r){return ui.button(s,BLUE,TINT,r);}
    private TextView smallNote(String text){
        TextView hint=ui.label(text,14,MUTED);
        hint.setTypeface(Typeface.DEFAULT);
        hint.setPadding(dp(4),dp(8),dp(4),dp(8));
        hint.setLineSpacing(dp(2),1);
        page.addView(hint);
        return hint;
    }
    private void note(String s){
        TextView t=ui.label(s,15,MUTED);t.setTypeface(Typeface.DEFAULT);
        t.setPadding(dp(4),dp(9),0,dp(10));page.addView(t);
    }
    private void start(String title,String action,Runnable go){
        root=ui.column();root.setBackgroundColor(WHITE);
        root.setPadding(dp(14),0,dp(14),dp(6));
        if(Build.VERSION.SDK_INT>=30){
            root.setOnApplyWindowInsetsListener((v,i)->{
                android.graphics.Insets edges=i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime() | WindowInsets.Type.displayCutout());
                v.setPadding(edges.left+dp(14),edges.top,edges.right+dp(14),edges.bottom+dp(6));
                return i;
            });
            getWindow().setDecorFitsSystemWindows(false);
        }
        LinearLayout header=row();
        TextView back=ui.button("‹",INK,WHITE,this::onBackPressed);back.setTextSize(32);
        back.setContentDescription("뒤로");header.addView(back,dp(48),-2);
        TextView t=ui.label(title,21,INK);t.setMaxLines(1);t.setEllipsize(TextUtils.TruncateAt.END);
        add(header,t);
        if(action!=null)header.addView(ui.button(action,BLUE,WHITE,go));
        root.addView(header);
        scroll=new ScrollView(this);page=ui.column();scroll.addView(page);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        root.setFocusableInTouchMode(true);root.requestFocus();
        setContentView(root);
    }
    private void footer(String text,Runnable r){
        TextView b=ui.button(text,WHITE,BLUE,r);
        b.setMinHeight(dp(54));b.setTextSize(18);root.addView(b,-1,-2);
    }
    private List<Cards.Card> list(){return d.group==null?d.all.areas:d.group.children;}
    private void browse(){
        d.form=null;d.target=null;
        if(shelf()){templates();return;}
        boolean groups=d.group==null;
        start(d.bin?"숨김과 휴지통":groups?"카드와 분류":d.group.label,
            d.bin?null:groups?"숨김·휴지통":"분류 편집",()->{
                if(groups){d.bin=true;browse();}else begin(d.group,true);
            });
        if(d.bin){
            note("다시 쓸 그림을 눌러 복구해요.");
            ArrayList<Cards.Card> hidden=new ArrayList<>();
            for(Cards.Card g:d.all.areas){
                if(!Library.available(g))hidden.add(g);
                for(Cards.Card c:g.children)if(!Library.available(c))hidden.add(c);
            }
            for(Cards.Card c:d.all.bank.children)if(!Library.available(c))hidden.add(c);
            if(hidden.isEmpty())note("숨기거나 삭제한 그림이 없어요.");
            grid(hidden,false,this::restore);
        }else{
            if(groups){
                LinearLayout actions=row();
                add(actions,button("＋ 새 분류",()->begin(null,true)));
                add(actions,button("＋ 새 카드",()->chooseGroup(g->{d.group=g;begin(null,false);})));
                page.addView(actions);
            }else page.addView(button("＋ 새 카드",()->begin(null,false)),-1,-2);
            page.addView(ui.button("개인화 카드  ›",BLUE,WHITE,()->{
                d.group=d.all.bank;templates();
            }),-1,-2);
            note(groups?"분류를 열어 카드를 담아요. 길게 끌면 순서가 바뀌어요.":"그림을 누르면 수정하고, 길게 끌면 옮겨요.");
            ArrayList<Cards.Card> shown=new ArrayList<>();
            for(Cards.Card c:list())if(Library.available(c))shown.add(c);
            if(shown.isEmpty())note("첫 카드를 추가해 보세요.");
            grid(shown,true,c->{
                if(groups){d.group=c;d.offset=0;browse();}else begin(c,false);
            });
        }
        if(!d.bin && groups && d.dirty)note("비어 있는 분류는 카드가 생길 때까지 키보드에 보이지 않아요.");
        if(d.dirty)footer("변경 내용 적용하기",this::applyAll);
        int y=d.offset;d.offset=0;
        scroll.post(()->scroll.scrollTo(0,y));
    }
    private void grid(List<Cards.Card> cards,boolean reorder,java.util.function.Consumer<Cards.Card> click){
        int n=Math.max(2,Math.min(7,(getResources().getConfiguration().screenWidthDp-28)/108));
        int initial=Math.min(cards.size(),Math.max(48,n*12));
        append(cards,reorder,click,n,0,initial);
    }
    private void append(List<Cards.Card> cards,boolean reorder,java.util.function.Consumer<Cards.Card> click,int n,int start,int end){
        LinearLayout line=null;
        for(int i=start;i<end;i++){
            if((i-start)%n==0){line=row();line.setWeightSum(n);page.addView(line);}
            Cards.Card c=cards.get(i);
            TextView t=ui.button("",INK,MIST,()->{d.offset=scroll.getScrollY();click.accept(c);});
            boolean group=d.all.areas.contains(c);
            String suffix="";
            if(group){
                int count=0;for(Cards.Card child:c.children)if(Library.available(child) && child.ready())count++;
                suffix=" · "+count;
            }else if(reorder && Deck.active(prefs) && d.deck.contains(c.id))suffix=" ✓";
            if(d.bin)suffix=c.archived?" · 휴지통":" · 숨김";
            if(c.personal)suffix=(c.ready()?" 🔒":" · 내용 없음")+suffix;
            t.setTextSize(15);t.setPadding(dp(3),dp(12),dp(3),dp(10));
            t.setCompoundDrawablePadding(dp(6));
            photos.show(t,c,photos.style(c),dp(68),c.label+suffix);
            t.setMaxLines(3);t.setEllipsize(TextUtils.TruncateAt.END);
            t.setContentDescription(c.label+suffix+(group?" 분류":" 카드")+
                    (c.personal?", 개인화 카드":""));
            if(reorder){
                t.setOnLongClickListener(v->v.startDragAndDrop(ClipData.newPlainText("move",""),new View.DragShadowBuilder(v),c,0));
                t.setOnDragListener((v,e)->{
                    if(!cards.contains(e.getLocalState()))return false;
                    if(e.getAction()==DragEvent.ACTION_DRAG_ENTERED)ui.surface(t,TINT);
                    if(e.getAction()==DragEvent.ACTION_DRAG_EXITED || e.getAction()==DragEvent.ACTION_DRAG_ENDED)ui.surface(t,MIST);
                    if(e.getAction()==DragEvent.ACTION_DROP){
                        List<Cards.Card> items=list();
                        int to=items.indexOf(c);
                        if(to>=0 && items.remove(e.getLocalState())){
                            items.add(to,(Cards.Card)e.getLocalState());d.dirty=true;d.offset=scroll.getScrollY();browse();
                        }
                    }
                    return true;
                });
            }
            add(line,t);
        }
        if(end<cards.size()){
            TextView more=button("더 보기 · "+end+" / "+cards.size(),()->{});
            more.setOnClickListener(v->{
                page.removeView(v);
                append(cards,reorder,click,n,end,Math.min(cards.size(),end+48));
            });
            page.addView(more,-1,-2);
        }
    }
    private boolean shelf(){return d.group==d.all.bank;}
    private void templates(){
        start("개인화 카드",null,null);
        smallNote("꼭 필요한 경우에만 사용해 주세요.\n"
                +"개인정보 유출 방지는 보장할 수 없으며, 직접 공유해 생긴 유출은 본인 책임입니다.\n"
                +"이 카드를 사용하면 위 내용에 동의한 것으로 간주합니다.");
        List<Cards.Card> items=new ArrayList<>(d.all.bank.children);
        for(Cards.Card g:d.all.areas)for(Cards.Card c:g.children)if(c.personal)items.add(c);
        LinearLayout line=null;
        for(int i=0;i<PERSONAL.length;i++){
            if(i%2==0){line=row();page.addView(line);}
            Cards.Card saved=null;
            for(Cards.Card c:items)if(c.preset==i){saved=c;break;}
            personalTile(line,i,saved);
        }
        int extra=0;
        for(Cards.Card c:items)if(c.preset<0){
            if(extra++%2==0){line=row();line.setWeightSum(2);page.addView(line);}
            personalTile(line,-1,c);
        }
        page.addView(button("＋ 다른 개인화 카드",()->newPersonal(-1)));
        note("카드를 보관한 뒤 분류에 옮겨야 키보드에 나와요.");
        if(d.dirty)footer("변경 내용 적용하기",this::applyAll);
    }
    private void newPersonal(int i){
        d.groupForm=false;d.target=null;d.form=Library.create(false);
        d.form.personal=true;d.form.preset=i;
        if(i>=0){d.form.label=PERSONAL[i];d.form.emoji=SYMBOLS[i];}
        d.include=false;
        form();
    }
    private Cards.Card owner(Cards.Card c){
        for(Cards.Card g:d.all.areas)if(g.children.contains(c))return g;
        return d.all.bank;
    }
    private void personalTile(LinearLayout line,int pos,Cards.Card saved){
        Cards.Card c=saved==null?new Cards.Card(new String[]{"","",SYMBOLS[pos],PERSONAL[pos]}):saved;
        String status=saved==null?"미입력":c.archived?"휴지통":c.hidden?"숨김":!c.ready()?"미입력":
                owner(c)==d.all.bank?"보관 중":owner(c).label+" · 배치됨";
        LinearLayout box=ui.column();
        ui.surface(box,saved!=null && c.ready()?TINT:MIST);
        box.setPadding(dp(5),dp(10),dp(5),dp(8));
        TextView title=ui.label("",15,INK);title.setGravity(Gravity.CENTER);
        photos.show(title,c,Cards.DRAWING,dp(44),c.label);
        box.addView(title);
        TextView state=ui.label(status,13,saved==null?MUTED:BLUE);
        state.setGravity(Gravity.CENTER);box.addView(state);
        box.setContentDescription(c.label+", "+status);
        box.setFocusable(true);box.setOnClickListener(v->{
            if(saved==null){newPersonal(pos);return;}
            if(!Library.available(saved)){restore(saved);return;}
            d.group=owner(saved);begin(saved,false);
        });
        add(line,box);
    }
    private void detach(Cards.Card c){
        d.deck.remove(c.id);d.unpinned.add(c.id);
        if(!shelf()){
            d.group.children.remove(c);
            d.all.bank.children.add(c);
            d.group=d.all.bank;
        }
    }
    private void chooseGroup(java.util.function.Consumer<Cards.Card> action){
        ArrayList<Cards.Card> groups=new ArrayList<>();
        ArrayList<String> labels=new ArrayList<>();
        for(Cards.Card c:d.all.areas)if(c!=d.group && Library.available(c)){
            groups.add(c);labels.add(c.label);
        }
        if(groups.isEmpty()){tell("먼저 다른 분류를 만들어 주세요.");return;}
        new AlertDialog.Builder(this).setTitle("어느 분류에 담을까요?").setItems(labels.toArray(new String[0]),(a,i)->action.accept(groups.get(i)))
            .setNegativeButton("취소",null).show();
    }
    private void copy(Cards.Card from,Cards.Card to){
        to.label=from.label;to.phrase=from.phrase;to.art=from.art;to.photo=from.photo;to.emoji=from.emoji;to.personal=from.personal;to.preset=from.preset;
    }
    private void begin(Cards.Card source,boolean group){
        d.groupForm=group;d.target=source;d.form=Library.create(group);
        d.include=source==null?Deck.active(prefs):d.deck.contains(source.id);
        if(source!=null)copy(source,d.form);
        form();
    }
    private EditText field(String hint,String text){
        EditText t=new EditText(this);t.setTextSize(18);t.setTextColor(INK);t.setSingleLine();
        t.setSaveEnabled(false);
        if(Build.VERSION.SDK_INT>=26){
            t.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            t.setImeOptions(t.getImeOptions() | android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        }
        t.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        ui.surface(t,MIST);t.setMinHeight(dp(54));t.setPadding(dp(14),0,dp(14),0);
        t.setHint(hint);t.setText(text);page.addView(t,-1,-2);return t;
    }
    private void capture(){
        d.form.label=name.getText().toString().trim();
        d.form.phrase=phrase==null?"":phrase.getText().toString().trim();
    }
    private void render(){
        capture();
        String label=d.form.label.isEmpty()?(d.groupForm?"새 분류":"새 카드"):d.form.label;
        String style=d.target==null?photos.base():photos.style(d.target);
        photos.show(preview,d.form,style,dp(98),label);
        preview.setContentDescription(label+" 그림 바꾸기");
    }
    private void form(){
        boolean fresh=d.target==null;
        start(d.form.personal?"개인화 카드":(fresh?"새 ":"")+(d.groupForm?"분류":"카드")+(fresh?"":" 편집"),"취소",this::browse);
        preview=button("",this::pick);
        preview.setTextSize(18);preview.setPadding(dp(6),dp(10),dp(6),dp(10));
        preview.setCompoundDrawablePadding(dp(6));
        LinearLayout.LayoutParams center=new LinearLayout.LayoutParams(dp(164),-2);
        center.gravity=Gravity.CENTER_HORIZONTAL;
        page.addView(preview,center);
        ui.gap(page,10);
        LinearLayout sources=row();
        add(sources,button("사진",this::pick));
        add(sources,button("파일",this::files));
        add(sources,button("그림",this::art));
        add(sources,button("이모지",this::emoji));
        page.addView(sources);
        if(Cards.ORIGINAL.equals(d.target==null?photos.base():photos.style(d.target)))
            note("이모지로 보이는 설정이에요. 사진을 보려면 카드 모양을 그림이나 실사로 바꿔 주세요.");
        note(d.groupForm?"분류 이름":"그림 아래에 보일 이름");
        name=field(d.groupForm?"예) 우리 교실":"예) 물",d.form.label);
        phrase=null;
        if(!d.groupForm){
            note(d.form.personal?"실제로 입력할 내용":"입력할 말 · 비워 두면 이름과 같아요");
            phrase=field(d.form.personal?"비워 두면 키보드에 나오지 않아요":"예) 물 주세요",
                    !d.form.personal && d.form.phrase.equals(d.form.label)?"":d.form.phrase);
            if(d.form.personal){
                TextView hint=smallNote("이 카드의 내용은 다른 친구들에게 보이지 않도록 주의하세요.");
                // Keep the note with its input when the keyboard reduces the visible area.
                EditText input=phrase;
                ScrollView host=scroll;
                host.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
                    if(input.hasFocus() && b-t<ob-ot && hint.getBottom()-input.getTop()<=b-t)
                        hint.post(()->hint.requestRectangleOnScreen(new Rect(0,0,hint.getWidth(),hint.getHeight()),true));
                });
                phrase.setSingleLine(false);phrase.setMaxLines(4);
                phrase.setHorizontallyScrolling(false);
            }else if(fresh){
                page.addView(ui.button("개인정보라면 개인화 카드로 바꾸기",BLUE,WHITE,()->{
                    capture();d.form.personal=true;d.group=d.all.bank;d.include=false;form();
                }));
            }
        }
        name.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){render();}
        });
        render();
        if(!d.groupForm && !shelf()){
            CheckBox inDeck=new CheckBox(this);inDeck.setText("한 단계 ‘내 카드’에도 담기");
            inDeck.setTextColor(INK);inDeck.setTextSize(16);inDeck.setMinHeight(dp(54));
            inDeck.setChecked(d.include);
            inDeck.setOnCheckedChangeListener((v,checked)->d.include=checked);
            page.addView(inDeck);
            if(Deck.active(prefs))note("체크하면 종류를 거치지 않고 바로 보여요.");
        }
        if(shelf()){
            note("보관만 하면 키보드에 나오지 않아요.");
            if(!fresh && d.target.ready())page.addView(button("분류에 배치하기",()->{
                capture();
                if(d.form.phrase.isEmpty()){tell("내용을 먼저 입력해 주세요.");return;}
                chooseGroup(g->{
                    if(!saveForm())return;
                    d.all.bank.children.remove(d.target);
                    g.children.add(d.target);
                    d.group=g;d.offset=0;
                    browse();
                });
            }),-1,-2);
            if(!fresh)page.addView(ui.button("휴지통으로",0xffb22929,WHITE,()->hide(true)));
        }else if(!fresh){
            LinearLayout order=row();
            add(order,button("‹ 앞으로",()->move(-1)));add(order,button("뒤로 ›",()->move(1)));
            page.addView(order);
            if(!d.groupForm)page.addView(button("다른 분류로 옮기기",()->chooseGroup(g->{
                capture();
                if(d.form.personal && d.form.phrase.isEmpty()){tell("내용을 먼저 입력해 주세요.");return;}
                if(!saveForm())return;
                d.group.children.remove(d.target);g.children.add(d.target);
                d.group=g;d.offset=0;browse();
            })),-1,-2);
            if(d.form.personal)page.addView(button("키보드에서 빼고 보관만 하기",()->{
                if(saveForm()){detach(d.target);browse();}
            }));
            LinearLayout hide=row();
            add(hide,button("숨기기",()->hide(false)));
            if(Library.custom(d.target))add(hide,ui.button("삭제",0xffb22929,MIST,()->hide(true)));
            page.addView(hide);
        }
        footer(shelf()?"보관함에 담기":fresh?(d.groupForm?"분류 만들고 카드 담기":"카드 담기"):"수정 마치기",()->{
            if(saveForm()){
                if(d.groupForm){d.group=d.target;d.offset=0;}
                browse();
            }
        });
    }
    private boolean saveForm(){
        capture();
        if(d.form.label.isEmpty()){name.setError("이름을 적어 주세요.");name.requestFocus();return false;}
        if(!d.form.personal && d.form.phrase.isEmpty())d.form.phrase=d.form.label;
        if(d.target==null){
            d.target=d.form;
            (d.groupForm?d.all.areas:d.group.children).add(d.target);
        }else copy(d.form,d.target);
        if(!d.groupForm){
            if(d.target.personal && !d.target.ready() && !shelf())detach(d.target);
            if(shelf())d.include=false;
            if(d.include)d.deck.add(d.target.id);
            else d.deck.remove(d.target.id);
        }
        d.dirty=true;
        return true;
    }
    private void move(int step){
        capture();
        if(d.form.personal && d.form.phrase.isEmpty()){tell("내용을 먼저 입력해 주세요.");return;}
        List<Cards.Card> items=d.groupForm?d.all.areas:d.group.children;
        int i=items.indexOf(d.target),j=i+step;
        while(j>=0 && j<items.size() && !Library.available(items.get(j)))j+=step;
        if(j<0 || j>=items.size()){tell(step<0?"맨 앞이에요.":"맨 뒤예요.");return;}
        if(!saveForm())return;
        Collections.swap(items,i,j);
        if(d.groupForm)d.group=null;
        browse();
    }
    private void hide(boolean trash){
        Cards.Card c=d.target;
        new AlertDialog.Builder(this).setTitle(c.label+(trash?" 삭제할까요?":" 숨길까요?"))
            .setMessage((d.groupForm?"안에 있는 카드도 함께 빠져요. ":"")+"숨김·휴지통에서 다시 꺼낼 수 있어요.")
            .setNegativeButton("취소",null).setPositiveButton(trash?"휴지통으로":"숨기기",(a,i)->{
                c.archived=trash;c.hidden=!trash;d.dirty=true;
                if(d.groupForm)d.group=null;
                browse();
            }).show();
    }
    private void restore(Cards.Card c){
        AlertDialog.Builder ask=new AlertDialog.Builder(this).setTitle(c.label)
            .setPositiveButton("복구",(a,i)->{
                c.archived=c.hidden=false;
                for(Cards.Card g:d.all.areas)if(g.children.contains(c))g.hidden=g.archived=false;
                d.dirty=true;browse();
            }).setNegativeButton("취소",null);
        if(c.archived && Library.custom(c) && c.children.isEmpty()){
            ask.setNeutralButton("완전히 삭제",(a,i)->new AlertDialog.Builder(this)
                .setTitle("적용하면 되돌릴 수 없어요").setMessage("사진과 내 카드, 고정 자리에서도 빠져요.")
                .setNegativeButton("취소",null).setPositiveButton("삭제",(b,j)->{
                    d.all.bank.children.remove(c);
                    d.all.areas.remove(c);
                    for(Cards.Card g:d.all.areas)g.children.remove(c);
                    d.deck.remove(c.id);d.removed.add(c.id);d.dirty=true;browse();
                }).show());
        }else if(c.archived && !c.children.isEmpty())ask.setMessage("분류를 완전히 지우려면 먼저 복구하고 안의 카드를 옮겨 주세요.");
        ask.show();
    }
    private void pick(){
        if(busy)return;
        capture();
        Intent intent=Build.VERSION.SDK_INT>=33 ? new Intent("android.provider.action.PICK_IMAGES"):
            new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
        try{startActivityForResult(intent.setType("image/*"),41);}
        catch(ActivityNotFoundException ex){files();}
    }
    private void files(){
        capture();
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),41);}
        catch(ActivityNotFoundException e){tell("사진을 여는 앱을 찾을 수 없어요.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=41 || result!=RESULT_OK || data==null || d==null || d.form==null)return;
        Cards.Card owner=d.form;busy=true;
        new Thread(()->{
            Bitmap bitmap=null;
            try{bitmap=PhotoCrop.read(getApplicationContext(),data.getData());}
            catch(IOException|RuntimeException e){}
            Bitmap image=bitmap;
            runOnUiThread(()->{
                busy=false;
                if(isDestroyed() || isFinishing() || owner!=d.form)return;
                if(image==null){tell("이 사진을 열 수 없어요. 다른 사진을 골라 주세요.");return;}
                new PhotoCrop(this,image).open(ui,f->{
                    d.created.add(f);owner.photo=f;render();
                });
            });
        },"AAC-photo").start();
    }
    private void emoji(){
        EditText t=new EditText(this);t.setHint("예) 🐬");t.setSingleLine();t.setText(d.form.emoji);
        new AlertDialog.Builder(this).setTitle("이모지 고르기").setView(t).setNegativeButton("취소",null)
            .setPositiveButton("사용",(a,i)->{
                if(t.getText().toString().trim().isEmpty())return;
                d.form.emoji=t.getText().toString().trim();d.form.art=d.form.photo="";render();
            }).show();
    }
    private void art(){
        ScrollView scroll=new ScrollView(this);
        LinearLayout content=ui.column();scroll.addView(content);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("그림 고르기").setView(scroll).setNegativeButton("취소",null).create();
        for(Cards.Card g:photos.originals().areas){
            ArrayList<Cards.Card> items=new ArrayList<>(g.children);items.add(0,g);
            LinearLayout line=null;
            for(int i=0;i<items.size();i++){
                if(i%3==0){line=row();line.setWeightSum(3);content.addView(line);}
                Cards.Card item=items.get(i);
                TextView t=ui.button("",INK,MIST,()->{
                    d.form.art=item.id;d.form.photo="";d.form.emoji=item.emoji;
                    if(name.length()==0)name.setText(item.label);
                    render();dialog.dismiss();
                });
                photos.show(t,item,Cards.DRAWING,dp(54),item.label);
                add(line,t);
            }
        }
        dialog.show();
    }
    private void cleanup(Set<String> files){
        for(String file:files)if(file.matches("aac-[a-f0-9-]+[.]jpg")){
            Photos.forget(file);
            new File(getCacheDir(),file).delete();
            new File(getNoBackupFilesDir(),file).delete();
        }
    }
    private void applyAll(){
        int count=0,inDeck=0;
        Set<String> unused=new HashSet<>(d.before.values());unused.addAll(d.created);
        for(Cards.Card g:d.all.areas){
            unused.remove(g.photo);
            for(Cards.Card c:g.children){
                unused.remove(c.photo);
                if(Library.available(g) && Library.available(c) && c.ready()){
                    count++;
                    if(d.deck.contains(c.id))inDeck++;
                }
            }
        }
        for(Cards.Card c:d.all.bank.children)unused.remove(c.photo);
        if(count==0 || Deck.active(prefs) && inDeck==0){
            tell(count==0?"보이는 분류에 카드를 한 장 이상 담아 주세요.":"한 단계에 쓸 카드를 한 장 이상 남겨 주세요.");return;
        }
        // Pending crops are cache files. Publish only images still referenced by this draft.
        for(String file:d.created){
            if(unused.contains(file))continue;
            File target=new File(getNoBackupFilesDir(),file);
            if(!target.isFile() && !new File(getCacheDir(),file).renameTo(target)){
                tell("사진을 다시 선택하거나 저장 공간을 확인해 주세요.");return;
            }
        }
        final String encrypted;
        try{encrypted=CardVault.seal(Library.encode(d.all));}
        catch(IOException e){tell("카드를 안전하게 저장할 수 없어요. 잠시 후 다시 시도해 주세요.");return;}
        SharedPreferences.Editor changes=prefs.edit().putString(Library.KEY,encrypted)
            .putString("deck",TextUtils.join(",",d.deck));
        d.unpinned.addAll(d.removed);
        for(int i=0;i<Shortcuts.SIZE;i++)if(d.unpinned.contains(prefs.getString("fixed_"+i,"")))changes.remove("fixed_"+i);
        for(String id:d.removed)changes.remove("face_"+id);
        if(!changes.commit()){
            // Preferences can still point to these files in memory after a failed disk write.
            d.created.removeIf(f->!unused.contains(f));
            tell("저장 공간을 확인하고 다시 적용해 주세요.");return;
        }
        SharedPreferences.Editor styles=getSharedPreferences("card_style",0).edit();
        for(String id:d.removed)styles.remove(id);
        styles.apply();
        cleanup(unused);d.created.clear();
        setResult(RESULT_OK);finish();
    }
    @Override public void onBackPressed(){
        if(d==null){finish();return;}
        if(d.form!=null){browse();return;}
        if(d.bin || d.group!=null){d.group=null;d.bin=false;d.offset=0;browse();return;}
        if(!d.dirty){finish();return;}
        new AlertDialog.Builder(this).setTitle("변경을 취소할까요?")
            .setNegativeButton("계속 편집",null).setPositiveButton("저장 안 함",(a,i)->finish()).show();
    }
    @Override protected void onDestroy(){
        if(isFinishing() && d!=null)cleanup(d.created);
        super.onDestroy();
    }
}
