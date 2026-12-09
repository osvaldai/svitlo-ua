package ua.osvald.svitlo;
import java.time.*;
import java.util.*;
import org.json.*;

public class Smoke {
    public static void main(String[] x)throws Exception{
        check(Data.flag("SURE_OFF")==Data.OFF,"SURE_OFF");
        check(Data.flag("PROBABLY_OFF")==Data.POSSIBLE,"PROBABLY_OFF");
        Data.Day a=new Data.Day(LocalDate.of(2026,12,9)),b=new Data.Day(a.date.plusDays(1));
        a.slots[47]=Data.OFF;b.slots[0]=Data.OFF;b.slots[1]=Data.POSSIBLE;
        List<Data.Interval> f=Data.intervals(Arrays.asList(a,b));
        check(f.size()==2&&f.get(0).duration().equals("1 год")&&f.get(1).duration().equals("30 хв"),"Midnight merge and possibility split");
        if(x.length==1&&!x[0].equals("--live")){
            java.nio.file.Path dir=java.nio.file.Paths.get(x[0]);
            JSONArray home=read(dir,"house-queue"),qs=read(dir,"queues");
            String name=null;
            for(int i=0;i<home.length();i++){
                JSONObject o=home.getJSONObject(i);
                if("ГПВ".equals(o.getJSONObject("outageType").getString("name")))name=o.getJSONObject("outage").getString("name").trim();
            }
            check(name!=null,"Live address response has GPV");
            int queueId=-1;
            for(int i=0;i<qs.length();i++)if(name.equals(qs.getJSONObject(i).getString("name").trim()))queueId=qs.getJSONObject(i).getInt("id");
            check(queueId>=0,"Live queue id");
            List<Data.Day> days=Data.parse(read(dir,"active"),read(dir,"times"),queueId);
            check(!days.isEmpty()&&Data.hasData(days.get(0)),"Live slots decoded");
            System.out.println("Live snapshots: Адміральська, 20 -> "+name+", dates "+days.size()+", intervals "+Data.intervals(days).size());
        }
        if(x.length!=0&&x[0].equals("--live")){
            List<Data.Entry> streets=Data.entries("ns/171/street","idstreet","nazstreet");
            Data.Entry street=streets.stream().filter(s->s.label.equals("вул. Адміральська")).findFirst().orElseThrow(AssertionError::new);
            List<Data.Entry> houses=Data.entries("street/"+street.id+"/dom","iddom","nazdom");
            Data.Entry home=houses.stream().filter(s->s.label.equals("20")).findFirst().orElseThrow(AssertionError::new);
            List<String> queues=Data.queues(home.id);check(!queues.isEmpty(),"Queue at public city hall address");
            JSONArray qs=Data.get("/api/outage-queue/by-type/3");int queueId=-1;
            for(int i=0;i<qs.length();i++){JSONObject q=qs.getJSONObject(i);if(q.getString("name").trim().equals(queues.get(0)))queueId=q.getInt("id");}
            check(queueId>=0,"Live queue id");
            List<Data.Day> days=Data.parse(Data.get("/api/v2/schedule/active"),Data.get("/api/schedule/time-series"),queueId);
            check(days.size()<=7,"Published schedule horizon");
            System.out.println("Live: Адміральська, 20 -> "+queues+", dates "+days.size()+", intervals "+Data.intervals(days).size());
        }
        System.out.println("PASS");
    }
    static JSONArray read(java.nio.file.Path dir,String name)throws Exception{return new JSONArray(new String(java.nio.file.Files.readAllBytes(dir.resolve(name+".json")),java.nio.charset.StandardCharsets.UTF_8));}
    static void check(boolean x,String m){if(!x)throw new AssertionError(m);}
}
