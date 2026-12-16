package ar.com.controlvoz;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.os.Bundle;
import android.content.Context;
import android.media.AudioManager;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Locale;

public class ControlService extends AccessibilityService {
    static ControlService instance;
    Pig pig;
    private LabelOverlay labels;
    private GridOverlay grid;
    private AssistantCommands assistant;
    private final ArrayList<AccessibilityNodeInfo> pendingChoices = new ArrayList<>();
    private final ArrayList<Rect> pendingBounds = new ArrayList<>();
    private final ArrayList<String> pendingLabels = new ArrayList<>();
    private final Handler choiceHandler = new Handler(Looper.getMainLooper());
    private final Runnable expireChoices = () -> clearChoices();
    private int pendingAction;
    private int pendingWindow = -1;
    private boolean restoreLabels;
    private boolean fromHermes;
    private static final java.util.regex.Pattern HERMES_CALL = java.util.regex.Pattern.compile("^(?:oye |che |hola )?(?:hermes|preguntale a hermes|pregunta a hermes|preguntar a hermes)[, ]+(.+)$");
    @Override protected void onServiceConnected() {
        try {
            android.util.Log.i("ControlVoz", "Conectando servicio de accesibilidad");
            instance = this;
            pig = new Pig(this); pig.update();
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
        clearChoices(false);
        if (grid != null) grid.hide();
        if (labels != null) labels.clear();
        if (assistant != null) assistant.close();
        instance = null;
        if (pig != null) pig.hide();
        super.onDestroy();
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        int type = event.getEventType();
        if (labels != null && (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED || type == AccessibilityEvent.TYPE_VIEW_SCROLLED)) labels.onWindowChanged(event.getWindowId(), event.getPackageName(),
                type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && MainActivity.class.getName().contentEquals(event.getClassName() == null ? "" : event.getClassName()));
    }
    @Override public void onInterrupt() { }
    boolean hideLabelsIfRequested(String key) {
        if (LabelVoiceCommands.classify(key) != LabelVoiceCommands.Action.HIDE) return false;
        if (labels != null) labels.clear();
        clearChoices(false);
        android.util.Log.i("ControlVoz", "Orden local: ocultar etiquetas");
        Toast.makeText(this, "Etiquetas ocultas", Toast.LENGTH_SHORT).show();
        return true;
    }
    private boolean showLabelsIfRequested(String key) {
        if (LabelVoiceCommands.classify(key) != LabelVoiceCommands.Action.SHOW) return false;
        clearChoices(false);
        boolean shown = getLabels().show();
        android.util.Log.i("ControlVoz", "Orden local: mostrar etiquetas; visibles=" + shown);
        Toast.makeText(this, shown ? "Etiquetas visibles" : "No encontré controles para etiquetar", Toast.LENGTH_SHORT).show();
        return true;
    }
    void runCommand(String command) {
        android.util.Log.i("ControlVoz", "Ejecutando comando en servicio");
        String key = MainActivity.normalize(command).replaceAll("[\\s.,!?¿¡;:]+$", "").trim(); boolean done = false;
        if (hideLabelsIfRequested(key)) return;
        if (showLabelsIfRequested(key)) return;
        java.util.regex.Matcher hermesCall = HERMES_CALL.matcher(key);
        if (!fromHermes && hermesCall.matches()) {
            if (HermesClient.enabled(this)) askHermes(hermesCall.group(1));
            else Toast.makeText(this, "Configurá Hermes en Configuración", Toast.LENGTH_LONG).show();
            return;
        }
        if (!pendingChoices.isEmpty()) {
            if (key.equals("cancelar") || key.equals("cancelar seleccion")) { clearChoices(); Toast.makeText(this, "Selección cancelada", Toast.LENGTH_SHORT).show(); return; }
            int number = choiceNumber(key);
            if (number != 0) { selectChoice(number); return; }
        }
        if (handleGridCommand(key)) return;
        if (getAssistant().run(key)) return;
        if (TextEditing.matches(key)) {
            String result = TextEditing.run(this, getRootInActiveWindow(), key, command);
            Toast.makeText(this, result, Toast.LENGTH_LONG).show();
            if (result.equals("Edición realizada")) getAssistant().say(result);
            return;
        }
        if (tryAudioCommand(key)) return;
        if (key.equals("atras") || key.equals("volver") || key.equals("ir atras")) done = performGlobalAction(GLOBAL_ACTION_BACK);
        else if (key.equals("inicio") || key.equals("ir a inicio") || key.equals("ir al inicio") || key.equals("ir a la pagina principal") || key.equals("pagina principal")) done = performGlobalAction(GLOBAL_ACTION_HOME);
        else if (key.equals("aplicaciones recientes") || key.equals("recientes") || key.equals("mostrar aplicaciones recientes") || key.equals("ver las aplicaciones recientes")) done = performGlobalAction(GLOBAL_ACTION_RECENTS);
        else if (key.equals("notificaciones") || key.equals("abrir notificaciones") || key.equals("mostrar notificaciones") || key.equals("ver las notificaciones")) done = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
        else if (key.equals("bloquear pantalla") || key.equals("pantalla de bloqueo")) done = android.os.Build.VERSION.SDK_INT >= 28 && performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
        else if (key.equals("hacer captura") || key.equals("hacer una captura de pantalla") || key.equals("captura de pantalla")) done = android.os.Build.VERSION.SDK_INT >= 28 && performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT);
        else if (key.equals("menu de apagado") || key.equals("apaga el dispositivo") || key.equals("apagar dispositivo")) done = performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
        else if (key.equals("ajustes rapidos") || key.equals("mostrar ajustes rapidos")) done = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS);
        else if (key.startsWith("escribir ") || key.startsWith("escribi ") || key.startsWith("escribe ")) done = writeText(getRootInActiveWindow(), command.substring(command.indexOf(' ') + 1));
        else if (key.matches("(punto|coma|dos puntos|punto y coma|nueva linea|salto de linea|signo de interrogacion de apertura|signo de interrogacion de cierre|signo de exclamacion de apertura|signo de exclamacion de cierre)")) {
            String symbol = key.equals("punto") ? "." : key.equals("coma") ? "," : key.equals("dos puntos") ? ":" : key.equals("punto y coma") ? ";" : key.equals("nueva linea") || key.equals("salto de linea") ? "\n" : key.equals("signo de interrogacion de apertura") ? "¿" : key.equals("signo de interrogacion de cierre") ? "?" : key.equals("signo de exclamacion de apertura") ? "¡" : "!";
            done = writeText(getRootInActiveWindow(), symbol);
        }
        else if (key.matches("^(mantener pulsado|manten pulsado|mantene pulsado|mantener presionado|manten presionado|mantene presionado) .+")) {
            String label = command.replaceFirst("(?iu)^(mantener|mantén|manten|mantené|mantene) (pulsado|presionado) ", "");
            int result = clickLabel(getRootInActiveWindow(), label, AccessibilityNodeInfo.ACTION_LONG_CLICK);
            if (result == 2) return; done = result == 1;
        }
        else if (key.matches("^(tocar|toca|pulsa|pulsar|presionar|presiona|seleccionar|selecciona|haz clic en) .+")) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) android.util.Log.w("ControlVoz", "No hay ventana activa para seleccionar etiqueta");
            String label = key.startsWith("haz clic en ") ? command.substring("haz clic en ".length()) : command.substring(command.indexOf(' ') + 1);
            int result = clickLabel(root, label, AccessibilityNodeInfo.ACTION_CLICK);
            if (result == 2) return;
            done = result == 1;
        }
        else if (key.matches("(deslizar|desliza|deslizarse|desliza el dedo) (hacia )?(izquierda|derecha|arriba|abajo)")) done = swipe(key);
        else if (key.equals("abajo") || key.equals("arriba") || key.matches("(desplazar|desplaza|desplazate|baja|sube) (hacia )?(abajo|arriba)")) done = scroll(getRootInActiveWindow(), key.contains("abajo") ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        android.util.Log.i("ControlVoz", "Resultado de la acción: " + done);
        if (!done && !fromHermes && HermesClient.enabled(this)) { askHermes(command); return; }
        Toast.makeText(this, done ? "Orden ejecutada" : "No pude ejecutar: " + command, Toast.LENGTH_LONG).show();
    }
    // --- Hermes Agent ---
    private void askHermes(String text) {
        Pig.signal("Procesando");
        Toast.makeText(this, "Consultando a Hermes…", Toast.LENGTH_SHORT).show();
        String visibleControls = HermesClient.shareLabels(this) ? screenLabels() : "";
        HermesClient.ask(this, text, visibleControls, (say, orders, error) -> {
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
                getAssistant().say(error);
                return;
            }
            if (say != null && !say.isEmpty()) { getAssistant().say(say); AssistantCommands.notifyResult(this, say, false); }
            else Pig.signal(ListeningService.instance == null ? "Descansando" : "Escuchando");
            runHermesOrders(orders, 0);
        });
    }
    private void runHermesOrders(java.util.List<String> orders, int index) {
        if (index >= orders.size() || index >= 8) return;
        String order = orders.get(index);
        if (!isSafeHermesOrder(order)) {
            Toast.makeText(this, "Hermes propuso una acción que no está habilitada: " + order, Toast.LENGTH_LONG).show();
            runHermesOrders(orders, index + 1);
            return;
        }
        String key = MainActivity.normalize(order);
        if (requiresHermesConfirmation(key)) {
            android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                    .setTitle("Hermes quiere tocar la pantalla")
                    .setMessage(order)
                    .setNegativeButton("Cancelar", (d, w) -> runHermesOrders(orders, index + 1))
                    .setPositiveButton("Permitir", (d, w) -> {
                        executeHermesOrder(order, key);
                        choiceHandler.postDelayed(() -> runHermesOrders(orders, index + 1), 1500);
                    }).create();
            if (dialog.getWindow() != null) dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY);
            dialog.show();
            return;
        }
        android.util.Log.i("ControlVoz", "Orden de Hermes: " + order);
        executeHermesOrder(order, key);
        // Dar tiempo a que la pantalla cambie antes de la siguiente orden.
        choiceHandler.postDelayed(() -> runHermesOrders(orders, index + 1), 1500);
    }

    private void executeHermesOrder(String order, String key) {
        java.util.regex.Matcher open = java.util.regex.Pattern.compile("^(?:abrir|abre|abri|abrime) (.+)$").matcher(key);
        if (open.matches() && !key.equals("abrir notificaciones")) {
            if (!HermesClient.openApp(this, open.group(1))) Toast.makeText(this, "No encontré la aplicación: " + open.group(1), Toast.LENGTH_LONG).show();
        } else {
            fromHermes = true;
            try { runCommand(order); } finally { fromHermes = false; }
        }
    }

    private boolean requiresHermesConfirmation(String key) {
        return key.matches("(?:tocar|toca|pulsa|pulsar|presionar|presiona|seleccionar|selecciona|haz clic en) .+");
    }
    private boolean isSafeHermesOrder(String order) {
        String key = MainActivity.normalize(order).trim();
        return key.matches("(?:abrir|abre|abri|abrime) [\\p{L}\\p{N} ._-]+")
                || requiresHermesConfirmation(key)
                || key.matches("(?:atras|volver|ir atras|inicio|ir al inicio|recientes|notificaciones|ajustes rapidos|mostrar etiquetas|ocultar etiquetas|arriba|abajo|desplazar (?:arriba|abajo)|deslizar (?:hacia )?(?:izquierda|derecha|arriba|abajo)|pausa|pausar|reproducir|reanudar|siguiente cancion|cancion anterior|subir volumen|bajar volumen|silenciar|activar sonido)");
    }

    private String screenLabels() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "";
        java.util.LinkedHashSet<String> found = new java.util.LinkedHashSet<>();
        java.util.ArrayDeque<AccessibilityNodeInfo> queue = new java.util.ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty() && found.size() < 50) {
            AccessibilityNodeInfo node = queue.poll();
            if (node.isVisibleToUser() && !node.isPassword() && !node.isEditable()) {
                CharSequence label = node.getText() != null ? node.getText() : node.getContentDescription();
                if (label != null) { String t = label.toString().trim().replaceAll("\\s+", " "); if (!t.isEmpty() && t.length() <= 60) found.add(t); }
            }
            for (int i = 0; i < node.getChildCount(); i++) { AccessibilityNodeInfo child = node.getChild(i); if (child != null) queue.add(child); }
            node.recycle();
        }
        return String.join(" | ", found);
    }
    private boolean handleGridCommand(String key) {
        boolean show = key.matches("(mostrar|muestra|mostra|mostrame) (la )?cuadricula");
        boolean hide = key.matches("(ocultar|oculta|esconde|esconder) (la )?cuadricula");
        if (show) { if (grid == null) grid = new GridOverlay(this); boolean ok = grid.show(); Toast.makeText(this, ok ? "Cuadrícula activada" : "No pude mostrar la cuadrícula", Toast.LENGTH_LONG).show(); return true; }
        if (hide) { if (grid != null) grid.hide(); Toast.makeText(this, "Cuadrícula oculta", Toast.LENGTH_SHORT).show(); return true; }
        if (grid == null || !grid.isVisible()) return false;
        boolean ok; int number = choiceNumber(key);
        if (number != 0) ok = grid.zoom(number);
        else if (key.equals("mas cuadrados") || key.equals("menos cuadrados")) ok = grid.density(key.startsWith("mas"));
        else if (key.matches("(tocar|toca|haz clic en|pulsa|pulsar) (el )?.+")) {
            String value = key.replaceFirst("^(tocar|toca|haz clic en|pulsa|pulsar) (el )?", ""); number = choiceNumber(value);
            if (number == 0) return false; ok = grid.tap(number, false);
        } else if (key.matches("(mantener pulsado|manten pulsado|mantene pulsado|mantener presionado) (el )?.+")) {
            String value = key.replaceFirst("^(mantener pulsado|manten pulsado|mantene pulsado|mantener presionado) (el )?", ""); number = choiceNumber(value);
            if (number == 0) return false; ok = grid.tap(number, true);
        } else if (key.matches("desliza(r)? (hacia )?(arriba|abajo|izquierda|derecha)( desde (el )?(centro|[0-9]+))?")) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(arriba|abajo|izquierda|derecha)(?: desde (?:el )?(centro|[0-9]+))?$").matcher(key);
            if (!m.find()) return false; number = m.group(2) == null || m.group(2).equals("centro") ? 0 : Integer.parseInt(m.group(2)); ok = grid.swipe(m.group(1), number);
        } else if (key.matches("(ampliar|amplia|reducir|reduce)( (el )?[0-9]+)?( con los dedos)?")) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("[0-9]+").matcher(key); number = m.find() ? Integer.parseInt(m.group()) : 0;
            ok = grid.pinch(key.startsWith("ampl"), number);
        } else return false;
        Toast.makeText(this, ok ? "Orden ejecutada" : "Número o acción no disponible en la cuadrícula", Toast.LENGTH_SHORT).show(); return true;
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
        else if (key.matches("(silenciar|silencia|silencia el volumen|silenciar volumen|silenciar musica|silencia la musica|silenciar sonido|silenciar el sonido|silencia el sonido|poner silencio|poner en silencio|pon el volumen en silencio|mute|mutear)")) direction = AudioManager.ADJUST_MUTE;
        else if (key.matches("(activar sonido|activar el sonido|activa el sonido|quitar silencio|quitar el silencio|quita el modo silencio|desilenciar|desmutear|quitar mute|sacar mute|sacar el silencio|activar volumen)")) direction = AudioManager.ADJUST_UNMUTE;
        if (direction == 99) return null;
        if (audio.isVolumeFixed()) return "El dispositivo no permite cambiar este volumen";
        try { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI); return direction == AudioManager.ADJUST_MUTE ? "Sonido multimedia silenciado" : direction == AudioManager.ADJUST_UNMUTE ? "Sonido multimedia activado" : "Volumen multimedia ajustado"; }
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
        root.recycle();
        if (target == null) return false;
        try {
            if (!target.isEditable() || target.isPassword()) return false;
            if (android.os.Build.VERSION.SDK_INT >= 33 && insertThroughEditor(target, text)) return true;
            return TextEditing.insert(target, text);
        } finally {
            target.recycle();
        }
    }

    @android.annotation.TargetApi(33)
    private boolean insertThroughEditor(AccessibilityNodeInfo target, String text) {
        android.accessibilityservice.InputMethod editor = getInputMethod();
        if (editor == null || !editor.getCurrentInputStarted()) return false;
        android.view.inputmethod.EditorInfo info = editor.getCurrentInputEditorInfo();
        if (info == null || info.packageName == null || target.getPackageName() == null
                || !info.packageName.contentEquals(target.getPackageName())) return false;
        android.accessibilityservice.InputMethod.AccessibilityInputConnection connection =
                editor.getCurrentInputConnection();
        if (connection == null) return false;
        // El editor reemplaza la selección e ignora el texto de ejemplo al insertar.
        connection.commitText(text, 1, null);
        return true;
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
        clearChoices();
        if (root == null) return 0; String wanted = labelKey(label); ArrayList<Match> matches = new ArrayList<>();
        collectMatches(root, wanted, matches); root.recycle(); int best = 0;
        for (Match match : matches) best = Math.max(best, match.score);
        ArrayList<AccessibilityNodeInfo> choices = new ArrayList<>();
        for (Match match : matches) if (match.score == best && best > 0 && !choices.contains(match.node)) choices.add(match.node);
        int result = choices.size() > 1 ? beginChoices(choices, action) : choices.size() == 1 && choices.get(0).performAction(action) ? 1 : 0;
        android.util.Log.i("ControlVoz", "Resultado de selección por etiqueta: " + result + ", coincidencias: " + choices.size());
        for (Match match : matches) match.node.recycle(); return result;
    }
    private int beginChoices(ArrayList<AccessibilityNodeInfo> choices, int action) {
        if (choices.size() > 40) { Toast.makeText(this, "Hay demasiadas opciones; nombrá una con más detalle", Toast.LENGTH_LONG).show(); return 2; }
        restoreLabels = labels != null && labels.isShowingLabels();
        for (AccessibilityNodeInfo node : choices) {
            pendingChoices.add(AccessibilityNodeInfo.obtain(node));
            Rect bounds = new Rect(); node.getBoundsInScreen(bounds); pendingBounds.add(bounds);
            pendingLabels.add(labelKey(LabelOverlay.labelForInteractive(node)));
        }
        pendingAction = action; pendingWindow = choices.get(0).getWindowId();
        if (!getLabels().showChoices(pendingChoices)) { clearChoices(); Toast.makeText(this, "No pude mostrar las opciones", Toast.LENGTH_LONG).show(); return 2; }
        choiceHandler.postDelayed(expireChoices, 60000);
        String prompt = "Hay " + choices.size() + " opciones. Decí el número que querés";
        Toast.makeText(this, prompt, Toast.LENGTH_LONG).show(); getAssistant().say(prompt);
        return 2;
    }
    private void clearChoices() { clearChoices(true); }
    private void clearChoices(boolean restore) {
        choiceHandler.removeCallbacks(expireChoices);
        if (!pendingChoices.isEmpty() && assistant != null) assistant.cancelSpeech();
        if (!pendingChoices.isEmpty() && labels != null) labels.clear();
        for (AccessibilityNodeInfo node : pendingChoices) node.recycle();
        pendingChoices.clear(); pendingBounds.clear(); pendingLabels.clear(); pendingWindow = -1;
        boolean shouldRestore = restore && restoreLabels; restoreLabels = false;
        if (shouldRestore && labels != null) labels.show();
    }
    private static int choiceNumber(String key) {
        String value = key.replaceFirst("^(opcion|numero|la opcion|el numero|la|el) ", "");
        if (value.matches("[0-9]{1,3}")) { int n = Integer.parseInt(value); return n == 0 ? -1 : n; }
        String[] words = {"uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce", "trece", "catorce", "quince", "dieciseis", "diecisiete", "dieciocho", "diecinueve", "veinte", "veintiuno", "veintidos", "veintitres", "veinticuatro", "veinticinco", "veintiseis", "veintisiete", "veintiocho", "veintinueve", "treinta", "treinta y uno", "treinta y dos", "treinta y tres", "treinta y cuatro", "treinta y cinco", "treinta y seis", "treinta y siete", "treinta y ocho", "treinta y nueve", "cuarenta"};
        if (value.equals("una") || value.equals("un") || value.equals("primera") || value.equals("primero")) return 1;
        if (value.equals("segunda") || value.equals("segundo")) return 2;
        if (value.equals("tercera") || value.equals("tercero")) return 3;
        for (int i = 0; i < words.length; i++) if (value.equals(words[i])) return i + 1;
        return 0;
    }
    private void selectChoice(int number) {
        if (number < 1 || number > pendingChoices.size()) { Toast.makeText(this, "Decí un número entre 1 y " + pendingChoices.size(), Toast.LENGTH_LONG).show(); return; }
        int index = number - 1; AccessibilityNodeInfo root = getRootInActiveWindow();
        boolean sameWindow = root != null && root.getWindowId() == pendingWindow;
        if (root != null) root.recycle();
        AccessibilityNodeInfo node = pendingChoices.get(index); Rect bounds = new Rect();
        boolean valid = sameWindow && node.refresh() && node.isVisibleToUser() && node.isEnabled();
        if (valid) { node.getBoundsInScreen(bounds); valid = bounds.equals(pendingBounds.get(index)) && labelKey(LabelOverlay.labelForInteractive(node)).equals(pendingLabels.get(index)); }
        boolean done = valid && node.performAction(pendingAction);
        clearChoices();
        Toast.makeText(this, done ? "Orden ejecutada" : "Las opciones cambiaron; repetí la orden", Toast.LENGTH_LONG).show();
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
