package ua.osvald.svitlo;
import android.graphics.*;
import java.time.*;

final class Chart {
    static final int[] COLORS={0xff43535a,0xffaaf0cf,0xfff7c368,0xffff807e};
    private static final String[] AXIS={"00:00","06:00","12:00","18:00","24:00"};
    static Bitmap bitmap(Data.Day day,boolean marker){
        final int w=660,h=105; Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b); Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final float left=8,right=652,top=21,bottom=55,sw=(right-left)/48f;
        c.save();
        Path clip=new Path();clip.addRoundRect(left,top,right,bottom,13,13,Path.Direction.CW);c.clipPath(clip);
        p.setColor(COLORS[0]);c.drawRect(left,top,right,bottom,p);
        for(int run=0;run<48;){
            int color=day.slots[run],end=run+1;
            while(end<48&&day.slots[end]==color)end++;
            float x=left+run*sw,to=left+end*sw;
            p.setColor(color>=0&&color<COLORS.length?COLORS[color]:COLORS[0]);
            c.drawRect(x,top,to+0.7f,bottom,p);
            if(color==Data.POSSIBLE){
                c.save();c.clipRect(x,top,to,bottom);p.setColor(0x2210191d);p.setStrokeWidth(3);
                for(float px=x-35;px<to;px+=12)c.drawLine(px,bottom,px+34,top,p);
                c.restore();
            }
            run=end;
        }
        p.setColor(0x3210191d);p.setStrokeWidth(1.4f);
        for(int i=2;i<48;i+=2){float x=left+i*sw;c.drawLine(x,top,x,bottom,p);}
        c.restore();
        ZonedDateTime now=ZonedDateTime.now(Data.KYIV);
        if(marker&&day.date.equals(now.toLocalDate())){
            float x=left+((now.getHour()*60+now.getMinute())/1440f)*(right-left);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xff152026);p.setStrokeWidth(7.5f);c.drawLine(x,12,x,65,p);
            p.setColor(0xfff4f9f8);p.setStrokeWidth(3);c.drawLine(x,12,x,65,p);c.drawCircle(x,12,5.5f,p);
        }
        p.setColor(0xffb6c7cb);p.setTypeface(Typeface.create("sans-serif-medium",0));p.setTextSize(24);
        for(int i=0;i<AXIS.length;i++){
            p.setTextAlign(i==0?Paint.Align.LEFT:i==4?Paint.Align.RIGHT:Paint.Align.CENTER);
            c.drawText(AXIS[i],left+(right-left)*i/4f,96,p);
        }
        return b;
    }
    // Horizontal ribbon for small launcher cells, deliberately independent of the in-app chart.
    static Bitmap widgetBitmap(Data.Day day, ZonedDateTime now, boolean marker){
        final int w=600,h=44;
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final float l=1,r=599,t=3,d=41,step=(r-l)/48f;
        Path rounding=new Path();
        rounding.addRoundRect(l,t,r,d,11,11,Path.Direction.CW);
        c.save();c.clipPath(rounding);
        for(int first=0;first<48;){
            final int state=day.slots[first];int end=first+1;
            while(end<48&&day.slots[end]==state)end++;
            p.setColor(COLORS[state>=0&&state<COLORS.length?state:0]);
            c.drawRect(l+step*first,t,l+step*end+0.5f,d,p);
            if(state==Data.POSSIBLE){
                // Same hatching as the in-app chart: "possible" and "planned" differ by pattern, not only by colour.
                final float from=l+step*first,to=l+step*end;
                c.save();c.clipRect(from,t,to,d);p.setColor(0x2210191d);p.setStrokeWidth(3);
                for(float px=from-38;px<to;px+=12)c.drawLine(px,d,px+38,t,p);
                c.restore();
            }
            first=end;
        }
        c.restore();
        if(marker&&day.date.equals(now.toLocalDate())){
            float x=l+((now.getHour()*60+now.getMinute())/1440f)*(r-l);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xff17232b);p.setStrokeWidth(7);c.drawLine(x,3,x,41,p);
            p.setColor(0xfff6fafb);p.setStrokeWidth(3);c.drawLine(x,3,x,41,p);
        }
        return b;
    }
}
