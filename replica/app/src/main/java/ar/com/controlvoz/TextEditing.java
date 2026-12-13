package ar.com.controlvoz;

import android.content.*;
import android.os.Bundle;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.regex.*;

final class TextEditing {
    static boolean matches(String key) {
        return key.matches("(copia|copiar|corta|cortar|pega|pegar|selecciona(r)? todo( el texto)?|eliminar todo|borrar todo|borra lo seleccionado|pon el cursor al (principio|final))")
                || key.startsWith("borra las ") || key.startsWith("reemplaza ");
    }
    static String run(Context context, AccessibilityNodeInfo root, String key, String raw) {
        if (root == null) return "No hay un campo editable enfocado";
        AccessibilityNodeInfo node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        root.recycle();
        if (node == null) return "No hay un campo editable enfocado";
        try {
            if (!node.isEditable() || node.isPassword()) return "El campo no permite esta edición o es una contraseña";
            String text = node.getText() == null ? "" : node.getText().toString();
            boolean done;
            if (key.startsWith("selecciona")) done = select(node, 0, text.length());
            else if (key.startsWith("pon el cursor")) {
                int at = key.endsWith("final") ? text.length() : 0;
                done = select(node, at, at);
            } else if (key.equals("eliminar todo") || key.equals("borrar todo")) done = setText(node, "");
            else if (key.startsWith("reemplaza ")) {
                Matcher match = Pattern.compile("(?iu)^reemplaza (.+?) por (.*)$").matcher(raw.trim());
                if (!match.matches()) return "Usá reemplaza texto por texto nuevo";
                if (!text.contains(match.group(1))) return "No encontré ese texto; la sustitución distingue mayúsculas y acentos";
                done = setText(node, text.replace(match.group(1), match.group(2)));
            } else if (key.equals("pega") || key.equals("pegar")) done = node.performAction(AccessibilityNodeInfo.ACTION_PASTE);
            else {
                int start = node.getTextSelectionStart(), end = node.getTextSelectionEnd();
                if (start < 0 || end < 0 || start > text.length() || end > text.length()) return "La aplicación no expone la selección del texto";
                int lo = Math.min(start, end), hi = Math.max(start, end);
                if (key.startsWith("borra las ")) {
                    Matcher match = Pattern.compile("borra las ([0-9]+) palabras (anteriores|siguientes)").matcher(key);
                    if (!match.matches()) return "Indicá cuántas palabras anteriores o siguientes borrar";
                    int count;
                    try { count = Integer.parseInt(match.group(1)); } catch (NumberFormatException e) { return "Cantidad de palabras inválida"; }
                    if (count <= 0) return "Cantidad de palabras inválida";
                    int[] range = WordRange.find(text, lo, hi, count, match.group(2).equals("anteriores"));
                    lo = range[0]; hi = range[1];
                }
                if (lo == hi) return "No hay texto seleccionado para esa acción";
                ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
                boolean copy = key.startsWith("copi"), cut = key.startsWith("cort");
                if (copy) { clipboard.setPrimaryClip(ClipData.newPlainText("Texto", text.substring(lo, hi))); done = true; }
                else {
                    if (!node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_PASTE)) return "La aplicación no admite pegar para borrar la selección";
                    if (!select(node, lo, hi)) return "La aplicación no admite seleccionar ese rango";
                    ClipData previous = clipboard.getPrimaryClip();
                    ClipData restore = cut ? ClipData.newPlainText("Texto", text.substring(lo, hi)) : previous;
                    clipboard.setPrimaryClip(ClipData.newPlainText("Texto", ""));
                    try { done = node.performAction(AccessibilityNodeInfo.ACTION_PASTE); }
                    finally {
                        if (restore != null) clipboard.setPrimaryClip(restore);
                        else if (android.os.Build.VERSION.SDK_INT >= 28) clipboard.clearPrimaryClip();
                    }
                }
            }
            return done ? "Edición realizada" : "La aplicación no admite esta acción de edición";
        } catch (SecurityException e) { return "Android no permitió acceder al portapapeles"; }
        finally { node.recycle(); }
    }
    private static boolean select(AccessibilityNodeInfo node, int start, int end) {
        Bundle args = new Bundle();
        args.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, start);
        args.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, end);
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args);
    }
    private static boolean setText(AccessibilityNodeInfo node, String text) {
        Bundle args = new Bundle(); args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
    }
}
