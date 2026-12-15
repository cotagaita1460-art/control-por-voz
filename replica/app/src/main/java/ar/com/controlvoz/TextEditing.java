package ar.com.controlvoz;

import android.content.*;
import android.os.Bundle;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.regex.*;

final class TextEditing {
    private static String fieldValue(AccessibilityNodeInfo node) {
        CharSequence value = node.getText();
        if (value == null || node.isShowingHintText()) return "";
        String text = value.toString();
        int start = node.getTextSelectionStart();
        int end = node.getTextSelectionEnd();
        if (start > 0 || end > 0) return text;

        CharSequence hint = node.getHintText();
        if (hint == null) hint = node.getExtras().getCharSequence(
                "androidx.view.accessibility.AccessibilityNodeInfoCompat.HINT_TEXT_KEY");
        if (!android.text.TextUtils.isEmpty(hint)) {
            return android.text.TextUtils.equals(value, hint) ? "" : text;
        }

        // Algunos editores de chat publican el ejemplo como único texto sin informar el cursor.
        // Si hay una selección disponible o acciones de copia, respetamos el borrador.
        if (node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_COPY)
                || node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CUT)) return text;
        String label = MainActivity.normalize(text).replaceAll("[.…]+$", "").trim();
        if (label.matches("mensaje|escribe (un |tu )?mensaje|escribi (un |tu )?mensaje|message|type a message")) {
            return "";
        }
        return text;
    }

    static boolean insert(AccessibilityNodeInfo node, String insertion) {
        String value = fieldValue(node);
        int start = node.getTextSelectionStart();
        int end = node.getTextSelectionEnd();
        if (start < 0 || end < 0 || start > value.length() || end > value.length()) {
            start = end = value.length();
        }
        int lo = Math.min(start, end);
        int hi = Math.max(start, end);
        if (!setText(node, value.substring(0, lo) + insertion + value.substring(hi))) return false;
        int cursor = lo + insertion.length();
        select(node, cursor, cursor);
        return true;
    }

    static boolean matches(String key) {
        return key.matches("(copia|copiar|corta|cortar|pega|pegar|selecciona(r)? todo( el texto)?|eliminar todo|borrar todo|borra todo el texto|borra lo seleccionado|borra el texto seleccionado|pon el cursor al (principio|final)|ve al (principio|final) del texto|deselecciona( el texto)?|selecciona( el texto)? hasta el (principio|final)( del texto)?|borra (desde el principio|hasta el final)( del texto)?)")
                || key.matches("(avanza|retrocede) [0-9]+ palabras?")
                || key.matches("selecciona las [0-9]+ palabras (anteriores|siguientes)")
                || key.startsWith("pon el cursor antes de ") || key.startsWith("pon el cursor despues de ")
                || key.startsWith("inserta ") || key.startsWith("borra las ") || key.startsWith("reemplaza ") || key.startsWith("sustituye ");
    }
    static String run(Context context, AccessibilityNodeInfo root, String key, String raw) {
        if (root == null) return "No hay un campo editable enfocado";
        AccessibilityNodeInfo node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        root.recycle();
        if (node == null) return "No hay un campo editable enfocado";
        try {
            if (!node.isEditable() || node.isPassword()) return "El campo no permite esta edición o es una contraseña";
            String text = fieldValue(node);
            int start = node.getTextSelectionStart(), end = node.getTextSelectionEnd();
            if (text.isEmpty()) { start = 0; end = 0; }
            boolean hasSelection = start >= 0 && end >= 0 && start <= text.length() && end <= text.length();
            int lo = hasSelection ? Math.min(start, end) : 0, hi = hasSelection ? Math.max(start, end) : 0;
            boolean done;
            if (key.matches("selecciona(r)? todo( el texto)?")) done = select(node, 0, text.length());
            else if (key.matches("(pon el cursor al (principio|final)|ve al (principio|final) del texto)")) {
                int at = key.endsWith("final") ? text.length() : 0;
                if (key.endsWith("final del texto")) at = text.length();
                done = select(node, at, at);
            } else if (key.equals("eliminar todo") || key.equals("borrar todo") || key.equals("borra todo el texto")) done = setText(node, "");
            else if (key.startsWith("reemplaza ") || key.startsWith("sustituye ")) {
                Matcher match = Pattern.compile("(?iu)^(?:reemplaza|sustituye) (.+?) por (.*)$").matcher(raw.trim());
                if (!match.matches()) return "Usá reemplaza texto por texto nuevo";
                if (!text.contains(match.group(1))) return "No encontré ese texto; la sustitución distingue mayúsculas y acentos";
                done = setText(node, text.replace(match.group(1), match.group(2)));
            } else if (key.startsWith("inserta ")) {
                Matcher match = Pattern.compile("(?iu)^inserta (.+?) (delante|antes|detrás|detras|después|despues) de (.+)$").matcher(raw.trim());
                if (!match.matches()) return "Decí inserta texto antes o después de una frase";
                int at = uniqueIndex(text, match.group(3));
                if (at < 0) return at == -2 ? "Hay varias coincidencias; indicá una frase más precisa" : "No encontré esa frase";
                String where = MainActivity.normalize(match.group(2));
                if (where.equals("detras") || where.equals("despues")) at += match.group(3).length();
                String insertion = match.group(1);
                if (at > 0 && !Character.isWhitespace(text.charAt(at - 1)) && !Character.isWhitespace(insertion.charAt(0))) insertion = " " + insertion;
                if (at < text.length() && !Character.isWhitespace(text.charAt(at)) && !Character.isWhitespace(insertion.charAt(insertion.length() - 1))) insertion += " ";
                done = setText(node, text.substring(0, at) + insertion + text.substring(at));
                if (done) select(node, at + insertion.length(), at + insertion.length());
            } else if (key.startsWith("pon el cursor antes de ") || key.startsWith("pon el cursor despues de ")) {
                Matcher match = Pattern.compile("(?iu)^pon el cursor (antes|después|despues) de (.+)$").matcher(raw.trim());
                if (!match.matches()) return "Indicá una frase";
                int at = uniqueIndex(text, match.group(2));
                if (at < 0) return at == -2 ? "Hay varias coincidencias; indicá una frase más precisa" : "No encontré esa frase";
                if (!match.group(1).equalsIgnoreCase("antes")) at += match.group(2).length();
                done = select(node, at, at);
            } else if (key.startsWith("deselecciona") || key.startsWith("selecciona ") || key.startsWith("avanza ") || key.startsWith("retrocede ") || key.startsWith("borra desde el principio") || key.startsWith("borra hasta el final")) {
                if (!hasSelection) return "La aplicación no expone la selección del texto";
                if (key.startsWith("deselecciona")) done = select(node, end, end);
                else if (key.startsWith("borra desde el principio") || key.startsWith("borra hasta el final")) {
                    int from = key.startsWith("borra desde") ? 0 : lo, to = key.startsWith("borra desde") ? hi : text.length();
                    done = setText(node, text.substring(0, from) + text.substring(to)); if (done) select(node, from, from);
                } else if (key.startsWith("selecciona") && key.contains("hasta el principio")) done = select(node, 0, end);
                else if (key.startsWith("selecciona") && key.contains("hasta el final")) done = select(node, start, text.length());
                else {
                    Matcher countMatch = Pattern.compile("(?:selecciona las |avanza |retrocede )([0-9]+) palabras?(?: (anteriores|siguientes))?").matcher(key);
                    if (!countMatch.matches()) return "Indicá cuántas palabras";
                    int count; try { count = Integer.parseInt(countMatch.group(1)); } catch (NumberFormatException e) { return "Cantidad inválida"; }
                    if (count < 1 || count > 10000) return "Cantidad inválida";
                    boolean previous = key.startsWith("retrocede") || "anteriores".equals(countMatch.group(2));
                    int[] range = WordRange.find(text, lo, hi, count, previous);
                    if (key.startsWith("selecciona")) done = select(node, range[0], range[1]);
                    else { int at = previous ? range[0] : range[1]; done = select(node, at, at); }
                }
            } else if (key.equals("pega") || key.equals("pegar")) done = node.performAction(AccessibilityNodeInfo.ACTION_PASTE);
            else {
                if (!hasSelection) return "La aplicación no expone la selección del texto";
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
    private static int uniqueIndex(String text, String phrase) {
        int first = text.indexOf(phrase); if (first < 0) return -1;
        return text.indexOf(phrase, first + 1) < 0 ? first : -2;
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
