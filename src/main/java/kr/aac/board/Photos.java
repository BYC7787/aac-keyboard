package kr.aac.board;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.text.SpannableString;
import android.text.style.AbsoluteSizeSpan;
import android.util.LruCache;
import android.widget.TextView;
import java.io.*;

final class Photos {
    private final SharedPreferences settings;
    private final Context context;
    private static final LruCache<String,Bitmap> cache = new LruCache<>(64);

    Photos(Context context) {
        this.context = context.getApplicationContext();
        settings = context.getSharedPreferences("card_style", Context.MODE_PRIVATE);
    }

    Cards readCards() {
        return Library.read(this,context.getSharedPreferences("input_mode",0),false);
    }

    void migratePhotos() throws IOException {
        CardVault.migratePhotos(context.getNoBackupFilesDir());
        CardVault.migratePhotos(context.getCacheDir());
    }

    void unavailable(){
        android.widget.Toast.makeText(context,"저장한 카드를 열 수 없어 기본 그림만 표시해요. 앱을 삭제하지 말고 다시 열어 주세요.",
                android.widget.Toast.LENGTH_LONG).show();
    }

    Cards originals() {
        try {
            return new Cards(context.getAssets().open("cards.tsv"));
        } catch (IOException e) {
            throw new IllegalStateException("Missing or invalid card catalog", e);
        }
    }

    void listen(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        settings.registerOnSharedPreferenceChangeListener(listener);
    }

    void stopListening(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        settings.unregisterOnSharedPreferenceChangeListener(listener);
    }

    String base() { return settings.getString("base", Cards.DRAWING); }

    void setBase(String style) { settings.edit().putString("base",style).apply(); }

    String override(Cards.Card card) { return settings.getString(card.id,null); }

    String style(Cards.Card card) {
        SharedPreferences options=context.getSharedPreferences("input_mode",Context.MODE_PRIVATE);
        if (Deck.active(options) && options.contains("face_"+card.id))
            return options.getString("face_"+card.id,base());
        String override = override(card);
        return override == null ? base() : override;
    }

    void setOverride(Cards.Card card, String style) {
        settings.edit().putString(card.id,style).apply();
    }

    static void forget(String path){cache.remove(path);}

    void prepareDrag(Cards data,SharedPreferences options) {
        java.util.List<Cards.Card> items=Deck.active(options)?Deck.saved(data,options):data.areas;
        String[] styles=new String[Math.min(items.size(),7)];
        for(int i=0;i<styles.length;i++)styles[i]=style(items.get(i));
        new Thread(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            for(int i=0;i<styles.length;i++)load(items.get(i),styles[i]);
        },"AAC-drag-images").start();
    }

    private Bitmap load(Cards.Card card,String style) {
        if(Cards.ORIGINAL.equals(style))return null;
        if(!card.photo.isEmpty()){
            Bitmap own=cache.get(card.photo);
            if(own==null){
                BitmapFactory.Options opts=new BitmapFactory.Options();
                opts.inSampleSize=2;
                File source=new File(context.getNoBackupFilesDir(),card.photo);
                if(!source.isFile())source=new File(context.getCacheDir(),card.photo);
                try {
                    byte[] jpeg=CardVault.photo(source);
                    own=BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,opts);
                } catch(IOException e){return null;}
                if(own!=null)cache.put(card.photo,own);
            }
            if(own!=null)return own;
        }
        if(card.art.isEmpty())return null;
        String path = card.asset(style);
        Bitmap image = cache.get(path);
        if (image == null && !Cards.ORIGINAL.equals(style)) {
            try (InputStream input = context.getAssets().open(path)) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 2;
                image = BitmapFactory.decodeStream(input,null,opts);
                if (image != null) cache.put(path,image);
            } catch (IOException ignored) {
                // Keep the original symbol and label usable even if an asset fails.
            }
        }
        return image;
    }

    void show(TextView button, Cards.Card card, String style, int size, String label) {
        Bitmap image=load(card,style);
        if (image == null) {
            button.setCompoundDrawables(null,null,null,null);
            SpannableString text = new SpannableString(card.emoji + "\n" + label);
            text.setSpan(new AbsoluteSizeSpan(Math.round(size * .76f)),0,card.emoji.length(),0);
            button.setMaxLines(2);
            button.setText(text);
            return;
        }
        BitmapDrawable icon = new BitmapDrawable(button.getResources(),image) {
            private final Path clip = new Path();

            @Override public void draw(Canvas canvas) {
                clip.rewind();
                clip.addRoundRect(new RectF(getBounds()),size * .14f,size * .14f,Path.Direction.CW);
                int saved = canvas.save();
                canvas.clipPath(clip);
                super.draw(canvas);
                canvas.restoreToCount(saved);
            }
        };
        icon.setBounds(0,0,size,size);
        icon.setFilterBitmap(true);
        button.setCompoundDrawables(null,icon,null,null);
        button.setMaxLines(1);
        button.setText(label);
    }
}
