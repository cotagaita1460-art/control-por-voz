package ar.com.controlvoz;

import android.app.*;
import android.content.*;

public class TimerReceiver extends BroadcastReceiver {
    static PendingIntent pending(Context context) {
        return PendingIntent.getBroadcast(context, 40, new Intent(context, TimerReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    @Override public void onReceive(Context context, Intent intent) {
        AssistantCommands.notifyResult(context, "Temporizador terminado", true);
        PendingResult result = goAsync();
        SpeechOutput speech = new SpeechOutput(context);
        speech.speakOnce("Temporizador terminado", result::finish);
    }
}
