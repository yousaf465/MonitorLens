package pk.yousaf.monitorlens;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import com.googlecode.tesseract.android.TessBaseAPI;

public class Main extends Activity implements SurfaceHolder.Callback {
    static final int BG=0xff09131c, PANEL=0xff1c3040, MINT=0xff68ebca, WHITE=0xfff0f6fc, MUTED=0xffacc2d3;
    LinearLayout root;
    FrameLayout stage;
    SurfaceView surface;
    TextView status;
    Camera cam;
    boolean resumed,busy,ready,asked;
    int level=1,angle;
    String band="auto";
    Bitmap original,shown;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    protected void onCreate(Bundle b){
        super.onCreate(b);
        root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(dp(12)+i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop()+dp(6),
                dp(12)+i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom()+dp(10));return i;});
        getWindow().getDecorView().setSystemUiVisibility(1792);
        setContentView(root);live();
    }
    LinearLayout row(){
        LinearLayout l=new LinearLayout(this);l.setGravity(17);root.addView(l,-1,-2);return l;
    }
    TextView label(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(17);return t;
    }
    TextView button(LinearLayout l,String s,boolean accent,Runnable action){
        TextView t=label(s,14,accent?BG:WHITE);t.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable g=new GradientDrawable();g.setColor(accent?MINT:PANEL);g.setCornerRadius(dp(16));t.setBackground(g);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(50),1);p.setMargins(dp(3),dp(4),dp(3),dp(4));
        l.addView(t,p);t.setOnClickListener(v->{if(!busy)action.run();});return t;
    }
    void layout(String mode){
        root.removeAllViews();surface=null;ready=false;
        LinearLayout head=row();TextView name=label("MonitorLens",22,WHITE);
        name.setTypeface(Typeface.DEFAULT_BOLD);name.setGravity(19);head.addView(name,new LinearLayout.LayoutParams(0,dp(48),1));
        head.addView(label(mode+"   /   1.2",12,MINT));
        stage=new FrameLayout(this);stage.setBackgroundColor(Color.BLACK);
        root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        status=label("",13,MUTED);root.addView(status,-1,dp(46));
    }
    final String[] strengths={"Off","Light","Strong"};
    boolean autoSave(){return getPreferences(0).getBoolean("autoSave",true);}
    String autoLabel(){return autoSave()?"Auto-save · On":"Auto-save · Off";}
    void live(){
        release();lastUri=null;lastSaved=shown=original=null;level=getPreferences(0).getInt("captureFilter",1);layout("CAMERA");
        surface=new SurfaceView(this);stage.addView(surface);surface.getHolder().addCallback(this);
        stage.addView(new View(this){
            protected void onDraw(Canvas c){
                Paint p=new Paint(1);p.setColor(0x60ffffff);p.setStrokeWidth(dp(1));
                float w=getWidth(),h=getHeight();
                for(int i=1;i<3;i++){c.drawLine(w*i/3,0,w*i/3,h,p);c.drawLine(0,h*i/3,w,h*i/3,p);}
            }
        });
        stage.setOnClickListener(v->focus());
        LinearLayout settings=row();
        TextView filterChoice=button(settings,"Moiré · "+strengths[level],false,()->{});
        filterChoice.setOnClickListener(v->{
            if(busy)return;
            new AlertDialog.Builder(this).setTitle("Moiré filter for captures")
                .setSingleChoiceItems(strengths,level,(d,i)->{
                    level=i;getPreferences(0).edit().putInt("captureFilter",i).apply();
                    filterChoice.setText("Moiré · "+strengths[i]);d.dismiss();
                }).show();
        });
        TextView auto=button(settings,autoLabel(),false,()->{});
        auto.setOnClickListener(v->{
            if(busy)return;
            getPreferences(0).edit().putBoolean("autoSave",!autoSave()).apply();
            auto.setText(autoLabel());
        });
        LinearLayout l=row();
        button(l,"Import",false,()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),2));
        button(l,"Capture",true,this::shoot);
        button(l,"Flicker",false,this::bands);
        status.setText("Align the screen with the grid");
    }
    public void surfaceCreated(SurfaceHolder h){if(surface!=null && h==surface.getHolder()){ready=true;open();}}
    public void surfaceChanged(SurfaceHolder h,int f,int w,int h2){}
    public void surfaceDestroyed(SurfaceHolder h){if(surface!=null&&h==surface.getHolder()){ready=false;release();}}
    protected void onResume(){super.onResume();resumed=true;open();}
    protected void onPause(){resumed=false;if(cam!=null)busy=false;release();super.onPause();}
    protected void onDestroy(){worker.shutdown();super.onDestroy();}
    void release(){if(cam!=null){cam.release();cam=null;}}
    public void onRequestPermissionsResult(int code,String[] p,int[] g){
        if(g.length>0&&g[0]==0)open();else status.setText("Allow camera access or import a photo");
    }
    void open(){
        if(!resumed||!ready||cam!=null||busy||surface==null)return;
        if(checkSelfPermission("android.permission.CAMERA")!=PackageManager.PERMISSION_GRANTED){
            if(!asked){asked=true;requestPermissions(new String[]{"android.permission.CAMERA"},1);}return;
        }
        if(stage.getWidth()==0){stage.post(this::open);return;}
        try{
            int id=0;Camera.CameraInfo info=new Camera.CameraInfo();
            for(;id<Camera.getNumberOfCameras();id++){Camera.getCameraInfo(id,info);if(info.facing==0)break;}
            cam=Camera.open(id);angle=(info.orientation-getWindowManager().getDefaultDisplay().getRotation()*90+360)%360;
            cam.setDisplayOrientation(angle);
            Camera.Parameters p=cam.getParameters();
            Camera.Size pic=Collections.min(p.getSupportedPictureSizes(),Comparator.comparingDouble(s->
                Math.abs(s.width*s.height-8000000)/8000000.0+Math.abs(1.333-(double)s.width/s.height)));
            Camera.Size prev=Collections.min(p.getSupportedPreviewSizes(),Comparator.comparingDouble(s->
                Math.abs((double)s.width/s.height-(double)pic.width/pic.height)*10+Math.abs(s.width-1440)/3000.0));
            p.setPictureSize(pic.width,pic.height);p.setPreviewSize(prev.width,prev.height);
            p.setJpegQuality(97);p.setRotation(0);
            if(p.getSupportedFocusModes().contains("continuous-picture"))p.setFocusMode("continuous-picture");
            List<String> choices=p.getSupportedAntibanding();
            if(choices!=null&&choices.contains(band))p.setAntibanding(band);
            cam.setParameters(p);
            float ratio=angle%180==0?(float)prev.width/prev.height:(float)prev.height/prev.width;
            int w=Math.min(stage.getWidth(),Math.round(stage.getHeight()*ratio));
            surface.setLayoutParams(new FrameLayout.LayoutParams(w,Math.round(w/ratio),17));
            stage.getChildAt(1).setLayoutParams(new FrameLayout.LayoutParams(w,Math.round(w/ratio),17));
            cam.setPreviewDisplay(surface.getHolder());cam.startPreview();hint();
        }catch(Exception e){release();status.setText("Camera unavailable · Tap Capture to retry");}
    }
    void hint(){if(cam!=null)status.setText("Tap to refocus   •   Flicker  "+Objects.toString(cam.getParameters().getAntibanding(),"unavailable"));}
    void bands(){
        if(cam==null){open();return;}
        List<String> list=cam.getParameters().getSupportedAntibanding();
        if(list==null||list.isEmpty()){status.setText("Flicker control unavailable on this camera");return;}
        new AlertDialog.Builder(this).setTitle("Anti-banding").setItems(list.toArray(new String[0]),(d,i)->{
            band=list.get(i);release();open();}).show();
    }
    void focus(){
        if(cam==null||busy)return;
        try{cam.cancelAutoFocus();cam.autoFocus((ok,c)->{if(c==cam&&!busy){status.setText(ok?"Focus locked":"Try moving slightly farther away");}});}catch(Exception ignored){hint();}
    }
    void shoot(){
        if(cam==null){asked=false;open();return;}
        busy=true;status.setText("Capturing…");
        try{cam.takePicture(null,null,(bytes,c)->{
            if(cam!=c)return;
            release();load(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes)),angle,autoSave());
        });}catch(Exception e){busy=false;release();open();}
        root.postDelayed(()->{if(cam!=null&&busy&&original==null){busy=false;release();open();}},8000);
    }
    protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==2&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            release();load(ImageDecoder.createSource(getContentResolver(),data.getData()),0,false);
        }
    }
    interface Job {Runnable run() throws Exception;}
    void task(String msg,Job job){
        busy=true;status.setText(msg);
        worker.execute(()->{
            try{Runnable finish=job.run();runOnUiThread(()->{if(!isDestroyed()){busy=false;finish.run();}});}
            catch(Exception|LinkageError|OutOfMemoryError e){runOnUiThread(()->{if(!isDestroyed()){
                busy=false;if(original==null)open();status.setText(msg.equals("Saving…")?"Not saved · Check storage and tap Save to retry":"Couldn’t finish · "+e.getClass().getSimpleName());}});}
        });
    }
    Bitmap rotate(Bitmap b,int degrees){
        Matrix m=new Matrix();m.postRotate(degrees);return Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);
    }
    void load(ImageDecoder.Source source,int degrees,boolean saveCapture){
        task("Opening photo…",()->{
            Bitmap raw=ImageDecoder.decodeBitmap(source,(dec,info,s)->{
                int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                double scale=Math.min(1,Math.min(3200.0/Math.max(w,h),Math.sqrt(5000000.0/w/h)));
                dec.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
                dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);dec.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));});
            Bitmap b=rotate(raw,degrees);return ()->{original=shown=b;review();filter(level,saveCapture);};
        });
    }
    void review(){
        layout("REVIEW");stage.addView(new Detail(this,shown));
        status.setText("Moiré filter  ·  Tap to zoom  ·  "+shown.getWidth()+" × "+shown.getHeight());
        LinearLayout modes=row();String[] names={"Off","Light","Strong"};
        for(int i=0;i<3;i++){int n=i;button(modes,names[i],i==level,()->{if(n!=level)filter(n);});}
        LinearLayout edit=row();
        button(edit,"Rotate",false,()->{original=rotate(original,90);shown=original;filter(level);});
        button(edit,"Crop",false,this::crop);
        button(edit,"OCR once",false,this::ocr);
        LinearLayout output=row();button(output,"Camera",false,this::discard);button(output,lastUri!=null&&shown!=lastSaved?"Save copy":"Save",false,this::save);button(output,"ChatGPT",true,this::chatMenu);
    }
    void discard(){
        if(lastSaved==shown&&lastUri!=null){live();return;}
        new AlertDialog.Builder(this).setTitle("Return to camera?").setMessage("Unsaved edits will be lost.")
            .setNegativeButton("Stay",null).setPositiveButton("Continue",(d,i)->live()).show();
    }
    boolean cropping;
    public void onBackPressed(){if(busy)return;if(cropping){cropping=false;review();}else if(original!=null)discard();else super.onBackPressed();}
    void filter(int n){filter(n,false);}
    void filter(int n,boolean saveCapture){
        if(n==0){shown=original;level=0;review();if(saveCapture)save();return;}
        task("Reducing screen patterns…",()->{
            int w=original.getWidth(),h=original.getHeight();int[] a=new int[w*h];
            original.getPixels(a,0,w,0,0,w,h);Filter.apply(a,w,h,n);
            Bitmap out=Bitmap.createBitmap(a,w,h,Bitmap.Config.ARGB_8888);
            return ()->{level=n;shown=out;review();if(saveCapture)save();};
        });
    }
    class CropView extends View{
        RectF bounds=new RectF(),box=new RectF();float x,y;
        Paint p=new Paint(3);
        CropView(){super(Main.this);}
        protected void onSizeChanged(int w,int h,int oldW,int oldH){
            float scale=Math.min((float)w/shown.getWidth(),(float)h/shown.getHeight());
            float a=scale*shown.getWidth()/2,b=scale*shown.getHeight()/2;
            bounds.set(w/2f-a,h/2f-b,w/2f+a,h/2f+b);box.set(bounds);
        }
        protected void onDraw(Canvas c){
            c.drawBitmap(shown,null,bounds,p);c.save();c.clipOutRect(box);c.drawColor(0xa0000000);c.restore();
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setColor(MINT);c.drawRect(box,p);
        }
        public boolean onTouchEvent(MotionEvent e){
            float a=Math.max(bounds.left,Math.min(bounds.right,e.getX())),b=Math.max(bounds.top,Math.min(bounds.bottom,e.getY()));
            if(e.getAction()==0){x=a;y=b;}
            box.set(Math.min(x,a),Math.min(y,b),Math.max(x,a),Math.max(y,b));invalidate();return true;
        }
        void apply(){
            if(box.width()<dp(12)||box.height()<dp(12)){status.setText("Drag a larger rectangle");return;}
            float s=original.getWidth()/bounds.width();
            int l=Math.round((box.left-bounds.left)*s),t=Math.round((box.top-bounds.top)*s);
            int r=Math.min(original.getWidth(),Math.round((box.right-bounds.left)*s));
            int b=Math.min(original.getHeight(),Math.round((box.bottom-bounds.top)*s));
            if(r-l<8||b-t<8)return;
            original=Bitmap.createBitmap(original,l,t,r-l,b-t);shown=original;cropping=false;review();filter(level);
        }
    }
    void crop(){
        cropping=true;layout("CROP");CropView v=new CropView();stage.addView(v);
        status.setText("Drag diagonally to select an area");LinearLayout l=row();
        button(l,"Cancel",false,()->{cropping=false;review();});button(l,"Apply crop",true,v::apply);
    }
    static final String GPT="com.openai.chatgpt";
    Bitmap lastSaved;
    Uri lastUri;
    void chatMenu(){
        String link=getPreferences(0).getString("thread","");
        String[] choices={link.isEmpty()?"Previous chat · Copy & open":"Saved chat · Copy & open",
            "Share directly to ChatGPT",link.isEmpty()?"Set a conversation link":"Change or clear conversation link"};
        new AlertDialog.Builder(this).setTitle("ChatGPT")
            .setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,choices),
                (d,i)->{if(i==2)editLink(link);else exportImage(i+1);})
            .setView(chatNote()).setNegativeButton("Cancel",null).show();
    }
    View chatNote(){
        TextView t=label("Both options save a PNG in Pictures/MonitorLens. Copy & open replaces your clipboard. Paste in the intended chat or use + to select the saved photo. Direct sharing may start a new chat.",14,MUTED);
        t.setPadding(dp(16),dp(8),dp(16),dp(8));return t;
    }
    void editLink(String current){
        EditText field=new EditText(this);field.setSingleLine();field.setText(current);
        field.setHint("https://chatgpt.com/c/…");
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Conversation link")
            .setMessage("Use the address of your own chat from the browser. Public share links cannot resume a chat. Clear to return to the last app screen.")
            .setView(field).setPositiveButton("Save",null).setNegativeButton("Cancel",null)
            .setNeutralButton("Clear",(d,i)->getPreferences(0).edit().remove("thread").apply()).show();
        dialog.getButton(-1).setOnClickListener(v->{
            String url=field.getText().toString().trim();
            if(!url.matches("https://chatgpt[.]com/c/[A-Za-z0-9_-]{8,128}/?")){
                field.setError("Use a private chatgpt.com/c/ address");return;
            }
            getPreferences(0).edit().putString("thread",url).apply();dialog.dismiss();chatMenu();
        });
    }
    void deliver(Uri uri,int mode){
        status.setText("Saved to Pictures/MonitorLens  ·  OCR optional");
        if(mode==0||!resumed)return;
        ClipData clip=ClipData.newUri(getContentResolver(),"MonitorLens",uri);
        if(mode==2){
            Intent send=new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).setPackage(GPT);
            send.setClipData(clip);
            try{startActivity(send);return;}
            catch(ActivityNotFoundException|SecurityException e){
                status.setText("Direct share unavailable · Try Previous chat");return;
            }
        }
        try{
            android.os.PersistableBundle flags=new android.os.PersistableBundle();
            flags.putBoolean("android.content.extra.IS_SENSITIVE",true);
            clip.getDescription().setExtras(flags);
            getSystemService(ClipboardManager.class).setPrimaryClip(clip);
        }catch(RuntimeException e){status.setText("Copy unavailable · Select the saved photo with +");}
        String link=getPreferences(0).getString("thread","");
        Intent launch=link.isEmpty()?getPackageManager().getLaunchIntentForPackage(GPT):null;
        if(launch==null)launch=new Intent(Intent.ACTION_VIEW,Uri.parse(link.isEmpty()?"https://chatgpt.com/":link));
        try{startActivity(launch);}
        catch(ActivityNotFoundException|SecurityException e){status.setText("Open ChatGPT manually and attach the saved photo");}
    }
    void save(){exportImage(0);}
    void exportImage(int mode){
        if(lastSaved==shown&&lastUri!=null){
            try(android.os.ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(lastUri,"r")){
                if(fd!=null){deliver(lastUri,mode);return;}
            }catch(IOException|SecurityException ignored){}
        }
        task("Saving…",()->{
            ContentResolver cr=getContentResolver();ContentValues values=new ContentValues();
            values.put("_display_name","MonitorLens_"+System.currentTimeMillis()+".png");
            values.put("mime_type","image/png");values.put("relative_path","Pictures/MonitorLens");values.put("is_pending",1);
            Uri u=cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
            if(u==null)throw new IOException();
            try{
                try(OutputStream out=cr.openOutputStream(u)){if(!shown.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();}
                values.clear();values.put("is_pending",0);if(cr.update(u,values,null,null)!=1)throw new IOException();
            }catch(Exception e){cr.delete(u,null,null);throw e;}
            return ()->{lastUri=u;lastSaved=shown;review();deliver(u,mode);};
        });
    }
    void ocr(){
        task("Reading English text on device…",()->{
            File dir=new File(getFilesDir(),"tessdata");dir.mkdirs();File f=new File(dir,"eng.traineddata");
            if(!f.exists()){
                File temp=new File(dir,"model.tmp");
                try(InputStream in=getAssets().open("eng.traineddata");OutputStream out=new FileOutputStream(temp)){
                    byte[] buf=new byte[32768];int count;while((count=in.read(buf))>0)out.write(buf,0,count);
                }
                if(!temp.renameTo(f))throw new IOException();
            }
            int w=shown.getWidth(),h=shown.getHeight();int[] a=new int[w*h];shown.getPixels(a,0,w,0,0,w,h);
            Filter.forText(a);Bitmap bw=Bitmap.createBitmap(a,w,h,Bitmap.Config.ARGB_8888);
            TessBaseAPI api=new TessBaseAPI();
            try{
                if(!api.init(getFilesDir().getAbsolutePath()+"/","eng"))throw new IOException();
                api.setImage(bw);api.setPageSegMode(3);String result=api.getUTF8Text();
                if(result==null||result.trim().isEmpty()){api.setPageSegMode(11);result=api.getUTF8Text();}
                String value=result==null?"":result.trim();return ()->showText(value);
            }finally{api.recycle();bw.recycle();}
        });
    }
    void showText(String value){
        status.setText("Review text before using it");
        EditText e=new EditText(this);e.setText(value);e.setHint("No text found. Try cropping or changing the filter.");
        e.setMinLines(4);e.setMaxLines(12);e.setGravity(51);e.setTextSize(16);e.setPadding(dp(20),dp(8),dp(20),dp(8));
        new AlertDialog.Builder(this).setTitle("English text").setView(e).setNegativeButton("Close",null)
            .setNeutralButton("Share",(d,i)->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,e.getText().toString()),"Share text")))
            .setPositiveButton("Copy",(d,i)->{getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("MonitorLens",e.getText().toString()));status.setText("Text copied");}).show();
    }
}
