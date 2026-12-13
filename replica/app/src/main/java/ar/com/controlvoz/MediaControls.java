package ar.com.controlvoz;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.provider.Settings;
import android.view.KeyEvent;
import java.util.List;

final class MediaControls {
    private MediaControls() { }
    static boolean accessGranted(Context context) {
        ComponentName listener = new ComponentName(context, MediaSessionAccess.class);
        if (Build.VERSION.SDK_INT >= 27) return context.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(listener);
        String enabled = Settings.Secure.getString(context.getContentResolver(), "enabled_notification_listeners");
        if (enabled == null) return false;
        for (String part : enabled.split(":")) if (listener.equals(ComponentName.unflattenFromString(part))) return true;
        return false;
    }
    static String send(Context context, int key) {
        if (!accessGranted(context)) return "Activá el acceso a notificaciones para controlar el reproductor";
        MediaSessionManager manager = (MediaSessionManager) context.getSystemService(Context.MEDIA_SESSION_SERVICE);
        List<MediaController> sessions;
        try { sessions = manager.getActiveSessions(new ComponentName(context, MediaSessionAccess.class)); }
        catch (SecurityException e) { return "Activá el acceso a notificaciones para controlar el reproductor"; }
        MediaController target = choose(sessions);
        if (target == null) return "No hay un reproductor activo. Abrí uno y empezá a reproducir";
        try {
            boolean down = target.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
            boolean up = target.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
            if (!down || !up) return "El reproductor no aceptó el comando";
            String label;
            try { label = context.getPackageManager().getApplicationLabel(context.getPackageManager().getApplicationInfo(target.getPackageName(), 0)).toString(); }
            catch (android.content.pm.PackageManager.NameNotFoundException e) { label = "el reproductor"; }
            return "Orden enviada a " + label;
        } catch (SecurityException | IllegalArgumentException e) { return "No se pudo controlar el reproductor"; }
    }
    static MediaController choose(List<MediaController> sessions) {
        MediaController paused = null;
        for (MediaController session : sessions) {
            PlaybackState state = session.getPlaybackState(); if (state == null) continue;
            int value = state.getState();
            if (value == PlaybackState.STATE_PLAYING || value == PlaybackState.STATE_BUFFERING || value == PlaybackState.STATE_CONNECTING || value == PlaybackState.STATE_FAST_FORWARDING || value == PlaybackState.STATE_REWINDING) return session;
            if (paused == null && value == PlaybackState.STATE_PAUSED) paused = session;
        }
        return paused;
    }
}
