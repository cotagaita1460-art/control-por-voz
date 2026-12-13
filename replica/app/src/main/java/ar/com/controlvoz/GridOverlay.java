package ar.com.controlvoz;

import android.accessibilityservice.GestureDescription;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/** Cuadrícula temporal para seleccionar posiciones que no tienen etiqueta accesible. */
final class GridOverlay {
    private final ControlService service;
    private final WindowManager windows;
    private final RectF area = new RectF();
    private GridView view;
    private int divisions = 3;
    GridOverlay(ControlService service) { this.service = service; windows = (WindowManager) service.getSystemService(Context.WINDOW_SERVICE); }
    boolean isVisible() { return view != null; }
    boolean show() {
        hide(); divisions = 3;
        android.util.DisplayMetrics m = service.getResources().getDisplayMetrics();
        area.set(0, 0, m.widthPixels, m.heightPixels);
        GridView next = new GridView(service);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, -3);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        try { windows.addView(next, p); view = next; return true; }
        catch (RuntimeException e) { android.util.Log.w("ControlVoz", "No se pudo mostrar la cuadrícula", e); return false; }
    }
    void hide() { if (view != null) { try { windows.removeView(view); } catch (IllegalArgumentException ignored) { } view = null; } }
    boolean density(boolean more) { if (!isVisible()) return false; divisions = Math.max(2, Math.min(5, divisions + (more ? 1 : -1))); view.invalidate(); return true; }
    private RectF cell(int number) {
        if (!isVisible() || number < 1 || number > divisions * divisions) return null;
        int index = number - 1, col = index % divisions, row = index / divisions;
        float width = area.width() / divisions, height = area.height() / divisions;
        return new RectF(area.left + col * width, area.top + row * height, area.left + (col + 1) * width, area.top + (row + 1) * height);
    }
    boolean zoom(int number) { RectF rect = cell(number); if (rect == null) return false; area.set(rect); view.invalidate(); return true; }
    private void toScreen(RectF rect) { int[] location = new int[2]; view.getLocationOnScreen(location); rect.offset(location[0], location[1]); }
    boolean tap(int number, boolean longPress) {
        RectF rect = cell(number); if (rect == null) return false;
        toScreen(rect);
        Path path = new Path(); path.moveTo(rect.centerX(), rect.centerY());
        return service.dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path, 0, longPress ? 1000 : 80)).build(), null, null);
    }
    boolean swipe(String direction, int number) {
        RectF rect = number == 0 ? new RectF(area) : cell(number); if (rect == null || !isVisible()) return false;
        toScreen(rect);
        float x = rect.centerX(), y = rect.centerY(), dx = 0, dy = 0;
        float w = Math.max(40, Math.min(rect.width() * .35f, area.width() * .25f));
        float h = Math.max(40, Math.min(rect.height() * .35f, area.height() * .25f));
        if (direction.equals("izquierda")) dx = -w; else if (direction.equals("derecha")) dx = w;
        else if (direction.equals("arriba")) dy = -h; else dy = h;
        Path path = new Path(); path.moveTo(x, y); path.lineTo(x + dx, y + dy);
        return service.dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path, 0, 400)).build(), null, null);
    }
    boolean pinch(boolean expand, int number) {
        RectF rect = number == 0 ? new RectF(area) : cell(number); if (rect == null || !isVisible()) return false;
        toScreen(rect);
        float x = rect.centerX(), y = rect.centerY(), distance = Math.max(12, Math.min(rect.width(), rect.height()) * .18f);
        float from = expand ? distance * .3f : distance, to = expand ? distance : distance * .3f;
        Path left = new Path(); left.moveTo(x - from, y); left.lineTo(x - to, y);
        Path right = new Path(); right.moveTo(x + from, y); right.lineTo(x + to, y);
        return service.dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(left, 0, 500)).addStroke(new GestureDescription.StrokeDescription(right, 0, 500)).build(), null, null);
    }
    private final class GridView extends View {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        GridView(Context context) { super(context); setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); paint.setColor(0x554080FF); paint.setStyle(Paint.Style.FILL); canvas.drawRect(area, paint);
            paint.setColor(Color.WHITE); paint.setStrokeWidth(3); paint.setStyle(Paint.Style.STROKE);
            float w = area.width() / divisions, h = area.height() / divisions;
            for (int row = 0; row < divisions; row++) for (int col = 0; col < divisions; col++) canvas.drawRect(area.left + col*w, area.top + row*h, area.left + (col+1)*w, area.top + (row+1)*h, paint);
            paint.setStyle(Paint.Style.FILL); paint.setTextSize(Math.max(20, Math.min(42, Math.min(w, h) / 3))); paint.setShadowLayer(3, 1, 1, Color.BLACK);
            for (int row = 0; row < divisions; row++) for (int col = 0; col < divisions; col++) canvas.drawText(String.valueOf(row*divisions+col+1), area.left + col*w + 8, area.top + row*h + paint.getTextSize() + 4, paint);
        }
    }
}
