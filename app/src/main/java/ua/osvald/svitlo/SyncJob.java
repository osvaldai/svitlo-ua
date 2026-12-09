package ua.osvald.svitlo;
import android.app.job.*;
import android.content.*;

public class SyncJob extends JobService {
    static final int ID=9042;
    static void ensure(Context c){
        JobScheduler s=c.getSystemService(JobScheduler.class);
        if(s.getPendingJob(ID)==null)s.schedule(new JobInfo.Builder(ID,new ComponentName(c,SyncJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15*60_000L).setPersisted(true).build());
    }
    @Override public boolean onStartJob(JobParameters p){
        new Thread(()->{try{Context c=getApplicationContext();for(String id:Profiles.all(c)){if(Thread.currentThread().isInterrupted())break;try{Data.refresh(c,id);}catch(Exception ignored){}}TimelineWidget.updateAll(c);}finally{jobFinished(p,false);}},"svitlo-sync").start();return true;
    }
    @Override public boolean onStopJob(JobParameters p){return false;}
}
