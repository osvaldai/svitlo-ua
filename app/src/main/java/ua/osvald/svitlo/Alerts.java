package ua.osvald.svitlo;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Alerts extends BroadcastReceiver {
    static final String FIRE="ua.osvald.svitlo.ALERT";
    private static final String WAKE=FIRE+".V2";
    static final String CHANNEL="outages";
    private static final int ALARM_REQUEST=503;
    private static final long MINUTE=60_000L;
    private static final long LEAD=15*MINUTE;
    private static final long MAX_LATE=10*MINUTE;
    private static final long KEEP_SENT=2*24*60*MINUTE;
    private static final String SENT="alertEventsV2";
    private static boolean cancelledLegacy;
    enum Phase {
        BEFORE_START("Вимкнення незабаром за графіком"),
        START("Початок вимкнення за графіком"),
        BEFORE_END("За графіком світло повернеться незабаром"),
        END("Світло має повернутися за графіком");
        final String title;
        Phase(String t){title=t;}
    }

    static PendingIntent open(Context c){
        return PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static PendingIntent open(Context c,String profile){
        return PendingIntent.getActivity(c,profile.hashCode(),new Intent(c,MainActivity.class).putExtra("profile",profile),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static void channel(Context c){
        NotificationChannel x=new NotificationChannel(CHANNEL,"Планові відключення",NotificationManager.IMPORTANCE_DEFAULT);
        x.setDescription("За 15 хв до вимкнення, на початку, за 15 хв до завершення та наприкінці. За графіком, не за датчиком.");
        c.getSystemService(NotificationManager.class).createNotificationChannel(x);
    }
    private static boolean enabled(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        return n!=null&&n.areNotificationsEnabled()&&
            (Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED);
    }
    private static PendingIntent alarm(Context c,long at,int flags){
        return PendingIntent.getBroadcast(c,ALARM_REQUEST,new Intent(c,Alerts.class).setAction(WAKE).putExtra("at",at),PendingIntent.FLAG_IMMUTABLE|flags);
    }
    private static void cancelOld(Context c,AlarmManager a){
        if(cancelledLegacy)return;
        cancelledLegacy=true;
        for(int j=0;j<48;j++){
            PendingIntent old=PendingIntent.getBroadcast(c,j,new Intent(c,Alerts.class).setAction(FIRE),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_NO_CREATE);
            if(old!=null){a.cancel(old);old.cancel();}
        }
    }

    static final class Event{
        final String profile;
        final Data.Interval interval;
        final Phase phase;
        final long start,end,at;
        Event(String id,Data.Interval i,Phase p){
            profile=id;interval=i;phase=p;start=i.start.toEpochMilli();end=i.end.toEpochMilli();
            switch(p){
                case BEFORE_START: at=start-LEAD;break;
                case START: at=start;break;
                case BEFORE_END: at=end-LEAD;break;
                default: at=end;
            }
        }
        String key(){return end+":"+start+":"+phase.name();}
        boolean canFire(long now){
            if(now<at||now-at>MAX_LATE)return false;
            switch(phase){
                case BEFORE_START:return now<start;
                case START:return now<end;
                case BEFORE_END:return now>=start&&now<end;
                default:return true;
            }
        }
        boolean meaningful(){return phase!=Phase.BEFORE_END||at>start;}
    }

    private static Set<String> prune(Set<String> stored,long now){
        Set<String> out=new HashSet<>();
        for(String key:stored){
            int at=key.indexOf(':');if(at<=0)continue;
            try{long end=Long.parseLong(key.substring(0,at));if(end>=now-KEEP_SENT)out.add(key);}catch(NumberFormatException ignored){}
        }
        return out;
    }
    private static List<Event> events(Context c,long now,boolean pruneSaved){
        List<Event> events=new ArrayList<>();
        for(String id:Profiles.all(c)){
            SharedPreferences p=Profiles.data(c,id);
            if(!p.getBoolean("alerts",true))continue;
            Data.Cache cache=Data.cache(p);
            if(!cache.fresh(now))continue;
            Set<String> stored=p.getStringSet(SENT,java.util.Collections.emptySet());
            Set<String> sent=prune(stored,now);
            if(pruneSaved&&!stored.equals(sent))p.edit().putStringSet(SENT,sent).apply();
            for(Data.Interval i:Data.intervals(cache.days)){
                if(i.state!=Data.OFF)continue;
                for(Phase phase:Phase.values()){
                    Event event=new Event(id,i,phase);
                    if(event.at<now-MAX_LATE||!event.meaningful()||sent.contains(event.key()))continue;
                    events.add(event);
                }
            }
        }
        events.sort(Comparator.comparingLong(event->event.at));
        return events;
    }
    static synchronized void replan(Context c){
        long now=System.currentTimeMillis();
        AlarmManager a=c.getSystemService(AlarmManager.class);
        cancelOld(c,a);
        if(!enabled(c)){cancelCurrent(c,a);return;}
        long next=0;
        for(Event e:events(c,now,true)){
            // Do not backfill reminders when users open the app or save an address.
            if(e.at>=now-1500){next=e.at;break;}
        }
        if(next==0){cancelCurrent(c,a);return;}
        PendingIntent pi=alarm(c,next,PendingIntent.FLAG_UPDATE_CURRENT);
        long trigger=Math.max(next,now+200);
        try{
            if(Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms())a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,trigger,pi);
            else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,trigger,pi);
        }catch(SecurityException ex){a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,trigger,pi);}
    }
    private static void cancelCurrent(Context c,AlarmManager a){
        PendingIntent pi=alarm(c,0,PendingIntent.FLAG_NO_CREATE);
        if(pi!=null){a.cancel(pi);pi.cancel();}
    }
    private static synchronized void fire(Context c,long planned){
        final long now=System.currentTimeMillis();
        if(enabled(c)&&planned>0&&planned<=now&&now-planned<=MAX_LATE){
            channel(c);
            NotificationManager manager=c.getSystemService(NotificationManager.class);
            for(Event event:events(c,now,false)){
                if(event.at>planned||event.at>now)break;
                if(event.at!=planned||!event.canFire(now)||!Profiles.exists(c,event.profile))continue;
                SharedPreferences p=Profiles.data(c,event.profile);
                if(!Data.fresh(p)||!p.getBoolean("alerts",true))continue;
                Set<String> sent=prune(p.getStringSet(SENT,java.util.Collections.emptySet()),now);
                if(!sent.add(event.key()))continue;
                String address=Profiles.title(c,event.profile);
                String detail="Плановий інтервал "+event.interval.detail();
                String body=address+" · "+detail;
                Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.bolt)
                    .setContentTitle(event.phase.title).setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setContentIntent(open(c,event.profile)).setAutoCancel(true).build();
                p.edit().putStringSet(SENT,sent).apply();
                manager.notify(event.profile,27,n);
            }
        }
        replan(c);
        TimelineWidget.updateAll(c);
    }
    @Override public void onReceive(Context c,Intent i){
        if(WAKE.equals(i.getAction())){fire(c,i.getLongExtra("at",0));return;}
        if(FIRE.equals(i.getAction()))return;
        SyncJob.ensure(c);replan(c);TimelineWidget.updateAll(c);
    }
}
