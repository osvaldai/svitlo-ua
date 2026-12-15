package ua.osvald.svitlo;

import android.content.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class Data {
    static final String BASE="https://off.energy.mk.ua";
    static final ZoneId KYIV=kyiv();
    private static ZoneId kyiv(){try{return ZoneId.of("Europe/Kyiv");}catch(DateTimeException e){return ZoneId.of("Europe/Kiev");}}
    static final int UNKNOWN=0, ON=1, POSSIBLE=2, OFF=3;
    static final DateTimeFormatter HM=DateTimeFormatter.ofPattern("HH:mm").withZone(KYIV);
    static SharedPreferences p(Context c){return Profiles.data(c,Profiles.selected(c));}
    static JSONArray get(String path) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();
        c.setConnectTimeout(8000); c.setReadTimeout(10000); c.setInstanceFollowRedirects(false);
        c.setRequestProperty("Accept","application/json");
        try {
            if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
            try(InputStream in=c.getInputStream(); ByteArrayOutputStream b=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192]; int n;
                while((n=in.read(buf))!=-1){ b.write(buf,0,n); if(b.size()>3_000_000)throw new IOException("Large response"); }
                return new JSONArray(shallow(b.toString(StandardCharsets.UTF_8.name())));
            }
        } finally { c.disconnect(); }
    }
    static final int MAX_DEPTH=32;
    // org.json parses recursively: a reply of ~3 MB of "[[[[" throws StackOverflowError, an Error that
    // the sync job and UI do not catch, so one broken or hostile source would crash the app on every sync.
    static String shallow(String s)throws JSONException{
        boolean quoted=false,escaped=false;int depth=0;
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(quoted){if(escaped)escaped=false;else if(c=='\\')escaped=true;else if(c=='"')quoted=false;continue;}
            if(c=='"')quoted=true;
            else if(c=='['||c=='{'){if(++depth>MAX_DEPTH)throw new JSONException("Response nested too deeply");}
            else if(c==']'||c=='}'){if(--depth<0)throw new JSONException("Unbalanced response");}
        }
        return s;
    }
    static class Entry {
        final int id; final String label;
        Entry(int id,String label){this.id=id;this.label=label;}
    }
    static List<Entry> entries(String path,String id,String label)throws Exception{
        JSONArray src=get("/api/addr/"+path); List<Entry> out=new ArrayList<>();
        for(int i=0;i<src.length();i++){JSONObject o=src.getJSONObject(i);out.add(new Entry(o.getInt(id),o.getString(label).trim()));}
        out.sort(Comparator.comparing(x->x.label,java.text.Collator.getInstance(new Locale("uk","UA"))));
        return out;
    }
    static List<String> queues(int home)throws Exception{
        JSONArray a=get("/api/addr/dom/"+home+"/outage-queue"); Set<String> out=new LinkedHashSet<>();
        for(int i=0;i<a.length();i++){
            JSONObject o=a.getJSONObject(i);JSONObject t=o.optJSONObject("outageType"),q=o.optJSONObject("outage");
            if(t!=null&&q!=null&&"ГПВ".equals(t.optString("name").trim())){
                String v=q.optString("name").trim(); if(!v.isEmpty())out.add(v);
            }
        }
        return new ArrayList<>(out);
    }
    static int flag(String s){
        switch(s){case "OFF":case "SURE_OFF":return OFF;case "PROBABLY_OFF":return POSSIBLE;case "ENABLE":return ON;default:return UNKNOWN;}
    }
    static final class Day {
        final LocalDate date; final int[] slots=new int[48];
        Day(LocalDate d){date=d;}
    }
    static final class Interval {
        final Instant start,end;final int state;
        Interval(Instant s,Instant e,int t){start=s;end=e;state=t;}
        String hours(){return HM.format(start)+"–"+HM.format(end);}
        String duration(){long m=Duration.between(start,end).toMinutes(); return (m/60>0?m/60+" год":"")+(m%60>0?(m/60>0?" ":"")+(m%60)+" хв":"");}
        String detail(){return hours()+"  ·  "+duration();}
    }
    static List<Day> parse(JSONArray schedules,JSONArray times,int q)throws Exception{
        Map<Integer,Integer> idx=new HashMap<>();
        for(int j=0;j<times.length();j++){JSONObject t=times.getJSONObject(j);LocalTime l=LocalTime.parse(t.getString("start"));if(l.getMinute()%30==0&&l.getSecond()==0)idx.put(t.getInt("id"),l.getHour()*2+l.getMinute()/30);}
        if(idx.size()!=48)throw new JSONException("Unexpected time slots");
        TreeMap<LocalDate,Day> days=new TreeMap<>();
        for(int i=0;i<schedules.length();i++){
            JSONObject s=schedules.getJSONObject(i);Instant from=Instant.parse(s.getString("from")),to=Instant.parse(s.getString("to"));
            if(!to.isAfter(from))throw new JSONException("Invalid schedule bounds");
            LocalDate d=from.atZone(KYIV).toLocalDate();
            Day day=new Day(d);JSONArray series=s.getJSONArray("series");
            // The operator's active feed lists affected slots; omitted slots in this published day are not scheduled outages.
            ZonedDateTime midnight=d.atStartOfDay(KYIV);
            for(int j=0;j<48;j++){Instant at=midnight.plusMinutes(j*30L).toInstant();if(!at.isBefore(from)&&!at.isAfter(to))day.slots[j]=ON;}
            for(int j=0;j<series.length();j++){
                JSONObject row=series.getJSONObject(j);if(row.getInt("outage_queue_id")!=q)continue;
                Integer k=idx.get(row.getInt("time_series_id"));if(k==null)throw new JSONException("Unknown time slot");
                int f=flag(row.getString("type")); if(day.slots[k]==ON||f>day.slots[k])day.slots[k]=f;
            }
            days.put(d,day);
        }
        return new ArrayList<>(days.values());
    }
    static ArrayList<Interval> intervals(List<Day> days){
        ArrayList<Interval> out=new ArrayList<>();
        for(Day day:days){
            for(int i=0;i<48;){
                int s=day.slots[i],j=i+1;while(j<48&&day.slots[j]==s)j++;
                if(s>=POSSIBLE){
                    Instant a=day.date.atStartOfDay(KYIV).plusMinutes(i*30L).toInstant(), b=j==48?day.date.plusDays(1).atStartOfDay(KYIV).toInstant():day.date.atStartOfDay(KYIV).plusMinutes(j*30L).toInstant();
                    if(!out.isEmpty()){Interval last=out.get(out.size()-1);if(last.state==s&&last.end.equals(a)){out.set(out.size()-1,new Interval(last.start,b,s));i=j;continue;}}
                    out.add(new Interval(a,b,s));
                } i=j;
            }
        } return out;
    }
    enum CacheState { MISSING, READABLE, CORRUPT }
    static final class Cache {
        final CacheState state;
        final List<Day> days;
        final long updated;
        Cache(CacheState state,List<Day> days,long updated){
            this.state=state;this.days=Collections.unmodifiableList(days);this.updated=updated;
        }
        boolean fresh(long now){return state==CacheState.READABLE&&updated>0&&updated<=now&&now-updated<3*3600_000L;}
    }
    static Cache cache(SharedPreferences prefs){return decodeCache(prefs.getAll());}
    static Cache decodeCache(Map<String,?> snapshot){
        // Payload and timestamp must come from the same preferences snapshot.
        Object raw=snapshot.get("days"),time=snapshot.get("updated");
        if(raw==null&&!snapshot.containsKey("days")&&(time==null||Long.valueOf(0).equals(time)))
            return new Cache(CacheState.MISSING,Collections.emptyList(),0);
        try {
            if(!(raw instanceof String))throw new JSONException("Invalid cached schedule");
            JSONTokener tokens=new JSONTokener(shallow((String)raw));
            Object value=tokens.nextValue();
            if(!(value instanceof JSONArray)||tokens.nextClean()!=0)throw new JSONException("Invalid cached schedule");
            JSONArray rows=(JSONArray)value;List<Day> out=new ArrayList<>();
            LocalDate previous=null;
            for(int i=0;i<rows.length();i++){
                JSONArray item=rows.getJSONArray(i);
                if(item.length()!=49)throw new JSONException("Invalid cached day size");
                Day d=new Day(LocalDate.parse(item.getString(0)));
                if(previous!=null&&!d.date.isAfter(previous))throw new JSONException("Invalid cached date order");
                for(int j=0;j<d.slots.length;j++){
                    Object slot=item.get(j+1);
                    if(!(slot instanceof Integer)||(int)slot<UNKNOWN||(int)slot>OFF)
                        throw new JSONException("Invalid cached slot");
                    d.slots[j]=(int)slot;
                }
                out.add(d);previous=d.date;
            }
            return new Cache(CacheState.READABLE,out,time instanceof Long?Math.max(0,(long)time):0);
        }catch(JSONException|DateTimeException e){
            return new Cache(CacheState.CORRUPT,Collections.emptyList(),0);
        }
    }
    static Day day(List<Day> days,LocalDate date){for(Day d:days)if(d.date.equals(date))return d;return new Day(date);}
    static boolean hasData(Day d){for(int x:d.slots)if(x!=UNKNOWN)return true;return false;}
    static boolean fresh(Context c){return fresh(p(c));}
    static boolean fresh(SharedPreferences prefs){return cache(prefs).fresh(System.currentTimeMillis());}
    static void refresh(Context c)throws Exception{refresh(c,Profiles.selected(c));}
    static synchronized void refresh(Context c,String profile)throws Exception{
        SharedPreferences pref=Profiles.data(c,profile);String chosen=pref.getString("queue","");if(chosen.isEmpty())return;
        String region=pref.getString("region","mk");
        List<Day> days;
        if(!"mk".equals(region)){days=Regional.load(region,chosen);}else{
        int q=-1;
        JSONArray queues=get("/api/outage-queue/by-type/3");
        for(int i=0;i<queues.length();i++){JSONObject n=queues.getJSONObject(i);if(chosen.equals(n.getString("name").trim())){q=n.getInt("id");break;}}
        if(q<0)throw new IOException("Queue not listed");
        JSONArray times=get("/api/schedule/time-series");
        days=parse(get("/api/v2/schedule/active"),times,q);
        }
        JSONArray packed=new JSONArray();
        for(Day d:days){JSONArray a=new JSONArray().put(d.date.toString());for(int s:d.slots)a.put(s);packed.put(a);}
        if(!Profiles.exists(c,profile)||!chosen.equals(pref.getString("queue","")))return;
        pref.edit().putString("days",packed.toString()).putLong("updated",System.currentTimeMillis()).apply();
        Alerts.replan(c);
        TimelineWidget.updateAll(c);
    }
}
