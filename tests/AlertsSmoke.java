package ua.osvald.svitlo;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

public class AlertsSmoke {
    private static final long M=60_000L;
    private static void check(boolean test,String label){
        if(!test)throw new AssertionError(label);
    }
    public static void main(String[] args){
        long start=Instant.parse("2026-12-09T16:00:00Z").toEpochMilli(),end=start+120*M;
        Data.Interval times=new Data.Interval(Instant.ofEpochMilli(start),Instant.ofEpochMilli(end),Data.OFF);
        long[] expected={start-15*M,start,end-15*M,end};
        Set<String> keys=new HashSet<>();
        int j=0;
        for(Alerts.Phase p:Alerts.Phase.values()){
            Alerts.Event e=new Alerts.Event("home",times,p);
            check(e.at==expected[j++],p+" time");
            check(!e.canFire(e.at-1),p+" slipped early");
            check(e.canFire(e.at),p+" missed exact trigger");
            check(e.canFire(e.at+9*M),p+" missed slight system delay");
            check(!e.canFire(e.at+11*M),p+" stale");
            check(e.key().equals(new Alerts.Event("home",times,p).key()),p+" unstable key");
            check(keys.add(e.key()),p+" duplicate key");
        }
        Data.Interval shortTimes=new Data.Interval(Instant.ofEpochMilli(start),Instant.ofEpochMilli(start+15*M),Data.OFF);
        check(!new Alerts.Event("home",shortTimes,Alerts.Phase.BEFORE_END).meaningful(),"short interval app would beep twice at start");
        check(!new Alerts.Event("home",shortTimes,Alerts.Phase.START).canFire(start+15*M),"start after end");
        System.out.println("PASS four scheduled alert phases, keys, windows and overlap");
    }
}
