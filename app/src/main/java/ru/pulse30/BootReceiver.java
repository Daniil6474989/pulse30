package ru.pulse30;
import android.content.*;
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){ReminderReceiver.channel(c);ReminderReceiver.schedule(c,false);}
}
