package ua.osvald.svitlo;

import org.json.*;

public final class JsonDepthSmoke {
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    private static boolean rejected(String s){try{Data.shallow(s);return false;}catch(JSONException expected){return true;}}
    private static String nested(int depth){StringBuilder b=new StringBuilder();for(int i=0;i<depth;i++)b.append('[');for(int i=0;i<depth;i++)b.append(']');return b.toString();}
    public static void main(String[] args)throws Exception{
        String feed="{\"fact\":{\"data\":{\"1796767200\":{\"GPV1.1\":{\"1\":\"no\",\"2\":\"yes\"}}}},\"lastUpdated\":\"2026-12-09T09:00:00Z\"}";
        check(Data.shallow(feed).equals(feed),"real mirror shape passes unchanged");
        check(Data.shallow("[{\"id\":1,\"name\":\"1.1\",\"outage\":{\"name\":\"[{[{\"}}]").startsWith("["),"brackets inside strings are ignored");
        check(Data.shallow("[\"a\\\"]]]]\"]").length()>0,"escaped quote keeps the string open");
        check(Data.shallow(nested(Data.MAX_DEPTH)).length()==Data.MAX_DEPTH*2,"limit depth accepted");
        check(rejected(nested(Data.MAX_DEPTH+1)),"one level deeper rejected");
        check(rejected(nested(1_500_000)),"3 MB of brackets rejected before org.json recursion");
        check(rejected("]["),"unbalanced close rejected");
        System.out.println("PASS JSON depth guard");
    }
}
