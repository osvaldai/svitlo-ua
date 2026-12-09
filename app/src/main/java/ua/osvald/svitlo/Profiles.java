package ua.osvald.svitlo;

import android.content.*;
import org.json.*;
import java.util.*;

final class Profiles {
    static final String LEGACY="legacy";
    static final int LIMIT=12;
    static SharedPreferences meta(Context c){return c.getSharedPreferences("profiles",0);}
    static SharedPreferences legacy(Context c){return c.getSharedPreferences("schedule",0);}
    static SharedPreferences data(Context c,String id){return LEGACY.equals(id)?legacy(c):c.getSharedPreferences("schedule_"+id,0);}
    private static List<String> read(Context c){
        List<String> ids=new ArrayList<>();
        try{JSONArray a=new JSONArray(meta(c).getString("ids","[]"));for(int i=0;i<a.length();i++)ids.add(a.getString(i));}catch(JSONException ignored){}
        if(!meta(c).getBoolean("migrated",false)){
            if(!legacy(c).getString("queue","").isEmpty()){ids.add(LEGACY);legacy(c).edit().putString("region","mk").apply();}
            meta(c).edit().putString("ids",new JSONArray(ids).toString()).putBoolean("migrated",true).apply();
        }
        return ids;
    }
    static synchronized List<String> all(Context c){return read(c);}
    static synchronized String selected(Context c){
        List<String> ids=read(c);String s=meta(c).getString("selected","");
        return ids.contains(s)?s:ids.isEmpty()?LEGACY:ids.get(0);
    }
    static synchronized boolean exists(Context c,String id){return read(c).contains(id);}
    static synchronized void select(Context c,String id){if(read(c).contains(id))meta(c).edit().putString("selected",id).apply();}
    static synchronized String add(Context c,String region,String address,String queue,String label){
        List<String> ids=read(c);
        for(String id:ids){SharedPreferences p=data(c,id);
            if(region.equals(p.getString("region","mk"))&&address.equalsIgnoreCase(p.getString("address",""))&&queue.equals(p.getString("queue",""))){if(!label.isEmpty())p.edit().putString("label",label).apply();select(c,id);return id;}
        }
        if(ids.size()>=LIMIT)return null;
        String id=UUID.randomUUID().toString();
        data(c,id).edit().putString("region",region).putString("address",address).putString("queue",queue).putString("label",label).apply();
        ids.add(id);meta(c).edit().putString("ids",new JSONArray(ids).toString()).putString("selected",id).apply();return id;
    }
    static synchronized void remove(Context c,String id){
        List<String> ids=read(c);if(!ids.remove(id))return;
        meta(c).edit().putString("ids",new JSONArray(ids).toString()).apply();
        data(c,id).edit().clear().apply();
    }
    static String title(Context c,String id){
        SharedPreferences p=data(c,id);String s=p.getString("label","");return s.isEmpty()?p.getString("address","Адреса"):s;
    }
}
