package ar.com.controlvoz;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Handler;
import android.os.Looper;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Cliente del servidor API de Hermes Agent (endpoint compatible con OpenAI).
 * Se usa cuando Control por voz no reconoce una orden o cuando el usuario dice
 * «Hermes ...». Hermes responde con texto para decir y, opcionalmente, una lista
 * de órdenes de Control por voz que la app ejecuta en orden.
 */
final class HermesClient {
    static final String PREFS = "hermes";
    private static final int MAX_HISTORY = 12;
    private static final String SYSTEM =
        "Sos el cerebro de «Control por voz», una app Android que controla el teléfono del usuario. "
        + "Respondé SIEMPRE con un único objeto JSON, sin texto alrededor ni bloques de código: "
        + "{\"decir\": \"respuesta breve en español rioplatense para leer en voz alta\", \"ordenes\": [\"orden 1\", \"orden 2\"]}. "
        + "\"ordenes\" puede estar vacía. Cada orden debe ser una frase que la app ya entiende, por ejemplo: "
        + "abrir <app>, tocar <etiqueta visible>, mantener pulsado <etiqueta>, escribir <texto>, atrás, inicio, "
        + "desplazar abajo, desplazar arriba, deslizar izquierda, recientes, notificaciones, ajustes rápidos, "
        + "captura de pantalla, mostrar etiquetas, pausa, reproducir, siguiente canción, subir volumen, bajar volumen, "
        + "pon temporizador de N minutos, llama a <contacto>, que hora es. "
        + "Para tocar algo usá exactamente una de las etiquetas de la pantalla que te paso. "
        + "Usá tus herramientas (búsqueda web, memoria, etc.) para responder preguntas; el teléfono solo se controla con \"ordenes\". "
        + "No realices llamadas, envíes mensajes, compres, borres ni confirmes formularios. "
        + "Devolvé órdenes de ejecución solo para navegación, abrir apps, desplazamiento, volumen y controles multimedia.";

    interface Callback { void done(String say, List<String> orders, String error); }

    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final JSONArray history = new JSONArray();

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
    static boolean enabled(Context c) {
        SharedPreferences p = prefs(c);
        return p.getBoolean("activo", false) && !p.getString("url", "").isEmpty();
    }
    static void clearHistory() { synchronized (history) { while (history.length() > 0) history.remove(0); } }

    static boolean shareLabels(Context context) {
        return prefs(context).getBoolean("compartir_etiquetas", false);
    }

    static void ask(Context context, String text, String screen, Callback callback) {
        SharedPreferences p = prefs(context);
        String base = p.getString("url", "http://127.0.0.1:8642/v1").trim().replaceAll("/+$", "");
        String key = p.getString("clave", "").trim();
        String model = p.getString("modelo", "hermes-agent").trim();
        worker.execute(() -> {
            String say = null, error = null; List<String> orders = new ArrayList<>();
            HttpURLConnection http = null;
            try {
                JSONArray messages = new JSONArray();
                messages.put(new JSONObject().put("role", "system").put("content", SYSTEM));
                synchronized (history) { for (int i = 0; i < history.length(); i++) messages.put(history.get(i)); }
                String content = text + (screen == null || screen.isEmpty() ? "" : "\n\nControles visibles: " + screen);
                JSONObject user = new JSONObject().put("role", "user").put("content", content);
                messages.put(user);
                JSONObject body = new JSONObject().put("model", model.isEmpty() ? "hermes-agent" : model)
                    .put("messages", messages).put("stream", false);

                URL endpoint = new URL(base + (base.endsWith("/v1") ? "/chat/completions" : "/v1/chat/completions"));
                if (!"https".equalsIgnoreCase(endpoint.getProtocol())
                        && !("http".equalsIgnoreCase(endpoint.getProtocol()) && isLoopback(endpoint.getHost()))) {
                    throw new Exception("Para conexiones remotas configurá HTTPS");
                }
                http = (HttpURLConnection) endpoint.openConnection();
                http.setRequestMethod("POST");
                http.setConnectTimeout(10000);
                http.setReadTimeout(180000); // Hermes puede usar herramientas antes de contestar
                http.setDoOutput(true);
                http.setRequestProperty("Content-Type", "application/json");
                if (!key.isEmpty()) http.setRequestProperty("Authorization", "Bearer " + key);
                try (OutputStream out = http.getOutputStream()) { out.write(body.toString().getBytes(StandardCharsets.UTF_8)); }

                int code = http.getResponseCode();
                String raw = read(code >= 400 ? http.getErrorStream() : http.getInputStream());
                if (code == 401 || code == 403) throw new Exception("Clave de Hermes incorrecta");
                if (code >= 400) throw new Exception("Hermes respondió " + code);
                JSONObject choice = new JSONObject(raw).getJSONArray("choices").getJSONObject(0);
                String answer = choice.getJSONObject("message").optString("content", "").trim();

                JSONObject parsed = extractJson(answer);
                if (parsed != null) {
                    say = parsed.optString("decir", "");
                    JSONArray list = parsed.optJSONArray("ordenes");
                    if (list != null) for (int i = 0; i < list.length(); i++) {
                        String o = list.optString(i, "").trim(); if (!o.isEmpty()) orders.add(o);
                    }
                } else say = answer;

                synchronized (history) {
                    history.put(new JSONObject().put("role", "user").put("content", text));
                    history.put(new JSONObject().put("role", "assistant").put("content", answer));
                    while (history.length() > MAX_HISTORY) history.remove(0);
                }
            } catch (java.net.SocketTimeoutException e) { error = "Hermes tardó demasiado";
            } catch (java.io.IOException e) { error = "No pude conectar con Hermes";
                android.util.Log.w("ControlVoz", "Hermes sin conexión", e);
            } catch (Exception e) { error = e.getMessage() == null ? "Error con Hermes" : e.getMessage();
                android.util.Log.w("ControlVoz", "Hermes falló", e);
            } finally { if (http != null) http.disconnect(); }
            final String s = say, err = error;
            main.post(() -> callback.done(s, orders, err));
        });
    }

    /** Prueba rápida desde Configuración. */
    static void test(Context context, Callback callback) { ask(context, "Respondé solo con {\"decir\":\"Hermes conectado\",\"ordenes\":[]}", null, callback); }

    private static boolean isLoopback(String host) {
        return "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "::1".equals(host);
    }

    private static JSONObject extractJson(String text) {
        int start = text.indexOf('{'), end = text.lastIndexOf('}');
        if (start < 0 || end <= start) return null;
        try { return new JSONObject(text.substring(start, end + 1)); } catch (Exception e) { return null; }
    }
    private static String read(InputStream in) throws java.io.IOException {
        if (in == null) return "";
        try (InputStream s = in) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream(); byte[] b = new byte[8192]; int n;
            while ((n = s.read(b)) > 0) buf.write(b, 0, n);
            return buf.toString("UTF-8");
        }
    }

    /** Abre una app por nombre (las órdenes «abrir» se resuelven fuera de ControlService). */
    static boolean openApp(Context context, String name) {
        String wanted = MainActivity.normalize(name).replaceFirst("^(la aplicacion |aplicacion |la app |app )", "");
        PackageManager pm = context.getPackageManager();
        String alias = AppAliases.get(context, wanted);
        Intent launch = alias == null ? null : pm.getLaunchIntentForPackage(alias);
        if (launch == null) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            ResolveInfo partial = null;
            for (ResolveInfo item : pm.queryIntentActivities(query, 0)) {
                String label = MainActivity.normalize(item.loadLabel(pm).toString());
                if (label.equals(wanted)) { partial = item; break; }
                if (partial == null && !wanted.isEmpty() && label.contains(wanted)) partial = item;
            }
            if (partial != null) launch = pm.getLaunchIntentForPackage(partial.activityInfo.packageName);
        }
        if (launch == null) return false;
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        return true;
    }
}
