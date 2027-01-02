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
    private Runnable previous;

    private Ui ui;
    private Photos photos;
    private SharedPreferences prefs;
    private Draft d;
    private LinearLayout root,page;
    private ScrollView scroll;
    private EditText name,phrase;
    private TextView preview;
    private boolean busy;
    private enum Step { BROWSE, WARNING, SOURCE, WORD, DESTINATION }
    private static final class Draft {
        Step step=Step.BROWSE;
        Cards.Card origin,moving;
        Cards all;
        Cards.Card group,target,form;
        boolean groupForm,dirty,bin,managing,editing;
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
        if(d.form!=null){form();return;}
        switch(d.step){
            case WARNING:warning();break;
            case SOURCE:moveSource();break;
            case WORD:moveWord(d.origin);break;
            case DESTINATION:destination(d.origin,d.moving);break;
            default:browse();
        }
    }
    @Override public Object onRetainNonConfigurationInstance(){
        if(d!=null && d.form!=null && previous==null)capture();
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
    private TextView button(String s,Runnable r){return ui.button(s,FOREST,TINT,r);}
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
        if(action!=null){
            TextView control=ui.button(action,FOREST,WHITE,go);
            if("🗑".equals(action)){
                control.setContentDescription((d.groupForm?"분류":"카드")+" 삭제");
                control.setTextSize(23);control.setTextColor(INK);
            }
            header.addView(control);
        }
        root.addView(header);
        scroll=new ScrollView(this);page=ui.column();scroll.addView(page);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        root.setFocusableInTouchMode(true);root.requestFocus();
        setContentView(root);
    }
    private void footer(String text,Runnable r){
        TextView b=ui.button(text,WHITE,FOREST,r);
        b.setMinHeight(dp(54));b.setTextSize(18);root.addView(b,-1,-2);
    }
    private List<Cards.Card> list(){return d.group==null?d.all.areas:d.group.children;}
    private void browse(){
        d.form=null;d.target=null;d.step=Step.BROWSE;d.origin=d.moving=null;
        previous=null;
        d.all.bank.label="보관함";
        d.all.bank.emoji="📥";
        boolean groups=d.group==null;
        if(groups && !d.editing && !d.bin){
            start("카드와 분류",null,null);
            ui.gap(page,16);
            action("📁","새 분류를 만들어요",()->begin(null,true));
            action("🖼","새 카드를 만들어요",this::newCard);
            action("↔","카드의 분류를 옮겨요",this::moveSource);
            action("✎","카드를 편집해요",()->{d.editing=true;browse();});
            if(d.dirty)footer("변경 내용 적용하기",this::applyAll);
            return;
        }
        start(d.bin?"복구할 그림":groups?"카드와 분류":d.group.label,
            d.bin?null:d.managing?"완료":"관리",()->{d.managing=!d.managing;browse();});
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
            if(d.managing){
                if(groups)page.addView(button("휴지통 · 이전 그림 복구",()->{d.managing=false;d.bin=true;browse();}));
                note("그림을 눌러 수정하거나 화살표로 순서를 바꿔요.");
            }else if(groups){
                page.addView(button("보관함 · 미배치 카드",()->{d.group=d.all.bank;browse();}),-1,-2);
                note("편집할 분류를 골라요");
            }
            ArrayList<Cards.Card> shown=new ArrayList<>();
            for(Cards.Card c:list())if(Library.available(c))shown.add(c);
            if(shown.isEmpty())empty(shelf()?"보관 중인 카드가 없어요":"아직 카드가 없어요");
            if(!d.managing && !groups && !shelf() && shown.isEmpty())
                page.addView(button("카드를 만들고 보관하기",this::newCard));
            grid(shown,true,c->{
                if(d.managing){d.managing=false;begin(c,groups);return;}
                if(groups){d.group=c;d.offset=0;browse();}else begin(c,false);
            });
        }
        if(!d.bin && groups && d.dirty)note("비어 있는 분류는 카드가 생길 때까지 키보드에 보이지 않아요.");
        if(d.dirty)footer("변경 내용 적용하기",this::applyAll);
        int y=d.offset;d.offset=0;
        scroll.post(()->scroll.scrollTo(0,y));
    }
    private void grid(List<Cards.Card> cards,boolean reorder,java.util.function.Consumer<Cards.Card> click){
        int n=Math.max(2,Math.min(7,(getResources().getConfiguration().screenWidthDp-28)/112));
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
                suffix=count==0?" · 비어 있음":" · "+count;
            }else if(reorder && Deck.active(prefs) && d.deck.contains(c.id))suffix=" ✓";
            if(d.bin)suffix=c.archived?" · 휴지통":" · 숨김";
            if(c.personal)suffix=(c.ready()?" 🔒":" · 내용 없음")+suffix;
            t.setTextSize(15);t.setPadding(dp(3),dp(12),dp(3),dp(10));
            t.setCompoundDrawablePadding(dp(6));
            photos.show(t,c,photos.style(c),dp(68),c.label+suffix);
            t.setMaxLines(3);t.setEllipsize(TextUtils.TruncateAt.END);
            t.setContentDescription(c.label+suffix+(group?" 분류":" 카드")+
                    (c.personal?", 보호된 카드":""));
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
            if(d.managing && reorder){
                LinearLayout tile=ui.column(),arrows=row();
                tile.addView(t,-1,-2);
                for(int step:new int[]{-1,1}){
                    TextView arrow=ui.button(step<0?"‹":"›",FOREST,WHITE,()->{
                        d.offset=scroll.getScrollY();move(c,step);
                    });
                    arrow.setTextSize(24);
                    arrow.setContentDescription(c.label+(step<0?" 앞으로":" 뒤로"));
                    arrow.setEnabled(step<0?cards.indexOf(c)>0:cards.indexOf(c)<cards.size()-1);
                    if(!arrow.isEnabled())arrow.setAlpha(.25f);
                    arrows.addView(arrow,new LinearLayout.LayoutParams(0,dp(48),1));
                }
                tile.addView(arrows);add(line,tile);
            }else add(line,t);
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
    private void empty(String message){
        TextView text=ui.label(message,17,MUTED);
        text.setGravity(Gravity.CENTER);text.setMinHeight(dp(130));
        ui.surface(text,MIST);page.addView(text,-1,-2);ui.gap(page,12);
    }
    private void action(String icon,String text,Runnable go){
        TextView t=ui.button(text,INK,MIST,go);
        t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(86));t.setTextSize(18);t.setPadding(dp(18),dp(14),dp(14),dp(14));
        t.setCompoundDrawablePadding(dp(16));
        TextView symbol=ui.label(icon,27,FOREST);
        symbol.setGravity(Gravity.CENTER);
        int size=dp(48);
        Bitmap bitmap=Bitmap.createBitmap(getResources().getDisplayMetrics(),size,size,Bitmap.Config.ARGB_8888);
        symbol.layout(0,0,size,size);
        symbol.draw(new Canvas(bitmap));
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(new android.graphics.drawable.BitmapDrawable(getResources(),bitmap),null,null,null);
        page.addView(t,-1,-2);ui.gap(page,14);
    }
    private static final String PRIVACY="card_notice_v1";
    private void newCard(){
        if(prefs.getBoolean(PRIVACY,false))begin(null,false);
        else warning();
    }
    private void warning(){
        d.step=Step.WARNING;
        previous=this::browse;
        start("새 카드","취소",previous);
        page.addView(ui.label("개인정보를 입력하기 전에",23,INK));
        note("개인정보는 기기 안에 암호화해 저장하지만, 완벽한 보안을 보장할 수는 없어요.");
        note("기기 분실이나 해킹, 악성 앱 때문에 정보가 노출될 수 있어요. 주변 사람이 화면을 보거나 다른 앱에 공유할 때도 주의하세요.");
        note("꼭 필요한 정보만 입력하고 기기를 안전하게 관리해 주세요.");
        smallNote("개발자는 앱에 책임이 없는 사유로 발생한 피해에 대해 법령이 허용하는 범위에서 책임을 지지 않습니다.");
        CheckBox agreed=new CheckBox(this);
        agreed.setText("위 내용을 확인했습니다");agreed.setTextColor(INK);
        agreed.setTextSize(17);agreed.setMinHeight(dp(60));agreed.setSaveEnabled(false);
        page.addView(agreed,-1,-2);
        TextView next=ui.button("다음",WHITE,FOREST,()->{
            if(!agreed.isChecked())return;
            prefs.edit().putBoolean(PRIVACY,true).apply();
            begin(null,false);
        });
        next.setEnabled(false);next.setAlpha(.4f);next.setMinHeight(dp(54));
        agreed.setOnCheckedChangeListener((v,on)->{next.setEnabled(on);next.setAlpha(on?1:.4f);});
        root.addView(next,-1,-2);
    }
    private List<Cards.Card> groups(Cards.Card except){
        List<Cards.Card> result=new ArrayList<>();
        for(Cards.Card g:d.all.areas)if(g!=except && Library.available(g))result.add(g);
        return result;
    }
    private void select(String title,List<Cards.Card> items,Runnable back,java.util.function.Consumer<Cards.Card> click){
        previous=back;
        start(title,"취소",()->{browse();});
        if(items.isEmpty())empty("옮길 수 있는 카드가 없어요");
        grid(items,false,click);
    }
    private void moveSource(){
        d.step=Step.SOURCE;
        List<Cards.Card> items=groups(null);
        items.add(0,d.all.bank);
        select("어디에 있는 카드인가요?",items,this::browse,this::moveWord);
    }
    private void moveWord(Cards.Card from){
        d.step=Step.WORD;d.origin=from;
        List<Cards.Card> items=new ArrayList<>();
        for(Cards.Card c:from.children)if(Library.available(c) && c.ready())items.add(c);
        select("옮길 카드를 골라요",items,this::moveSource,c->destination(from,c));
    }
    private void destination(Cards.Card from,Cards.Card c){
        d.step=Step.DESTINATION;d.moving=c;
        List<Cards.Card> targets=groups(from);
        if(from!=d.all.bank)targets.add(d.all.bank);
        select("어디로 옮길까요?",targets,()->moveWord(from),to->{
            if(!from.children.remove(c))return;
            if(to==d.all.bank){d.deck.remove(c.id);d.unpinned.add(c.id);}
            to.children.add(c);d.editing=true;d.dirty=true;d.group=to;d.offset=0;
            browse();tell("카드를 옮겼어요. 적용하면 저장돼요.");
        });
    }
    private void copy(Cards.Card from,Cards.Card to){
        to.label=from.label;to.phrase=from.phrase;to.art=from.art;to.photo=from.photo;to.emoji=from.emoji;to.personal=from.personal;to.preset=from.preset;
    }
    private void begin(Cards.Card source,boolean group){
        d.groupForm=group;d.target=source;d.form=Library.create(group);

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
        if(d.groupForm && d.target==null && d.form.photo.isEmpty() && d.form.art.isEmpty() && "📁".equals(d.form.emoji)){
            preview.setCompoundDrawables(null,null,null,null);
            preview.setText("아래에서 그림을\n선택해 주세요");
            preview.setContentDescription(preview.getText());return;
        }
        photos.show(preview,d.form,style,dp(98),label);
        preview.setContentDescription(label+" 그림 바꾸기");
    }
    private void form(){
        boolean fresh=d.target==null;
        previous=null;
        start((fresh?"새 ":"")+(d.groupForm?"분류":"카드")+(fresh?"":" 편집"),fresh?"취소":"🗑",fresh?this::browse:this::trash);
        preview=button("",this::pick);
        preview.setTextSize(18);preview.setPadding(dp(6),dp(10),dp(6),dp(10));
        preview.setCompoundDrawablePadding(dp(6));
        LinearLayout.LayoutParams center=new LinearLayout.LayoutParams(dp(164),-2);
        center.gravity=Gravity.CENTER_HORIZONTAL;
        page.addView(preview,center);
        ui.gap(page,10);
        LinearLayout sources=row();
        add(sources,button("사진",this::pick));
        add(sources,button("카메라",this::camera));
        add(sources,button("그림",this::art));
        add(sources,button("이모지",this::emoji));
        page.addView(sources);
        if(Cards.ORIGINAL.equals(d.target==null?photos.base():photos.style(d.target)))
            note("이모지로 보이는 설정이에요. 사진을 보려면 카드 모양을 그림이나 실사로 바꿔 주세요.");
        note(d.groupForm?"분류 이름":"그림 아래에 보일 이름");
        name=field(d.groupForm?"예) 우리 교실":"예) 물",d.form.label);
        phrase=null;
        if(!d.groupForm){
            ui.gap(page,16);
            LinearLayout help=row();
            add(help,ui.label("입력할 말",16,INK));
            TextView example=button("?",()->new AlertDialog.Builder(this)
                    .setTitle("카드를 누르면 어떤 말이 나올까요?")
                    .setMessage("이름이 ‘물’이고 비워 두면\n→ 물\n\n이름이 ‘집 주소’이고 ‘가상시 예시로 123’을 적으면\n→ 가상시 예시로 123")
                    .setPositiveButton("닫기",null).show());
            example.setContentDescription("입력할 말 예시 보기");help.addView(example,dp(48),dp(48));
            page.addView(help);
            smallNote("다른 내용이 입력되길 바랄 때만 적으세요.");
            phrase=field("비워 두면 카드 이름이 입력돼요",!d.form.personal && d.form.phrase.equals(d.form.label)?"":d.form.phrase);
            phrase.setSingleLine(false);phrase.setMaxLines(4);phrase.setHorizontallyScrolling(false);
            if(d.form.personal)smallNote("🔒 보호된 카드예요. 자동 보내기와 음성 미리듣기를 하지 않아요.");
        }
        name.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){render();}
        });
        render();
        if(fresh && !d.groupForm)smallNote("보관함에 저장한 뒤 ‘카드의 분류를 옮겨요’에서 배치하세요.");
        footer(fresh?(d.groupForm?"분류 만들기":"보관함에 담기"):"수정 마치기",()->{
            if(saveForm()){
                if(d.groupForm){d.group=d.target;d.editing=true;d.offset=0;}else if(fresh){d.group=null;d.editing=false;d.offset=0;}
                browse();
            }
        });
    }
    private boolean saveForm(){
        capture();
        if(d.form.label.isEmpty()){name.setError("이름을 적어 주세요.");name.requestFocus();return false;}
        if(d.form.phrase.isEmpty())d.form.phrase=d.form.label;
        if(!d.groupForm && !d.form.phrase.equals(d.form.label))d.form.personal=true;
        if(d.target==null){
            d.target=d.form;
            (d.groupForm?d.all.areas:d.all.bank.children).add(d.target);
        }else copy(d.form,d.target);
        d.dirty=true;
        return true;
    }
    private void trash(){
        Cards.Card card=d.target;
        new AlertDialog.Builder(this).setTitle(card.label+" 삭제할까요?")
            .setMessage((d.groupForm?"안의 카드도 키보드에서 빠져요. ":"")+"관리에서 복구할 수 있어요.")
            .setNegativeButton("취소",null).setPositiveButton("휴지통으로",(a,i)->{
                card.archived=true;d.dirty=true;browse();
            }).show();
    }
    private void move(Cards.Card card,int step){
        List<Cards.Card> items=list();
        int i=items.indexOf(card),j=i+step;
        while(j>=0 && j<items.size() && !Library.available(items.get(j)))j+=step;
        if(j<0 || j>=items.size()){tell(step<0?"맨 앞이에요.":"맨 뒤예요.");return;}
        Collections.swap(items,i,j);d.dirty=true;
        browse();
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
    private void camera(){
        if(busy)return;
        capture();
        try{startActivityForResult(new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE),42);}
        catch(ActivityNotFoundException|SecurityException ex){tell("카메라를 열 수 없어요. 사진에서 골라 주세요.");}
    }
    private void files(){
        capture();
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),41);}
        catch(ActivityNotFoundException e){tell("사진을 여는 앱을 찾을 수 없어요.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==42 && result==RESULT_OK && data!=null && d!=null && d.form!=null){
            Object thumb=data.getExtras()==null?null:data.getExtras().get("data");
            if(thumb instanceof Bitmap)new PhotoCrop(this,(Bitmap)thumb).open(ui,f->{
                d.created.add(f);d.form.photo=f;render();
            });
            else tell("사진에서 다시 골라 주세요.");
            return;
        }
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
        if(previous!=null){previous.run();return;}
        if(d.form!=null || d.managing){d.managing=false;browse();return;}
        if(d.bin || d.group!=null){d.group=null;d.bin=false;d.offset=0;browse();return;}
        if(d.editing){d.editing=false;browse();return;}
        if(!d.dirty){finish();return;}
        new AlertDialog.Builder(this).setTitle("변경을 취소할까요?")
            .setNegativeButton("계속 편집",null).setPositiveButton("저장 안 함",(a,i)->finish()).show();
    }
    @Override protected void onDestroy(){
        if(isFinishing() && d!=null)cleanup(d.created);
        super.onDestroy();
    }
}
