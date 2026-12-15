package ar.com.controlvoz;

import android.content.*;
import androidx.lifecycle.*;
import app.rive.runtime.kotlin.RiveAnimationView;
import app.rive.runtime.kotlin.core.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;

import android.view.*;
import android.widget.*;

final class Pig {
    final ControlService service;
    final WindowManager wm;
    final SharedPreferences prefs;
    WindowManager.LayoutParams frame;
    Face face;
    private static java.lang.ref.WeakReference<Face> dashboard = new java.lang.ref.WeakReference<>(null);
    static void showDashboard(Face portrait) {
        dashboard = new java.lang.ref.WeakReference<>(portrait);
        ControlService control = ControlService.instance;
        if (control != null && control.pig != null) portrait.show(control.pig.displayMood());
    }
    private static boolean dashboardVisible;
    static void dashboardVisible(boolean visible) {
        dashboardVisible = visible;
        ControlService service = ControlService.instance;
        if (service != null && service.pig != null) service.pig.updateVisibility();
    }
    private void updateVisibility() {
        if (face != null) face.setVisibility(dashboardVisible ? View.GONE : View.VISIBLE);
    }
    private boolean music;
    private String displayMood() {
        return music && "Descansando".equals(mood) ? "Al ritmo" : mood;
    }
    String mood = "Descansando";
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private TextView bubble;
    private final Runnable dismiss = () -> dismissBubble();
    private android.media.session.MediaSession.Token lastSession;
    private int lastPlayback;
    private boolean wasPlaying = false;

    private void observePlayback() {
        if (!MediaControls.accessGranted(service)) return;
        android.media.session.MediaSessionManager manager = service.getSystemService(android.media.session.MediaSessionManager.class);
        try {
            android.media.session.MediaController player = MediaControls.choose(manager.getActiveSessions(new ComponentName(service, MediaSessionAccess.class)));
            if (player == null || player.getPlaybackState() == null) { lastSession = null; return; }
            int current = player.getPlaybackState().getState();
            if (player.getSessionToken().equals(lastSession) && current != lastPlayback) {
                if (current == android.media.session.PlaybackState.STATE_PAUSED) {
                    message("Música en pausa");
                    if (wasPlaying) setMood("Descansando");
                }
                if (current == android.media.session.PlaybackState.STATE_PLAYING) {
                    message("Reproduciendo música");
                    if (!wasPlaying) setMood("Bailando");
                }
                wasPlaying = current == android.media.session.PlaybackState.STATE_PLAYING;
            }
            lastSession = player.getSessionToken();
            lastPlayback = current;
        } catch (SecurityException ignored) { lastSession = null; }
    }

    void dismissBubble() {
        if (bubble != null) { wm.removeView(bubble); bubble = null; }
    }

    void message(String text) {
        if (face == null) return;
        handler.removeCallbacks(dismiss);
        dismissBubble();
        bubble = new TextView(service);
        bubble.setText(text); bubble.setTextColor(0xffedfffa); bubble.setTextSize(15);
        bubble.setMaxLines(2); bubble.setMaxWidth(Math.round(220 * service.getResources().getDisplayMetrics().density));
        bubble.setPadding(20,12,20,12); bubble.setBackground(surface(0xff203048,20));
        WindowManager.LayoutParams b = new WindowManager.LayoutParams();
        b.copyFrom(frame); b.width = -2; b.height = -2;
        b.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        b.y = frame.y > 90 ? frame.y - 85 : frame.y + frame.height;
        wm.addView(bubble,b); handler.postDelayed(dismiss,3200);
    }

    static void heard(String text) {
        ControlService c = ControlService.instance;
        if (c != null && c.pig != null) {
            c.pig.message("Escuché «" + text + "»");
            c.pig.setMood("Cantando");
        }
    }

    private final Runnable observe = new Runnable() {
        public void run() {
            if (face == null) return;
            observePlayback();
            boolean playing = service.getSystemService(android.media.AudioManager.class).isMusicActive();
            if (playing != music) { music = playing; setMood(mood); }
            handler.postDelayed(this, 2000);
        }
    };

    Pig(ControlService service) {
        this.service = service;
        wm = service.getSystemService(WindowManager.class);
        prefs = service.getSharedPreferences("mascota", 0);
    }

    static GradientDrawable surface(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    void setMood(String s) {
        mood = s;
        String selected = displayMood();
        if (face != null) {
            face.show(selected);
            face.setContentDescription("Chanchito. " + selected + ". Escuchar una orden");
        }
        Face portrait = dashboard.get();
        if (portrait != null) portrait.show(selected);
    }

    static void signal(String s) {
        ControlService c = ControlService.instance;
        if (c != null && c.pig != null) c.pig.setMood(s);
    }

    static final class Face extends FrameLayout implements LifecycleOwner {
        static final String[] POSES = {"Descansando", "Escuchando", "Procesando", "Hablando",
                "Cantando", "Bailando", "Al ritmo", "Saludar"};
        private static boolean initialized;
        private LifecycleRegistry lifecycle;
        private RiveAnimationView animation;
        private int pose;

        Face(Context context) {
            super(context);
            setContentDescription("Chanchito");
        }

        @Override public Lifecycle getLifecycle() { return lifecycle; }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (!initialized) {
                Rive.INSTANCE.init(getContext().getApplicationContext(), RendererType.Skia);
                initialized = true;
            }
            lifecycle = new LifecycleRegistry(this);
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE);
            ViewTreeLifecycleOwner.set(this, this);
            animation = new RiveAnimationView(getContext(), null);
            animation.setOpaque(false);
            animation.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            animation.setRiveResource(R.raw.chanchito, "Chanchito", null, "Companero",
                    true, Fit.CONTAIN, Alignment.CENTER, Loop.AUTO);
            addView(animation, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START);
            animation.setNumberState("Companero", "Estado", pose);
        }

        @Override protected void onDetachedFromWindow() {
            removeView(animation);
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY);
            animation = null;
            super.onDetachedFromWindow();
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent event) {
            return isClickable();
        }

        void show(String mood) {
            int index = java.util.Arrays.asList(POSES).indexOf(mood);
            if (index == 7) { greet(); return; }
            int next = Math.max(0, index);
            if (next == pose) return;
            pose = next;
            if (animation != null) animation.setNumberState("Companero", "Estado", pose);
        }

        void greet() {
            if (animation != null) animation.fireState("Companero", "Saludo");
        }
    }

    void update() {
        if (!prefs.getBoolean("visible",false)) { hide(); return; }
        int size = Math.round(prefs.getInt("size",64)*service.getResources().getDisplayMetrics().density);
        if (face == null) {
            face = new Face(service);
            frame = new WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,PixelFormat.TRANSLUCENT);
            frame.gravity = Gravity.TOP | Gravity.LEFT;
            frame.x = prefs.getInt("x",16); frame.y = prefs.getInt("y",180);
            face.setOnClickListener(v -> {
                face.greet();
                if (ListeningService.instance != null) { message("Te escucho"); return; }
                if (service.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    message("Permití el micrófono en Control por voz"); return;
                }
                try { service.startForegroundService(new Intent(service, ListeningService.class)); message("Iniciando escucha"); }
                catch (RuntimeException e) { message("Iniciá la escucha desde Control por voz"); }
            });
            face.setOnLongClickListener(v -> {
                Intent open = new Intent(service, MainActivity.class);
                open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                service.startActivity(open);
                return true;
            });
            face.setOnTouchListener(new View.OnTouchListener() {
                float x, y;
                int left, top;
                boolean moved, handled;
                final View target = face;
                final Runnable longPress = () -> {
                    if (target == face && target.isShown()) handled = target.performLongClick();
                };

                @Override public boolean onTouch(View v, MotionEvent event) {
                    switch (event.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            x = event.getRawX(); y = event.getRawY();
                            left = frame.x; top = frame.y;
                            moved = false; handled = false;
                            v.postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                            break;
                        case MotionEvent.ACTION_MOVE:
                            if (handled) break;
                            int dx = Math.round(event.getRawX() - x);
                            int dy = Math.round(event.getRawY() - y);
                            if (!moved && Math.abs(dx) + Math.abs(dy) > ViewConfiguration.get(service).getScaledTouchSlop()) {
                                moved = true;
                                v.removeCallbacks(longPress);
                            }
                            if (moved) {
                                frame.x = left + dx; frame.y = top + dy;
                                clamp(); wm.updateViewLayout(v, frame);
                            }
                            break;
                        case MotionEvent.ACTION_UP:
                            v.removeCallbacks(longPress);
                            if (moved) prefs.edit().putInt("x", frame.x).putInt("y", frame.y).apply();
                            else if (!handled) v.performClick();
                            break;
                        case MotionEvent.ACTION_POINTER_DOWN:
                        case MotionEvent.ACTION_CANCEL:
                            v.removeCallbacks(longPress);
                            handled = true;
                            break;
                    }
                    return true;
                }
            });
            clamp(); wm.addView(face,frame); handler.post(observe);
        }
        frame.width=size; frame.height=size; clamp();
        face.setAlpha(prefs.getInt("alpha",95)/100f);
        wm.updateViewLayout(face,frame); updateVisibility(); setMood(mood);
    }

    void clamp() {
        android.util.DisplayMetrics m=service.getResources().getDisplayMetrics();
        frame.x=Math.max(0,Math.min(frame.x,m.widthPixels-frame.width));
        frame.y=Math.max(0,Math.min(frame.y,m.heightPixels-frame.height));
    }

    void hide(){
        handler.removeCallbacks(observe);
        handler.removeCallbacks(dismiss);
        dismissBubble();
        lastSession=null;
        if(face!=null){ wm.removeView(face); face=null; }
    }

}
