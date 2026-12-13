package ar.com.controlvoz;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.Locale;

final class SpeechOutput {
    private TextToSpeech engine;
    private boolean ready, closed, warnedUnavailable, initialized;
    private String pendingSpeech;
    private Runnable completion;
    private final Handler handler = new Handler(Looper.getMainLooper());
    SpeechOutput(Context context) {
        try {
            engine = new TextToSpeech(context.getApplicationContext(), status -> handler.post(() -> {
                if (closed || engine == null) return;
                try {
                    Locale locale = Locale.getDefault();
                    int language = status == TextToSpeech.SUCCESS ? engine.setLanguage(locale.getLanguage().equals("es") ? locale : new Locale("es")) : -1;
                    ready = language >= 0; initialized = true;
                    if (ready && pendingSpeech != null) { String text = pendingSpeech; pendingSpeech = null; speak(text); }
                    if (!ready) { pendingSpeech = null; finish(); }
                } catch (Throwable t) {
                    ready = false; initialized = true; pendingSpeech = null;
                    android.util.Log.e("ControlVoz", "TTS init failed", t);
                    finish();
                }
            }));
            engine.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { handler.post(() -> Pig.signal("Hablando")); android.util.Log.i("ControlVoz", "Respuesta hablada iniciada"); }
                @Override public void onDone(String id) { handler.post(() -> { Pig.signal(ListeningService.instance == null ? "Descansando" : "Escuchando"); finish(); }); }
                @Override public void onError(String id) { handler.post(() -> { Pig.signal(ListeningService.instance == null ? "Descansando" : "Escuchando"); finish(); }); }
            });
        } catch (Throwable t) {
            engine = null;
            ready = false; initialized = true;
            android.util.Log.e("ControlVoz", "TTS init failed", t);
        }
    }
    void speak(String text) {
        if (!closed && !initialized && engine != null) { pendingSpeech = text; return; }
        if (closed || unavailable()) return;
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "respuesta") == TextToSpeech.ERROR) finish();
    }
    void cancel() { pendingSpeech = null; if (engine != null) engine.stop(); }
    void speakOnce(String text, Runnable done) {
        if (closed || unavailable()) {
            // Liberar también el PendingResult del receptor cuando se omite la voz.
            close();
            done.run();
            return;
        }
        completion = done;
        handler.postDelayed(this::finish, 8000);
        speak(text);
    }
    private boolean unavailable() {
        if (engine != null && ready) return false;
        if (!warnedUnavailable) {
            warnedUnavailable = true;
            android.util.Log.w("ControlVoz", "TTS unavailable; skipping speech");
        }
        return true;
    }
    private void finish() {
        if (completion != null) { Runnable done = completion; completion = null; close(); done.run(); }
    }
    void close() { closed = true; handler.removeCallbacksAndMessages(null); if (engine != null) { engine.stop(); engine.shutdown(); } }
}
