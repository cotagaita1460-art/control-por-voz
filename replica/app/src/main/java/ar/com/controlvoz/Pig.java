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
    private final Runnable observe = new Runnable() {
        public void run() {
            if (face == null) return;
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
        Face(Context c) { super(c); setContentDescription("Chanchito"); }
        void oval(Canvas c, int color, float x,float y,float a,float b) {
            p.setColor(color); c.drawOval(x-a,y-b,x+a,y+b,p);
        }
        @Override protected void onDraw(Canvas c) {
            c.save(); c.scale(getWidth()/100f,getHeight()/100f);
            oval(c,0xff54d9c8,50,50,49,49);
            oval(c,0xff202b42,50,50,46,46);
            if(music && !mood.equals("Hablando")) { c.rotate((float)Math.sin(System.currentTimeMillis()/320.0)*4,50,50); postInvalidateDelayed(80); }
            boolean listen = mood.equals("Escuchando");
            float ear = listen ? 23 : 30;
            oval(c,0xffed95b0,26,ear,10,14); oval(c,0xffed95b0,74,ear,10,14);
            oval(c,0xffffbccc,50,52,33,29);
            float eye = mood.equals("Descansando") ? 1.5f : 4;
            oval(c,0xff392a46,37,49,3,eye); oval(c,0xff392a46,63,49,3,eye);
            oval(c,0xffef88a8,50,61,14,9);
            oval(c,0xff8a4460,44,60,2,3); oval(c,0xff8a4460,56,60,2,3);
            if (mood.equals("Hablando")) {
                oval(c,0xff8a4460,50,72,5,2+(System.currentTimeMillis()/150)%3);
                postInvalidateDelayed(150);
            }
            c.restore();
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
            face.setOnClickListener(v -> service.startActivity(new Intent(service,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP)));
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
        if(face!=null){face.mood=s; face.setContentDescription("Chanchito. "+s+". Abrir control por voz"); face.invalidate();}
    }
    static void signal(String s) {
        ControlService c=ControlService.instance;
        if(c!=null && c.pig!=null) c.pig.state(s);
    }
    void hide(){handler.removeCallbacks(observe);if(face!=null){wm.removeView(face);face=null;}}
}
