package ar.com.controlvoz;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.util.DisplayMetrics;
import android.os.Bundle;
import android.content.Context;
import android.media.AudioManager;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Locale;

public class ControlService extends AccessibilityService {
    static ControlService instance;
    private LabelOverlay labels;
    private AssistantCommands assistant;
    @Override protected void onServiceConnected() {
        try {
            android.util.Log.i("ControlVoz", "Conectando servicio de accesibilidad");
            instance = this;
            android.util.Log.i("ControlVoz", "Servicio de accesibilidad conectado; inicialización diferida");
        } catch (Throwable t) {
            android.util.Log.e("ControlVoz", "Crash en onServiceConnected", t);
        }
    }
    private LabelOverlay getLabels() {
        if (labels == null) {
            android.util.Log.i("ControlVoz", "Inicializando etiquetas");
            labels = new LabelOverlay(this);
            android.util.Log.i("ControlVoz", "Etiquetas inicializadas");
        }
        return labels;
    }
    private AssistantCommands getAssistant() {
        if (assistant == null) {
            android.util.Log.i("ControlVoz", "Inicializando asistente");
            assistant = new AssistantCommands(this);
            android.util.Log.i("ControlVoz", "Asistente inicializado");
        }
        return assistant;
    }
    @Override public void onDestroy() {
        android.util.Log.i("ControlVoz", "Destruyendo servicio de accesibilidad");
        if (labels != null) labels.clear();
        if (assistant != null) assistant.close();
        instance = null;
        super.onDestroy();
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { if (labels != null && event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) labels.onWindowChanged(event.getWindowId(), event.getPackageName()); }
    @Override public void onInterrupt() { }
    void runCommand(String command) {
        android.util.Log.i("ControlVoz", "Ejecutando comando en servicio");
        String key = MainActivity.normalize(command).replaceAll("[\\s.,!?¿¡;:]+$", "").trim(); boolean done = false;
        if (getAssistant().run(key)) return;
        if (TextEditing.matches(key)) {
            String result = TextEditing.run(this, getRootInActiveWindow(), key, command);
            Toast.makeText(this, result, Toast.LENGTH_LONG).show();
            if (result.equals("Edición realizada")) getAssistant().say(result);
            return;
        }
        if (tryAudioCommand(key)) return;
        if (key.equals("mostrar etiquetas") || key.equals("muestra etiquetas") || key.equals("mostra etiquetas") || key.equals("mostrar las etiquetas")) done = getLabels().show();
        else if (key.equals("ocultar etiquetas") || key.equals("oculta etiquetas") || key.equals("ocultar las etiquetas")) { if (labels != null) labels.clear(); done = true; }
        else if (key.equals("atras") || key.equals("volver") || key.equals("ir atras")) done = performGlobalAction(GLOBAL_ACTION_BACK);
        else if (key.equals("inicio") || key.equals("ir a inicio") || key.equals("ir al inicio") || key.equals("ir a la pagina principal") || key.equals("pagina principal")) done = performGlobalAction(GLOBAL_ACTION_HOME);
        else if (key.equals("aplicaciones recientes") || key.equals("recientes") || key.equals("mostrar aplicaciones recientes")) done = performGlobalAction(GLOBAL_ACTION_RECENTS);
        else if (key.equals("notificaciones") || key.equals("abrir notificaciones") || key.equals("mostrar notificaciones")) done = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
        else if (key.equals("bloquear pantalla") || key.equals("pantalla de bloqueo")) done = performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
        else if (key.equals("hacer captura") || key.equals("captura de pantalla")) done = performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT);
        else if (key.equals("menu de apagado")) done = performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
        else if (key.equals("ajustes rapidos") || key.equals("mostrar ajustes rapidos")) done = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS);
        else if (key.startsWith("escribir ") || key.startsWith("escribi ") || key.startsWith("escribe ")) done = writeText(getRootInActiveWindow(), command.substring(command.indexOf(' ') + 1));
        else if (key.matches("^(mantener pulsado|mantene pulsado|mantener presionado|mantene presionado) .+")) {
            String label = command.replaceFirst("(?iu)^(mantener|mantené|mantene) (pulsado|presionado) ", "");
            int result = clickLabel(getRootInActiveWindow(), label, AccessibilityNodeInfo.ACTION_LONG_CLICK);
            if (result == 2) { Toast.makeText(this, "Hay varios controles con esa etiqueta", Toast.LENGTH_LONG).show(); return; } done = result == 1;
        }
        else if (key.matches("^(tocar|toca|pulsa|pulsar|presionar|presiona|seleccionar|selecciona) .+")) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) android.util.Log.w("ControlVoz", "No hay ventana activa para seleccionar etiqueta");
            int result = clickLabel(root, command.substring(command.indexOf(' ') + 1), AccessibilityNodeInfo.ACTION_CLICK);
            if (result == 2) { Toast.makeText(this, "Hay varios controles con esa etiqueta; nombrá uno de forma más precisa", Toast.LENGTH_LONG).show(); return; }
            done = result == 1;
        }
        else if (key.matches("(deslizar|desliza|deslizarse|desliza el dedo) (hacia )?(izquierda|derecha|arriba|abajo)")) done = swipe(key);
        else if (key.equals("abajo") || key.equals("arriba") || key.matches("(desplazar|desplaza|desplazate|baja|sube) (hacia )?(abajo|arriba)")) done = scroll(getRootInActiveWindow(), key.contains("abajo") ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        android.util.Log.i("ControlVoz", "Resultado de la acción: " + done);
        Toast.makeText(this, done ? "Orden ejecutada" : "No pude ejecutar: " + command, Toast.LENGTH_LONG).show();
    }
    boolean tryAudioCommand(String command) {
        String result = audioCommand(MainActivity.normalize(command).replaceAll("[\\s.,!?¿¡;:]+$", "").trim());
        if (result == null) return false;
        Toast.makeText(this, result, Toast.LENGTH_LONG).show(); return true;
    }
    private String audioCommand(String key) {
        AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        int code = 0;
        if (key.matches("(pausa|pausar|pausa la musica|pausala|parar la musica|detener la musica|pausar musica|pausar la musica|pausar reproduccion|pausa la reproduccion|detener musica|pausar contenido multimedia)")) code = KeyEvent.KEYCODE_MEDIA_PAUSE;
        else if (key.matches("(reproducir|reproduce|reproduci|reanudar|reanuda|continuar|continua|reproducir musica|reproduce musica|reproducila|reproduce la musica|reanuda la musica|reanudar la musica|reproducir la musica|reanudar musica|reanudar reproduccion|reproducir contenido multimedia)")) code = KeyEvent.KEYCODE_MEDIA_PLAY;
        else if (key.matches("(siguiente|siguiente cancion|siguiente la cancion|la siguiente cancion|cambia la cancion|cambiar cancion|cancion siguiente|proxima cancion|pasar cancion|pasa la cancion|siguiente pista|siguiente tema)")) code = KeyEvent.KEYCODE_MEDIA_NEXT;
        else if (key.matches("(anterior|la cancion anterior|volver a la cancion anterior|cancion anterior|pista anterior|tema anterior|anterior cancion)")) code = KeyEvent.KEYCODE_MEDIA_PREVIOUS;
        if (code != 0) {
            return MediaControls.send(this, code);
        }
        int direction = 99;
        if (key.matches("(sube|subir|subi|aumenta|aumentar)( el)? volumen( de musica| multimedia)?") || key.equals("mas volumen")) direction = AudioManager.ADJUST_RAISE;
        else if (key.matches("(baja|bajar|bajame|bajale|disminuye|disminuir)( el)? volumen( de musica| multimedia)?") || key.equals("menos volumen")) direction = AudioManager.ADJUST_LOWER;
        else if (key.matches("(silenciar|silencia|silencia el volumen|silenciar volumen|silenciar musica|silencia la musica)")) direction = AudioManager.ADJUST_MUTE;
        else if (key.matches("(activar sonido|activar el sonido|activa el sonido|quitar silencio|quitar el silencio|desilenciar)")) direction = AudioManager.ADJUST_UNMUTE;
        if (direction == 99) return null;
        if (audio.isVolumeFixed()) return "El dispositivo no permite cambiar este volumen";
        try { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI); return "Volumen multimedia ajustado"; }
        catch (SecurityException e) { return "Android no permitió cambiar el volumen"; }
    }
    private boolean swipe(String key) {
        DisplayMetrics metrics = getResources().getDisplayMetrics(); float w = metrics.widthPixels, h = metrics.heightPixels; Path path = new Path();
        if (key.endsWith("izquierda")) { path.moveTo(w * .8f, h * .5f); path.lineTo(w * .2f, h * .5f); }
        else if (key.endsWith("derecha")) { path.moveTo(w * .2f, h * .5f); path.lineTo(w * .8f, h * .5f); }
        else if (key.endsWith("arriba")) { path.moveTo(w * .5f, h * .8f); path.lineTo(w * .5f, h * .2f); }
        else { path.moveTo(w * .5f, h * .2f); path.lineTo(w * .5f, h * .8f); }
        return dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path, 0, 350)).build(), null, null);
    }
    private boolean writeText(AccessibilityNodeInfo root, String text) {
        if (root == null) return false;
        AccessibilityNodeInfo target = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (target == null || !target.isEditable() || target.isPassword()) return false;
        // Algunos campos exponen su sugerencia en getText() mientras están vacíos.
        CharSequence existing = target.isShowingHintText() ? null : target.getText();
        String previous = existing == null ? "" : existing.toString();
        int start = target.getTextSelectionStart(), end = target.getTextSelectionEnd();
        if (start < 0 || end < 0 || start > previous.length() || end > previous.length()) { start = previous.length(); end = start; }
        int lo = Math.min(start, end), hi = Math.max(start, end); String updated = previous.substring(0, lo) + text + previous.substring(hi);
        Bundle args = new Bundle(); args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, updated);
        boolean done = target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        if (done) { Bundle selection = new Bundle(); selection.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, lo + text.length()); selection.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, lo + text.length()); target.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selection); }
        target.recycle(); root.recycle(); return done;
    }
    private boolean scroll(AccessibilityNodeInfo node, int action) {
        if (node == null) return false; if (node.isScrollable() && node.performAction(action)) return true;
        for (int i = 0; i < node.getChildCount(); i++) { AccessibilityNodeInfo child = node.getChild(i); if (child != null) { boolean done = scroll(child, action); child.recycle(); if (done) return true; } } return false;
    }
    private static final class Match { AccessibilityNodeInfo node; int score; Match(AccessibilityNodeInfo n, int s) { node = n; score = s; } }
    private static String labelKey(CharSequence value) {
        if (value == null) return "";
        return Normalizer.normalize(value.toString().toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replaceAll("[^\\p{L}\\p{N}]+", " ").trim().replaceAll("\\s+", " ");
    }
    private static int score(String spoken, CharSequence label) {
        String candidate = labelKey(label); if (candidate.isEmpty() || spoken.isEmpty()) return 0;
        if (candidate.equals(spoken)) return 3;
        if ((" " + candidate + " ").contains(" " + spoken + " ")) return 2;
        if (candidate.contains("search field") && (spoken.equals("buscar") || spoken.equals("busqueda") || spoken.equals("campo de busqueda") || spoken.equals("adonde vas") || spoken.equals("a donde vas") || spoken.equals("donde vas"))) return 1;
        return 0;
    }
    private int clickLabel(AccessibilityNodeInfo root, String label, int action) {
        if (root == null) return 0; String wanted = labelKey(label); ArrayList<Match> matches = new ArrayList<>();
        collectMatches(root, wanted, matches); root.recycle(); int best = 0;
        for (Match match : matches) best = Math.max(best, match.score);
        ArrayList<AccessibilityNodeInfo> choices = new ArrayList<>();
        for (Match match : matches) if (match.score == best && best > 0 && !choices.contains(match.node)) choices.add(match.node);
        int result = choices.size() > 1 ? 2 : choices.size() == 1 && choices.get(0).performAction(action) ? 1 : 0;
        android.util.Log.i("ControlVoz", "Resultado de selección por etiqueta: " + result + ", coincidencias: " + choices.size());
        for (Match match : matches) match.node.recycle(); return result;
    }
    private void collectMatches(AccessibilityNodeInfo node, String wanted, ArrayList<Match> matches) {
        if (!node.isVisibleToUser()) return;
        int value = Math.max(score(wanted, node.getText()), score(wanted, node.getContentDescription()));
        if (node.isClickable() || node.isLongClickable()) value = Math.max(value, score(wanted, LabelOverlay.labelForInteractive(node)));
        if (android.os.Build.VERSION.SDK_INT >= 26) value = Math.max(value, score(wanted, node.getHintText()));
        if (value > 0) {
            AccessibilityNodeInfo target = findTarget(node);
            if (target != null) matches.add(new Match(target, value));
        }
        for (int i = 0; i < node.getChildCount(); i++) { AccessibilityNodeInfo child = node.getChild(i); if (child != null) { collectMatches(child, wanted, matches); child.recycle(); } }
    }
    private AccessibilityNodeInfo findTarget(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo current = AccessibilityNodeInfo.obtain(node);
        while (current != null) {
            if ((current.isClickable() || current.isLongClickable()) && current.isEnabled() && current.isVisibleToUser()) return current;
            AccessibilityNodeInfo parent = current.getParent(); current.recycle(); current = parent;
        }
        return firstClickableDescendant(node);
    }
    private AccessibilityNodeInfo firstClickableDescendant(AccessibilityNodeInfo node) {
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i); if (child == null) continue;
            if ((child.isClickable() || child.isLongClickable()) && child.isEnabled() && child.isVisibleToUser()) return child;
            AccessibilityNodeInfo found = firstClickableDescendant(child); child.recycle(); if (found != null) return found;
        }
        return null;
    }
}
