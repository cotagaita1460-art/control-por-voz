package ar.com.controlvoz;

import android.content.*;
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
    String mood = "Descansando";
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private TextView bubble;
    private final Runnable dismiss = () -> dismissBubble();
    private android.media.session.MediaSession.Token lastSession;
    private int lastPlayback;
    private void observePlayback() {
        if (!MediaControls.accessGranted(service)) return;
        android.media.session.MediaSessionManager manager = service.getSystemService(android.media.session.MediaSessionManager.class);
        try {
            android.media.session.MediaController player = MediaControls.choose(manager.getActiveSessions(new ComponentName(service, MediaSessionAccess.class)));
            if (player == null || player.getPlaybackState() == null) { lastSession = null; return; }
            int current = player.getPlaybackState().getState();
            if (player.getSessionToken().equals(lastSession) && current != lastPlayback) {
                if (current == android.media.session.PlaybackState.STATE_PAUSED) message("Música en pausa");
                if (current == android.media.session.PlaybackState.STATE_PLAYING) message("Reproduciendo música");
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
        if (c != null && c.pig != null) c.pig.message("Escuché «" + text + "»");
    }
    private final Runnable observe = new Runnable() {
        public void run() {
            if (face == null) return;
            observePlayback();
            boolean playing = service.getSystemService(android.media.AudioManager.class).isMusicActive();
            if (playing != face.music) { face.music = playing; face.invalidate(); }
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
    static class Face extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        String mood = "Descansando";
        boolean music;
        final android.graphics.drawable.Drawable portrait;
        Face(Context c) {
            super(c); portrait = c.getDrawable(R.drawable.companero);
            setContentDescription("Chanchito");
        }
        @Override protected void onDraw(Canvas c) {
            float phase = (android.os.SystemClock.uptimeMillis() % 60000) / 240f;
            boolean talking = mood.equals("Hablando");
            c.save();
            if (music) c.rotate((float)Math.sin(phase)*5,getWidth()/2f,getHeight()/2f);
            if (talking) c.scale(1f,1f+(float)Math.sin(phase*2)*.04f,getWidth()/2f,getHeight()/2f);
            if (mood.equals("Escuchando")) c.rotate(-6,getWidth()/2f,getHeight()/2f);
            portrait.setBounds(0,0,getWidth(),getHeight()); portrait.draw(c); c.restore();
            if (music || talking) postInvalidateDelayed(80);
        }
    }
    void update() {
        if (!prefs.getBoolean("visible",false)) { hide(); return; }
        int size = Math.round(prefs.getInt("size",64)*service.getResources().getDisplayMetrics().density);
        if (face == null) {
            face = new Face(service);
            frame = new WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
            frame.gravity = Gravity.TOP | Gravity.LEFT;
            frame.x = prefs.getInt("x",16); frame.y = prefs.getInt("y",180);
            face.setOnClickListener(v -> {
                if (ListeningService.instance != null) { message("Te escucho"); return; }
                if (service.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    message("Permití el micrófono en Control por voz"); return;
                }
                try { service.startForegroundService(new Intent(service, ListeningService.class)); message("Iniciando escucha"); }
                catch (RuntimeException e) { message("Iniciá la escucha desde Control por voz"); }
            });
            face.setOnTouchListener(new View.OnTouchListener() {
                float x,y; int left,top; boolean moved;
                public boolean onTouch(View v, MotionEvent e) {
                    switch(e.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN: x=e.getRawX(); y=e.getRawY(); left=frame.x; top=frame.y; moved=false; return true;
                        case MotionEvent.ACTION_MOVE:
                            int dx=Math.round(e.getRawX()-x), dy=Math.round(e.getRawY()-y);
                            if(Math.abs(dx)+Math.abs(dy)>ViewConfiguration.get(service).getScaledTouchSlop()) moved=true;
                            if(moved){frame.x=left+dx; frame.y=top+dy; clamp(); wm.updateViewLayout(face,frame);} return true;
                        case MotionEvent.ACTION_UP:
                            if(moved) prefs.edit().putInt("x",frame.x).putInt("y",frame.y).apply(); else v.performClick();
                            return true;
                        default: return true;
                    }
                }
            });
            clamp(); wm.addView(face,frame); handler.post(observe);
        }
        frame.width=size; frame.height=size; clamp();
        face.setAlpha(prefs.getInt("alpha",95)/100f);
        wm.updateViewLayout(face,frame); state(mood);
    }
    void clamp() {
        android.util.DisplayMetrics m=service.getResources().getDisplayMetrics();
        frame.x=Math.max(0,Math.min(frame.x,m.widthPixels-frame.width));
        frame.y=Math.max(0,Math.min(frame.y,m.heightPixels-frame.height));
    }
    void state(String s) {
        mood=s;
        if(face!=null){face.mood=s; face.setContentDescription("Chanchito. "+s+". Escuchar una orden"); face.invalidate();}
    }
    static void signal(String s) {
        ControlService c=ControlService.instance;
        if(c!=null && c.pig!=null) c.pig.state(s);
    }
    void hide(){handler.removeCallbacks(observe);handler.removeCallbacks(dismiss);dismissBubble();lastSession=null;if(face!=null){wm.removeView(face);face=null;}}
}
