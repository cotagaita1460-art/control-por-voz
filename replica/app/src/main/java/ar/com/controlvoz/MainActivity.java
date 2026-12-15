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
        setTheme(android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);
        assistant = new AssistantCommands(this);
        buildHome();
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
    private static final int INK = 0xff39142e, PINK = 0xfffce3eb, MINT = 0xff64e4d1, WHITE = 0xffffffff;
    private boolean resumed;
    private TextView access;
    private Button accessButton;
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value); view.setTextSize(size); view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD));
        return view;
    }
    private Button action(String label, int color, int background, Runnable run) {
        Button button = new Button(this);
        button.setAllCaps(false); button.setText(label); button.setTextSize(14);
        button.setTextColor(color); button.setMinWidth(0); button.setMinimumWidth(0);
        button.setPadding(dp(12),0,dp(12),0);
        button.setBackground(Pig.surface(background,dp(28)));
        button.setOnClickListener(v -> run.run());
        return button;
    }
    private void place(LinearLayout parent, android.view.View child, int width, int height, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width < 0 ? width : dp(width), height < 0 ? height : dp(height));
        params.topMargin=dp(gap); parent.addView(child,params);
    }
    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER); return row;
    }
    private void buildHome() {
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(PINK);
        getWindow().setStatusBarColor(PINK); getWindow().setNavigationBarColor(PINK);
        getWindow().getDecorView().setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        LinearLayout home = new LinearLayout(this); home.setOrientation(LinearLayout.VERTICAL);
        home.setGravity(android.view.Gravity.CENTER_HORIZONTAL); home.setFocusableInTouchMode(true);
        home.setPadding(dp(18),dp(12),dp(18),dp(16)); scroll.addView(home);
        LinearLayout header=row(); place(home,header,-1,-2,0);
        header.addView(text("Control por voz",23,INK,true),new LinearLayout.LayoutParams(0,-2,1));
        header.addView(action("Tutorial",INK,WHITE,()->tutorial(0)));
        Button settings=action("⚙",INK,WHITE,this::options); settings.setContentDescription("Ajustes"); place(header,settings,48,48,0);
        LinearLayout banner=row(); banner.setPadding(dp(14),dp(8),dp(8),dp(8)); banner.setBackground(Pig.surface(INK,dp(19))); place(home,banner,-1,-2,12);
        access=text("",15,WHITE,false); banner.addView(access,new LinearLayout.LayoutParams(0,-2,1));
        accessButton=action("Activar",INK,MINT,()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        banner.addView(accessButton);

        home.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,0,1));
        Pig.Face portrait=new Pig.Face(this); Pig.showDashboard(portrait);
        android.graphics.drawable.GradientDrawable circle=Pig.surface(WHITE,dp(200)); circle.setStroke(dp(3),MINT);
        portrait.setBackground(circle); portrait.setOnClickListener(v->configurePig()); portrait.setContentDescription("Personalizar chanchito");
        int diameter=Math.min(270,Math.min(getResources().getConfiguration().screenWidthDp-64,
                Math.max(140,getResources().getConfiguration().screenHeightDp-430)));
        place(home,portrait,diameter,diameter,22);
        place(home,text("¡Hola! ¿Qué hacemos?",23,INK,true),-2,-2,12);
        status=text("Tocá el micrófono y hablame",15,INK,false); status.setGravity(android.view.Gravity.CENTER); place(home,status,-1,-2,4);
        home.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,0,1));
        LinearLayout chips=row(); place(home,chips,-1,-2,14);
        chips.addView(action("Abrir WhatsApp",INK,WHITE,()->execute("Abrir WhatsApp")));
        android.view.View spacer=new android.view.View(this); chips.addView(spacer,dp(8),1);
        chips.addView(action("Pausar música",INK,WHITE,()->execute("pausa")));
        ImageButton mic=new ImageButton(this); mic.setImageResource(R.drawable.ic_mic_home);
        mic.setContentDescription("Hablar"); mic.setBackground(Pig.surface(0xffb62360,dp(50)));
        mic.setOnClickListener(v->listen()); mic.setElevation(dp(3)); place(home,mic,68,68,12);
        home.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,0,.5f));
        LinearLayout composer=row(); composer.setBackground(Pig.surface(WHITE,dp(30))); composer.setPadding(dp(14),dp(4),dp(4),dp(4)); place(home,composer,-1,-2,14);
        input=new EditText(this); input.setSingleLine(true); input.setTextSize(16); input.setBackgroundColor(0);
        input.setTextColor(INK); input.setHintTextColor(0xff705565); input.setHint("Escribir una orden");
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener((v,id,event)->{boolean enter=event!=null && event.getKeyCode()==android.view.KeyEvent.KEYCODE_ENTER;
            if(id!=android.view.inputmethod.EditorInfo.IME_ACTION_SEND && !enter)return false;
            if(enter && event.getAction()!=android.view.KeyEvent.ACTION_DOWN)return true;
             sendWritten();return true;});
        composer.addView(input,new LinearLayout.LayoutParams(0,-2,1));
        Button send=action("→",MINT,INK,this::sendWritten); send.setContentDescription("Ejecutar orden escrita"); place(composer,send,48,48,0);
        setContentView(scroll);
    }
    private void sendWritten() {
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);
        execute(input.getText().toString());
    }
    private void options() {
        String[] items={"Mi chanchito","Iniciar escucha continua","Detener escucha","Accesibilidad","Control de reproductores","Enseñar nombre de una aplicación","Aplicaciones disponibles","Tutorial"};
        new AlertDialog.Builder(this).setTitle("Ajustes").setItems(items,(dialog,i)->{
            switch(i) {
                case 0: configurePig(); break;
                case 1: startContinuous(); break;
                case 2: stopService(new Intent(this,ListeningService.class)); break;
                case 3: startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); break;
                case 4: new AlertDialog.Builder(this).setTitle(items[i]).setMessage("Activá el acceso a notificaciones de Control por voz para controlar el reproductor activo.").setNegativeButton("Cancelar",null).setPositiveButton("Abrir ajustes",(d,w)->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))).show(); break;
                case 5: teachAlias(); break;
                case 6: showApps(); break;
                case 7: tutorial(0); break;
            }
        }).show();
    }
    private void tutorial(int step) {
        String[] titles={"Activá el control","Dale una orden","Usá las etiquetas","Controlá la música","Personalizá tu chanchito"};
        String[] pages={"En Inicio tocá Activar. En los ajustes de accesibilidad de Android, elegí Control por voz y activá el servicio. Después volvé a la app.",
                "Tocá el micrófono y decí «abrir Calculadora». También podés escribir la orden y tocar la flecha. Para seguir dando órdenes sobre otras apps, elegí Iniciar escucha continua en Ajustes.",
                "Con otra app abierta, decí «mostrar etiquetas». Decí «tocar Buscar» para elegir ese control. Si aparecen varias opciones, decí su número. Para retirar los nombres de la pantalla, decí «ocultar etiquetas».",
                "Con música reproduciéndose, probá «pausa», «siguiente canción» o «subir volumen». Si hace falta, abrí Ajustes y elegí Control de reproductores.",
                "Tocá el chanchito de Inicio. Activá Flotar sobre otras apps y ajustá su tamaño y opacidad. Podés arrastrarlo a un costado y tocarlo para iniciar la escucha. Mantenelo presionado para abrir Control por voz."};
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(titles[step]+" · "+(step+1)+"/"+titles.length).setMessage(pages[step])
                .setNegativeButton("Cerrar",null).setPositiveButton(step==titles.length-1?"Listo":"Siguiente",(d,w)->{if(step+1<titles.length)tutorial(step+1);});
        if(step>0)dialog.setNeutralButton("Anterior",(d,w)->tutorial(step-1));
        dialog.show();
    }
    private void configurePig() {
        android.content.SharedPreferences prefs=getSharedPreferences("mascota",0);
        LinearLayout box=new LinearLayout(this); box.setPadding(32,20,32,20); box.setOrientation(LinearLayout.VERTICAL);
        Pig.Face preview=new Pig.Face(this); box.addView(preview,140,140);
        Spinner poses = new Spinner(this);
        String[] states=Pig.Face.POSES;
        poses.setContentDescription("Probar expresión");
        poses.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,states));
        poses.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(AdapterView<?> parent){}
            public void onItemSelected(AdapterView<?> parent,android.view.View item,int index,long id){
                preview.show(states[index]);
            }
        });
        box.addView(poses);
        Switch toggle=new Switch(this); toggle.setText("Flotar sobre otras apps"); toggle.setChecked(prefs.getBoolean("visible",false)); box.addView(toggle);
        toggle.setOnCheckedChangeListener((b,on)->{
            prefs.edit().putBoolean("visible",on).apply(); updatePig();
            if(on && ControlService.instance==null) Toast.makeText(this,"Activá Control por voz en Accesibilidad",Toast.LENGTH_LONG).show();
        });
        pigSlider(box,"Tamaño","size",48,240,64);
        pigSlider(box,"Opacidad","alpha",40,100,95);
        TextView hint=new TextView(this); hint.setText("Arrastrá el chanchito para moverlo. Tocá su cara para hablarle sin salir de la app que estás usando. Mantenelo presionado para abrir Control por voz."); box.addView(hint);
        Pig.dashboardVisible(false);
        new AlertDialog.Builder(this).setTitle("Mi chanchito").setView(box).setPositiveButton("Listo",null).setOnDismissListener(d->Pig.dashboardVisible(resumed)).show();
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
    @Override protected void onResume() {
        super.onResume();
        resumed=true;
        Pig.dashboardVisible(true);
        String enabled = Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        android.content.ComponentName component = new android.content.ComponentName(this, ControlService.class);
        boolean active = false;
        if (enabled != null) for (String id : enabled.split(":")) {
            if (component.equals(android.content.ComponentName.unflattenFromString(id))) { active=true; break; }
        }
        access.setText(active?"La accesibilidad está activa":"La accesibilidad está desactivada");
        accessButton.setText(active?"Ajustes":"Activar");
    }
    @Override protected void onPause() {
        resumed=false;
        Pig.dashboardVisible(false);
        super.onPause();
    }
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
        if (ControlService.instance != null && ControlService.instance.hideLabelsIfRequested(key)) return;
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
