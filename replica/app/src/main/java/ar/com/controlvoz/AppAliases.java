package ar.com.controlvoz;
import android.content.Context;

final class AppAliases {
    private static final String PREFS = "aliases_apps";
    static String get(Context context, String spoken) {
        String key = MainActivity.normalize(spoken);
        String saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, null);
        if (saved != null) return saved;
        if (key.equals("weiss") || key.equals("weis") || key.equals("weiz") || key.equals("güéis") || key.equals("gueis")) return "com.waze";
        return null;
    }
    static void put(Context context, String spoken, String packageName) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(MainActivity.normalize(spoken), packageName).apply();
    }
}
