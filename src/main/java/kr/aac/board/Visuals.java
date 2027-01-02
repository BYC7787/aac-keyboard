package kr.aac.board;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.text.*;
import android.text.style.ImageSpan;
import android.view.*;
import android.widget.*;
import static kr.aac.board.Ui.*;

/** The sketches are drawn locally. The previews use the same pictures as the IME. */
final class Visuals {
    private Visuals() {}

    static void control(TextView t,String label) {
        t.setText(label);
        int icon=Math.round(19*t.getResources().getDisplayMetrics().density);
        if (t.getWidth()>0 && t.getPaint().measureText(label)+icon*1.45f>t.getWidth()) return;
        if (t.getWidth()==0) return;
        Drawable d=new Symbol(label,t.getCurrentTextColor());
        d.setBounds(0,0,icon,icon);
        SpannableString s=new SpannableString("  "+label);
        s.setSpan(new ImageSpan(d,android.os.Build.VERSION.SDK_INT>=29 ? ImageSpan.ALIGN_CENTER : ImageSpan.ALIGN_BOTTOM),0,1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        t.setText(s);
    }

    static void decorate(TextView t) {
        t.addOnLayoutChangeListener((v,l,top,r,b,ol,ot,or,ob)->{
            if (r-l!=or-ol) control(t,t.getText().toString().trim());
        });
    }

    static class Symbol extends Drawable {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String word;
        Symbol(String word,int color) {
            this.word=word;
            p.setColor(color);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(2);
        }
        @Override public void draw(Canvas c) {
            int state=c.save();
            float k=getBounds().width()/24f;
            c.scale(k,k);
            p.setStyle(Paint.Style.STROKE);
            if(word.equals("설정")){
                for(int i=0;i<3;i++){
                    int y=5+7*i,x=i==1?16:8;
                    c.drawLine(2,y,x-3,y,p);c.drawLine(x+3,y,22,y,p);c.drawCircle(x,y,2.7f,p);
                }
            }else if(word.equals("그림")){
                c.drawRoundRect(2,3,22,21,4,4,p);c.drawCircle(8,9,1.8f,p);
                c.drawLine(4,18,10,13,p);c.drawLine(10,13,13,16,p);
                c.drawLine(13,16,17,11,p);c.drawLine(17,11,22,16,p);
            }else if(word.equals("내 카드")){
                for(int x=2;x<20;x+=11)for(int y=2;y<20;y+=11)c.drawRoundRect(x,y,x+8,y+8,2,2,p);
            }else if(word.equals("보내기")){
                Path arrow=new Path();
                arrow.moveTo(3,4);arrow.lineTo(3,9);arrow.quadTo(3,15,10,15);arrow.lineTo(21,15);
                arrow.moveTo(15,9);arrow.lineTo(21,15);arrow.lineTo(15,21);
                p.setStrokeWidth(2.7f);c.drawPath(arrow,p);
            }else if(word.equals("줄바꿈")){
                c.drawLine(21,4,21,15,p);c.drawLine(21,15,3,15,p);
                c.drawLine(3,15,9,9,p);c.drawLine(3,15,9,21,p);
            }else if(word.equals("검색")){
                c.drawCircle(10,10,7,p);c.drawLine(15,15,22,22,p);
            }else if(word.equals("이동") || word.equals("다음 칸")){
                c.drawLine(3,12,21,12,p);c.drawLine(21,12,14,5,p);c.drawLine(21,12,14,19,p);
            }else if (word.equals("키보드")) {
                c.drawRoundRect(1,4,23,20,3,3,p);
                for(int y=8;y<14;y+=4) for(int x=5;x<21;x+=5) c.drawPoint(x,y,p);
                c.drawLine(8,16,16,16,p);
            } else if (word.equals("지우기")) {
                Path path=new Path();
                path.moveTo(1,12);path.lineTo(8,4);path.lineTo(22,4);
                path.lineTo(22,20);path.lineTo(8,20);path.close();
                c.drawPath(path,p);
                c.drawLine(12,9,18,15,p);c.drawLine(12,15,18,9,p);
            } else if (word.equals("멈춤")) {
                p.setStrokeWidth(4);
                c.drawLine(8,5,8,19,p);c.drawLine(16,5,16,19,p);
            } else if (word.equals("선택") || word.equals("완료")) {
                p.setStrokeWidth(3);
                c.drawLine(4,12,10,18,p);c.drawLine(10,18,21,6,p);
            } else if (word.equals("시작") || word.equals("계속")) {
                p.setStyle(Paint.Style.FILL);
                Path path=new Path();
                path.moveTo(6,3);path.lineTo(21,12);path.lineTo(6,21);path.close();
                c.drawPath(path,p);
            } else {
                c.drawLine(18,12,4,12,p);c.drawLine(4,12,11,5,p);c.drawLine(4,12,11,19,p);
            }
            c.restoreToCount(state);
        }
        @Override public void setAlpha(int a) { p.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static final class Example extends View {
        private final int mode;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Example(Context context,int mode) {
            super(context);
            this.mode=mode;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c) {
            c.scale(getWidth()/76f,getHeight()/60f);
            for(int i=0;i<6;i++) {
                int x=2+i%3*24,y=6+i/3*24;
                p.setStyle(Paint.Style.FILL);
                p.setColor(i==1 ? (mode==1 ? 0xffffdb20 : 0xffdcece1) : 0xffeaf1ed);
                c.drawRoundRect(x,y,x+21,y+21,5,5,p);
                if (i==1 && mode==1) {
                    p.setColor(0xff8b6500); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.7f);
                    c.drawRoundRect(x,y,x+21,y+21,5,5,p);
                }
            }
            p.setColor(FOREST); p.setStyle(Paint.Style.FILL); p.setStrokeCap(Paint.Cap.ROUND);
            if (mode==0) {
                c.drawCircle(37,17,5,p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); c.drawCircle(37,17,8,p);
                p.setColor(WHITE);p.setStrokeWidth(9);c.drawLine(39,20,51,43,p);
                p.setColor(FOREST);p.setStrokeWidth(5);c.drawLine(39,20,51,43,p);
            } else if (mode==1) {
                p.setColor(0xff554200);
                for(int i=0;i<3;i++) c.drawCircle(31+i*5,17,1.6f,p);
                p.setColor(FOREST);p.setStrokeWidth(3);
                c.drawLine(14,40,57,40,p);c.drawLine(51,34,57,40,p);c.drawLine(51,46,57,40,p);
            } else {
                p.setStrokeWidth(4);
                c.drawCircle(14,42,5,p);
                c.drawLine(14,42,39,14,p);c.drawLine(28,14,39,14,p);c.drawLine(39,14,39,25,p);
            }
        }
    }
}
