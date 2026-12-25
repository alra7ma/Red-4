# قواعد المشروع الإلزامية (AGENTS.md)

## 1. البنية وتقسيم الملفات
- مسؤولية واحدة لكل ملف: الهدف **400 سطر** والسقف **500 سطر**.
- عند الحاجة لتقسيم ملف كبير، احتفظ بالواجهة العامة الأصلية كـ Facade دون تغيير أي `testTag` أو معرّف مورد أو نص أو سكربت داخلي.
- استخرج أي منطق يتكرر أكثر من مرتين إلى دالة أو ملف مشترك.

## 2. التوثيق الموحّد
- ملف `AGENTS.md` هو المرجع الوحيد لقواعد المشروع؛ لا تُكرّر القواعد في ترويسات الكود.
- ملف `README.md` مختصر وهيكلي (أقل من 150 سطراً قدر الإمكان) ولا يُحدَّث إلا عند تغييرات جوهرية في المزايا أو البنية أو التوقيع.
- ملف `CHANGELOG.md` مستقل، ويُضاف إليه **سطر واحد موجز بالتاريخ** لكل دفعة برمجية مكتملة.

## 3. السياق والنظافة
- استخدم `grep` وقراءة نطاقات أسطر محددة بدلاً من قراءة الملفات الضخمة أو `CHANGELOG.md` كاملة.
- يُحظر إبقاء أصول أو ملفات بلا مرجع أو مجلدات فارغة داخل شجرة المصدر.

## 4. التحقق والبناء
- شغّل اختبارات الوحدة (`./gradlew :app:testDebugUnitTest`) والبناء (`compile_applet` أو `./gradlew :app:assembleDebug`) بعد تعديلات الكود أو في نهاية الدفعة فقط، وتجاوزهما للتعديلات التوثيقية البحتة.
- حافظ على الكاش التزايدي لـ Gradle وتجنّب `clean` إلا للضرورة.

## 5. الهوية والتوقيع والأمان
- **لا تغيّر** `applicationId` (`com.aistudio.redcounter.vfnmrx`) أو `namespace` (`com.example`).
- **لا تخفّض** `versionCode` (حالياً `1`).
- **لا تحذف أو تعيد توليد** `debug.keystore.base64` و**لا تُزِل** `!debug.keystore.base64` من `.gitignore`.
- **لا تعدّل أو تحذف** `signingConfigs` (`release`, `debugConfig`) أو إسنادها داخل `buildTypes` في `app/build.gradle.kts`، ولا خطوة فك التوقيع في `.github/workflows/blank.yml`.
- **لا تخزّن أو تنشر** أي أسرار أو محتويات `debug.keystore.base64` أو `.jks` أو `.env` داخل الكود أو `README.md` أو `CHANGELOG.md` أو `local.properties`.
- **إعدادات الحجم لهاتف Vivo V25e (ثابتة للنسخ القادمة):** أبقِ `ndk.abiFilters` على `arm64-v8a` فقط، و`isDebuggable = false` مع `isMinifyEnabled = true` و`isShrinkResources = true` و`isCrunchPngs = true` في `debug` و`release`، و`android.enableR8.fullMode=true` في `gradle.properties`، و`-allowaccessmodification` و`-repackageclasses ''` في `app/proguard-rules.pro`، ولا تُعِد إضافة كثافات الأيقونات المنخفضة (`mdpi`/`hdpi`/`xhdpi`).

## 6. دورة حياة WebView والخدمات الخلفية
- اجعل تدمير `WebView` آمناً وغير متكرر (idempotent) عبر `disposeSafely`.
- امنع التدمير المتداخل داخل `onRenderProcessGone` (استخدم `SafeTeardownWebViewClient` بدون إعادة تدمير داخلية).
- حافظ على أولوية العرض النشط (`RENDERER_PRIORITY_IMPORTANT`) وتجنّب `RENDERER_PRIORITY_WAIVED` أثناء العرض النشط أو الاستخدام المتكرر.
- افحص بقاء العرض حياً (`webViewAlive` أو مطابقة المرجع `reusableWebView === webView`) قبل استدعاء JavaScript أو تحديث الحالة.
- ألغِ جميع المهام والـ Coroutines والمستمعات في `onDispose` و`onDestroy`.

## 7. تنسيق العربية (RTL / BiDi)
- ابدأ كل فقرة عربية بالمحرف الفعلي `U+2067` (RLI) وأنهها بالمحرف الفعلي `U+2069` (PDI).
- اعزل كل كلمة إنجليزية أو اسم ملف أو مسار أو رمز أو كود أو نص خطأ أو وحدة لاتينية بين المحرف الفعلي `U+2066` (LRI) و`U+2069` (PDI).
- استخدم المحارف الخفية الفعلية داخل النص نفسه وليس رموزها المكتوبة.
- لا تستخدم علامات الكود المضمّنة (`) حول الكلمات المعزولة داخل الفقرة، والْتزم بهذا التنسيق في جميع الردود العربية القادمة.
