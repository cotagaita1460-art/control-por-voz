package ar.com.controlvoz;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.widget.Toast;
import java.util.*;
import java.util.regex.*;

final class AssistantCommands {
    static final String SHOW_HELP = "show_commands";
    private final Context context;
    private SpeechOutput speech;
    AssistantCommands(Context context) {
        this.context = context;
        try { speech = new SpeechOutput(context); }
        catch (Throwable t) {
            speech = null;
            android.util.Log.e("ControlVoz", "SpeechOutput init failed", t);
        }
    }
    void close() { if (speech != null) speech.close(); }
    void say(String text) { if (speech != null) speech.speak(text); }
    void cancelSpeech() { if (speech != null) speech.cancel(); }
    private void reply(String text) { if (speech == null) return; say(text); notifyResult(context, text, false); }
    static void notifyResult(Context context, String text, boolean alarm) {
        if (!alarm && ListeningService.instance != null) { ListeningService.instance.notifyStatus(text); return; }
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        String channel = alarm ? "temporizador" : "respuestas";
        manager.createNotificationChannel(new NotificationChannel(channel, alarm ? "Temporizador" : "Respuestas", alarm ? NotificationManager.IMPORTANCE_HIGH : NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(context, 41, new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.notify(alarm ? 40 : 41, new Notification.Builder(context, channel).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Control por voz").setContentText(text).setContentIntent(open).setAutoCancel(true).build());
    }
    boolean run(String key) {
        if (key.matches("que (hora es|hora tiene|hora tienes)")) {
            reply("Son las " + android.text.format.DateFormat.getTimeFormat(context).format(new Date()));
        } else if (key.equals("calcula") || key.startsWith("calcula ")) {
            try { reply("El resultado es " + java.math.BigDecimal.valueOf(Arithmetic.calculate(key.length() > 8 ? key.substring(8) : "")).stripTrailingZeros().toPlainString()); }
            catch (IllegalArgumentException e) { reply("No pude calcular eso"); }
        } else if (key.matches("(cancela|cancelar) (el )?temporizador")) {
            context.getSystemService(AlarmManager.class).cancel(TimerReceiver.pending(context));
            context.getSystemService(NotificationManager.class).cancel(40);
            reply("Temporizador cancelado");
        } else if (key.matches("(pon (un )?)?temporizador( de)? .*")) {
            Matcher match = Pattern.compile("(?:pon (?:un )?)?temporizador(?: de)? ([0-9]+) (minutos?|segundos?)").matcher(key);
            try {
                if (!match.matches()) throw new IllegalArgumentException();
                long millis = Math.multiplyExact(Long.parseLong(match.group(1)), match.group(2).startsWith("minuto") ? 60000L : 1000L);
                if (millis <= 0) throw new IllegalArgumentException();
                long at = Math.addExact(SystemClock.elapsedRealtime(), millis);
                // shortcut: inexacto, usar setExactAndAllowWhileIdle si el usuario lo nota
                context.getSystemService(AlarmManager.class).set(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, TimerReceiver.pending(context));
                reply("Temporizador iniciado");
            } catch (IllegalArgumentException | ArithmeticException e) { reply("Duración inválida"); }
        } else if (key.startsWith("llama a ") || key.startsWith("llamar a ")) {
            call(key.substring(key.indexOf(" a ") + 3).trim());
        } else if (key.equals("ayuda") || key.equals("mostrar todos los comandos") || key.equals("que puedo decir") || key.equals("que puedo hacer")) {
            context.startActivity(new Intent(context, MainActivity.class).putExtra(SHOW_HELP, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        } else return false;
        return true;
    }
    private void toast(String message) { Toast.makeText(context, message, Toast.LENGTH_LONG).show(); }
    private void call(String name) {
        String number = name.matches("\\+?[0-9][0-9 ]*") ? name.replace(" ", "") : null;
        if (number == null) {
            if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                toast("Sin permiso de contactos; elegí el número en el marcador"); dial(null, false); return;
            }
            Map<String, Set<String>> exact = new HashMap<>(), partial = new HashMap<>();
            try (Cursor cursor = context.getContentResolver().query(Phone.CONTENT_URI, new String[]{Phone.CONTACT_ID, Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
                if (cursor == null) { toast("No pude leer los contactos"); return; }
                while (cursor.moveToNext()) {
                    String label = cursor.getString(1), phone = cursor.getString(2);
                    if (label == null || phone == null || name.isEmpty()) continue;
                    String normalized = MainActivity.normalize(label);
                    Map<String, Set<String>> matches = normalized.equals(name) ? exact : normalized.contains(name) ? partial : null;
                    if (matches != null) matches.computeIfAbsent(cursor.getString(0), ignored -> new HashSet<>()).add(android.telephony.PhoneNumberUtils.normalizeNumber(phone));
                }
            } catch (SecurityException e) { toast("Sin permiso de contactos; abrí el marcador"); dial(null, false); return; }
            Map<String, Set<String>> found = exact.isEmpty() ? partial : exact;
            if (found.size() > 1) { toast("Hay varios contactos con ese nombre"); return; }
            if (found.isEmpty()) { toast("No encontré ese contacto"); return; }
            Set<String> numbers = found.values().iterator().next();
            if (numbers.size() != 1) { toast("Ese contacto tiene varios números; decí el número completo"); return; }
            number = numbers.iterator().next();
        }
        if (!number.matches("\\+?[0-9]+")) { toast("El contacto no tiene un número válido"); return; }
        boolean allowed = context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
        if (!allowed) toast("Sin permiso de llamadas; confirmá la llamada en el marcador");
        dial(number, allowed);
    }
    private void dial(String number, boolean direct) {
        Intent intent = new Intent(direct ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.fromParts("tel", number == null ? "" : number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { context.startActivity(intent); }
        catch (SecurityException e) { if (direct) { toast("Android no permitió llamar; abrí el marcador"); dial(number, false); } else toast("Android no permitió abrir el marcador"); }
        catch (ActivityNotFoundException e) { toast("No hay una aplicación de teléfono disponible"); }
    }
}
