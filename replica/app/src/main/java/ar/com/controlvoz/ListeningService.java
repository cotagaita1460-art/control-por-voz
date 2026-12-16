package ar.com.controlvoz;

import android.app.*;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.os.*;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;

public class ListeningService extends Service implements RecognitionListener {
    static ListeningService instance;
    private static final String CHANNEL = "escucha";
    private static final String STOP = "ar.com.controlvoz.STOP";
    private SpeechRecognizer recognizer;
    private int failures;
    private AudioFeed audioFeed;
    private boolean externalAudio = android.os.Build.VERSION.SDK_INT >= 33;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running;
    private boolean pausedForSpeech;
    private int speechPauseCount;
    private final Runnable resumeSpeech = () -> {
        if (!running || !pausedForSpeech || speechPauseCount > 0) return;
        pausedForSpeech = false;
        listen();
    };

    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (intent != null && STOP.equals(intent.getAction())) { stopSelf(); return START_NOT_STICKY; }
        if (running) return START_NOT_STICKY;
        instance = this;
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL, "Escucha por voz", NotificationManager.IMPORTANCE_LOW));
        startForeground(21, notification("Iniciando escucha"));
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { stopSelf(); return START_NOT_STICKY; }
        try { recognizer = SpeechRecognizer.createSpeechRecognizer(this); recognizer.setRecognitionListener(this); running = true; listen(); }
        catch (Exception e) { android.util.Log.e("ControlVoz", "Error al iniciar el reconocedor", e); stopSelf(); }
        return START_NOT_STICKY;
    }
    private Notification notification(String message) {
        Intent stop = new Intent(this, ListeningService.class).setAction(STOP);
        PendingIntent pending = PendingIntent.getService(this, 1, stop, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent open = PendingIntent.getActivity(this, 2, new Intent(this, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Control por voz").setContentText(message).setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null, "Detener", pending).build()).build();
    }
    void notifyStatus(String message) { getSystemService(NotificationManager.class).notify(21, notification(message)); }
    void pauseForSpeech() {
        Runnable pause = () -> {
            if (!running) return;
            speechPauseCount++;
            handler.removeCallbacks(resumeSpeech);
            if (pausedForSpeech) return;
            pausedForSpeech = true;
            closeAudio();
            if (recognizer != null) {
                try { recognizer.cancel(); }
                catch (RuntimeException e) { android.util.Log.w("ControlVoz", "No se pudo pausar el reconocimiento", e); }
            }
        };
        if (Looper.myLooper() == Looper.getMainLooper()) pause.run(); else handler.post(pause);
    }
    void resumeAfterSpeech() {
        Runnable resume = () -> {
            if (!running || !pausedForSpeech || speechPauseCount == 0) return;
            speechPauseCount--;
            if (speechPauseCount > 0) return;
            handler.removeCallbacks(resumeSpeech);
            handler.postDelayed(resumeSpeech, 700);
        };
        if (Looper.myLooper() == Looper.getMainLooper()) resume.run(); else handler.post(resume);
    }
    private void listen() {
        if (!running || pausedForSpeech) return;
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault().toLanguageTag())
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        if (externalAudio && android.os.Build.VERSION.SDK_INT >= 33) {
            try {
                audioFeed = new AudioFeed(); audioFeed.start();
                intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, audioFeed.source)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000)
                    .putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
                    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
                AudioFeed current = audioFeed;
                handler.postDelayed(() -> {
                    if (running && audioFeed == current && android.os.SystemClock.elapsedRealtime() - current.lastWrite > 4000) {
                        android.util.Log.w("ControlVoz", "Reconocedor no consume fuente externa");
                        fail("El reconocedor no acepta el audio externo. Abrí la app para reintentar.");
                    }
                }, 7000);
            } catch (Exception e) { android.util.Log.w("ControlVoz", "Fuente externa no disponible", e); closeAudio(); fail("No se pudo iniciar el micrófono. Abrí la app para reintentar."); return; }
        }
        try { recognizer.startListening(intent); } catch (Exception e) { android.util.Log.e("ControlVoz", "Error iniciando escucha", e); closeAudio(); stopSelf(); }
    }
    private void fail(String message) {
        PendingIntent open = PendingIntent.getActivity(this, 2, new Intent(this, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification warning = new Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_alert).setContentTitle("Escucha detenida").setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setAutoCancel(true).setContentIntent(open).build();
        getSystemService(NotificationManager.class).notify(22, warning); stopSelf();
    }
    private void closeAudio() { if (audioFeed != null) { audioFeed.close(); audioFeed = null; } }
    private void restart(long delay) { if (running && !pausedForSpeech) handler.postDelayed(this::listen, delay); }
    @Override public void onReadyForSpeech(Bundle params) { if (!pausedForSpeech) { Pig.signal("Escuchando"); notifyStatus(externalAudio ? "Escuchando · audio propio" : "Escuchando · modo compatible"); } }
    @Override public void onBeginningOfSpeech() { }
    @Override public void onRmsChanged(float rms) { }
    @Override public void onBufferReceived(byte[] buffer) { }
    @Override public void onEndOfSpeech() { if (!pausedForSpeech) Pig.signal("Procesando"); }
    @Override public void onPartialResults(Bundle results) { }
    @Override public void onEvent(int event, Bundle params) { }
    @Override public void onError(int error) {
        if (!running || pausedForSpeech) return;
        if (externalAudio) {
            closeAudio(); failures++;
            android.util.Log.w("ControlVoz", "Error en reconocimiento con audio propio: " + error + ", intento " + failures);
            if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS || error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE || failures >= 4) {
                fail("Google no pudo reconocer el audio (error " + error + "). Revisá el idioma o la conexión y reintentá."); return;
            }
            restart(Math.min(1500L * failures, 5000)); return;
        }
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS || error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE || error == SpeechRecognizer.ERROR_TOO_MANY_REQUESTS) { android.util.Log.e("ControlVoz", "Reconocimiento detenido: " + error); stopSelf(); return; }
        if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) { failures = 0; restart(500); return; }
        failures++; if (failures > 5) { android.util.Log.e("ControlVoz", "Reconocimiento detenido: " + error); stopSelf(); return; }
        restart(Math.min(1000L * failures, 5000));
    }
    @Override public void onSegmentResults(Bundle results) { if (pausedForSpeech) return; failures = 0; deliver(results); }
    @Override public void onEndOfSegmentedSession() { if (running) { closeAudio(); restart(500); } }
    @Override public void onResults(Bundle results) {
        if (pausedForSpeech) { closeAudio(); return; }
        failures = 0; deliver(results); if (running) { closeAudio(); restart(400); }
    }
    private void deliver(Bundle results) {
        if (!running || pausedForSpeech) return;
        ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (matches != null && !matches.isEmpty()) {
            String raw = "";
            for (String candidate : matches) {
                if (candidate != null && candidate.matches(".*[\\p{L}\\p{N}].*")) { raw = candidate.trim().replaceAll("[\\s.,!?¿¡;:]+$", "").trim(); break; }
            }
            if (raw.isEmpty()) return;
            Pig.heard(raw);
            String key = MainActivity.normalize(raw);
            notifyStatus("Escuché: " + raw);
            if (key.equals("dejar de escuchar") || key.equals("detener escucha")) { stopSelf(); return; }
            if ((key.startsWith("abrir ") || key.startsWith("abre ") || key.startsWith("abri ")) && !key.equals("abrir notificaciones")) openApp(raw.substring(raw.indexOf(' ') + 1));
            else if (ControlService.instance != null) ControlService.instance.runCommand(raw);
            else { notifyStatus("Servicio de accesibilidad desactivado"); stopSelf(); return; }
        }
    }
    private void openApp(String query) {
        String wanted = MainActivity.normalize(query).replaceFirst("^(la aplicacion |aplicacion |la app |app )", "");
        String aliasPackage = AppAliases.get(this, wanted);
        if (aliasPackage != null) {
            Intent aliasLaunch = getPackageManager().getLaunchIntentForPackage(aliasPackage);
            if (aliasLaunch != null) { aliasLaunch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(aliasLaunch); return; }
        }
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        ArrayList<ResolveInfo> exact = new ArrayList<>(), partial = new ArrayList<>();
        for (ResolveInfo item : getPackageManager().queryIntentActivities(intent, 0)) { String name = MainActivity.normalize(item.loadLabel(getPackageManager()).toString()); if (name.equals(wanted)) exact.add(item); else if (!wanted.isEmpty() && name.contains(wanted)) partial.add(item); }
        ArrayList<ResolveInfo> found = exact.isEmpty() ? partial : exact;
        if (found.size() != 1) { android.widget.Toast.makeText(this, found.isEmpty() ? "No encontré: " + query : "Hay varias aplicaciones con ese nombre", android.widget.Toast.LENGTH_LONG).show(); return; }
        Intent launch = getPackageManager().getLaunchIntentForPackage(found.get(0).activityInfo.packageName);
        if (launch != null) { launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(launch); }
    }
    @Override public void onDestroy() { Pig.signal("Descansando"); instance = null; running = false; pausedForSpeech = false; speechPauseCount = 0; handler.removeCallbacksAndMessages(null); closeAudio(); if (recognizer != null) { recognizer.cancel(); recognizer.destroy(); recognizer = null; } super.onDestroy(); }
}
