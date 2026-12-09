package ua.osvald.svitlo;

import org.json.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

public final class RegionalTests {
    public static void main(String[] args)throws Exception {
        Instant now=Instant.parse("2026-12-09T09:00:00Z");
        JSONObject hours=new JSONObject().put("1","first").put("2","second").put("3","mfirst").put("4","msecond").put("5","maybe").put("6","no").put("7","yes").put("8","unrecognized");
        JSONObject dates=new JSONObject().put("1796767200",new JSONObject().put("GPV1.1",hours));
        JSONObject doc=new JSONObject().put("lastUpdated",now.minusSeconds(30).toString()).put("fact", new JSONObject().put("data",dates));
        int[] prefix={3,1,1,3,2,1,1,2,2,2,3,3,1,1,0,0};
        List<Data.Day> day=Regional.parseMirror(doc,"1.1",now);
        if(day.size()!=1||!Arrays.equals(prefix,Arrays.copyOf(day.get(0).slots,prefix.length)))throw new AssertionError("Wrong half-hour conversion");
        if(!Regional.parseMirror(doc,"2.2",now).isEmpty())throw new AssertionError("Missing queue must not appear as powered");
        doc.put("lastUpdateStatus", new JSONObject().put("ok",false));
        try{Regional.parseMirror(doc,"1.1",now);throw new AssertionError("Provider failure was accepted");}catch(java.io.IOException expected){}
        doc.remove("lastUpdateStatus");doc.put("lastUpdated",now.minus(Duration.ofHours(37)).toString());
        try{Regional.parseMirror(doc,"1.1",now);throw new AssertionError("Stale file was accepted");}catch(java.io.IOException expected){}

        if(args.length>0){
            int valid=0;
            try(DirectoryStream<Path> files=Files.newDirectoryStream(Paths.get(args[0]),"*.json")){
                for(Path p:files){
                    JSONObject snap;
                    try{snap=new JSONObject(new String(Files.readAllBytes(p),java.nio.charset.StandardCharsets.UTF_8));}
                    catch(JSONException notSchedule){continue;}
                    if(!snap.has("fact"))continue;
                    JSONObject days=snap.getJSONObject("fact").getJSONObject("data");
                    JSONObject queues=days.getJSONObject(days.keys().next());
                    int resolved=0;Iterator<String> it=queues.keys();
                    while(it.hasNext()){
                        String q=it.next();if(q.matches("GPV[1-9][0-9]{0,2}[.][1-9][0-9]?")&&!Regional.parseMirror(snap,q.substring(3),now).isEmpty())resolved++;
                    }
                    if(resolved<1)throw new AssertionError("No readable slots in "+p);
                    valid++;
                    System.out.println(p.getFileName()+": "+resolved+" groups parsed");
                }
            }
            if(valid!=16)throw new AssertionError("Expected 16 snapshots but read "+valid);
        }
        System.out.println("Regional schedule checks passed");
    }
}
