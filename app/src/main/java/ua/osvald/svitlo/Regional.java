package ua.osvald.svitlo;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

final class Regional {
    private static final String DTEK="uapowerguardkit/outage-data-ua";
    private static final String OE="yaroslav2901/OE_OUTAGE_DATA";
    private static final String RAW="https://raw.githubusercontent.com/";
    private static final String YASNO="https://app.yasno.ua/api/blackout-service/public/shutdowns/addresses/v2/";
    private static final String LOE="https://power-api.loe.lviv.ua/api/";
    private static final String TOE="https://api-poweron.toe.com.ua/api/";
    private static final String[][] REGIONS={
        {"mk","Миколаївська область","","https://off.energy.mk.ua/"},
        {"kyiv","Київ","kyiv","https://www.dtek-kem.com.ua/ua/shutdowns"},
        {"kyiv-region","Київська область","kyiv-region","https://www.dtek-krem.com.ua/ua/shutdowns"},
        {"dnipro","Дніпропетровська область · ДТЕК","dnipro","https://www.dtek-dnem.com.ua/ua/shutdowns"},
        {"odesa","Одеська область · ДТЕК","odesa","https://www.dtek-oem.com.ua/ua/shutdowns"},
        {"zhytomyr","Житомирська область","Zhytomyroblenergo","https://www.ztoe.com.ua/unhooking-search.php"},
        {"zakarpattia","Закарпатська область","Zakarpattiaoblenerho","https://zakarpat.energy/"},
        {"zaporizhzhia","Запорізька область","Zaporizhzhiaoblenergo","https://www.zoe.com.ua/"},
        {"ivano-frankivsk","Івано-Франківська область","Prykarpattiaoblenerho","https://svitlo.oe.if.ua/"},
        {"lviv","Львівська область","Lvivoblenerho","https://poweron.loe.lviv.ua/"},
        {"poltava","Полтавська область","Poltavaoblenergo","https://www.poe.pl.ua/"},
        {"rivne","Рівненська область","Rivneoblenergo","https://www.roe.vsei.ua/"},
        {"ternopil","Тернопільська область","Ternopiloblenerho","https://www.toe.com.ua/"},
        {"kharkiv","Харківська область","Kharkivoblenerho","https://www.oblenergo.kharkiv.ua/"},
        {"khmelnytskyi","Хмельницька область","Khmelnytskoblenerho","https://hoe.com.ua/"},
        {"cherkasy","Черкаська область","Cherkasyoblenergo","https://cherkasyoblenergo.com/"},
        {"chernihiv","Чернігівська область","Chernihivoblenergo","https://chernihivoblenergo.com.ua/"}
    };
    private static String[] column(int col){String[] a=new String[REGIONS.length];for(int i=0;i<a.length;i++)a[i]=REGIONS[i][col];return a;}
    static String[] regionLabels(){return column(1);}
    static String[] regionKeys(){return column(0);}
    private static String[] row(String region){
        for(String[] r:REGIONS)if(r[0].equals(region))return r;
        throw new IllegalArgumentException("Unknown region");
    }
    private static boolean mirrorDtek(String region){return Arrays.asList("kyiv","kyiv-region","dnipro","odesa").contains(region);}
    static String sourceLabel(String region){return "mk".equals(region)?"Миколаївобленерго":mirrorDtek(region)?"outage-data-ua · дзеркало ДТЕК":"OE_OUTAGE_DATA · дані операторів";}
    static String sourceUrl(String region){return "mk".equals(region)?operatorUrl(region):"https://github.com/"+(mirrorDtek(region)?DTEK:OE);}
    static String reportUrl(String region){return "mk".equals(region)||mirrorDtek(region)?null:"https://t.me/OUTAGE_CHAT";}
    static String operatorUrl(String region){return row(region)[3];}

    private static String read(String u)throws Exception{
        final URL url=new URL(u);final String h=url.getHost();
        if(!"https".equals(url.getProtocol())||!Arrays.asList("raw.githubusercontent.com","app.yasno.ua","power-api.loe.lviv.ua","api-poweron.toe.com.ua").contains(h))throw new IOException("Unsupported data host");
        HttpURLConnection x=(HttpURLConnection)url.openConnection();
        x.setConnectTimeout(8000);x.setReadTimeout(10000);x.setInstanceFollowRedirects(false);
        x.setRequestProperty("Accept","application/json");x.setRequestProperty("User-Agent","SvitloMK-Android/0.2");
        try{
            int status=x.getResponseCode();if(status!=200)throw new IOException("Data source HTTP "+status);
            try(InputStream in=x.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];for(int n;(n=in.read(buf))!=-1;){out.write(buf,0,n);if(out.size()>3_000_000)throw new IOException("Data response exceeds limit");}
                return Data.shallow(out.toString(StandardCharsets.UTF_8.name()));
            }
        }finally{x.disconnect();}
    }
    private static final Map<String,JSONObject> feeds=new HashMap<>();
    private static final Map<String,Long> downloaded=new HashMap<>();
    private static JSONObject feed(String region)throws Exception{
        String file=row(region)[2];if(file.isEmpty())throw new IOException("Official Mykolaiv data uses its own source");
        long now=System.currentTimeMillis();
        synchronized(feeds){if(now-downloaded.getOrDefault(region,0L)<60_000L)return feeds.get(region);}
        JSONObject v=new JSONObject(read(RAW+(mirrorDtek(region)?DTEK:OE)+"/main/data/"+file+".json"));
        synchronized(feeds){feeds.put(region,v);downloaded.put(region,now);}
        return v;
    }
    private static JSONObject fact(JSONObject doc,Instant now)throws Exception{
        JSONObject status=doc.optJSONObject("lastUpdateStatus");
        if(status!=null&&!status.optBoolean("ok",false))throw new IOException("Source reports a failed update");
        Instant updated=Instant.parse(doc.getString("lastUpdated"));
        if(updated.isBefore(now.minus(Duration.ofHours(36)))||updated.isAfter(now.plus(Duration.ofMinutes(20))))throw new IOException("Outdated schedule source");
        JSONObject data=doc.getJSONObject("fact").optJSONObject("data");
        return data==null?new JSONObject():data;
    }
    static List<String> queues(String region)throws Exception{
        if("mk".equals(region)){
            JSONArray a=Data.get("/api/outage-queue/by-type/3");List<String> q=new ArrayList<>();
            for(int i=0;i<a.length();i++)q.add(a.getJSONObject(i).getString("name").trim());
            return q;
        }
        JSONObject doc=feed(region), data=fact(doc,Instant.now());
        LocalDate today=LocalDate.now(Data.KYIV);Set<String> out=new HashSet<>();
        for(Iterator<String> i=data.keys();i.hasNext();){
            String k=i.next();LocalDate d=date(k);
            if(d!=null&&!d.isBefore(today)&&!d.isAfter(today.plusDays(1)))addQueueKeys(data.optJSONObject(k),out);
        }
        if(out.isEmpty()){
            JSONObject p=doc.optJSONObject("preset");if(p!=null)addQueueKeys(p.optJSONObject("sch_names"),out);
        }
        List<String> list=new ArrayList<>(out);
        list.sort(Comparator.comparingInt((String x)->Integer.parseInt(x.split("[.]")[0])).thenComparing(Comparator.naturalOrder()));
        return list;
    }
    private static void addQueueKeys(JSONObject object,Set<String> out){
        if(object==null)return;
        for(Iterator<String> i=object.keys();i.hasNext();){
            String key=i.next();if(key.matches("GPV[1-9][0-9]{0,2}[.][1-9][0-9]?"))out.add(key.substring(3));
        }
    }
    static List<Data.Day> load(String region,String queue)throws Exception{
        if("mk".equals(region)){
            JSONArray q=Data.get("/api/outage-queue/by-type/3");int id=-1;
            for(int i=0;i<q.length();i++)if(queue.equals(q.getJSONObject(i).getString("name").trim()))id=q.getJSONObject(i).getInt("id");
            if(id<0)throw new IOException("Queue not listed");
            return Data.parse(Data.get("/api/v2/schedule/active"),Data.get("/api/schedule/time-series"),id);
        }
        return parseMirror(feed(region),queue,Instant.now());
    }
    private static LocalDate date(String s){
        try{return Instant.ofEpochSecond(Long.parseLong(s)).atZone(Data.KYIV).toLocalDate();}catch(RuntimeException e){return null;}
    }
    static List<Data.Day> parseMirror(JSONObject doc,String queue,Instant now)throws Exception{
        JSONObject data=fact(doc,now);LocalDate today=now.atZone(Data.KYIV).toLocalDate();
        TreeMap<LocalDate,Data.Day> days=new TreeMap<>();
        for(Iterator<String> i=data.keys();i.hasNext();){
            String k=i.next();LocalDate d=date(k);
            if(d==null||d.isBefore(today)||d.isAfter(today.plusDays(1)))continue;
            JSONObject qs=data.optJSONObject(k), hours=qs==null?null:qs.optJSONObject("GPV"+queue);
            if(hours==null)continue;
            Data.Day day=new Data.Day(d);
            for(int h=1;h<=24;h++){
                int off=(h-1)*2;String mark=hours.optString(Integer.toString(h),"");
                switch(mark){
                    case "yes": day.slots[off]=Data.ON;day.slots[off+1]=Data.ON;break;
                    case "no": day.slots[off]=Data.OFF;day.slots[off+1]=Data.OFF;break;
                    case "first": day.slots[off]=Data.OFF;day.slots[off+1]=Data.ON;break;
                    case "second": day.slots[off]=Data.ON;day.slots[off+1]=Data.OFF;break;
                    case "maybe": day.slots[off]=Data.POSSIBLE;day.slots[off+1]=Data.POSSIBLE;break;
                    case "mfirst": day.slots[off]=Data.POSSIBLE;day.slots[off+1]=Data.ON;break;
                    case "msecond": day.slots[off]=Data.ON;day.slots[off+1]=Data.POSSIBLE;break;
                    default: break;
                }
            }
            if(Data.hasData(day))days.put(d,day);
        }
        return new ArrayList<>(days.values());
    }

    static final class AddressChoice {
        final String id,label;
        AddressChoice(String id,String label){this.id=id;this.label=label;}
    }
    static boolean addressSupported(String r){return Arrays.asList("kyiv","dnipro","lviv","ternopil").contains(r);}
    static boolean needsCity(String r){return "dnipro".equals(r)||"lviv".equals(r)||"ternopil".equals(r);}
    private static String esc(String v)throws Exception{return URLEncoder.encode(v,StandardCharsets.UTF_8.name());}
    private static String ids(String v)throws IOException{if(v==null||!v.matches("[0-9]{1,12}"))throw new IOException("Invalid address ID");return v;}
    private static boolean qok(String q,int min){return q!=null&&q.trim().length()>=min&&q.length()<=128;}
    private static String yasno(String r,String city)throws Exception{
        if("kyiv".equals(r))return "regionId=25&dsoId=902";
        if("dnipro".equals(r))return "regionId=3&dsoId=301"+(city==null?"":"&cityId="+ids(city));
        throw new IOException("Unsupported address operator");
    }
    private static List<AddressChoice> options(String uri,String label)throws Exception{
        JSONArray a=new JSONArray(read(uri));List<AddressChoice> out=new ArrayList<>();
        for(int i=0;i<a.length();i++){
            JSONObject z=a.getJSONObject(i);String t=z.optString(label,"").trim();
            if(!t.isEmpty())out.add(new AddressChoice(ids(z.optString("id")),t));
        }
        return out;
    }
    static List<AddressChoice> cities(String r,String query)throws Exception{
        if(!qok(query,3))return Collections.emptyList();
        if("lviv".equals(r)||"ternopil".equals(r))return options(("lviv".equals(r)?LOE:TOE)+"pw_cities?pagination=false&name="+esc(query.trim()),"name");
        return "dnipro".equals(r)?options(YASNO+"cities?"+yasno(r,null)+"&query="+esc(query.trim()),"value"):Collections.emptyList();
    }
    static List<AddressChoice> streets(String r,String cityId,String query)throws Exception{
        if(!qok(query,3))return Collections.emptyList();
        if("lviv".equals(r)||"ternopil".equals(r))return options(("lviv".equals(r)?LOE:TOE)+"pw_streets?pagination=false&city.id="+ids(cityId)+"&name="+esc(query.trim()),"name");
        return options(YASNO+"streets?"+yasno(r,cityId)+"&query="+esc(query.trim()),"value");
    }
    private static final class HouseCache{
        final Map<String,Set<String>> data;
        final long expires;
        HouseCache(Map<String,Set<String>> data){this.data=data;expires=System.currentTimeMillis()+60_000;}
    }
    private static final Map<String,HouseCache> houseCache=new LinkedHashMap<>();
    private static Map<String,Set<String>> operatorHouses(String r,String city,String street,String house)throws Exception{
        boolean lviv="lviv".equals(r);
        String key=r+":"+ids(city)+":"+ids(street)+(lviv?":"+house.trim():"");
        synchronized(houseCache){HouseCache c=houseCache.get(key);if(c!=null&&c.expires>System.currentTimeMillis())return c.data;}
        JSONArray entries=lviv?new JSONArray(read(LOE+"pw_accounts?pagination=false&city.id="+ids(city)+"&street.id="+ids(street)+"&buildingName="+esc(house.trim()))):
            new JSONObject(read(TOE+"pw-accounts/building-names?cityId="+ids(city)+"&streetId="+ids(street))).optJSONArray("buildingNames");
        Map<String,Set<String>> names=new LinkedHashMap<>();
        if(entries!=null)for(int i=0;i<entries.length();i++){
            JSONObject item=entries.getJSONObject(i);String n=item.optString("buildingName").trim(),q=item.optString("chergGpv").trim();
            if(!n.isEmpty()){
                Set<String> set=names.computeIfAbsent(n,x->new TreeSet<>());
                if(q.matches("[1-9][0-9]?[.][1-9]"))set.add(q);
            }
        }
        synchronized(houseCache){if(houseCache.size()>20)houseCache.clear();houseCache.put(key,new HouseCache(names));}
        return names;
    }
    static List<AddressChoice> houses(String r,String cityId,String streetId,String query)throws Exception{
        if(!qok(query,1))return Collections.emptyList();
        if("lviv".equals(r)||"ternopil".equals(r)){
            Map<String,Set<String>> houses=operatorHouses(r,cityId,streetId,query);
            String term=query.trim().toLowerCase(Locale.ROOT);
            List<AddressChoice> out=new ArrayList<>();
            for(String address:houses.keySet())if(address.toLowerCase(Locale.ROOT).contains(term))out.add(new AddressChoice(address,address));
            return out;
        }
        return options(YASNO+"houses?"+yasno(r,cityId)+"&streetId="+ids(streetId)+"&query="+esc(query.trim()),"value");
    }
    static List<String> addressQueues(String r,String cityId,String streetId,String houseId)throws Exception{
        if("lviv".equals(r)||"ternopil".equals(r)){
            if(!qok(houseId,1))return Collections.emptyList();
            Set<String> queues=operatorHouses(r,cityId,streetId,houseId).get(houseId.trim());
            return queues==null?Collections.emptyList():new ArrayList<>(queues);
        }
        JSONObject z=new JSONObject(read(YASNO+"group?"+yasno(r,cityId)+"&streetId="+ids(streetId)+"&houseId="+ids(houseId)));
        int g=z.optInt("group"),sub=z.optInt("subgroup");
        return g>0&&sub>0?Collections.singletonList(g+"."+sub):Collections.emptyList();
    }
}
