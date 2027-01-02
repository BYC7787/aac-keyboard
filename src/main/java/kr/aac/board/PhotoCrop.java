package kr.aac.board;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.UUID;
import java.util.function.Consumer;
import static kr.aac.board.Ui.*;

final class PhotoCrop extends View {
    private final Bitmap image;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private float x,y,lastX,lastY,zoom=1;
    private boolean fit;
    PhotoCrop(Context c,Bitmap image){super(c);this.image=image;setContentDescription("손가락으로 사진 위치 조절");}

    static Bitmap read(Context context,Uri uri)throws IOException{
        if(uri==null || !"content".equals(uri.getScheme()))throw new IOException();
        ContentResolver r=context.getContentResolver();
        BitmapFactory.Options opt=new BitmapFactory.Options();
        opt.inJustDecodeBounds=true;
        try(InputStream in=r.openInputStream(uri)){BitmapFactory.decodeStream(in,null,opt);}
        if(opt.outWidth<=0 || opt.outHeight<=0)throw new IOException();
        opt.inJustDecodeBounds=false;
        opt.inSampleSize=1;
        while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>1536)opt.inSampleSize*=2;
        Bitmap b;
        try(InputStream in=r.openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,opt);}
        if(b==null)throw new IOException();
        int orientation=1;
        try(InputStream in=r.openInputStream(uri)){
            orientation=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);
        }catch(IOException ignored){}
        Matrix m=new Matrix();
        switch(orientation){
            case 2:m.setScale(-1,1);break;
            case 3:m.setRotate(180);break;
            case 4:m.setScale(1,-1);break;
            case 5:m.setRotate(90);m.postScale(-1,1);break;
            case 6:m.setRotate(90);break;
            case 7:m.setRotate(-90);m.postScale(-1,1);break;
            case 8:m.setRotate(-90);break;
        }
        return Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);
    }
    private void paintImage(Canvas c,int size){
        c.drawColor(WHITE);
        float w=image.getWidth(),h=image.getHeight();
        float scale=zoom*size/(fit?Math.max(w,h):Math.min(w,h));
        float dx=Math.max(0,(w*scale/size-1)/2),dy=Math.max(0,(h*scale/size-1)/2);
        x=Math.min(dx,Math.max(-dx,x));y=Math.min(dy,Math.max(-dy,y));
        c.save();
        c.translate((.5f+x)*size,(.5f+y)*size);
        c.scale(scale,scale);
        c.drawBitmap(image,null,new RectF(-w/2,-h/2,w/2,h/2),paint);
        c.restore();
    }
    protected void onDraw(Canvas c){paintImage(c,getWidth());}
    public boolean onTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN)getParent().requestDisallowInterceptTouchEvent(true);
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE){
            x+=(e.getX()-lastX)/getWidth();y+=(e.getY()-lastY)/getWidth();invalidate();
        }
        lastX=e.getX();lastY=e.getY();
        return true;
    }
    private void save(AlertDialog dialog,Consumer<String> use){
        Activity owner=(Activity)getContext();
        Button confirm=dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        if(!confirm.isEnabled())return;
        confirm.setEnabled(false);
        // Snapshot the exact crop while still on the UI thread.
        Bitmap b=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888);
        paintImage(new Canvas(b),512);
        File file=new File(owner.getCacheDir(),"aac-"+UUID.randomUUID()+".jpg");
        new Thread(()->{
            boolean saved=false;
            try{
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                if(!b.compress(Bitmap.CompressFormat.JPEG,92,out))throw new IOException();
                CardVault.writePhoto(file,out.toByteArray());
                saved=true;
            }catch(IOException|RuntimeException ignored){
                // Do not log image contents or paths.
            }finally{b.recycle();}
            boolean ok=saved;
            owner.runOnUiThread(()->{
                if(owner.isDestroyed() || owner.isFinishing() || !dialog.isShowing()){
                    new android.util.AtomicFile(file).delete();
                    return;
                }
                dialog.dismiss();
                if(ok)use.accept(file.getName());
                else{
                    new android.util.AtomicFile(file).delete();
                    Toast.makeText(owner,"사진을 안전하게 저장할 수 없어요. 저장 공간을 확인하고 다시 시도해 주세요.",Toast.LENGTH_LONG).show();
                }
            });
        },"AAC-save-photo").start();
    }
    void open(Ui ui,Consumer<String> use){
        LinearLayout col=ui.column();col.setGravity(Gravity.CENTER_HORIZONTAL);
        int s=ui.dp(Math.min(260,getResources().getConfiguration().screenWidthDp-94));
        col.addView(this,s,s);
        SeekBar bar=new SeekBar(getContext());bar.setMax(200);bar.setContentDescription("사진 확대");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar v){}
            public void onStopTrackingTouch(SeekBar v){}
            public void onProgressChanged(SeekBar v,int n,boolean user){zoom=1+n/100f;invalidate();}
        });
        col.addView(bar,-1,ui.dp(48));
        LinearLayout row=new LinearLayout(getContext());
        for(int i=0;i<2;i++){
            boolean full=i==0;
            row.addView(ui.button(full?"전체 보기":"꽉 채우기",FOREST,TINT,()->{
                fit=full;x=y=0;bar.setProgress(0);invalidate();
            }),new LinearLayout.LayoutParams(0,-2,1));
        }
        col.addView(row,-1,-2);
        ScrollView scroll=new ScrollView(getContext());scroll.addView(col);
        AlertDialog dialog=new AlertDialog.Builder(getContext()).setTitle("사진을 밀어서 맞춰요").setView(scroll)
            .setNegativeButton("취소",null).setPositiveButton("이 사진 쓰기",null).show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->save(dialog,use));
    }
}
