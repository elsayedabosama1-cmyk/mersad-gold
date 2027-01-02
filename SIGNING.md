# توقيع الإصدار — مرصد الذهب

التوقيع بيحصل **محليًا** على جهاز البناء، مش على GitHub Actions.

## المفتاح

- مفتاح إصدار RSA 4096، صالح لحد ٢٠٥١-١٢-٢٥ (المفتاح الجديد من ٣.٦.٤).
- ملف المفتاح: `mersad-gold-3.6.4.jks` — **خارج المستودع** (ملف محلي/نسخة احتياطية عند المالك). المستودع عام، ومفيش فيه أي مفتاح ولا كلمة سر.
- كلمة السر: في الـvault باسم «مفتاح توقيع مرصد الذهب 3.6.4 — المفتاح الجديد (2026-12-31)».
- `keystore.properties` مستثنى من المستودع (`.gitignore`).

بصمة الشهادة (SHA-256):

```
01:95:4E:7C:62:EC:3E:E5:DE:95:99:99:A8:9F:A1:4B:44:AF:05:2D:B0:8C:76:83:FF:58:2A:48:94:51:8D:81
```

## البناء والتوقيع

```bash
./gradlew bundleRelease     # AAB موقّع (اللي بيترفع للمتجر)
./gradlew assembleRelease   # APK موقّع (للتجربة)
```

المخرجات: `app/build/outputs/bundle/release/app-release.aab` و`app/build/outputs/apk/release/app-release.apk`.

## التحقق بعد البناء

```bash
keytool -printcert -jarfile app-release.aab      # البصمة لازم تطابق اللي فوق
jarsigner -verify app-release.aab
```

## النشر

- المستودع **عام**: https://github.com/elsayedabosama1-cmyk/mersad-gold
- الإصدارات على https://github.com/elsayedabosama1-cmyk/mersad-gold/releases — التحميل من غير تسجيل دخول.
- كل إصدار: تاج `vX.Y.Z` + الأصول المرفقة + Release notes.

> ⚠️ أي نسخة جديدة لازم تتوقّع بنفس المفتاح. الملف من غير كلمة السر مالوش فايدة، والكلمة من غير الملف كده.
