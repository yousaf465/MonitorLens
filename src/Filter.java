package pk.yousaf.monitorlens;

final class Filter {
    // Separable box passes. The second, wider blur affects only chroma.
    static void pass(int[] a,int[] b,int w,int h,int r){
        for(int y=0;y<h;y++){
            int base=y*w,R=0,G=0,B=0,n=r*2+1;
            for(int i=-r;i<w+r;i++){
                int p=a[base+Math.min(w-1,Math.max(0,i))];
                R+=p>>16&255; G+=p>>8&255; B+=p&255;
                if(i<r)continue;
                b[(i-r)*h+y]=0xff000000|((R+r)/n<<16)|((G+r)/n<<8)|(B+r)/n;
                p=a[base+Math.max(0,i-2*r)];
                R-=p>>16&255; G-=p>>8&255; B-=p&255;
            }
        }
    }
    static int clip(int v){return Math.min(255,Math.max(0,v));}
    static int lum(int p){return (77*(p>>16&255)+150*(p>>8&255)+29*(p&255))>>8;}
    static void apply(int[] a,int w,int h,int level){
        if(level==0)return;
        int[] b=new int[a.length];
        int r=level==2?2:1;
        pass(a,b,w,h,r); pass(b,a,h,w,r);
        int[] c=new int[a.length];
        pass(a,b,w,h,r*3); pass(b,c,h,w,r*3);
        for(int i=0;i<a.length;i++){
            int p=c[i],d=lum(a[i])-lum(p);
            a[i]=0xff000000|clip((p>>16&255)+d)<<16|clip((p>>8&255)+d)<<8|clip((p&255)+d);
        }
    }
    static void forText(int[] a){
        long sum=0;
        for(int p:a)sum+=lum(p);
        boolean invert=sum<128L*a.length;
        for(int i=0;i<a.length;i++){
            int v=lum(a[i]);
            a[i]=0xff000000|clip(((invert?255-v:v)-128)*5/4+128)*65793;
        }
    }
}
