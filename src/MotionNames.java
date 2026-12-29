package com.qatra.app;

import java.util.Map;

// مطابقة نص أيقونة الصفحة الرئيسية مع اسم التطبيق (Java صافية ليسهل اختبارها)
final class MotionNames {
    // يحذف الرموز المخفية (اتجاه النص وأمثالها) ويوحّد المسافات
    static String clean(String s) {
        return s.replaceAll("\\p{Cf}", "").replace('\u00A0', ' ').replaceAll("[ \\t]+", " ").trim();
    }

    static String match(String text, Map<String, String> labels) {
        String t = clean(text);
        if (t.isEmpty()) return null;
        String pkg = labels.get(t);
        if (pkg != null) return pkg;
        // بلا عدد الإشعارات: "اسم (3)" أو "اسم 3"
        String bare = t.replaceAll("\\s*\\(\\p{Nd}+\\+?\\)$|\\s+\\p{Nd}+\\+?$", "");
        pkg = labels.get(bare);
        if (pkg != null) return pkg;
        // الاسم يأتي أولاً، وبعد الفاصل عدد الإشعارات أو وصف
        String[] parts = t.split("[,،·\\n\\-]");
        pkg = parts.length == 0 ? null : labels.get(parts[0].trim());
        if (pkg != null) return pkg;
        // أطول اسم يبدأ به النص، بشرط ألا تأتي بعده كلمة أخرى
        String best = null;
        int length = 0;
        for (Map.Entry<String, String> e : labels.entrySet()) {
            String name = e.getKey();
            if (name.length() <= length || !t.startsWith(name)) continue;
            String rest = t.substring(name.length()).trim();
            if (rest.isEmpty() || !Character.isLetter(rest.charAt(0))) {
                best = e.getValue();
                length = name.length();
            }
        }
        return best;
    }
}
