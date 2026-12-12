# SYREX — لعبة ألغاز أندرويد (50 مرحلة)

لعبة ألغاز بواجهة عربية، مبنية بـ HTML/JS داخل WebView. المراحل الخمسون مولّدة بخوارزمية تضمن أن كل مرحلة لها حل.

## بناء ملف APK

### الطريقة 1: Android Studio (الأسهل)
1. ثبّت Android Studio من developer.android.com/studio
2. File ← Open ← اختر هذا المجلد، وانتظر انتهاء Gradle Sync.
3. Build ← Build Bundle(s) / APK(s) ← Build APK(s)
4. الملف الناتج: `app/build/outputs/apk/debug/app-debug.apk`

### الطريقة 2: بدون تثبيت شيء (GitHub Actions)
1. أنشئ مستودعًا جديدًا على GitHub وارفع محتويات هذا المجلد (بما فيه `.github`).
2. افتح تبويب Actions ← "Build SYREX APK" ← انتظر اكتمال التشغيل.
3. نزّل `SYREX-apk` من قسم Artifacts، وفيه ملف APK.

### الطريقة 3: سطر الأوامر
مع JDK 17 وAndroid SDK (متغير `ANDROID_HOME`):
```
gradle assembleDebug
```

## التثبيت على الهاتف
انقل APK إلى الهاتف وافتحه، وفعّل "التثبيت من مصادر غير معروفة" إن طُلب.

## للنشر على Google Play
ابنِ حزمة موقّعة (Build ← Generate Signed Bundle / APK) بمفتاح خاص بك.

## تعديل اللعبة
كل منطق اللعبة والواجهة في ملف واحد: `app/src/main/assets/index.html`
- أنماط المراحل وأحجامها: الدالة `cfg`
- عدد التبديلات (الصعوبة): المتغير `k` في `makeLevel`
