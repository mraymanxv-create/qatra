package com.qatra.app;

import java.util.List;
import java.util.Locale;

// تحليل الأوامر المحلية (عربية ودارجة وإنجليزية) دون إنترنت ، بلا أي اعتماد على أندرويد
final class VoiceCommands {
    static final int NONE = 0, DOWN = 1, UP = 2, RIGHT = 3, LEFT = 4, BACK = 5, HOME = 6, RECENTS = 7,
            NOTIFICATIONS = 8, VOL_UP = 9, VOL_DOWN = 10, MUTE = 11, LOCK = 12, STOP = 13, UNMUTE = 14;

    // التشكيل يسقط، والهمزات والتاء المربوطة توحَّد
    static String norm(String s) {
        if (s == null) return "";
        String in = s.toLowerCase(Locale.ROOT);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < in.length(); i++) {
            char c = in.charAt(i);
            if ((c >= 0x064B && c <= 0x065F) || c == 0x0670 || c == 0x0640) continue;
            if (c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ') c = 'ا';
            else if (c == 'ى') c = 'ي';
            else if (c == 'ة') c = 'ه';
            else if (c == 'ؤ') c = 'و';
            else if (c == 'ئ') c = 'ي';
            else if (c == 'گ' || c == 'ڭ') c = 'ك';
            if (Character.isLetterOrDigit(c)) b.append(c);
            else b.append(' ');
        }
        return b.toString().trim().replaceAll("\\s+", " ");
    }

    private static final String[][] WORDS = {
            {},
            {"انزل", "نزل", "هبط", "هود", "لتحت", "تحت", "للاسفل", "اسفل", "مرر", "مرر لتحت", "مرر للاسفل", "انزل لتحت", "هبط لتحت", "انزل شويه", "التالي", "الفيديو التالي", "الفيديو اللي بعده", "الفيديو الي بعده", "اللي بعده", "الي بعده", "دوز", "scroll down", "down", "next", "swipe up"},
            {"اصعد", "اطلع", "طلع", "لفوق", "فوق", "للاعلي", "اعلي", "مرر لفوق", "مرر للاعلي", "اطلع لفوق", "طلع لفوق", "السابق", "الفيديو السابق", "الفيديو اللي قبله", "اللي قبله", "الي قبله", "scroll up", "up", "previous"},
            {"يمين", "لليمين", "مرر يمين", "مرر لليمين", "swipe right", "right"},
            {"يسار", "لليسار", "شمال", "ليسر", "مرر يسار", "مرر لليسار", "swipe left", "left"},
            {"ارجع", "رجع", "رجوع", "ولي", "للخلف", "ارجع للخلف", "رجع اللور", "back", "go back", "retour"},
            {"الرييسيه", "هوم", "الصفحه الرييسيه", "الشاشه الرييسيه", "روح للرييسيه", "home", "go home"},
            {"الاخيره", "التطبيقات الاخيره", "الاخيرين", "recents", "recent apps"},
            {"الاشعارات", "اشعارات", "افتح الاشعارات", "وريني الاشعارات", "notifications"},
            {"ارفع الصوت", "علي الصوت", "زيد الصوت", "زيد فالصوت", "طلع الصوت", "volume up"},
            {"اخفض الصوت", "خفض الصوت", "نقص الصوت", "نقص من الصوت", "وطي الصوت", "هبط الصوت", "نزل الصوت", "volume down"},
            {"كتم", "اكتم", "كتم الصوت", "اكتم الصوت", "اسكت", "صامت", "mute"},
            {"اقفل الشاشه", "قفل الشاشه", "اقفل الهاتف", "سد الشاشه", "سد التليفون", "طفي الشاشه", "lock screen", "lock"},
            {"توقف", "الغاء", "خلاص", "وقف", "صافي", "باراكا", "بس", "stop", "cancel", "annuler"},
            {"رجع الصوت", "الغي الكتم", "unmute"},
    };

    private static String clean(String n) {
        return n.replaceAll("(^| )(من فضلك|لو سمحت|عافاك|بليز|please|يا فلوكس|فلوكس)(?= |$)", " ")
                .trim().replaceAll("\\s+", " ");
    }

    static int local(String heard) {
        String n = clean(norm(heard));
        for (int c = 1; c < WORDS.length; c++)
            for (String w : WORDS[c]) if (norm(w).equals(n)) return c;
        return NONE;
    }

    static boolean yes(String heard) {
        String n = clean(norm(heard));
        for (String w : new String[]{"نعم", "ايه", "اه", "اي", "واخا", "اكد", "تاكيد", "موافق", "yes", "ok", "okay", "oui"})
            if (norm(w).equals(n)) return true;
        return false;
    }

    // ما بعد "افتح" ، أو null
    static String openTarget(String heard) {
        String n = clean(norm(heard));
        for (String v : new String[]{"افتح", "حل", "شغل", "open", "ouvre"}) {
            if (n.startsWith(v + " ")) {
                String t = n.substring(v.length() + 1);
                return t.startsWith("تطبيق ") ? t.substring(6) : t;
            }
        }
        return null;
    }

    // ما بعد "اضغط على" ، أو null
    static String tapTarget(String heard) {
        String n = clean(norm(heard));
        for (String v : new String[]{"اضغط علي", "اضغط", "انقر علي", "انقر", "كليكي علي", "كليكي", "ورك علي", "tap on", "tap", "click on", "click"}) {
            if (n.startsWith(v + " ")) return n.substring(v.length() + 1);
        }
        return null;
    }

    // ما بعد "اكتب" بنصه الأصلي، فقط إن لم يحدد المكان (وإلا يذهب إلى Gemini)
    static String typeText(String heard) {
        String s = heard == null ? "" : heard.trim();
        int sp = s.indexOf(' ');
        if (sp < 0) return null;
        String first = norm(s.substring(0, sp));
        if (!first.equals("اكتب") && !first.equals("كتب") && !first.equals("type")) return null;
        String rest = s.substring(sp + 1).trim();
        String n = " " + norm(rest) + " ";
        if (n.contains(" في ") || n.contains(" ف ") || n.contains(" in ") || n.contains(" فالبحث ")) return null;
        return rest.isEmpty() || n.startsWith(" ملاحظه ") || n.startsWith(" تذكير ") ? null : rest;
    }

    private static final String[][] ALIASES = {
            {"انستقرام", "instagram"}, {"انستغرام", "instagram"}, {"انستا", "instagram"}, {"واتساب", "whatsapp"}, {"واتس اب", "whatsapp"},
            {"الواتساب", "whatsapp"}, {"يوتيوب", "youtube"}, {"اليوتيوب", "youtube"}, {"فيسبوك", "facebook"}, {"فايسبوك", "facebook"},
            {"تيك توك", "tiktok"}, {"تيكتوك", "tiktok"}, {"تلغرام", "telegram"}, {"تليجرام", "telegram"}, {"سناب شات", "snapchat"},
            {"سناب", "snapchat"}, {"كروم", "chrome"}, {"ماسنجر", "messenger"}, {"سبوتيفاي", "spotify"}, {"الكاميرا", "camera"},
            {"الاعدادات", "settings"}, {"جيميل", "gmail"}, {"خرايط جوجل", "maps"}, {"نتفليكس", "netflix"},
    };

    // رقم التطبيق المطابق أو -1 ؛ المطابقة صارمة لأن الخطأ يفتح تطبيقاً آخر
    static int app(String target, List<String> labels) {
        String t = norm(target);
        if (t.isEmpty()) return -1;
        String alias = null;
        for (String[] a : ALIASES) if (norm(a[0]).equals(t)) alias = a[1];
        for (int i = 0; i < labels.size(); i++) {
            String l = norm(labels.get(i));
            if (l.equals(t) || (alias != null && l.equals(alias))) return i;
        }
        String flat = t.replace(" ", "");
        int found = -1;
        for (int i = 0; i < labels.size(); i++) {
            String l = norm(labels.get(i)).replace(" ", "");
            if (l.equals(flat) || (flat.length() >= 5 && distance(l, flat) <= 1)) {
                if (found >= 0) return -1;
                found = i;
            }
        }
        return found;
    }

    static int distance(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 1) return 9;
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++)
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            int[] x = prev;
            prev = cur;
            cur = x;
        }
        return prev[b.length()];
    }

    // أزرار لا تُضغط دون تأكيد
    static boolean sensitive(String label) {
        String n = " " + norm(label) + " ";
        for (String w : new String[]{"ارسال", "ارسل", "حذف", "احذف", "امسح", "مسح", "شراء", "اشتر", "ادفع", "دفع", "تحويل", "نشر", "انشر", "تاكيد", "اتصال", "اتصل",
                "الغاء التثبيت", "ازاله التثبيت", "اعاده ضبط", "تسجيل الخروج", "حظر", "send", "delete", "remove", "buy", "pay", "purchase", "order", "transfer",
                "post", "publish", "confirm", "uninstall", "reset", "log out", "block", "call", "envoyer", "supprimer", "payer", "acheter", "publier"}) {
            String k = " " + norm(w);
            if (n.contains(k + " ") || (w.length() > 4 && n.contains(k))) return true;
        }
        return false;
    }
}
