# شَفْرة (SHAFRA) — Android Native (Kotlin + Jetpack Compose)

> «فكّها قبل الفجر.»

تطبيق ألغاز يومي عربي فاخر بلغة **Kotlin** وواجهة **Jetpack Compose** متجاوبة مع الهواتف وأجهزة التابلت أندرويد.

## المميزات
- شاشة **تسجيل الدخول عبر Google** أولاً مع حركة بصرية ناعمة وانتقال سلس للعبة.
- خلفية كونية متحركة بنجوم متلألئة، إطار بنفسجي متوهج، اهتزاز عند الإجابة الخطأ، وانفجار جسيمات ذهبية عند الفوز.
- لغز واحد يومياً يتجدد تلقائياً **الساعة 4 الفجر** بتوقيت المستخدم مع عدّاد تنازلي حي.
- **3 محاولات فقط** لكل لغز + كشف **حل لغز إمبارح** تلقائياً في اليوم التالي.
- تطبيع ذكي للعربية (`ArabicNormalizer`): توحيد الهمزات `أ/إ/آ ← ا`، `ة ← ه`، `ى ← ي`، حذف التشكيل والتطويل، ودعم «ال» التعريف.
- إشعارات ذكية عبر `WorkManager` (**9 الصبح / 12 الضهر / 9 بالليل**) بدون إزعاج الساعة 4 الفجر.
- كارت مشاركة بدون حرق الإجابة.

## البناء والتوقيع على GitHub Actions (من التليفون)
1. أنشئ Repository جديد على GitHub وارفع ملفات المشروع دي.
2. ادخل على **Settings → Secrets and variables → Actions → New repository secret** وأضف الـ 4 متغيرات من ملف `shafra-keystore-secrets.txt`:
   - `ANDROID_KEYSTORE_BASE64`
   - `ANDROID_KEYSTORE_PASSWORD`
   - `ANDROID_KEY_ALIAS`
   - `ANDROID_KEY_PASSWORD`
3. ادخل على تبويب **Actions** وشغّل **Build & Sign Shafra Android**.
4. نزّل `shafra-release-apk` للتجربة على موبايلك والتابلت، أو `shafra-release-aab` للرفع على Google Play.

**مهم جداً:** لا ترفع ملف `.jks` أو `keystore.properties` جوه الريبو أبداً!

## إضافة الـ 5,000 لغز
ضع ملف الـ 5,000 لغز بنفس تنسيق `app/src/main/assets/sample_riddles.json` وشغّل:
```bash
python3 scripts/validate_riddles.py path/to/riddles_5000.json
```
