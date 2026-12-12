package com.ahmad.assistant;

import java.util.Arrays;
import java.util.List;

/** يحوّل الجملة إلى أمر. Java صرفة بدون أندرويد حتى تُختبر على أي جهاز. */
public class Command {
    public enum Type { FLASH_ON, FLASH_OFF, WA_CHAT, WA_MESSAGE, CALL, SEARCH, YOUTUBE, TIMER, ALARM,
        VOLUME_UP, VOLUME_DOWN, MUTE, BATTERY, TIME, WIFI, BLUETOOTH, SETTINGS, CAMERA, OPEN_APP, UNKNOWN }

    public final Type type;
    public String arg = "";   // اسم الشخص أو التطبيق أو نص البحث
    public String alt = "";   // الاسم بدون حرف الجر الملتصق
    public String body = "";  // نص الرسالة
    public int hour = -1, minute = 0, seconds = 0;

    private Command(Type type) { this.type = type; }

    public static String normalize(String s) {
        StringBuilder out = new StringBuilder();
        for (char c : s.toLowerCase().toCharArray()) {
            if ((c >= 'ً' && c <= 'ٟ') || c == 'ـ' || c == 'ٰ') continue;
            if (c == 'أ' || c == 'إ' || c == 'آ') c = 'ا';
            else if (c == 'ة') c = 'ه';
            else if (c == 'ى' || c == 'ئ') c = 'ي';
            else if (c == 'ؤ') c = 'و';
            else if (c == 'گ' || c == 'ڨ') c = 'غ';
            else if (c >= '٠' && c <= '٩') c = (char) ('0' + c - '٠');
            if ("؟?!.،,؛\"".indexOf(c) >= 0) c = ' ';
            out.append(c);
        }
        return out.toString().trim().replaceAll("\\s+", " ");
    }

    private static final List<String> FILLERS = Arrays.asList("لو", "سمحت", "بدي", "بدك", "ممكن", "يا", "مساعد",
            "مساعدي", "بليز", "رجاء", "رجاءا", "فيك", "اذا", "هلا", "طيب");
    private static final List<String> OPEN = Arrays.asList("افتح", "افتحلي", "فتاح", "فتحلي", "شغل", "شغلي",
            "شغللي", "اشغل", "فوت", "روح");
    private static final List<String> CALL = Arrays.asList("اتصل", "اتصلي", "دق", "دقلي", "رن", "رنلي",
            "خابر", "خابرلي", "كلم");
    private static final List<String> SEND = Arrays.asList("ابعت", "ابعتلي", "بعات", "ارسل", "اكتب");

    public static Command parse(String input) {
        String[] raw = input.trim().split("\\s+");
        String[] w = new String[raw.length];
        for (int i = 0; i < raw.length; i++) w[i] = normalize(raw[i]);

        int s = 0;
        while (s < w.length - 1 && (FILLERS.contains(w[s]) || w[s].isEmpty())) s++;
        String first = w[s];
        String text = join(w, s, w.length);

        if (SEND.contains(first)) return message(raw, w, s + 1);

        // "افتح واتساب افتح محادثه احمد"
        for (int i = s; i < w.length; i++) {
            if (w[i].matches("(ال)?(محادثه|دردشه|شات)")) {
                int from = i + 1;
                while (from < w.length && w[from].matches("مع|تبع")) from++;
                String name = join(w, from, w.length)
                        .replaceFirst(" (علي |ع )?(ب|بال|عال|ال)?(واتس|واتساب)$", "");
                if (!name.isEmpty()) return person(Type.WA_CHAT, name);
            }
        }

        if (CALL.contains(first)) {
            int from = s + 1;
            while (from < w.length - 1 && w[from].matches("علي|ع|ل|ب|مع|لي")) from++;
            if (from < w.length) return person(Type.CALL, join(w, from, w.length));
        }

        if (text.contains("يوتيوب")) {
            String q = text.replaceFirst("(^| )((علي|ع|في) )?(ال|عال|بال)?يوتيوب", "").trim()
                    .replaceFirst("^(ابحث|دور)( (عن|علي|ع))?( |$)", "")
                    .replaceFirst("^(افتح|شغل|شغلي|اشغل|سمعني)( |$)", "");
            if (!q.isEmpty()) return withArg(Type.YOUTUBE, q);
        }
        if (first.matches("ابحث|دور|دورلي|فتش|غوغل")) {
            String q = text.substring(first.length()).trim().replaceFirst("^((عن|علي|ع|بغوغل|بجوجل|بالنت) )+", "");
            if (!q.isEmpty()) return withArg(Type.SEARCH, q);
        }

        if (text.matches(".*(موقت|مؤقت|تايمر|عداد).*")) return timer(w);
        if (text.matches(".*(منبه|فيقني|صحيني).*")) return alarm(text);

        if (text.matches(".*(فلاش|كشاف|لمبه|الضو|الضوء).*")) {
            return new Command(text.matches(".*(طفي|طفيلي|سكر|وقف|اقفل|الغي).*") ? Type.FLASH_OFF : Type.FLASH_ON);
        }
        if (text.contains("صوت") || text.contains("صامت")) {
            if (text.matches(".*(صامت|اكتم|كتم|اسكت).*")) return new Command(Type.MUTE);
            if (text.matches(".*(وطي|واطي|خفض|نزل|قلل).*")) return new Command(Type.VOLUME_DOWN);
            if (text.matches(".*(علي|ارفع|زيد|قوي).*")) return new Command(Type.VOLUME_UP);
        }
        if (text.matches(".*(بطاريه|البطاريه|الشحن).*")) return new Command(Type.BATTERY);
        if (text.matches(".*(قديش|كم|شو) (صارت )?(هي )?الساعه.*")) return new Command(Type.TIME);
        if (text.matches(".*(واي ?فاي|wifi).*")) return new Command(Type.WIFI);
        if (text.contains("بلوتوث")) return new Command(Type.BLUETOOTH);
        if (text.matches(".*(الاعدادات|اعدادات|الضبط).*")) return new Command(Type.SETTINGS);
        if (text.matches(".*(كاميرا|الكاميرا).*")) return new Command(Type.CAMERA);

        if (OPEN.contains(first)) {
            int from = s + 1;
            while (from < w.length - 1 && w[from].matches("علي|ع|لي|تطبيق|برنامج|لعبه")) from++;
            if (from < w.length) return withArg(Type.OPEN_APP, join(w, from, w.length));
        }
        return new Command(Type.UNKNOWN);
    }

    /** "ابعت [رساله] لاحمد [انو] نص الرساله" */
    private static Command message(String[] raw, String[] w, int i) {
        while (i < w.length && w[i].matches("رساله|مسج|ل|الي|ع")) i++;
        if (i >= w.length) return new Command(Type.UNKNOWN);
        int nameEnd = i + 1, bodyStart = i + 1;
        for (int j = i + 1; j < w.length; j++) {
            if (w[j].matches("انو|انه|قلو|قله|قلا|قلها|وقلو|وقله|نصها")) { nameEnd = j; bodyStart = j + 1; break; }
        }
        Command c = person(Type.WA_MESSAGE, join(w, i, nameEnd));
        c.body = join(raw, bodyStart, raw.length);
        return c;
    }

    private static Command person(Type t, String name) {
        Command c = withArg(t, name);
        if (name.length() > 2 && (name.startsWith("ل") || name.startsWith("ب"))) c.alt = name.substring(1);
        return c;
    }

    private static Command withArg(Type t, String arg) {
        Command c = new Command(t);
        c.arg = arg;
        return c;
    }

    private static Command timer(String[] w) {
        Command c = new Command(Type.TIMER);
        int n = -1;
        for (String x : w) {
            if (x.matches("\\d{1,4}")) n = Integer.parseInt(x);
            else if (x.equals("نص") || x.equals("نصف")) n = -2;
            else if (x.equals("ربع")) n = -3;
            else if (x.matches("(ل)?دقيقتين")) c.seconds = 120;
            else if (x.equals("ساعتين")) c.seconds = 7200;
            else if (x.matches("(ل)?(دقيقه|دقايق|دقاءق|دقائق)")) c.seconds = n == -2 ? 30 : 60 * (n < 0 ? 1 : n);
            else if (x.matches("(ل)?(ثانيه|ثواني)")) c.seconds = n < 0 ? 1 : n;
            else if (x.matches("(ل)?(ساعه|ساعات)")) c.seconds = n == -2 ? 1800 : n == -3 ? 900 : 3600 * (n < 0 ? 1 : n);
        }
        if (c.seconds == 0 && n > 0) c.seconds = 60 * n;
        return c;
    }

    private static Command alarm(String text) {
        Command c = new Command(Type.ALARM);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})(?:[: ](\\d{2}))?").matcher(text);
        if (m.find()) {
            int h = Integer.parseInt(m.group(1));
            int min = m.group(2) == null ? (text.contains("ونص") ? 30 : text.contains("وربع") ? 15 : 0)
                    : Integer.parseInt(m.group(2));
            if (text.matches(".*(المسا|مساء|المغرب|بالليل|العصر|بعد الظهر).*") && h < 12) h += 12;
            if (h < 24 && min < 60) { c.hour = h; c.minute = min; }
        }
        return c;
    }

    private static String strip(String text, String words) {
        StringBuilder b = new StringBuilder();
        for (String x : text.split(" ")) if (!x.matches(words)) b.append(x).append(' ');
        return b.toString().trim();
    }

    private static String join(String[] a, int from, int to) {
        StringBuilder b = new StringBuilder();
        for (int i = from; i < to; i++) b.append(a[i]).append(' ');
        return b.toString().trim();
    }
}
