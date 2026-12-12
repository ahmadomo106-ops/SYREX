package com.ahmad.assistant;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.telephony.PhoneNumberUtils;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int REQ_SPEECH = 1, REQ_CONTACTS = 2;
    private static final String COUNTRY_CODE = "963"; // للأرقام المحفوظة بصيغة 09...

    private LinearLayout chat;
    private ScrollView scroll;
    private EditText input;
    private TextToSpeech tts;
    private boolean ttsReady;
    private Command pending;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = column();
        root.setBackgroundColor(Color.parseColor("#0B1220"));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(12), dp(12), dp(12), dp(12));

        chat = column();
        scroll = new ScrollView(this);
        scroll.addView(chat);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout chips = new LinearLayout(this);
        for (final String example : new String[]{"شغل الفلاش", "طفي الفلاش", "افتح واتساب",
                "افتح محادثة احمد", "قديش البطارية"}) {
            Button b = button(example, "#1E293B");
            b.setOnClickListener(v -> run(example));
            chips.addView(b, margins(-2, -2));
        }
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.addView(chips);
        root.addView(hs);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        input = new EditText(this);
        input.setHint("اكتب أمرك…");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.GRAY);
        input.setSingleLine();
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener((v, id, e) -> { submit(); return true; });
        bar.addView(input, new LinearLayout.LayoutParams(0, -2, 1));
        Button send = button("إرسال", "#334155");
        send.setOnClickListener(v -> submit());
        bar.addView(send, margins(-2, -2));
        Button mic = button("🎤", "#0F766E");
        mic.setOnClickListener(v -> listen());
        bar.addView(mic, margins(dp(72), dp(56)));
        root.addView(bar);
        setContentView(root);

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS)
                ttsReady = tts.setLanguage(new Locale("ar")) >= TextToSpeech.LANG_AVAILABLE;
        });
        bubble("أهلين! اضغط 🎤 واحكي أمرك، أو اكتبه.", false);
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    private void submit() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        run(text);
    }

    private void listen() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SY")
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "احكي أمرك");
        try {
            startActivityForResult(i, REQ_SPEECH);
        } catch (Exception e) {
            reply("التعرف على الصوت غير متوفر. ثبّت تطبيق Google أو اكتب الأمر.");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_SPEECH || res != RESULT_OK || data == null) return;
        ArrayList<String> r = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (r != null && !r.isEmpty()) run(r.get(0));
    }

    private void run(String text) {
        bubble(text, true);
        try {
            execute(Command.parse(text));
        } catch (Exception e) {
            reply("ما قدرت أنفذ الأمر على هاد الجهاز.");
        }
    }

    private void execute(Command c) throws Exception {
        switch (c.type) {
            case FLASH_ON: torch(true); break;
            case FLASH_OFF: torch(false); break;
            case WA_CHAT:
            case WA_MESSAGE:
            case CALL: withContact(c); break;
            case OPEN_APP: openApp(c.arg); break;
            case SEARCH:
                open("https://www.google.com/search?q=" + Uri.encode(c.arg), "عم دور على " + c.arg);
                break;
            case YOUTUBE:
                open("https://www.youtube.com/results?search_query=" + Uri.encode(c.arg), "يوتيوب: " + c.arg);
                break;
            case TIMER:
                if (c.seconds <= 0 || c.seconds > 86400) { reply("لكم دقيقة المؤقت؟ مثلاً: مؤقت 5 دقايق"); break; }
                reply("ضبطت المؤقت.");
                startActivity(new Intent(AlarmClock.ACTION_SET_TIMER)
                        .putExtra(AlarmClock.EXTRA_LENGTH, c.seconds).putExtra(AlarmClock.EXTRA_SKIP_UI, false));
                break;
            case ALARM:
                if (c.hour < 0) { reply("أي ساعة؟ مثلاً: منبه الساعة 7 الصبح"); break; }
                reply(String.format(Locale.US, "منبه على %d:%02d", c.hour, c.minute));
                startActivity(new Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_HOUR, c.hour).putExtra(AlarmClock.EXTRA_MINUTES, c.minute));
                break;
            case VOLUME_UP: volume(AudioManager.ADJUST_RAISE, "عليت الصوت."); break;
            case VOLUME_DOWN: volume(AudioManager.ADJUST_LOWER, "وطيت الصوت."); break;
            case MUTE: volume(AudioManager.ADJUST_MUTE, "كتمت صوت الوسائط."); break;
            case BATTERY:
                BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
                reply("البطارية " + bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + "%");
                break;
            case TIME:
                reply("الساعة " + new SimpleDateFormat("h:mm", Locale.US).format(new Date()));
                break;
            case WIFI:
                reply("أندرويد ما بيسمح للتطبيقات تشغله لحالها، فتحتلك الإعدادات.");
                startActivity(new Intent(Build.VERSION.SDK_INT >= 29
                        ? Settings.Panel.ACTION_WIFI : Settings.ACTION_WIFI_SETTINGS));
                break;
            case BLUETOOTH:
                reply("فتحتلك إعدادات البلوتوث.");
                startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
                break;
            case SETTINGS:
                reply("فتحت الإعدادات.");
                startActivity(new Intent(Settings.ACTION_SETTINGS));
                break;
            case CAMERA:
                reply("فتحت الكاميرا.");
                startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
                break;
            default:
                reply("ما فهمت. جرب: شغل الفلاش، افتح محادثة احمد، اتصل بسامر، مؤقت 5 دقايق.");
        }
    }

    private void torch(boolean on) throws CameraAccessException {
        CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
        for (String id : cm.getCameraIdList()) {
            Boolean flash = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
            if (flash != null && flash) {
                cm.setTorchMode(id, on);
                reply(on ? "شغلت الفلاش." : "طفيت الفلاش.");
                return;
            }
        }
        reply("ما في فلاش بهالجهاز.");
    }

    private void volume(int direction, String msg) {
        ((AudioManager) getSystemService(AUDIO_SERVICE))
                .adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);
        reply(msg);
    }

    private void open(String url, String msg) {
        reply(msg);
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }

    private void openApp(String name) {
        String[][] aliases = {
                {"واتس", "whatsapp"}, {"فيس", "facebook"}, {"انست", "instagram"}, {"تلغرام", "telegram"},
                {"تليغرام", "telegram"}, {"تلكرام", "telegram"}, {"تلجرام", "telegram"}, {"يوتيوب", "youtube"},
                {"سناب", "snapchat"}, {"تيك", "tiktok"}, {"ماسنجر", "messenger"}, {"كروم", "chrome"},
                {"خرايط", "maps"}, {"خراءط", "maps"}, {"متجر", "play store"}, {"جيميل", "gmail"}};
        String wanted = Command.normalize(name);
        for (String[] a : aliases) if (wanted.contains(a[0])) wanted = a[1];
        String bare = wanted.startsWith("ال") ? wanted.substring(2) : wanted;

        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        ResolveInfo best = null;
        int bestScore = 0;
        for (ResolveInfo r : pm.queryIntentActivities(main, 0)) {
            String label = Command.normalize(r.loadLabel(pm).toString());
            String pkg = r.activityInfo.packageName.toLowerCase(Locale.US);
            int score = label.equals(wanted) || label.equals(bare) ? 4
                    : label.contains(bare) ? 3
                    : pkg.endsWith("." + bare) ? 2
                    : bare.length() > 3 && pkg.contains(bare.replace(" ", "")) ? 1 : 0;
            if (score > bestScore) { best = r; bestScore = score; }
        }
        if (best == null) { reply("ما لقيت تطبيق اسمه " + name); return; }
        reply("فتحت " + best.loadLabel(pm));
        startActivity(pm.getLaunchIntentForPackage(best.activityInfo.packageName));
    }

    private void withContact(Command c) {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            pending = c;
            requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_CONTACTS);
            return;
        }
        Map<String, String> found = find(c.arg, c.type);
        if (found.isEmpty() && !c.alt.isEmpty()) found = find(c.alt, c.type);
        if (found.isEmpty()) {
            reply("ما لقيت " + c.arg + (c.type == Command.Type.CALL ? " بجهات الاتصال." : " بجهات اتصال واتساب."));
            return;
        }
        final List<String> names = new ArrayList<>(found.keySet());
        final Map<String, String> numbers = found;
        if (names.size() == 1) { act(c, names.get(0), numbers.get(names.get(0))); return; }
        new AlertDialog.Builder(this).setTitle("مين قصدك؟")
                .setItems(names.toArray(new String[0]), (d, i) -> act(c, names.get(i), numbers.get(names.get(i))))
                .show();
    }

    /** الاسم -> الرقم. المطابقة التامة تلغي الجزئية. */
    private Map<String, String> find(String query, Command.Type type) {
        boolean call = type == Command.Type.CALL;
        Uri uri = call ? ContactsContract.CommonDataKinds.Phone.CONTENT_URI : ContactsContract.Data.CONTENT_URI;
        String where = call ? null : ContactsContract.Data.MIMETYPE + " IN (?,?)";
        String[] args = call ? null : new String[]{"vnd.android.cursor.item/vnd.com.whatsapp.profile",
                "vnd.android.cursor.item/vnd.com.whatsapp.w4b.profile"};
        String[] cols = {ContactsContract.Data.DISPLAY_NAME, ContactsContract.Data.DATA1};
        Map<String, String> exact = new LinkedHashMap<>(), partial = new LinkedHashMap<>();
        scan(uri, cols, where, args, query, exact, partial);
        // واتساب ما زامن جهات الاتصال: نرجع لأرقام الهاتف
        if (!call && exact.isEmpty() && partial.isEmpty())
            scan(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, cols, null, null, query, exact, partial);
        return exact.isEmpty() ? partial : exact;
    }

    private void scan(Uri uri, String[] cols, String where, String[] args, String query,
                      Map<String, String> exact, Map<String, String> partial) {
        String q = Command.normalize(query);
        try (Cursor cur = getContentResolver().query(uri, cols, where, args, null)) {
            while (cur != null && cur.moveToNext()) {
                String name = cur.getString(0), number = cur.getString(1);
                if (name == null || number == null) continue;
                String n = Command.normalize(name);
                if (n.equals(q)) exact.put(name, number);
                else if ((" " + n).contains(" " + q)) partial.put(name, number);
            }
        }
    }

    private void act(Command c, String name, String number) {
        if (c.type == Command.Type.CALL) {
            reply("رقم " + name + " جاهز، اضغط اتصال.");
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
            return;
        }
        String url = "https://wa.me/" + international(number);
        if (!c.body.isEmpty()) url += "?text=" + Uri.encode(c.body);
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        for (String pkg : new String[]{"com.whatsapp", "com.whatsapp.w4b"}) {
            if (getPackageManager().getLaunchIntentForPackage(pkg) != null) { i.setPackage(pkg); break; }
        }
        reply(c.body.isEmpty() ? "فتحت محادثة " + name : "جهزت الرسالة لـ" + name + "، اضغط إرسال.");
        startActivity(i);
    }

    private String international(String number) {
        if (number.contains("@")) return number.substring(0, number.indexOf('@'));
        String n = PhoneNumberUtils.normalizeNumber(number);
        if (n.startsWith("+")) return n.substring(1);
        if (n.startsWith("00")) return n.substring(2);
        if (n.startsWith("0")) return COUNTRY_CODE + n.substring(1);
        return n;
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        if (req != REQ_CONTACTS || pending == null) return;
        Command c = pending;
        pending = null;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) withContact(c);
        else reply("بدون إذن جهات الاتصال ما فيني لاقي الأشخاص.");
    }

    private void reply(String text) {
        bubble(text, false);
        if (ttsReady) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "r");
    }

    private void bubble(String text, boolean mine) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(17);
        t.setTextColor(Color.WHITE);
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        t.setBackground(round(mine ? "#0F766E" : "#1E293B"));
        LinearLayout.LayoutParams p = margins(-2, -2);
        p.gravity = mine ? Gravity.START : Gravity.END;
        chat.addView(t, p);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private Button button(String text, String color) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        b.setBackground(round(color));
        b.setPadding(dp(14), 0, dp(14), 0);
        return b;
    }

    private GradientDrawable round(String color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor(color));
        g.setCornerRadius(dp(18));
        return g;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams margins(int w, int h) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(4), dp(4), dp(4), dp(4));
        return p;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
