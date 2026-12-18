package ru.pulse30;
import android.content.Context;
import org.json.*;
import java.time.*;
final class Store {
    static synchronized JSONObject read(Context c) {
        try {
            String saved=c.getSharedPreferences("pulse",0).getString("state",null);
            if(saved!=null) return new JSONObject(saved);
            JSONObject s=new JSONObject();
            s.put("start",LocalDate.now().toString()); s.put("entries",new JSONObject());
            JSONObject settings=new JSONObject(); settings.put("enabled",true); settings.put("from","18:00"); settings.put("to","21:30"); settings.put("interval",30);
            s.put("settings",settings); s.put("snooze",0); return s;
        } catch(Exception e) { return new JSONObject(); }
    }
    static synchronized void write(Context c,JSONObject s) {
        c.getSharedPreferences("pulse",0).edit().putString("state",s.toString()).commit();
    }
    static JSONObject settings(JSONObject s){JSONObject t=s.optJSONObject("settings");return t==null?new JSONObject():t;}
    static int day(JSONObject s,LocalDate d){try{return (int)java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(s.getString("start")),d)+1;}catch(Exception e){return 0;}}
    static boolean workout(int d){return d==1||d==4||d==8||d==10||d==12||d==15||d==17||d==19||d==22||d==24||d==26||d==29;}
    static JSONObject record(JSONObject s,String date){JSONObject all=s.optJSONObject("entries");JSONObject e=all==null?null:all.optJSONObject(date);return e==null?new JSONObject():e;}
    static synchronized void mark(Context c,String key){
        JSONObject s=read(c);String date=LocalDate.now().toString();
        try {JSONObject e=record(s,date);e.put(key,true);if("workout".equals(key))e.put("rest",false);JSONObject all=s.optJSONObject("entries");if(all==null)all=new JSONObject();all.put(date,e);s.put("entries",all);write(c,s);}catch(JSONException ignored){}
    }
}
