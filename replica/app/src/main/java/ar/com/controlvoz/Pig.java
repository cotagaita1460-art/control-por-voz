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
        private static final int N = 36;
        private final float[] vertices = new float[2*(N+1)*(N+1)];
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Bitmap portrait;
        private final long born = android.os.SystemClock.uptimeMillis();
        String mood = "Descansando";
        boolean music;
        long greeted;
        Face(Context c) {
            super(c);
            portrait = ((android.graphics.drawable.BitmapDrawable)c.getDrawable(R.drawable.companero)).getBitmap();
            setContentDescription("Chanchito");
        }
        // Compact smooth region of influence, in normalized portrait coordinates.
        private static float weight(float distance, float radius) {
            float u = Math.max(0, 1-Math.abs(distance)/radius);
            return u*u*(3-2*u);
        }
        private static float sin(double angle) { return (float)Math.sin(angle); }
        void greet() { greeted=android.os.SystemClock.uptimeMillis(); invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            long now=android.os.SystemClock.uptimeMillis();
            float t=(now-born)/1000f;
            boolean animate=android.animation.ValueAnimator.areAnimatorsEnabled();
            boolean speaking=mood.equals("Hablando");
            boolean thinking=mood.equals("Procesando");
            boolean listening=mood.equals("Escuchando");
            float blink=animate ? weight((t%4.7f)-3.6f,.17f) : 0;
            float mouth=speaking ? .5f+.5f*sin(t*17+sin(t*8)) : .76f;
            float breathe=animate ? sin(t*2.1) : 0;
            float greet=animate && now-greeted<950 ? sin((now-greeted)*.015f)*(1-(now-greeted)/950f) : 0;
            float tilt=listening ? -6 : thinking ? 7 : 0;
            if (music && animate) tilt+=sin(t*5)*5;
            int idx=0;
            for(int row=0;row<=N;row++) for(int col=0;col<=N;col++) {
                float x=(float)col/N,y=(float)row/N;
                float dx=0,dy=0;
                float eyeX=x<.5f ? .323f : .657f;
                float eye=weight(x-eyeX,.112f);
                float eyeY=y-.376f;
                // Compress each eyelid toward its centre, moving the surrounding cheek with it.
                float lid=Math.min(1,Math.abs(eyeY)/.085f)*weight(Math.max(0,Math.abs(eyeY)-.085f),.09f);
                dy-=Math.signum(eyeY)*.082f*lid*eye*(blink+(thinking && x>.5f ? .25f*(1-blink):0));
                float jaw=y-.48f;
                dy-=weight(x-.49f,.095f)*weight(jaw-.073f,.075f)*mouth*.059f;
                float ear=weight(x-(x<.5f?.19f:.84f),.20f)*weight(y-(x<.5f?.13f:.24f),.20f);
                dy-=ear*((listening?.063f:0)+greet*.055f+.013f*breathe);
                float paw=weight(x-.73f,.115f)*weight(y-.67f,.095f);
                dy-=paw*greet*.075f;
                dy-=breathe*.008f*weight(y-.72f,.25f);
                dx+=(thinking?.012f:0)*eye*weight(eyeY,.1f);
                vertices[idx++]=(x+dx)*getWidth();
                vertices[idx++]=(y+dy)*getHeight();
            }
            canvas.save();
            canvas.scale(.91f,.91f,getWidth()/2f,getHeight()/2f);
            canvas.translate(0,breathe*getHeight()*.017f);
            canvas.rotate(tilt,getWidth()/2f,getHeight()*.72f);
            canvas.drawBitmapMesh(portrait,N,N,vertices,0,null,0,paint);
            canvas.restore();
            if (animate && isShown()) postInvalidateDelayed(50);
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
                face.greet();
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
