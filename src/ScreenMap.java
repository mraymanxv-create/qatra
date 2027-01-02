package com.qatra.app;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;

// خريطة مبسطة للشاشة: النص والمركز ونوع العنصر ، بلا لقطة شاشة ، وحقول كلمة السر مستثناة
final class ScreenMap {
    static final class Item {
        int id;
        String text = "", kind = "click";
        Rect box = new Rect();
        AccessibilityNodeInfo node;
    }

    final List<Item> items = new ArrayList<>();
    String pkg = "";
    private static final int MAX = 80;

    static ScreenMap read(AccessibilityNodeInfo root, int sw, int sh) {
        ScreenMap m = new ScreenMap();
        if (root == null) return m;
        m.pkg = String.valueOf(root.getPackageName());
        List<Item> main = new ArrayList<>(), rest = new ArrayList<>();
        int[] seen = {0};
        m.walk(root, 0, sw, sh, main, rest, seen);
        for (Item i : main) if (m.items.size() < MAX) m.items.add(i);
        for (Item i : rest) if (m.items.size() < MAX) m.items.add(i);
        for (int i = 0; i < m.items.size(); i++) m.items.get(i).id = i;
        return m;
    }

    private void walk(AccessibilityNodeInfo n, int depth, int sw, int sh, List<Item> main, List<Item> rest, int[] seen) {
        if (n == null || depth > 45 || ++seen[0] > 1500) return;
        if (n.isVisibleToUser() && !n.isPassword()) {
            boolean edit = n.isEditable(), scroll = n.isScrollable(), click = n.isClickable();
            CharSequence text = n.getText(), desc = n.getContentDescription();
            String t = join(text, desc);
            if (edit && t.isEmpty() && n.getHintText() != null) t = n.getHintText().toString();
            // أيقونة بلا اسم: نأخذ اسمها البرمجي (like_button مثلاً)
            if (t.isEmpty() && (click || edit)) {
                String id = n.getViewIdResourceName();
                if (id != null) t = "#" + id.substring(id.lastIndexOf('/') + 1);
            }
            if (!t.isEmpty() || edit || scroll) {
                Rect r = new Rect();
                n.getBoundsInScreen(r);
                if (r.width() > 0 && r.height() > 0 && r.centerX() >= 0 && r.centerX() < sw && r.centerY() >= 0 && r.centerY() < sh) {
                    Item i = new Item();
                    i.text = t.length() > 60 ? t.substring(0, 60) : t;
                    i.kind = edit ? "input" : scroll && !click ? "scroll" : click ? "click" : "text";
                    i.box = r;
                    i.node = n;
                    (click || edit ? main : rest).add(i);
                }
            }
        }
        for (int c = 0; c < n.getChildCount(); c++) walk(n.getChild(c), depth + 1, sw, sh, main, rest, seen);
    }

    private static String join(CharSequence a, CharSequence b) {
        String x = a == null ? "" : a.toString().replace('\n', ' ').trim();
        String y = b == null ? "" : b.toString().replace('\n', ' ').trim();
        if (x.isEmpty()) return y;
        if (y.isEmpty() || x.equals(y)) return x;
        return x + " · " + y;
    }

    Item byId(int id) {
        return id >= 0 && id < items.size() ? items.get(id) : null;
    }

    String describe() {
        StringBuilder b = new StringBuilder();
        for (Item i : items) {
            b.append(i.id).append('|').append(i.kind).append('|').append(i.box.centerX()).append(',').append(i.box.centerY())
                    .append('|').append(i.text.replace('|', ' ')).append('\n');
        }
        return b.toString();
    }
}
