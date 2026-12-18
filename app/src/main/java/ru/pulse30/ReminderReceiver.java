package ru.pulse30;
import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.time.*;
public class ReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL="habit_reminders", FIRE="ru.pulse30.FIRE", WALK="ru.pulse30.WALK", WORKOUT="ru.pulse30.WORKOUT", SNOOZE="ru.pulse30.SNOOZE";
    static final int NOTICE=101;
    static PendingIntent alarm(Context c){return PendingIntent.getBroadcast(c,1,new Intent(c,ReminderReceiver.class).setAction(FIRE),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static PendingIntent action(Context c,String action,int id){return PendingIntent.getBroadcast(c,id,new Intent(c,ReminderReceiver.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static void channel(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Напоминания о привычках",NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Повторные напоминания о прогулках и запланированных тренировках");ch.enableVibration(true);ch.setVibrationPattern(new long[]{0,250,150,250});n.createNotificationChannel(ch);
    }
    static LocalTime time(String value,LocalTime fallback){try{return LocalTime.parse(value);}catch(Exception e){return fallback;}}
    static LocalTime from(JSONObject t){return time(t.optString("from"),LocalTime.of(18,0));}
    static LocalTime to(JSONObject t){return time(t.optString("to"),LocalTime.of(21,30));}
    static boolean missing(JSONObject s,LocalDate d){
        int day=Store.day(s,d);if(day<1||day>30)return false;
        JSONObject e=Store.record(s,d.toString());return !e.optBoolean("walk")||(Store.workout(day)&&!e.optBoolean("workout")&&!e.optBoolean("rest"));
    }
    static int interval(JSONObject t){int i=t.optInt("interval",30);return i==15||i==30||i==60||i==120?i:30;}
    static void schedule(Context c,boolean afterFire){
        AlarmManager am=c.getSystemService(AlarmManager.class);am.cancel(alarm(c));
        JSONObject s=Store.read(c), t=Store.settings(s);
        if(!t.optBoolean("enabled",true)) {c.getSystemService(NotificationManager.class).cancel(NOTICE);return;}
        LocalDateTime now=LocalDateTime.now();LocalTime start=from(t),end=to(t);
        if(!end.isAfter(start))return;
        LocalDate programStart;
        try { programStart=LocalDate.parse(s.getString("start")); }
        catch (JSONException | java.time.format.DateTimeParseException e) { return; }
        LocalDate today=now.toLocalDate();
        LocalDate first=today.isBefore(programStart)?programStart:today;
        LocalDate lastDay=programStart.plusDays(29);
        LocalDateTime candidate=null;
        for(LocalDate d=first;!d.isAfter(lastDay);d=d.plusDays(1)){
            if(!missing(s,d))continue;
            LocalDateTime lo=d.atTime(start),hi=d.atTime(end);
            LocalDateTime x=lo;
            if(d.equals(today) && !now.isBefore(lo)) {
                x=now.plusMinutes(afterFire?interval(t):1);
                long snooze=s.optLong("snooze",0);
                if(snooze>System.currentTimeMillis()) {
                    LocalDateTime sn=LocalDateTime.ofInstant(Instant.ofEpochMilli(snooze),ZoneId.systemDefault());
                    if(sn.isAfter(x))x=sn;
                }
                // Do not repeatedly reset an already scheduled reminder when reopening the app.
                if(!afterFire){
                    long last=c.getSharedPreferences("pulse",0).getLong("last_notice",0);
                    if(last>0){
                        LocalDateTime due=LocalDateTime.ofInstant(Instant.ofEpochMilli(last),ZoneId.systemDefault()).plusMinutes(interval(t));
                        if(due.isAfter(x))x=due;
                    }
                }
            }
            if(!x.isAfter(hi)){candidate=x;break;}
        }
        if(candidate==null)return;
        long at=candidate.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        try{if(Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms())am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,alarm(c));else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,alarm(c));}
        catch(SecurityException e){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,alarm(c));}
    }
    static void notifyNow(Context c,boolean test){
        channel(c);NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled())return;
        JSONObject s=Store.read(c),t=Store.settings(s);LocalDate date=LocalDate.now();LocalTime now=LocalTime.now();
        JSONObject e=Store.record(s,date.toString());int day=Store.day(s,date);
        boolean walk=!e.optBoolean("walk"), workout=Store.workout(day)&&!e.optBoolean("workout")&&!e.optBoolean("rest");
        if(!test && (!t.optBoolean("enabled",true)||day<1||day>30||now.isBefore(from(t))||now.isAfter(to(t))||(!walk&&!workout)||s.optLong("snooze",0)>System.currentTimeMillis()))return;
        String message=test?"Уведомления работают. Это проверочное сообщение.":walk&&workout?"Сегодня ещё не отмечены прогулка и тренировка.":walk?"Если уже прогулялся, отметь выполненное.":"Время запланированной тренировки. Если нужен отдых, выбери его в приложении.";
        PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=new Notification.Builder(c,CHANNEL).setSmallIcon(ru.pulse30.R.drawable.ic_notification).setContentTitle(test?"Пульс 30 · тест":"Пульс 30 · пора свериться с планом").setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(open).setAutoCancel(true).setCategory(Notification.CATEGORY_REMINDER);
        if(!test&&walk)b.addAction(new Notification.Action.Builder(null,"Прогулка ✓",action(c,WALK,2)).build());
        if(!test&&workout)b.addAction(new Notification.Action.Builder(null,"Тренировка ✓",action(c,WORKOUT,3)).build());
        if(!test)b.addAction(new Notification.Action.Builder(null,"Позже на 1 ч",action(c,SNOOZE,4)).build());
        try{nm.notify(NOTICE,b.build());if(!test)c.getSharedPreferences("pulse",0).edit().putLong("last_notice",System.currentTimeMillis()).apply();}catch(SecurityException ignored){}
    }
    @Override public void onReceive(Context c,Intent intent){
        String a=intent.getAction();if(a==null)return;
        if(FIRE.equals(a)){notifyNow(c,false);schedule(c,true);return;}
        if(WALK.equals(a))Store.mark(c,"walk");
        else if(WORKOUT.equals(a))Store.mark(c,"workout");
        else if(SNOOZE.equals(a)){JSONObject s=Store.read(c);try{s.put("snooze",System.currentTimeMillis()+3600000L);Store.write(c,s);}catch(JSONException ignored){}}
        else return;
        c.getSystemService(NotificationManager.class).cancel(NOTICE);schedule(c,false);
    }
}
