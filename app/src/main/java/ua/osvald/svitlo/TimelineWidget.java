package ua.osvald.svitlo;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.widget.RemoteViews;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TimelineWidget extends AppWidgetProvider {
    static final int COMPACT=0, MEDIUM=1, EXPANDED=2;
    // Content sizes in dp, measured without the launcher's own margins.
    static final int MEDIUM_W=160, MEDIUM_H=100, EXPANDED_W=184, EXPANDED_H=174;

    static int variant(float w,float h){
        if(w>=EXPANDED_W&&h>=EXPANDED_H)return EXPANDED;
        if(w>=MEDIUM_W&&h>=MEDIUM_H)return MEDIUM;
        return COMPACT;
    }

    static void updateAll(Context c){
        AppWidgetManager m=AppWidgetManager.getInstance(c);
        int[] ids=m.getAppWidgetIds(new ComponentName(c,TimelineWidget.class));
        if(ids.length>0)update(c,m,ids);
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){
        update(c,m,ids);
        SyncJob.ensure(c);
    }
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options){
        super.onAppWidgetOptionsChanged(c,m,id,options);
        m.updateAppWidget(id,sized(c,new State(c),options));
    }
    static void update(Context c,AppWidgetManager m,int[] ids){
        if(ids.length==0)return;
        State s=new State(c);
        for(int id:ids)m.updateAppWidget(id,sized(c,s,m.getAppWidgetOptions(id)));
    }
    private static RemoteViews sized(Context c,State s,Bundle options){
        if(Build.VERSION.SDK_INT>=31){
            Map<SizeF,RemoteViews> variants=new LinkedHashMap<>();
            variants.put(new SizeF(108,43),render(c,s,COMPACT));
            variants.put(new SizeF(MEDIUM_W,MEDIUM_H),render(c,s,MEDIUM));
            variants.put(new SizeF(EXPANDED_W,EXPANDED_H),render(c,s,EXPANDED));
            return new RemoteViews(variants);
        }
        if(options==null)return render(c,s,COMPACT);
        int minW=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,0);
        int minH=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,0);
        int maxW=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,minW);
        int maxH=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,minH);
        int portrait=variant(minW,maxH),landscape=variant(maxW,minH);
        if(portrait==landscape)return render(c,s,portrait);
        return new RemoteViews(render(c,s,landscape),render(c,s,portrait));
    }
    private static RemoteViews render(Context c,State s,int kind){
        int layout=kind==EXPANDED?R.layout.widget_expanded:kind==MEDIUM?R.layout.widget_medium:R.layout.widget;
        RemoteViews v=new RemoteViews(c.getPackageName(),layout);
        v.setTextViewText(R.id.widget_title,s.title);
        v.setTextViewText(R.id.widget_next,kind==COMPACT?s.compact:s.headline);
        v.setTextColor(R.id.widget_next,s.headlineColor);
        if(kind>=MEDIUM){
            v.setTextViewText(R.id.widget_hint,s.hint);
            v.setImageViewBitmap(R.id.widget_chart,s.todayChart());
            v.setContentDescription(R.id.widget_chart,s.todayDescription+" · опублікований графік");
        }
        if(kind==EXPANDED){
            v.setTextViewText(R.id.widget_today,s.todayDescription);
            v.setTextViewText(R.id.widget_tomorrow,s.tomorrowDescription);
            if(Data.hasData(s.tomorrow))v.setImageViewBitmap(R.id.widget_chart_tomorrow,s.tomorrowChart());
            else {
                v.setViewVisibility(R.id.widget_chart_tomorrow,android.view.View.GONE);
                v.setViewVisibility(R.id.widget_axis_tomorrow,android.view.View.GONE);
            }
            v.setContentDescription(R.id.widget_chart_tomorrow,s.tomorrowDescription);
        }
        v.setOnClickPendingIntent(R.id.widget_root,Alerts.open(c));
        return v;
    }
    static final class State{
        final Data.Day today,tomorrow;
        final String title,headline,compact,hint,todayDescription,tomorrowDescription;
        final ZonedDateTime now;
        final int headlineColor;
        private Bitmap todayImage,tomorrowImage;
        State(Context c){
            now=ZonedDateTime.now(Data.KYIV);
            LocalDate date=now.toLocalDate();
            Instant instant=now.toInstant();
            SharedPreferences p=Data.p(c);
            String q=p.getString("queue","");
            String addr=p.getString("label","").trim();
            if(addr.isEmpty())addr=p.getString("address","").trim();
            title=q.isEmpty()?"Світло":(addr.isEmpty()?"Світло":addr)+" · "+q;
            Data.Cache cache=Data.cache(p);
            List<Data.Day> days=cache.days;
            today=Data.day(days,date);
            tomorrow=Data.day(days,date.plusDays(1));
            final boolean stale=!cache.fresh(instant.toEpochMilli());
            final boolean hasToday=Data.hasData(today),hasTomorrow=Data.hasData(tomorrow);
            todayDescription=hasToday?"Сьогодні"+(stale?" · кеш":""):"Сьогодні · немає даних";
            tomorrowDescription=hasTomorrow?"Завтра"+(stale?" · кеш":""):"Завтра · ще немає даних";
            Data.Interval next=null;
            if(!q.isEmpty())
                for(Data.Interval i:Data.intervals(days))if(i.end.isAfter(instant)){next=i;break;}
            if(q.isEmpty()){
                headline="Додай адресу";compact=headline;hint="Торкнись, щоб відкрити";headlineColor=0xfff6fafb;
            }else if(cache.state==Data.CacheState.CORRUPT){
                headline="Кеш пошкоджено";compact="Онови графік";hint="Відкрий застосунок";headlineColor=0xfff6fafb;
            }else if(next!=null){
                final boolean active=!next.start.isAfter(instant);
                final boolean isTomorrow=next.start.atZone(Data.KYIV).toLocalDate().isAfter(date);
                final String reason=next.state==Data.POSSIBLE?"Можливе":(active?"Зараз за планом":"Вимкнення");
                final String when=Data.HM.format(active?next.end:next.start);
                headline=next.hours();
                compact=stale?"З кешу · "+when:
                    isTomorrow?"Завтра "+when:
                    active?(next.state==Data.POSSIBLE?"≈ до ":"До ")+when:
                       (next.state==Data.POSSIBLE?"≈ з ":"З ")+when;
                hint=(stale?"З кешу · ":isTomorrow?"Завтра · ":"")+reason+" · "+next.duration();
                headlineColor=Chart.COLORS[next.state];
            }else if(hasToday){
                final boolean complete=java.util.Arrays.stream(today.slots).noneMatch(x->x==Data.UNKNOWN);
                headline=stale?"Збережений графік":!complete?"Неповний графік":"Без вимкнень";
                compact=stale?"Графік з кешу":!complete?"Неповні дані":"Без вимкн.";
                hint=stale?"Може застаріти":!complete?"Є прогалини в даних":"Більше не заплановано";
                headlineColor=stale||!complete?0xfff6fafb:Chart.COLORS[Data.ON];
            }else{
                headline="Немає графіка";compact=headline;hint="На сьогодні немає даних";headlineColor=0xfff6fafb;
            }
        }
        Bitmap todayChart(){
            if(todayImage==null)todayImage=Chart.widgetBitmap(today,now,true);
            return todayImage;
        }
        Bitmap tomorrowChart(){
            if(tomorrowImage==null)tomorrowImage=Chart.widgetBitmap(tomorrow,now,false);
            return tomorrowImage;
        }
    }
}
