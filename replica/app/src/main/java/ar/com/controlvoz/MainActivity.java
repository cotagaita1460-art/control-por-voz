package ar.com.controlvoz;

import android.app.Activity;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView status;
    private EditText input;
    private AssistantCommands assistant;
    @Override public void onCreate(Bundle state) {
        setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(state);
        assistant = new AssistantCommands(this);
        ScrollView scroll = new ScrollView(this);
        LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); layout.setPadding(32, 32, 32, 32); scroll.addView(layout);
        TextView title = new TextView(this); title.setText("Control por voz"); title.setTextSize(26); layout.addView(title);
        scroll.setBackgroundColor(0xff101625);
        getWindow().setStatusBarColor(0xff101625);
        title.setTextColor(0xfff5f2ff);
        Button companion = new Button(this); companion.setText("Mi chanchito · Personalizar");
        companion.setOnClickListener(v -> configurePig()); layout.addView(companion);
        Button settings = new Button(this); settings.setText("Ajustes de accesibilidad"); settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))); layout.addView(settings);
        Button mediaAccess = new Button(this); mediaAccess.setText("Activar control de reproductores"); mediaAccess.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Control de reproductores")
            .setMessage("Para identificar el reproductor activo, Android requiere acceso a notificaciones. La app solo usa este acceso para controlar sesiones multimedia; no guarda notificaciones. Activá Control por voz: reproductores en la siguiente pantalla.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Abrir ajustes", (dialog, which) -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))).show()); layout.addView(mediaAccess);
        Button continuous = new Button(this); continuous.setText("Iniciar escucha continua"); continuous.setOnClickListener(v -> startContinuous()); layout.addView(continuous);
        Button stop = new Button(this); stop.setText("Detener escucha"); stop.setOnClickListener(v -> stopService(new Intent(this, ListeningService.class))); layout.addView(stop);
        Button speak = new Button(this); speak.setText("Hablar"); speak.setOnClickListener(v -> listen()); layout.addView(speak);
        input = new EditText(this); input.setSingleLine(true); input.setHint("Escribir una orden"); layout.addView(input);
        Button run = new Button(this); run.setText("Ejecutar orden escrita"); run.setOnClickListener(v -> { String command = input.getText().toString(); ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0); execute(command); }); layout.addView(run);
        Button alias = new Button(this); alias.setText("Enseñar nombre de una aplicación"); alias.setOnClickListener(v -> teachAlias()); layout.addView(alias);
        Button list = new Button(this); list.setText("Ver aplicaciones disponibles"); list.setOnClickListener(v -> showApps()); layout.addView(list);
        layout.removeView(continuous); layout.addView(continuous,1);
        for(int i=0;i<layout.getChildCount();i++){
            if(layout.getChildAt(i) instanceof Button){
                Button b=(Button)layout.getChildAt(i);
                b.setAllCaps(false); b.setGravity(android.view.Gravity.CENTER_VERTICAL|android.view.Gravity.START);
                b.setPadding(28,12,28,12); b.setTextColor(b==continuous ? 0xff10232b : 0xfff1f4ff);
                b.setBackground(Pig.surface(b==continuous ? 0xff53dfc6 : 0xff202b42,22));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.topMargin=10; b.setLayoutParams(lp);
            }
        }
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(android.view.Gravity.CENTER_VERTICAL);
        card.setPadding(24,24,24,24);
        card.setBackground(Pig.surface(0xff242e49,28));
        Pig.Face portrait = new Pig.Face(this);
        int portraitSize = Math.round(70 * getResources().getDisplayMetrics().density);
        card.addView(portrait, portraitSize, portraitSize);
        LinearLayout caption = new LinearLayout(this);
        caption.setPadding(24,0,0,0); caption.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this); name.setText("Mi compañero"); name.setTextSize(22);
        caption.addView(name);
        status = new TextView(this); status.setTextColor(0xffb9e9e3); status.setTextSize(15);
        caption.addView(status); card.addView(caption);
        layout.addView(card,1);
         setContentView(scroll);
        showCommandHelp(getIntent());
        if (!getPreferences(MODE_PRIVATE).getBoolean("call_permissions_requested", false)) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("call_permissions_requested", true).apply();
            ArrayList<String> needed = new ArrayList<>();
            for (String permission : new String[]{Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS})
                if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) needed.add(permission);
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) needed.add(Manifest.permission.POST_NOTIFICATIONS);
            if (!needed.isEmpty()) requestPermissions(needed.toArray(new String[0]), 6);
        }
    }
    private void configurePig() {
        android.content.SharedPreferences prefs=getSharedPreferences("mascota",0);
        LinearLayout box=new LinearLayout(this); box.setPadding(32,20,32,20); box.setOrientation(LinearLayout.VERTICAL);
        Pig.Face preview=new Pig.Face(this); box.addView(preview,140,140);
        Spinner poses = new Spinner(this);
        String[] states={"Descansando","Escuchando","Procesando","Hablando","Con música","Saludar"};
        poses.setContentDescription("Probar expresión");
        poses.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,states));
        poses.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(AdapterView<?> parent){}
            public void onItemSelected(AdapterView<?> parent,android.view.View item,int index,long id){
                preview.mood=states[index]; preview.music=index==4;
                if(index==5) preview.greet(); preview.invalidate();
            }
        });
        box.addView(poses);
        Switch toggle=new Switch(this); toggle.setText("Flotar sobre otras apps"); toggle.setChecked(prefs.getBoolean("visible",false)); box.addView(toggle);
        toggle.setOnCheckedChangeListener((b,on)->{
            prefs.edit().putBoolean("visible",on).apply(); updatePig();
            if(on && ControlService.instance==null) Toast.makeText(this,"Activá Control por voz en Accesibilidad",Toast.LENGTH_LONG).show();
        });
        pigSlider(box,"Tamaño","size",48,100,64);
        pigSlider(box,"Opacidad","alpha",40,100,95);
        TextView hint=new TextView(this); hint.setText("Arrastrá el chanchito para moverlo. Tocá su cara para hablarle sin salir de la app que estás usando."); box.addView(hint);
        new AlertDialog.Builder(this).setTitle("Mi chanchito").setView(box).setPositiveButton("Listo",null).show();
    }
    private void updatePig() {
        ControlService c=ControlService.instance;
        if(c!=null && c.pig!=null)c.pig.update();
    }
    private void pigSlider(LinearLayout box,String name,String key,int min,int max,int initial) {
        android.content.SharedPreferences prefs=getSharedPreferences("mascota",0);
        TextView label=new TextView(this); box.addView(label);
        SeekBar bar=new SeekBar(this); bar.setContentDescription(name); box.addView(bar); bar.setMax(max-min);
        int value=prefs.getInt(key,initial); bar.setProgress(value-min); label.setText(name+" · "+value);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int n,boolean user){if(user){label.setText(name+" · "+(n+min));prefs.edit().putInt(key,n+min).apply();updatePig();}}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
    }
    @Override protected void onDestroy() { assistant.close(); super.onDestroy(); }
    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); setIntent(intent); showCommandHelp(intent); }
    private void showCommandHelp(Intent intent) {
        if (!intent.getBooleanExtra(AssistantCommands.SHOW_HELP, false)) return;
        intent.removeExtra(AssistantCommands.SHOW_HELP);
        new AlertDialog.Builder(this).setTitle("Qué podés decir").setMessage(
                "Abrir\nAbrir Calculadora; abrir una app por su nombre o alias.\n\n"
                + "Navegación\nAtrás; inicio; recientes; notificaciones; ajustes rápidos; bloquear pantalla; captura de pantalla; menú de apagado; tocar Buscar; mantener pulsado Buscar; mostrar etiquetas; ocultar etiquetas.\n\n"
                + "Desplazamiento\nArriba; abajo; deslizar hacia izquierda, derecha, arriba o abajo.\n\n"
                + "Cuadrícula opcional\nMostrar cuadrícula; decir un número para ampliar esa zona; tocar 5; mantener pulsado 5; más cuadrados; menos cuadrados; ocultar cuadrícula.\n\n"
                + "Volumen\nSubir volumen; bajar volumen; silenciar; activar sonido; pausa; reproducir; siguiente canción; canción anterior.\n\n"
                + "Dictado y edición\nEscribir hola; punto; coma; nueva línea; selecciona todo el texto; copia; corta; pega; avanza 2 palabras; selecciona las 2 palabras anteriores; pon el cursor antes de una frase; inserta texto antes de una frase; borra hasta el final; sustituye hola por buen día. Buscar frases distingue mayúsculas y acentos.\n\n"
                + "Llamadas\nLlama a un nombre de contacto o a un número. Con permiso llama directamente; sin permiso abre el marcador.\n\n"
                + "Asistente\nQué hora es; pon un temporizador de 5 minutos o 30 segundos; cancela el temporizador; calcula 2*(3+4). % calcula el resto.\n\n"
                + "Ayuda\nQué puedo decir; qué puedo hacer; detener escucha (durante escucha continua).")
                .setPositiveButton("Cerrar", null).show();
    }
    @Override protected void onResume() { super.onResume(); status.setText(ControlService.instance == null ? "Servicio de accesibilidad desactivado." : "Servicio de accesibilidad activo."); }
    private void startContinuous() {
        ArrayList<String> needed = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) needed.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) needed.add(Manifest.permission.POST_NOTIFICATIONS);
        
        if (!needed.isEmpty()) { requestPermissions(needed.toArray(new String[0]), 5); return; }
        if (ControlService.instance == null) { status.setText("Activá primero el servicio de accesibilidad."); return; }
        try { startForegroundService(new Intent(this, ListeningService.class)); status.setText("Iniciando escucha continua."); }
        catch (Exception e) { status.setText("No se pudo iniciar la escucha: " + e.getClass().getSimpleName()); }
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == 5) { if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED && (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) startContinuous(); else status.setText("Permití el micrófono y las notificaciones para usar la escucha continua."); }
    }
    private void listen() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH); intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-AR"); intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Decí una orden");
        try { startActivityForResult(intent, 1); } catch (Exception e) { status.setText("No hay un reconocedor de voz disponible."); }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 1 || result != RESULT_OK || data == null) return;
        ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS); if (matches == null || matches.isEmpty()) return;
        execute(matches.get(0));
    }
    static String normalize(String text) { return Normalizer.normalize(text.toLowerCase(Locale.ROOT).trim(), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replaceAll("\\s+", " "); }
    private void execute(String raw) {
        String command = raw.trim().replaceAll("[\\s.,!?¿¡;:]+$", ""); String key = normalize(command); if (key.isEmpty()) return; status.setText("Orden: " + command);
        if (assistant.run(key)) return;
        String[] prefixes = {"abrir ", "abre ", "abri ", "abrime "};
        for (String prefix : prefixes) if (key.startsWith(prefix) && !key.equals("abrir notificaciones")) { openApp(command.substring(prefix.length()).replaceFirst("(?i)^(la aplicaci[oó]n |aplicaci[oó]n |la app |app )", "")); return; }
        if (ControlService.instance == null) { status.setText("Activá primero el servicio de accesibilidad."); return; }
        if (ControlService.instance.tryAudioCommand(command)) return;
        moveTaskToBack(true);
        Handler handler = new Handler(Looper.getMainLooper());
        final long deadline = android.os.SystemClock.uptimeMillis() + 7000;
        Runnable task = new Runnable() {
            @Override public void run() {
                if (ControlService.instance != null) { ControlService.instance.runCommand(command); return; }
                if (android.os.SystemClock.uptimeMillis() < deadline) handler.postDelayed(this, 300);
                else Toast.makeText(getApplicationContext(), "El servicio de accesibilidad no está disponible", Toast.LENGTH_LONG).show();
            }
        };
        handler.postDelayed(task, 1500);
    }
    private ArrayList<ResolveInfo> apps() {
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        ArrayList<ResolveInfo> apps = new ArrayList<>(getPackageManager().queryIntentActivities(query, 0));
        Collections.sort(apps, Comparator.comparing(a -> normalize(a.loadLabel(getPackageManager()).toString()))); return apps;
    }
    private void launch(ResolveInfo item) { Intent launch = getPackageManager().getLaunchIntentForPackage(item.activityInfo.packageName); if (launch != null) startActivity(launch); else status.setText("No pude abrir esa aplicación."); }
    private void teachAlias() {
        EditText spoken = new EditText(this); spoken.setSingleLine(true); spoken.setHint("Ejemplo: weiss");
        new AlertDialog.Builder(this).setTitle("¿Qué nombre reconoce el teléfono?").setView(spoken).setNegativeButton("Cancelar", null).setPositiveButton("Elegir aplicación", (dialog, which) -> {
            String name = spoken.getText().toString().trim(); if (name.isEmpty()) { status.setText("Escribí el nombre reconocido."); return; }
            ArrayList<ResolveInfo> choices = apps(); String[] labels = new String[choices.size()];
            for (int i = 0; i < choices.size(); i++) labels[i] = choices.get(i).loadLabel(getPackageManager()).toString();
            new AlertDialog.Builder(this).setTitle("Elegí la aplicación").setItems(labels, (d, index) -> {
                ResolveInfo item = choices.get(index); AppAliases.put(this, name, item.activityInfo.packageName);
                status.setText("Guardado: " + name + " → " + labels[index]);
            }).setNegativeButton("Cancelar", null).show();
        }).show();
    }
    private void openApp(String name) {
        String aliasPackage = AppAliases.get(this, name);
        if (aliasPackage != null) { Intent launch = getPackageManager().getLaunchIntentForPackage(aliasPackage); if (launch != null) { startActivity(launch); return; } }
        String wanted = normalize(name); ArrayList<ResolveInfo> exact = new ArrayList<>(), partial = new ArrayList<>();
        for (ResolveInfo item : apps()) { String label = normalize(item.loadLabel(getPackageManager()).toString()); if (label.equals(wanted)) exact.add(item); else if (!wanted.isEmpty() && label.contains(wanted)) partial.add(item); }
        ArrayList<ResolveInfo> found = exact.isEmpty() ? partial : exact;
        if (found.isEmpty()) { status.setText("No encontré la aplicación: " + name); return; }
        if (found.size() == 1) { launch(found.get(0)); return; }
        chooseApps(found, "Elegí una aplicación");
    }
    private void showApps() { chooseApps(apps(), "Aplicaciones disponibles"); }
    private void chooseApps(ArrayList<ResolveInfo> apps, String title) {
        String[] names = new String[apps.size()]; for (int i = 0; i < apps.size(); i++) names[i] = apps.get(i).loadLabel(getPackageManager()).toString();
        new AlertDialog.Builder(this).setTitle(title).setItems(names, (dialog, which) -> launch(apps.get(which))).setNegativeButton("Cancelar", null).show();
    }
}
