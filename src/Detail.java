package pk.yousaf.monitorlens;
import android.content.Context;
import android.graphics.*;
import android.view.*;
class Detail extends View {
    final Bitmap image;
    final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    float cx,cy,lastX,lastY,downX,downY;
    boolean zoom;
    Detail(Context context,Bitmap source){super(context);image=source;}
    float fit(){return Math.min((float)getWidth()/image.getWidth(),(float)getHeight()/image.getHeight());}
    float scale(){return zoom?Math.max(1,2*fit()):fit();}
    float limit(float c,float size,float view){
        float edge=view/(2*scale());
        return edge*2>=size?size/2:Math.max(edge,Math.min(size-edge,c));
    }
    protected void onDraw(Canvas c){
        if(!zoom){cx=image.getWidth()/2f;cy=image.getHeight()/2f;}
        cx=limit(cx,image.getWidth(),getWidth());cy=limit(cy,image.getHeight(),getHeight());
        c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale(),scale());
        c.drawBitmap(image,null,new RectF(-cx,-cy,image.getWidth()-cx,image.getHeight()-cy),paint);
    }
    public boolean onTouchEvent(MotionEvent e){
        float x=e.getX(),y=e.getY();
        if(e.getAction()==0){downX=x;downY=y;}
        if(e.getAction()==2&&zoom){cx+=(lastX-x)/scale();cy+=(lastY-y)/scale();}
        if(e.getAction()==1&&Math.hypot(x-downX,y-downY)<ViewConfiguration.get(getContext()).getScaledTouchSlop()){
            if(!zoom){cx+=(x-getWidth()/2f)/fit();cy+=(y-getHeight()/2f)/fit();}
            zoom=!zoom;
        }
        lastX=x;lastY=y;invalidate();return true;
    }
}
