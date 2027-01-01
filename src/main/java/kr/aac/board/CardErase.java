package kr.aac.board;

import android.view.*;
import android.view.inputmethod.*;
import java.util.ArrayDeque;

/** Session-only undo boundaries. No editor text retained, only our own card labels. */
final class CardErase implements View.OnTouchListener {
    private final PictureKeyboard ime;
    private final ArrayDeque<String> cards=new ArrayDeque<>();
    private int end=-1, pressAt=-1;
    private View down;
    private boolean repeated;
    CardErase(PictureKeyboard ime){this.ime=ime;}

    void stop(){
        if(down!=null){
            down.removeCallbacks(repeat);
            down.setPressed(false);
            down=null;
        }
    }
    void reset(){stop();cards.clear();end=-1;}
    void selection(int a,int b){
        if(a!=b || (end>=0 && a!=end) || (down!=null && pressAt>=0 && a!=pressAt))reset();
    }
    private int cursor(InputConnection ic){
        if(ic==null)return -1;
        ExtractedTextRequest request=new ExtractedTextRequest();
        request.hintMaxChars=128;
        ExtractedText t=ic.getExtractedText(request,0);
        return t==null || t.selectionStart<0 || t.selectionStart!=t.selectionEnd ? -1 :
                t.startOffset+t.selectionStart;
    }
    boolean commit(InputConnection ic,String word){
        stop();
        if(!ime.byCard())return ic.commitText(word,1);
        int pos=cursor(ic);
        if(pos!=end)reset();
        boolean ok=ic.commitText(word,1);
        if(!ok || pos<0 || cursor(ic)!=pos+word.length()){
            reset();return ok;
        }
        end=pos+word.length();
        cards.push(word);
        if(cards.size()>128)cards.removeLast();
        return true;
    }
    private boolean match(InputConnection ic,int pos){
        if(cards.isEmpty() || pos!=end)return false;
        String word=cards.peek();
        CharSequence before=ic.getTextBeforeCursor(word.length(),0);
        return before!=null && word.contentEquals(before);
    }
    boolean known(){InputConnection ic=ime.getCurrentInputConnection();return match(ic,cursor(ic));}
    boolean erase(boolean loop){
        InputConnection ic=ime.getCurrentInputConnection();
        if(ic==null)return false;
        if(!android.text.TextUtils.isEmpty(ic.getSelectedText(0))){
            reset();
            if(!loop)ic.commitText("",1);
            return false;
        }
        int pos=cursor(ic);
        if(loop && (pos<=0 || pos!=pressAt))return false;
        if(ime.byCard()){
            if(match(ic,pos)){
                String word=cards.pop();
                end-=word.length();
                if(ic.deleteSurroundingText(word.length(),0) && cursor(ic)==end){
                    pressAt=end;
                    return !cards.isEmpty();
                }
                reset();return false;
            }
            reset();
            if(loop)return false;
        }
        CharSequence before=ic.getTextBeforeCursor(2,0);
        if(before!=null && before.length()==0)return false;
        if(!ic.deleteSurroundingTextInCodePoints(1,0)){
            if(!loop)ime.sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
            return false;
        }
        pressAt=cursor(ic);
        return pressAt>0 && pressAt<pos;
    }
    private final Runnable repeat=new Runnable(){
        @Override public void run(){
            if(down==null || !down.isShown() || !ime.isInputViewShown()){stop();return;}
            repeated=true;
            if(erase(true) && down!=null)down.postDelayed(this,ime.byCard()?520:190);
            else stop();
        }
    };
    @Override public boolean onTouch(View v,MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            stop();
            pressAt=cursor(ime.getCurrentInputConnection());
            down=v;repeated=false;v.setPressed(true);
            if(pressAt>0 && (!ime.byCard() || known()))v.postDelayed(repeat,720);
            return true;
        }
        if(down!=v)return true;
        if(action==MotionEvent.ACTION_CANCEL || e.getPointerCount()!=1 ||
                e.getX()<0 || e.getX()>=v.getWidth() || e.getY()<0 || e.getY()>=v.getHeight()){
            stop();return true;
        }
        if(action==MotionEvent.ACTION_UP){
            stop();
            if(!repeated)v.performClick();
        }
        return true;
    }
}
