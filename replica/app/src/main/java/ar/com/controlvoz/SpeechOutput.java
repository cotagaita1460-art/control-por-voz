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
    private String activeUtterance;
    private ListeningService pausedListener;
    private long utteranceSequence;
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
                @Override public void onStart(String id) { handler.post(() -> { if (isCurrent(id)) Pig.signal("Hablando"); }); android.util.Log.i("ControlVoz", "Respuesta hablada iniciada"); }
                @Override public void onDone(String id) { handler.post(() -> endUtterance(id)); }
                @Override public void onError(String id) { handler.post(() -> endUtterance(id)); }
                @Override public void onStop(String id, boolean interrupted) { handler.post(() -> endUtterance(id)); }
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
        String id = "respuesta-" + (++utteranceSequence);
        if (activeUtterance == null) pauseListening();
        activeUtterance = id;
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.ERROR) endUtterance(id);
    }
    void cancel() {
        pendingSpeech = null;
        if (engine != null) engine.stop();
        if (activeUtterance != null) endUtterance(activeUtterance);
    }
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
    private boolean isCurrent(String id) { return id != null && id.equals(activeUtterance); }
    private void endUtterance(String id) {
        if (!isCurrent(id)) return;
        activeUtterance = null;
        ListeningService listener = resumeListening();
        Pig.signal(listener == null ? "Descansando" : "Escuchando");
        finishCompletion();
    }
    private void pauseListening() {
        ListeningService listener = ListeningService.instance;
        if (listener != null) { pausedListener = listener; listener.pauseForSpeech(); }
    }
    private ListeningService resumeListening() {
        ListeningService listener = pausedListener;
        pausedListener = null;
        if (listener != null) listener.resumeAfterSpeech();
        return listener;
    }
    private void finish() {
        if (activeUtterance != null) { endUtterance(activeUtterance); return; }
        finishCompletion();
    }
    private void finishCompletion() {
        if (completion != null) { Runnable done = completion; completion = null; close(); done.run(); }
    }
    void close() {
        if (closed) return;
        if (activeUtterance != null) {
            activeUtterance = null;
            resumeListening();
        }
        closed = true;
        handler.removeCallbacksAndMessages(null);
        if (engine != null) { engine.stop(); engine.shutdown(); }
    }
}
