package ua.osvald.svitlo;

import java.time.LocalDate;
import java.util.Map;
import org.json.JSONArray;

public final class CacheSmoke {
    private static final long NOW=1_797_321_600_000L;
    private static final long UPDATED=NOW-60_000L;
    private static void check(boolean valid,String scenario){
        if(!valid)throw new AssertionError(scenario);
    }
    private static JSONArray day(String date,int slotCount,Object slot){
        JSONArray row=new JSONArray().put(date);
        for(int i=0;i<slotCount;i++)row.put(slot);
        return row;
    }
    private static Data.Cache decode(String raw,long updated){
        return Data.decodeCache(Map.of("days",raw,"updated",updated));
    }
    private static void bad(String raw,String scenario){
        assertBad(decode(raw,UPDATED),scenario);
    }
    private static void assertBad(Data.Cache cache,String scenario){
        check(cache.state==Data.CacheState.CORRUPT,scenario+": not classified as corrupt");
        check(cache.days.isEmpty()&&cache.updated==0&&!cache.fresh(NOW),scenario+": trusted bad payload or timestamp");
    }
    public static void main(String[] args)throws Exception{
        Data.Cache missing=Data.decodeCache(Map.of());
        check(missing.state==Data.CacheState.MISSING&&!missing.fresh(NOW)&&missing.updated==0,"first launch");
        Data.Cache empty=decode("[]",UPDATED);
        check(empty.state==Data.CacheState.READABLE&&empty.days.isEmpty()&&empty.fresh(NOW)&&empty.updated==UPDATED,"legitimate published empty response");

        String date="2026-12-15";
        JSONArray row=day(date,48,Data.ON).put(24,Data.OFF);
        String payload=new JSONArray().put(row).toString();
        Data.Cache fresh=decode(payload,UPDATED);
        check(fresh.state==Data.CacheState.READABLE&&fresh.fresh(NOW),"valid published day");
        check(Data.day(fresh.days,LocalDate.parse(date)).slots[23]==Data.OFF&&Data.intervals(fresh.days).size()==1,"valid outage retained");
        Data.Cache stale=decode(payload,NOW-3*3600_000L);
        check(stale.state==Data.CacheState.READABLE&&stale.days.size()==1&&!stale.fresh(NOW),"offline data kept at freshness limit");
        Data.Cache undated=Data.decodeCache(Map.of("days",payload));
        check(undated.state==Data.CacheState.READABLE&&undated.days.size()==1&&!undated.fresh(NOW),"valid offline data without timestamp");
        check(!decode(payload,NOW+1).fresh(NOW),"future timestamp cannot assert freshness");

        assertBad(Data.decodeCache(Map.of("updated",UPDATED)),"missing payload with old metadata");
        assertBad(Data.decodeCache(Map.of("days",42,"updated",UPDATED)),"wrong preference type");
        bad("[[","truncated JSON");
        bad("[] unexpected","trailing content");
        bad(new JSONArray().put(day(date,47,Data.ON)).toString(),"truncated day");
        bad(new JSONArray().put(day(date,48,4)).toString(),"unknown slot code");
        bad(new JSONArray().put(day(date,48,"1")).toString(),"coerced string slot");
        bad(new JSONArray().put(day("2026-02-30",48,Data.ON)).toString(),"invalid calendar date");
        bad(new JSONArray().put(row).put(row).toString(),"duplicate date");
        bad(new JSONArray().put(row).put(day("2026-12-14",48,Data.ON)).toString(),"out-of-order date");
        bad(new JSONArray().put(row).put(day("2026-12-16",15,Data.ON)).toString(),"mixed valid and malformed rows");
        System.out.println("PASS cache state: missing, valid empty, fresh and offline schedules, corrupt data and timestamp");
    }
}
