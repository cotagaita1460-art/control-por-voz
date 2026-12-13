package ar.com.controlvoz;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.io.OutputStream;

final class AudioFeed {
    final ParcelFileDescriptor source;
    private final ParcelFileDescriptor sink;
    private final AudioRecord recorder;
    private volatile boolean running;
    volatile long lastWrite;
    AudioFeed() throws IOException {
        int size = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (size <= 0) throw new IOException("Micrófono no disponible");
        ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe(); source = pipe[0]; sink = pipe[1];
        AudioRecord created = null;
        try {
            created = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(size * 2, 8192));
            if (created.getState() != AudioRecord.STATE_INITIALIZED) throw new IOException("No se pudo inicializar el micrófono");
        } catch (SecurityException e) { if (created != null) created.release(); source.close(); sink.close(); throw e; }
        catch (RuntimeException | IOException e) { if (created != null) created.release(); source.close(); sink.close(); throw e; }
        recorder = created;
    }
    void start() {
        running = true; lastWrite = SystemClock.elapsedRealtime(); recorder.startRecording();
        new Thread(() -> {
            try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(sink)) {
                byte[] data = new byte[4096];
                while (running) { int n = recorder.read(data, 0, data.length); if (n <= 0) break; out.write(data, 0, n); lastWrite = SystemClock.elapsedRealtime(); }
            } catch (IOException | IllegalStateException e) { if (running) Log.w("ControlVoz", "Audio interrumpido", e); }
        }, "audio-feed").start();
    }
    void close() {
        running = false;
        try { source.close(); } catch (IOException ignored) { }
        try { sink.close(); } catch (IOException ignored) { }
        try { recorder.stop(); } catch (IllegalStateException ignored) { }
        recorder.release();
    }
}
