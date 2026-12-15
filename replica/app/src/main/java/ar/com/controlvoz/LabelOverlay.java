package ar.com.controlvoz;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;

final class LabelOverlay {
    private final ControlService service;
    private final WindowManager wm;
    private final ArrayList<View> labels = new ArrayList<>();
    private final HashSet<String> seen = new HashSet<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refreshLabels = () -> { refreshScheduled = false; refresh(); };
    private boolean showingLabels, refreshScheduled;
    private int windowId = -1;
    private String targetPackage;
    LabelOverlay(ControlService service) { this.service = service; wm = (WindowManager) service.getSystemService(Context.WINDOW_SERVICE); }
    boolean isShowingLabels() { return showingLabels; }
    boolean show() {
        clear(); showingLabels = true; return refresh();
    }
    private boolean refresh() {
        if (!showingLabels) return false;
        AccessibilityNodeInfo root = service.getRootInActiveWindow();
        if (root == null) return false;
        String pkg = String.valueOf(root.getPackageName());
        if (service.getPackageName().equals(pkg)) { root.recycle(); removeLabels(); return false; }
        removeLabels(); windowId = root.getWindowId(); targetPackage = pkg;
        collect(root); root.recycle(); return !labels.isEmpty();
    }
    boolean showChoices(ArrayList<AccessibilityNodeInfo> choices) {
        clear();
        if (choices.isEmpty()) return false;
        windowId = choices.get(0).getWindowId();
        targetPackage = String.valueOf(choices.get(0).getPackageName());
        for (int i = 0; i < choices.size(); i++) {
            Rect bounds = new Rect(); choices.get(i).getBoundsInScreen(bounds);
            if (bounds.isEmpty() || !addLabel(String.valueOf(i + 1), bounds)) { clear(); return false; }
        }
        return true;
    }
    void onWindowChanged(int id, CharSequence pkg, boolean enteredDashboard) {
        if (enteredDashboard && showingLabels) { removeLabels(); return; }
        if (service.getPackageName().contentEquals(pkg == null ? "" : pkg)) return;
        if (showingLabels) { if (!refreshScheduled) { refreshScheduled = true; handler.postDelayed(refreshLabels, 500); } return; }
        if (windowId == -1) return;
        AccessibilityNodeInfo root = service.getRootInActiveWindow();
        if (root == null) return;
        String activePackage = String.valueOf(root.getPackageName()); root.recycle();
        if (targetPackage != null && !targetPackage.equals(activePackage) && !service.getPackageName().equals(activePackage)) clear();
    }
    private void collect(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || labels.size() >= 60) return;
        if ((node.isClickable() || node.isLongClickable()) && node.isEnabled() && !node.isPassword()) {
            String name = labelForInteractive(node); Rect bounds = new Rect(); node.getBoundsInScreen(bounds);
            String identity = bounds.toShortString() + "|" + name;
            if (!name.isEmpty() && !bounds.isEmpty() && seen.add(identity)) addLabel(name, bounds);
        }
        for (int i = 0; i < node.getChildCount(); i++) { AccessibilityNodeInfo child = node.getChild(i); if (child != null) { collect(child); child.recycle(); } }
    }
    static String labelForInteractive(AccessibilityNodeInfo node) {
        String own = labelFor(node); if (!own.isEmpty()) return own;
        AccessibilityNodeInfo parent = node.getParent();
        for (int depth = 0; parent != null && depth < 2; depth++) {
            String label = readable(parent.getContentDescription());
            AccessibilityNodeInfo next = parent.getParent(); parent.recycle(); parent = next;
            if (!label.isEmpty()) { if (parent != null) parent.recycle(); return label; }
        }
        if (parent != null) parent.recycle(); return "";
    }
    static String labelFor(AccessibilityNodeInfo node) {
        if (node == null || node.isPassword()) return "";
        String own = readable(node.getContentDescription());
        if (own.isEmpty() && !node.isEditable()) own = readable(node.getText());
        if (own.isEmpty() && android.os.Build.VERSION.SDK_INT >= 26) own = readable(node.getHintText());
        if (!own.isEmpty()) return own;
        for (int i=0; i<node.getChildCount(); i++) { AccessibilityNodeInfo child = node.getChild(i); if (child != null) { String label = labelFor(child); child.recycle(); if (!label.isEmpty()) return label; } }
        return "";
    }
    static String readable(CharSequence value) {
        if (value == null) return ""; String s = value.toString().trim(); if (s.isEmpty()) return "";
        String technical = s.toUpperCase(Locale.ROOT);
        if (technical.contains("SEARCH_FIELD")) return "Buscar";
        if (technical.equals("HAMBURGER_BUTTON")) return "Menú";
        if (s.matches("[A-Z0-9_]{3,}") && s.contains("_")) return "";
        s = s.replaceAll("\\s+", " "); return s.length() > 48 ? s.substring(0, 45) + "…" : s;
    }
    private boolean addLabel(String name, Rect bounds) {
        TextView text = new TextView(service); text.setText(name); text.setTextColor(Color.WHITE); text.setTextSize(13); text.setPadding(8, 3, 8, 3); text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        GradientDrawable bg = new GradientDrawable(); bg.setColor(Color.rgb(20, 65, 145)); bg.setCornerRadius(8); bg.setStroke(2, Color.WHITE); text.setBackground(bg);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, -3);
        p.gravity = Gravity.TOP | Gravity.LEFT; p.x = Math.max(0, bounds.left); p.y = Math.max(0, bounds.top);
        try { wm.addView(text, p); labels.add(text); return true; } catch (RuntimeException e) { android.util.Log.w("ControlVoz", "No se pudo mostrar una etiqueta", e); return false; }
    }
    private void removeLabels() { for (View v : labels) try { wm.removeViewImmediate(v); } catch (IllegalArgumentException ignored) {} labels.clear(); seen.clear(); windowId = -1; targetPackage = null; }
    void clear() { showingLabels = false; handler.removeCallbacks(refreshLabels); refreshScheduled = false; removeLabels(); }
}
