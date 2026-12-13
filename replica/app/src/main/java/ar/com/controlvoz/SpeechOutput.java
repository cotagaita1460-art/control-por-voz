package ar.com.controlvoz;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.Locale;

final class SpeechOutput {
    private TextToSpeech engine;
    private boolean ready, closed;
    private String pending;
    private Runnable completion;
    private final Handler handler = new Handler(Looper.getMainLooper());
    SpeechOutput(Context context) {
        engine = new TextToSpeech(context.getApplicationContext(), status -> handler.post(() -> {
            if (closed) return;
            Locale locale = Locale.getDefault();
            int language = status == TextToSpeech.SUCCESS ? engine.setLanguage(locale.getLanguage().equals("es") ? locale : new Locale("es")) : -1;
            ready = language >= 0;
            if (ready && pending != null) speak(pending); else if (!ready) finish();
        }));
        engine.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { handler.post(() -> finish()); }
            @Override public void onError(String id) { handler.post(() -> finish()); }
        });
    }
    void speak(String text) {
        if (closed) return;
        pending = text;
        if (ready && engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "respuesta") == TextToSpeech.ERROR) finish();
    }
    void speakOnce(String text, Runnable done) { completion = done; handler.postDelayed(this::finish, 8000); speak(text); }
    private void finish() {
        if (completion != null) { Runnable done = completion; completion = null; close(); done.run(); }
    }
    void close() { closed = true; handler.removeCallbacksAndMessages(null); engine.stop(); engine.shutdown(); }
}
