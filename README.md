# أرقام فودافون (Vodafone Numbers)

تطبيق أندرويد مبني بلغة **Kotlin** و**Jetpack Compose (Material Design 3)** لمراقبة العداد الإجمالي للأرقام (فودافون ريد وغيرها)، واستخراج وفرز الأرقام المميزة، مع تنبيهات فورية تتخطى الوضع الصامت وعدم الإزعاج (عدا وقت النوم)، ومخططات بيانية تفاعلية، وزر عائم، وويدجت متعددة، ونسخ احتياطي واسترجاع تلقائي ويدوي.

> **قاعدة توثيق إلزامية:** عند إجراء **أي تغيير** في ملفات التطبيق (ميزة، تعديل واجهة، إصلاح خطأ، إعداد بناء، أو حتى تفصيلة صغيرة أو ملاحظة/تحذير)، **يجب** توثيقه فوراً في هذا الملف (`README.md`) قبل إنهاء العمل أو الرفع إلى GitHub. هذه القاعدة مُسجَّلة أيضاً داخل `AGENTS.md` وفي ترويسة `RedCounterApp.kt`.

---

## 1. هوية التطبيق ومعلومات التثبيت والتحديث فوق النسخة القديمة

لضمان **تثبيت كل نسخة جديدة فوق النسخة القديمة مباشرة دون حذفها ودون فقدان البيانات**، يجب أن تبقى القيم التالية ثابتة تماماً وعدم تغييرها أو حذفها أبداً:

| البند | القيمة الحالية | المرجع في المشروع |
|---|---|---|
| اسم التطبيق الظاهر على شاشة المستخدم (`app_name`) | `أرقام فودافون` | `app/src/main/res/values/strings.xml` |
| اسم التطبيق في المنصة (`metadata.json`) | `Vodafone Numbers` | `metadata.json` |
| اسم المشروع (`rootProject.name`) | `Vodafone Numbers` | `settings.gradle.kts` |
| معرّف الحزمة (`applicationId`) | `com.aistudio.redcounter.vfnmrx` | `app/build.gradle.kts` |
| مساحة الأسماء (`namespace`) | `com.example` | `app/build.gradle.kts` |
| رقم الإصدار الداخلي (`versionCode`) | `1` (يجب زيادته فقط عند الحاجة، ولا يُخفَّض أبداً) | `app/build.gradle.kts` |
| اسم الإصدار (`versionName`) | `1.0` | `app/build.gradle.kts` |
| أقل إصدار أندرويد (`minSdk`) | `24` (Android 7.0) | `app/build.gradle.kts` |
| الإصدار المستهدف (`targetSdk` / `compileSdk`) | `36` (`minorApiLevel = 1`) | `app/build.gradle.kts` |
| لغة التجميع / JVM | Java `11` (`sourceCompatibility` / `targetCompatibility`) | `app/build.gradle.kts` |
| اللغات المُضمَّنة (`localeFilters`) | `ar`, `en` | `app/build.gradle.kts` |
| ملف البناء الناتج محلياً | `app/build/outputs/apk/debug/` (وفي AI Studio: `.build-outputs/app-debug.apk` بحجم **~4.7 MB** / `4,877,287` بايت) | Gradle / AI Studio |
| ملف البناء في GitHub Actions | `dist/Vodafone-Numbers.apk` (يُرفع كـ Artifact باسم `Vodafone-Numbers-APK` لمدة 31 يوماً) | `.github/workflows/blank.yml` |

### بصمات التوقيع الرسمية (`debug.keystore` / `debug.keystore.base64`)

هذه هي بيانات شهادة التوقيع الفعلية المستخرجة من `debug.keystore.base64` (ومطابِقة تماماً لملف `debug.keystore` بايت ببايت):

| البند | القيمة |
|---|---|
| نوع المخزن | `PKCS12` |
| الاسم المستعار (`keyAlias`) | `androiddebugkey` |
| المالك والمُصدِر (`Owner` / `Issuer`) | `CN=Android Debug, O=Android, C=US` |
| الرقم التسلسلي (`Serial number`) | `653077d2e52228e7467d431f31a22386` |
| تاريخ الإصدار (`Creation date`) | `Dec 22, 2026` |
| صالح من (`Valid from`) | `Mon Dec 21 03:47:03 UTC 2026` |
| صالح حتى (`Valid until`) | `Sat May 09 03:47:03 UTC 2054` |
| خوارزمية التوقيع | `SHA256withRSA` |
| المفتاح العام | `2048-bit RSA key` (X.509 `Version: 3`) |
| **بصمة SHA-1** | `9F:89:E8:28:25:26:7A:59:64:0F:3F:98:5D:28:91:9B:A8:85:9F:48` |
| **بصمة SHA-256** | `A3:A4:6E:70:C3:55:CB:5D:FE:B4:CE:EC:42:0C:4F:F0:0E:C2:09:46:D2:61:C0:8A:A8:73:BB:6E:5F:4A:77:83` |
| `sha256sum debug.keystore` | `daea2f106374c1e70ab359b24c48c4118e772174710125c1c679764fd7b3f555` (`2.6K`) |
| `sha256sum debug.keystore.base64` | `efe3f1ec8ec47d2c3f3ccc49a09adfb23eb45b113f7687ea5a1acf0b4d73425a` (`3.5K`) |

> **أمان الملفات:** لا تُلصَق محتويات `debug.keystore.base64` أو أي ملفات `.jks` أو `.env` داخل `README.md`. ملف `debug.keystore` مُستبعد في `.gitignore`، بينما يبقى `debug.keystore.base64` مُتتبَّعاً في المستودع عبر `!debug.keystore.base64`.

### شروط ضمان التحديث فوق النسخة القديمة بدون حذف

1. **إبقاء `applicationId` ثابتاً:** `com.aistudio.redcounter.vfnmrx`.
2. **استراتيجية التوقيع الحتمية رباعية المراحل في `.github/workflows/blank.yml`:** يختار مسار العمل `debug.keystore` بالترتيب التالي دون إفشال البناء عند غياب السر أو الملف ما دام الكاش مفعّلاً:
   1. سر GitHub Actions باسم `DEBUG_KEYSTORE_BASE64` (مع تنظيف المسافات والأسطر عبر `tr -d '[:space:]'` قبل `base64 -d`).
   2. ملف `debug.keystore.base64` في جذر المستودع إن وُجد (مع `tr -d '[:space:]'` قبل `base64 -d`).
   3. استعادة `.ci-cache/debug.keystore` عبر `actions/cache/restore@v5` بمفتاح ثابت خاص بالمشروع (`vodafone-numbers-debug-keystore-v1`).
   4. التوليد لمرة واحدة عند الغياب (`keytool -genkeypair`؛ `PKCS12`، `RSA` `2048`، صلاحية `10000` يوم، `CN=Android Debug,O=Android,C=US`) مع الحفظ الفوري في الكاش عبر `actions/cache/save@v5` عند `save_cache == 'true'`.
   - **إبقاء الكاش نشطاً:** يعمل جدول `schedule: - cron: '0 3 */5 * *'` ومهمة مستقلة `keep-keystore-cache` (`if: github.event_name == 'schedule'`) لاستدعاء `actions/cache/restore@v5` فقط وتجديد صلاحية الكاش قبل مهلة 7 أيام، بينما تُحرَس مهمة البناء بشرط `if: github.event_name != 'schedule'`.
   - **قيود الكاش المهمة:** قد يُحذف كاش GitHub Actions إذا توقّفت الجدولة بعد **60 يوماً بلا نشاط** في المستودع أو عند امتلاء سعة الكاش البالغة **`10 GB`**؛ لذلك يبقى السر **`DEBUG_KEYSTORE_BASE64`** هو الضمان الدائم على المدى الطويل.
3. **عدم تعديل `signingConfigs` (`release` / `debugConfig`) أو إسنادها في `buildTypes` داخل `app/build.gradle.kts`.**
4. **عدم تخفيض `versionCode`** (لا مشكلة في بقائه `1` طالما التطبيق مثبّت بنفس التوقيع، ولكن يُفضَّل زيادته تدريجياً عند إصدار نسخ رسمية).
5. **سبب رسالة «لم يتم تثبيت التطبيق لأن حزمة التثبيت تتعارض مع حزمة حالية»:** تظهر هذه الرسالة في أندرويد عند محاولة التثبيت فوق نسخة سابقة موقَّعة بمفتاح **مختلف**. عند اختلاف التوقيع، احذف النسخة القديمة **مرة واحدة فقط (بعد أخذ نسخة احتياطية)** ثم ثبّت النسخة الموقَّعة بالمفتاح الموحَّد؛ وبعدها ستُثبَّت جميع التحديثات اللاحقة فوقها مباشرة دون حذف أو فقدان بيانات.
6. **توافق إعداد `release`:** يعتمد `signingConfigs.release` على متغيرات البيئة `KEYSTORE_PATH` (أو `${rootDir}/my-upload-key.jks`) و`STORE_PASSWORD` و`KEY_PASSWORD` مع `keyAlias = "upload"`.

### التحقق اليدوي من تطابق البصمة

```bash
TMPKS=$(mktemp)
base64 -d debug.keystore.base64 > "$TMPKS"
keytool -list -v -keystore "$TMPKS" -storepass android -alias androiddebugkey
sha256sum debug.keystore.base64 "$TMPKS"
rm -f "$TMPKS"
```

---

## 2. المزايا والسلوكيات الحالية للتطبيق (بأدق التفاصيل)

### أ. المراقبة والخلفية والتنبيهات
- **مراقبة فورية ومستمرة:** خدمة `RedMonitorService` (`foregroundServiceType="dataSync"`, `stopWithTask="false"`) مع `ServiceWatchdogReceiver` و`MonitorBootReceiver` (تستعيد المراقبة عند `BOOT_COMPLETED`, `QUICKBOOT_POWERON`, `MY_PACKAGE_REPLACED`).
- **تخطي الوضع الصامت وعدم الإزعاج عند الضخ المفاجئ + الإيقاف بأزرار الصوت + الاهتزاز المباشر:**
  - مشغّل مخصص `AlarmAlertSoundPlayer` يستخدم مجرى الصوت `USAGE_ALARM` (المنبّه) لتشغيل نغمة التنبيه حتى لو كان الهاتف صامتاً أو في وضع عدم الإزعاج.
  - يشغّل **الاهتزاز مباشرة** عبر `VibratorManager` / `Vibrator` بسمة `USAGE_ALARM` (و`VibrationAttributes` على Android 13+) متى كان خيار «الاهتزاز» مفعلاً في الإعدادات، حتى على الأجهزة التي تكتم اهتزاز قناة الإشعار عند ضبط `setSound(null, null)`.
  - **إيقاف فوري للرنين والاهتزاز عند الضغط على زر رفع الصوت أو خفض الصوت:**
    - أثناء فتح التطبيق: عبر `MainActivity.dispatchKeyEvent`.
    - في الخلفية أو قفل الشاشة: عبر مستمع `android.media.VOLUME_CHANGED_ACTION` داخل `AlarmAlertSoundPlayer` (مع مهلة حماية `450ms` لتجاهل رفع الصوت البرمجي الابتدائي).
  - قناة إشعار التنبيه مهيّأة بـ `setBypassDnd(true)` في `NotificationHelper.kt`.
  - **الاستثناء الوحيد:** وضع النوم / ساعات الهدوء (`QuietHoursHelper`) في الإعدادات يمنع إطلاق الصوت والاهتزاز خلالها.
  - يعتمد على إذني `MODIFY_AUDIO_SETTINGS` و`VIBRATE`.
- **الزر العائم (Floating Overlay) وبطاقة الصلاحيات الموحّدة في الرئيسية:**
  - خدمة `FloatingCounterOverlayService` (`foregroundServiceType="specialUse"`).
  - أصبحت قيمة `floatingOverlayEnabled` الافتراضية **`true`** في `MonitorPreferences` و`SettingsDataStore` وبديل `LocalBackupHelper.parse`، ويُشغَّل الزر العائم تلقائياً فور فتح التطبيق (`RedCounterApp` و`MonitorViewModel.checkOnAppOpen`) أو فور منح إذن الظهور فوق التطبيقات الأخرى (`RedCounterAppShell` في `ON_RESUME`) دون الحاجة للدخول إلى الإعدادات.
  - تم دمج بطاقتَي الصلاحيات في الصفحة الرئيسية (`DashboardComponents.kt` و`DashboardScreen.kt`) داخل **بطاقة واحدة موحّدة** (`UnifiedPermissionsStrip` / `unified_permissions_strip`) تجمع أزرار: **«الزر العائم»**، **«استثناء البطارية»**، **«العمل في الخلفية»** (عند تفعيل تقييد الخلفية عبر `ActivityManager.isBackgroundRestricted` على Android 9+)، **«منع إيقاف النشاط»**، و(عند الحاجة) بيانات الخلفية والإشعارات — مع بقاء خيار العودة التلقائية للرئيسية عبر `PermissionReturnWatcher`.
  - **الفتح التلقائي التسلسلي لشاشات الأذونات الثلاث عند بدء التشغيل (`StartupPermissionFlow.kt` و`RedCounterAppShell.kt`):** بعد انتهاء الاستعادة التلقائية وإشعار الإشعارات وإعداد المجلد/التعريف، يقوم التطبيق تلقائياً بفتح شاشات الأذونات الناقصة تباعاً (مرة واحدة لكل تشغيلة لتجنّب التكرار): (1) نافذة **استثناء البطارية** (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`)، ثم (2) شاشة **الظهور فوق التطبيقات الأخرى** (لتفعيل الرجوع التلقائي السريع على Android 10+)، ثم (3) نافذة **«منع إيقاف نشاط التطبيق مؤقتاً»** المؤدية إلى صفحة معلومات التطبيق.
  - تم نقل مفتاح تفعيل/تعطيل الزر العائم إلى **أقصى أسفل مربع «فودافون ريد»** داخل الإعدادات (`SettingsMonitoringSection.kt`).
  - **مربع معاينة وتحكم مدمج أسفل المفتاح (`FloatingOverlayCustomizerCard`):** أُلغي الإشعار المؤقت الذي كان يظهر لمدة 3 ثوانٍ أعلى الشاشة (`floating_overlay_hint_notice`) واستُبدل ببطاقة هادئة مضمّنة تظهر مباشرةً أسفل مفتاح «العداد العائم» عند تفعيله، وتضم معاينة حية ومنزلقَي **الحجم (`75%–135%`)** و**الشفافية (`40%–100%`)** مع زر «إعادة الضبط» عند التعديل وحفظهما في `SettingsDataStore` و`LocalBackupHelper` وتطبيقهما فورياً داخل `FloatingCounterOverlayService`.
- **اللوحة السريعة والويدجت:**
  - زر `MonitorQuickTileService` في شريط الإعدادات السريعة.
  - 5 ويدجت رئيسية: `CounterCompactWidgetProvider`, `CounterLargeWidgetProvider`, `CounterExtraLargeWidgetProvider`, `CounterRateWidgetProvider`, `CounterMultiBoardWidgetProvider` مع `WidgetActionReceiver`.
- **ملخص الصباح:** `MorningSummaryReceiver` + `MonitorMorningSummaryHelper`.
- **النسخ الاحتياطي التلقائي واليدوي:**
  - عند تثبيت التطبيق وتشغيله لأول مرة (`RedCounterApp.attemptAutoRestoreOnLaunch`)، يقوم باستيراد **جميع** ملفات النسخ الاحتياطية الموجودة داخل مجلد «عداد الأرقام» (بدمج زمني عبر `importMultipleBackupPayloads` بوضع `REPLACE`) مباشرةً، بدلاً من الاكتفاء بملف واحد فقط.
  - على Android 11+ (عند عدم توفر صلاحية قراءة مباشرة للمجلد بعد التثبيت)، يظهر طلب ربط المجلد لمرة واحدة بعد التثبيت (ومتابَعاً براية `fresh_install_import_prompted`)؛ وفور اختيار مجلد «عداد الأرقام» تُستورَد جميع النسخ داخله مباشرةً مع الإعدادات ونغمة التنبيه.
  - يتم جدولة نسخة احتياطية تلقائية فورية عند **كل فتح للتطبيق** (العودة من الخلفية عبر `onActivityStarted`، والتشغيل البارد مباشرةً بعد انتهاء فحص الاستعادة الأولي في `RedCounterApp.onCreate()` لحماية النسخ السابقة على التثبيت الجديد)، ومؤجلة (`AUTO_BACKUP_DEBOUNCE_MS = 10_000L`) عند تغيّر البيانات، وفورية عند إغلاق الواجهة إلى الخلفية، بالإضافة إلى **نسخة احتياطية مجدولة على رأس كل ساعة (`HH:00:00`)** عبر `HourlyBackupScheduler` و`HourlyBackupReceiver` (تُحدّث `auto_backup_latest.json` و`auto_backup_snapshot.json` وتُعاد جدولتها تلقائياً بعد كل تشغيل وعند تشغيل التطبيق أو إعادة تشغيل الهاتف عبر `MonitorBootReceiver`).
  - زر **«استيراد كل النسخ في المجلد»** يستورد السجلات والبيانات مباشرة داخل التطبيق **بدون فتح شاشة معاينة** (بوضع `REPLACE` إذا لم تكن هناك بيانات بعد، وبوضع `MERGE` عند وجود بيانات حالية).
  - في الإعدادات: تم **حذف زر «فتح مجلد النسخ الاحتياطية»** عند ربط المجلد، وتم تغيير اسم زر **«استيراد عدة نسخ»** إلى **«استيراد»** بعرض متوازن مع زر «تصدير».
  - **تضمين واسترجاع نغمات التنبيه الصوتية المخصصة (`AlertToneStorageHelper`):** لكل عداد (**فودافون ريد** و**فودافون فليكس**) نغمة تنبيه مستقلة قابلة للاختيار والمعاينة وإعادة الضبط داخل قسمه في الإعدادات (`CounterAlertToneRow`) بعد إزالة منتقي النغمة من الإعدادات العامة. عند اختيار ملف صوتي أو عند التصدير، تُنسخ كل نغمة داخلياً في `filesDir/alert_tones/` بملف مستقل (`slotKey`) وتُضمَّن فعلياً داخل ملف النسخة الاحتياطية JSON ضمن `counterAlertToneData` (مع الإبقاء على `alertToneData` للتوافق مع النسخ الأقدم). وعند الاستيراد (مفرد أو متعدد أو استرجاع تلقائي)، تُفكّ كل نغمة وتُحفظ داخل مساحة التطبيق وتُلغى راية `needsAlertToneSelection`، مع دعم الوراثة الثلاثية في `CounterConfig` (`null` يرث النغمة العامة القديمة، `""` يعني الافتراضية صراحةً، وقيمة غير فارغة تعني نغمة خاصة بالعداد).
  - في الاستيراد المتعدد، إذا لم تتضمن أحدث نسخة `alertToneData`، تُستردّ النغمة المضمَّنة من أحدث نسخة سابقة تحتويها ضمن الدفعة.
  - **تضمين واسترجاع بيانات المستخدمين والرقم السري (`LocalBackupHelper` v6):** تحفظ النسخة الاحتياطية (التلقائية واليدوية) قائمة المستخدمين (`reserveUsers`: الاسم الأول، الاسم الأخير، الرقم القومي، وخيار إثبات الدفع) وبصمة الرقم السري المملّحة (`reserveUsersPin`: `saltBase64` + `hashBase64`) مع إعادة تشفير بيانات المستخدمين محلياً فور الاستعادة عبر `SecurePrefsCrypto`. تتضمن نافذتا الاستيراد المفرد والمتعدد خيار **«بيانات المستخدمين»** (`backup_cat_users` / `batch_backup_cat_users`)؛ في وضع **الاستبدال** تُستبدل البيانات، وفي وضع **الدمج** يُضاف المستخدمون غير الموجودين دون تكرار الرقم القومي مع عدم استبدال الرقم السري الحالي إن وُجد، مع توافق كامل مع النسخ الأقدم التي لا تحتوي `reserveUsers`.
  - **الرجوع التلقائي إلى الشاشة الرئيسية بعد تفعيل صلاحيات النظام (`PermissionReturnWatcher`):** عند فتح صفحات «إظهار فوق التطبيقات الأخرى» أو «إيقاف نشاط التطبيق مؤقتاً عند عدم استخدامه» أو «معلومات عن التطبيق» أو استثناء البطارية أو البيانات غير المقيدة، يراقب التطبيق تغيّر حالة الإذن (`false → true`) ويعيد فتح `MainActivity` مباشرةً على تبويب الرئيسية (`AppTab.DASHBOARD`). لصلاحية «إظهار فوق التطبيقات الأخرى» يستخدم التطبيق فتحاً مباشراً للإعدادات بدون `startActivityForResult`، مع إزالة راية `FLAG_ACTIVITY_REORDER_TO_FRONT` المتعارضة مع `FLAG_ACTIVITY_CLEAR_TOP`، وإضافة مراقبة فورية عبر `AppOpsManager.OnOpChangedListener` وفحص `Settings.canDrawOverlays || AppOpsManager` وإعادة محاولة عبر `PendingIntent` (`MODE_BACKGROUND_ACTIVITY_START_ALLOWED` على Android 14+) مع إلغاء المراقبة فوراً عند العودة (`ON_RESUME`) أو بعد 120 ثانية.

### ب. الرسم البياني في الصفحة الرئيسية
- **شريط أزرار الفلتر (`TelemetrySparkline.kt` + `ChartFilterComponents.kt`):**
  - الصف الأول: `الكل` (`ALL`) • `آخر 24 ساعة` (`LAST_24H`) • `آخر زيادة` (`SINCE_LAST_SURGE` — تم تغيير الاسم من «منذ آخر زيادة» وتبديل موقعه مع «مخصص»).
  - الصف الثاني: `مخصص` (`CUSTOM` — بدون أيقونة) • `بدون نقاط` (`chart_toggle_hide_dots` — بدون أيقونة) • `فواصل الأيام` (`chart_toggle_day_dividers` — بلون أخضر زمردي `SignalEmerald`).
  - نافذة **`مخصص`** (`CustomChartFilterDialog`) تدعم ثلاث وحدات:
    - **الأيام (`DAYS`):** `1, 2, 3, 5, 7, 10, 15, 20` (يوم واحد، يومان، 3، 5، 7، 10، 15، 20).
    - **زيادة كبيرة (`LARGE_INCREASES` — بدلاً من الساعات):** اختيارات سريعة `1` إلى `10` مع حد أقصى **`100`** (تم رفعه من `10` لإتاحة عرض أكثر من 10 زيادات كبيرة عبر زر `+` أو الإدخال اليدوي) وتنسيق لاحقة مختصر (`زيادة` / `يوم` / `قراءة`) لمنع تداخل النص مع زر `+` (مع تمرير `minAlertDelta` و`excludedSurgeTimestampsMs` لضمان مطابقة عدد القراءات المعايَنة داخل النافذة).
    - **عدد القراءات (`READINGS`):** `5, 10, 20, 50, 100, 150, 250, 500, 750, 1000`.
  - **العرض التلقائي عند فتح التطبيق:** يبدأ المخطط على **`آخر زيادة`** (`ChartTimeWindow.SINCE_LAST_SURGE`) مع تفعيل **`فواصل الأيام`** (`true`) و**`بدون نقاط`** (`true`).
  - **الأعمدة الرأسية وتسميات المحور الأفقي (`TelemetryChartCanvas.kt` + `ChartPrecisionMath.kt`):**
    - يتكيّف عدد الأعمدة الرأسية تلقائياً بين **`6` و`12` عموداً** حسب المدة المعروضة (`computeAdaptiveXAxisColumnCount(...)`).
    - أعمدة رأسية أوضح (`1.0.dp` متصلة بلون `onSurfaceVariant` شفافية `0.28f` فاتح / `0.36f` داكن) وتسميات تاريخ/وقت أوضح وأكبر قليلاً متمركزة تماماً أسفل منتصف كل عمود (`computeCenteredAxisLabelPositions(...)`).
  - **ترتيب عناصر بطاقة «مخطط العداد» وإطارها:** إطار أزرق واضح (`GeminiSapphire` بشفافية `0.50f` وسمك `1.dp` مطابق لوضوح إطار الساعات الذهبية بلون مختلف)، ويظهر أسفل الرسم البياني مباشرةً سطر دلالة الألوان (`LegendDot`) ثم شريط التكبير/التصغير و«توسيع» (`ChartZoomControlBar`) ثم أزرار التنظيف الأربعة مدمجة داخل نفس البطاقة (`SnapshotCleanupButtonsRow`) مع حذف سطر الإرشاد النصي أسفل الشريط وتنسيق كل كلمة في سطر مستقل داخل جميع الأزرار الأربعة.
  - زر `فواصل الأيام` يُظهر/يُخفي الخطوط الخضراء الفاصلة بين الأيام على الرسم البياني العادي وفي وضع ملء الشاشة (`FullscreenChartDialog.kt` / `TelemetryChartCanvas.kt`).
  - جميع الأزرار مبنية بمكون `CenteredChartChip` موحّد بارتفاع لمس لا يقل عن `48.dp`.

### ج. قسم الأرقام المميزة (VIP)
يتألف من 5 تبويبات: **الاستخراج** • **السجل** • **العائلات** • **الإحصاءات** • **الخزنة**.

- **المربع الموحّد لتصفية السجل وتوحيد شكل البطاقات والبحث بأسلوب فودافون (`RegistryTabScreen.kt` و`RegistryCards.kt`):**
  - يظهر أعلى تبويب السجل **مربع واحد موحّد** (`registry_first_run_scope_row`) للتبديل الفوري بين أوضاع العرض مع عدّاد أسفل كل خيار:
    - في **«أول جولة بعد الزيادة»** (`isFirstRunAfterIncrease == true`): يعرض **4 أزرار** (شبكة 2×2): **`كل الأرقام`** (`registry_filter_all_numbers`)، **`كل الأرقام الجديدة`** (`registry_filter_all_new_numbers`)، **`كل الأرقام المقبولة`** (`registry_filter_all_accepted`)، و**`الأرقام الجديدة المقبولة`** (`registry_filter_new_only`).
    - في **الجولات العادية** (`isFirstRunAfterIncrease == false`): يعرض **زرّين فقط**: **`كل الأرقام`** (`registry_filter_all_numbers`) و**`الأرقام المقبولة فقط`** (`registry_filter_all_accepted`).
  - أُزيل الزر الأزرق المنفصل ونافذة `AddedAfterSurgeNumbersDialog` بعد دمج عرض الأرقام الجديدة (المقبولة والمرفوضة) مباشرةً داخل السجل.
  - **توحيد شكل الأرقام في الأوضاع الأربعة والترتيب المرن:** تُعرض جميع الأوضاع بنفس تصميم البطاقات المسطّح والموحّد (`AnalyzedNumberCard`). عند اختيار **`كل الأرقام`** أو **`كل الأرقام الجديدة`** يظهر شريط **`registry_sort_bar`** بثلاثة خيارات للترتيب: **`تصاعدي`** (`ASCENDING`)، **`المقبول أولاً`** (`ACCEPTED_FIRST` — مع ترتيب المقبولة تصاعدياً والمرفوضة تصاعدياً)، و**`المرفوض أولاً`** (`REJECTED_FIRST` — مع ترتيب المرفوضة تصاعدياً والمقبولة تصاعدياً).
  - **شارة مقبول / مرفوض:** عند اختيار **`كل الأرقام`** أو **`كل الأرقام الجديدة`** تظهر شارة واضحة داخل كل بطاقة (**`مقبول • ...`** أو **`مرفوض`**) مع إعطاء الأرقام المرفوضة إطاراً وشريطاً جانبياً بلون الخطأ حتى لو كانت جديدة الآن.
  - **مربع بحث بأسلوب فودافون أسفل أزرار التصفية (`registry_search_bar`):** حقل رقمي يقبل الأرقام فقط (بما فيها تحويل الأرقام العربية `٠-٩` تلقائياً بحد أقصى 11 رقماً) بنص **`اكتب رقم`**، وبجوار زر المسح (المنقول يساراً بمحاذاة الفاصل مع الحفاظ على هدف لمس `48dp` عبر `registry_search_clear`) يظهر **مربع عدّاد إجمالي الأرقام المعروضة** (`registry_displayed_count_badge`) بنفس تصميم مربع «حجز»، وقائمة منسدلة على اليسار (`registry_search_mode_button`) للتبديل بين **`الرقم يشمل`**، **`الرقم يبدأ بـ`**، و**`الرقم ينتهي بـ`**، وتُطبَّق التصفية على الوضع النشط أياً كان.
  - **تكبير خط الأرقام لأقصى حد تلقائياً في سطر واحد مع تقريب الأزرار (`VisualAnatomy.kt`، `RegistryCards.kt`، `FamilyExplorerSection.kt`، `VaultTabScreen.kt`):** حُذف زر تغيير حجم الخط (`TT`) وكل ملحقاته، وضُبطت بطاقات الأرقام لإبقاء **الرقم + `حجز` + النجمة + النسخ في سطر واحد دائماً** مع تقريب العناصر الثلاثة من بعضها وتقليل الحواشي الأفقية، وتكبير خط الرقم تلقائياً عبر `onSizeChanged` و`TextMeasurer` إلى **أقصى حجم ممكن** (`11.sp..26.sp` بخطوات `0.5.sp` وبدون قص أو التفاف) في السجل والإحصاءات والعائلات والخزنة.
  - **تمييز الخانات المتغيرة في السلاسل والأزواج (`VisualAnatomy.kt`، `FamilyExplorerSection.kt`، `VipColors.kt`):** تُحسَب مواضع الأرقام المتغيرة داخل كل سلسلة أو زوج (`computeVaryingDigitIndices`) وتُمَيَّز الشريحة المتغيرة بتدرّج لوني مرجاني دافئ (`AnatomyStepAccentDark` / `AnatomyStepAccentLight`) وإطار واضح وخط سفلي رفيع محاذٍ للحافة السفلية، مع تمييز الخانة المتغيرة نفسها بوزن ولون أقوى عن الخانة الثابتة داخل نفس الشريحة.
  - يبقى تحديد الجولة المرجعية للمقارنة في `VipRunArchiveSerializer.findPreviousRunBefore(...)` مستنداً إلى الجولة السابقة زمنياً مع إظهار تنبيه عند مقارنة جولة حالية بأرشيف قديم يحفظ المقبول فقط داخل وضع **`كل الأرقام الجديدة`**.

1. **زر «حجز» بجانب كل رقم:**
   - متاح في: **السجل** (`registry_reserve_<number>`)، **العائلات** (`family_..._reserve_<number>`)، **الإحصاءات** (تفاصيل البنود العادية `stats_reserve_<number>` وبنود السلاسل/الأزواج `stats_chain_...` / `stats_pair_...`)، و**الخزنة** (`vault_reserve_btn_<number>`).
   - **لا يظهر زر «حجز» في الخزنة للأرقام التي لم تعد متوفرة في السجل الحالي** (`isUnavailable`).
   - عند الضغط (أو عند **إدخال/لصق رقم هاتف يدوياً داخل خانة «الرقم يشمل» / «اكتب رقم»** أو عند **وجود رقم ظاهر داخل قسم «الأرقام المختارة»** في الصفحة الحية): ينسخ الرقم إلى الحافظة (عند الضغط على زر حجز)، يفتح تبويب الصفحة الحية داخل التطبيق (`LiveWebViewScreen.kt`)، ثم ينفّذ `VodafoneReserveScript.buildReserveNumberJs(phoneNumber, attemptNonce, resumeStage = ...)` بالتسلسل الدقيق التالي (ويكتشف الإدخال اليدوي والرقم المختار عبر `buildDetectSearchInputPhoneJs()`؛ وعند رصد رقم في «الأرقام المختارة» يستكمل الحجز مباشرةً من مرحلة `STAGE_AFTER_CARD_CLICKED` بالضغط على «إختر هذا الخط» مع فتح اختيار المشتري بالتوازي):
     1. **لصق الرقم** في حقل البحث/الفلتر (`الرقم يشمل`) لمرة واحدة لكل محاولة حجز (يدعم حقول 8 و9 و11 رقماً، بما فيها اقتطاع `01` تلقائياً مثل `039991655` دون إعادة اللصق المتكرر).
     2. **الضغط على بطاقة الخط أعلى العداد** (`عدد الخطوط`) عبر تحديد أقرب شريحة خط فوق العداد ومطابقة الرقم وإرسال نقرة متكاملة على الغلاف القابل للنقر.
     3. **الانتظار القصير (`350ms`)** بعد الضغط على الخط مع تمرير فوري (`behavior: "auto"` بدلاً من `smooth`) واستقصاء تكيّفي سريع (`110ms–220ms`) في `LiveWebViewScreen.kt` (وإعادة النقر على شريحة الخط تلقائياً إذا تأخر ظهور الزر السفلي).
     4. **الضغط على زر «إختر هذا الخط» المثبّت أسفل الصفحة** (يبحث في كامل الصفحة وOpen Shadow DOM وsame-origin iframes مع تطبيع الهمزات العربية وتفضيل الأزرار `fixed`/`sticky` أسفل الشاشة فور تفعيلها).
     5. **انتظار فتح صفحة «الباقات» والضغط على زر «إختار باقة»** (مع تفضيل بطاقة `RED+ ESSENTIAL` / `369`–`288` عند تعدد الباقات).
     6. **في صفحة «الملخص»، اختيار «لنفسي» تلقائياً بـ 6 استراتيجيات متدرّجة قبل أي تدخّل يدوي:**
        1. فحص التأكيد المسبق (`isMyselfConfirmedInDom` مع التحقق من حقول الرقم القومي أو `radio`/`aria-pressed='true'`).
        2. التعديل المباشر لعناصر `<select>` الأصلية عبر `selectNativeOption` و`setFrameworkValue` (مع إعادة تعيين `_valueTracker` في React) **دون استدعاء `.click()`** لتفادي فتح نافذة نظام Android.
        3. الضغط على خيار/تبويب/زر «لنفسي» إن كان ظاهراً بالفعل (`findMyselfOptionInPopup` + `selectPopupMyselfOption`) مع استبعاد «لغيري»/«لشخص آخر»/«هدية».
        4. الضغط على زر فتح قائمة «بتشتري لمين؟» ثم إعادة الفحص الفوري في نفس الدورة لعناصر `<select>` أو القوائم المنبثقة التي تُركَّب لحظياً (`DROPDOWN_OPENED_WAITING_MYSELF` / `VERIFYING_MYSELF_SELECTION`).
        5. إرسال لمسة نظام أصلية حقيقية (`isTrusted`) عبر `WebView.dispatchTouchEvent(MotionEvent)` (`dispatchRealWebViewTap`) باستخدام الإحداثيات النسبية `needsRealTap` عند عدم استجابة النقرات الاصطناعية.
        6. محاكاة مفاتيح لوحة المفاتيح (`Space` / `ArrowDown` / `Enter` عبر `dispatchKey`) كخيار احتياطي إضافي.
        - **التدخل اليدوي كخيار أخير فقط:** لا يعيد السكربت `WAITING_USER_MYSELF` ولا يعرض بطاقة «اختر «لنفسي» ثم اضغط هنا» إلا إذا فشلت جميع المحاولات التلقائية (`whoAttemptCount >= 12`).
        - **اختيار المستخدم الذي سيُشترى الخط باسمه فقط (بالتوازي):**
          - إذا وُجد **مستخدم واحد فقط**: يُحدَّد صامتاً وتُملأ بياناته تلقائياً فور تأكيد `MYSELF_SELECTED` عبر `LaunchedEffect(pendingAutoFillUser)`.
          - إذا وُجد **أكثر من مستخدم**: تُفتح نافذة اختيار المشتري (`reserve_user_picker_dialog`) **بالتوازي** فور الضغط على بطاقة الخط ليختار المستخدم صاحب الخط فقط، ثم تُملأ البيانات فوراً لحظة تأكيد «لنفسي».
          - إذا لم يوجد مستخدمون محفوظون: تظهر رسالة إرشادية للإضافة من **الإعدادات ← المستخدمون**.
        - بعد ملء الحقول الثلاثة (**الرقم القومي**، **الاسم الأول**، **الاسم الأخير** مع استبعاد «رقم المصنع» وإعادة تعيين `_valueTracker` في React)، ينتظر السكربت **`PRE_NEXT_CLICK_DELAY_MS = 250ms`** فقط ثم يضغط **«التالى»** (`NEXT_CLICKED_WAITING_PAYMENT`)، ويستقصي بتكيّف سريع (`100ms–170ms`) لاختيار إثبات الدفع (**«تقديم أحد المستندات»** أو **«دفع مبلغ التأمين»**)، ثم تحديد مربع الإقرار (**«أقر على مشاركة بياناتي مع فوداوفن…»** / `فودافون`)، ثم الضغط على **«الذهاب للدفع»** (`DONE`).
        - **الرجوع خطوة بخطوة أثناء الحجز فقط (`resolveReserveBackAction`):** عند الدخول من زر **«حجز»** فقط (`isReserveSessionActive = true`) والضغط على زر الرجوع للخلف، يغلق التطبيق نافذة اختيار المستخدم أولاً إن كانت مفتوحة، ثم يرجع خطوة بخطوة داخل سجل الصفحة (`webView.goBack()` مع إلغاء التعبئة التلقائية المعلّقة وإخفاء البطاقة العائمة)، ولا يعود للرئيسية إلا عند الوصول لبداية السجل. أما الدخول المباشر لتبويب «الصفحة الحية» من الشريط السفلي فيعيد مباشرةً للتطبيق كالمعتاد.
   - **قسم «المستخدمون» المحمي برقم سري في الإعدادات (`SettingsUsersSection.kt` و`ReserveUsersStore.kt`):** يتيح حفظ بيانات عدة مستخدمين (الرقم القومي من 14 رقماً، الاسم الأول، الاسم الأخير، وبند **«بيانات دعم الدفع»**: **«تقديم أحد المستندات»** أو **«دفع مبلغ التأمين»**) وتعديلها وحذفها مع إخفاء جزئي للرقم القومي وإمكانية إظهاره عند الحاجة. تُشفَّر البيانات محلياً عبر `SecurePrefsCrypto` (AES-256-GCM)، ويُحفظ الرقم السري (4–8 أرقام) ببصمة `SHA-256` مملّحة (`12,000` دورة) مع تحقق ثابت الزمن وترميز `android.util.Base64` المتوافق مع API 24+، ويُعاد قفل القسم تلقائياً عند مغادرة الإعدادات (`DisposableEffect`). يتزامن القسم لحظياً عند استيراد نسخة احتياطية (`OnSharedPreferenceChangeListener`) ويجدول نسخاً احتياطياً تلقائياً عند أي تعديل في المستخدمين أو الرقم السري.
   - تظهر رسالة حالة الحجز وتُحدَّث في كل خطوة ثم تُمسح تلقائياً بعد 3.5 ثانية عبر `LaunchedEffect` مرتبط بـ `reserveClearToken` لتجنّب إلغائها المبكر.

2. **قسم العائلات (`FamiliesTabScreen.kt` + `FamilyExplorerSection.kt`):**
   - تُعرض كل سلسلة أو زوج **بدون إطار أو حشوة جانبية** (`FamilyGroupCard` بمؤشر `*_box`) مع شريط عنوان عالي التباين (`primaryContainer` / `onPrimaryContainer`) وأيقونة `Layers` وشارة عدد بارزة (`رقمان`، `3 أرقام`، `4 أرقام`، ...)، ويُفصل بين كل سلسلة وأخرى وبين كل زوج وآخر **خط فاصل أفقي واضح** (`FamilyGroupSeparator` بسمك `2.dp`) لتوسيع عرض البطاقات وتكبير الخط إلى أقصى حد ممكن. وكل رقم بداخله يُعرض ببطاقة `AnalyzedNumberCard` مطابقة تماماً لقسم السجل مع جميع الأزرار (التحليل الشرائحي، النجمة، النسخ، وحجز).
   - **فتح وإغلاق مجموعات السلاسل والأزواج عند توفر عناصر:** تتحول عناوين **`سلسلة بفارق X (N)`** و**`زوج بفارق X (N)`** (`family_section_toggle_s<step>_chains` / `_pairs`) إلى صفوف قابلة للطي والفتح مع أيقونة سهم (`ExpandLess`/`ExpandMore`) فقط عند توفر سلاسل أو أزواج بداخلها، بينما تبقى العناوين الفارغة («لا يوجد») نصاً عادياً بدون زر طي.
   - **تقسيم الأرقام غير المصنّفة إلى وحدات (`VisualAnatomy.kt`):** عند تفعيل **`من كل الأرقام`** أو عرض رقم غير مقسّم مرجعياً/نمطياً مثل `01039991559`، يتم تقسيم الأرقام الثمانية بعد `010` تلقائياً إلى وحدات ملونة مطابقة لأسلوب السجل (`[010] [3] [999] [1] [55] [9]`) بدلاً من دمجها في قطعة واحدة.
   - **تكبير مقاس خط الأرقام تلقائياً لأقصى حد في سطر واحد (`VisualAnatomy.kt` و`VaultTabScreen.kt`):** يستخدم الوضع المدمج (`compact = true`) قياس عرض فعلياً عبر `onSizeChanged` و`TextMeasurer` (متوافق مع `IntrinsicSize.Min` بدون `SubcomposeLayout`) لإعطاء الرقم أكبر مقاس واضح ممكن (`11.sp..26.sp` مع `includeFontPadding = false` و`letterSpacing = 0.sp` وحشوة أفقية `2.dp` ومسافة `1.5.dp`، والخط الاحتياطي في الخزنة `20.sp`) داخل صف أفقي واحد (`Row`) بدون التفاف إلى سطرين في **الخزنة** و**السجل** و**العائلات** و**الإحصاءات**.
   - **إخفاء `(0)` في العناوين الفارغة:** إذا لم توجد سلاسل أو أزواج في خطوة معينة، يُعرض العنوان بدون `(0)` وتكفي كلمة «لا يوجد» بالأسفل؛ أما عند وجود عناصر فيُعرض العدد بين قوسين مثل `(2)`. وتم تقوية خط عناوين الأقسام إلى `titleMedium` عريض بلون `onSurface`.
   - **أزرار الفلتر العلوية (صفان مطابقان لتصميم الرسم البياني في الصفحة الرئيسية):**
     - الصف الأول: `الكل` • `+1` • `+10` • `+100` • `+1000` باستخدام `CenteredChartChip` بدون تمرير أفقي أو قصّ على الشاشات الصغيرة (الأوزان: `0.95f`, `0.95f`, `0.98f`, `1.02f`, `1.10f`).
     - الصف الثاني (بعرض الصف الكامل): زر تبديل فوري بين:
       - **`من المقبولة فقط`** (الافتراضي — يفرز السلاسل والأزواج من الأرقام المقبولة فقط).
       - **`من كل الأرقام`** (مفعّل — يفرز السلاسل والأزواج من **جميع** الأرقام الفريدة المستخرجة عند الفرز، بما فيها المستبعدة).

3. **قسم الإحصاءات (`StatsTabScreen.kt`):**
   - عند الضغط على **أي بند سلسلة أو زوج** (الحالية بفارق `1`, `10`, `100`, `1000` وأي بنود سلاسل/أزواج تُضاف مستقبلاً بنفس البنية عبر `StatNumberGroup` و`groupsByRowIndex`)، يُعرض كل زوج أو سلسلة بعرض البطاقة الكامل **بدون إطار خارجي** مع **خط فاصل واضح** (`FamilyGroupSeparator`) بين كل مجموعة وأخرى باستخدام نفس `FamilyGroupCard` المحدّث بشريط العنوان عالي التباين وشارة العدد (`رقمان`، `3 أرقام`، ...).
   - تعرض شارة العدد في أعلى شاشة التفاصيل **عدد الأزواج/السلاسل** (`detail.groups.size`) وليس عدد الأرقام المنفردة (مثلاً `2` بدلاً من `4` لزوجين).
   - قاعدة محرك العائلات (`VipMetricsCalculator.computeFamilyStepBuckets`): أي رقم يدخل في أي سلسلة (3 أرقام أو أكثر) بأي فارق، يُستبعد تماماً من جميع الأزواج (رقمان) في جميع الفوارق، وتم توضيح وصف بند السلاسل في الجدول من «طول ≥ 3» إلى «3 أرقام أو أكثر».

---

## 3. الصلاحيات المعلنة في `AndroidManifest.xml`

- `INTERNET` / `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE`
- `VIBRATE` / `MODIFY_AUDIO_SETTINGS` / `WAKE_LOCK`
- `RECEIVE_BOOT_COMPLETED`
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` / `FOREGROUND_SERVICE_SPECIAL_USE`
- `POST_NOTIFICATIONS`
- `SYSTEM_ALERT_WINDOW`
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
- `USE_FULL_SCREEN_INTENT` (لإيقاظ الشاشة وعرض التطبيق فوق شاشة القفل تلقائياً عند زيادة كبيرة دون تجاوز حماية النظام)

إعدادات `<application>` المهمة:
- `android:allowBackup="true"`
- `android:hasFragileUserData="true"`
- `android:supportsRtl="true"`
- `android:usesCleartextTraffic="false"` (إلزام HTTPS)
- `android:dataExtractionRules="@xml/data_extraction_rules"` و`android:fullBackupContent="@xml/backup_rules"`
- `MainActivity`: `launchMode="singleTop"`, `exported="true"`, `configChanges="orientation|screenSize|screenLayout|smallestScreenSize"`، مع السماح الصريح بأخذ لقطات الشاشة ومعاينة التطبيق في قائمة المهام الحديثة (`clearFlags(FLAG_SECURE)` و`setRecentsScreenshotEnabled(true)` على Android 13+) وضبط `SecureFlagPolicy.SecureOff` في النوافذ المخصصة.

---

## 4. إصدارات الأدوات والمكتبات الأساسية (`gradle/libs.versions.toml`)

| الأداة / المكتبة | الإصدار |
|---|---|
| Gradle Wrapper (`gradle-wrapper.properties`) | `9.3.1` |
| Android Gradle Plugin (`agp`) | `9.1.1` |
| Kotlin | `2.4.21` |
| KSP (`googleDevtoolsKsp`) | `2.3.6` |
| Compose BOM | `2024.09.00` |
| Room (`runtime` / `ktx` / `compiler`) | `2.7.0` |
| DataStore Preferences | `1.1.7` |
| Lifecycle (`ktx` / `viewmodel-compose` / `runtime-compose`) | `2.8.7` |
| Activity Compose | `1.10.1` |
| Core KTX | `1.18.0` |
| Kotlinx Coroutines (`android` / `test`) | `1.10.2` |
| Robolectric | `4.16.1` |
| JUnit | `4.13.2` |
| JDK في CI (`.github/workflows/blank.yml`) | `21` (`temurin`) |

**ملاحظات إعداد `gradle.properties`:**
- `org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8`
- `org.gradle.parallel=true`
- `org.gradle.caching=true`
- `org.gradle.configuration-cache=true`
- `org.gradle.workers.max=4`
- `kotlin.compiler.execution.strategy=in-process`
- `android.nonTransitiveRClass=true`
- `googleServices.missing.passthrough=true`

**ملاحظة `buildTypes` في `app/build.gradle.kts`:**
- كلا الوضعين `debug` و`release` يفعّلان `isMinifyEnabled = true`, `isShrinkResources = true`, `isCrunchPngs = true` باستخدام `proguard-rules.pro`.
- `debug` يحتفظ بـ `isDebuggable = true`.
- `dependenciesInfo { includeInApk = false; includeInBundle = true }`.
- مستبعدات التغليف (`packaging.resources.excludes`): ملفات التراخيص والإصدارات و`kotlin-tooling-metadata.json` و`DebugProbesKt.bin`.

---

## 5. هيكل المشروع الفعلي

```text
.
├── .github/workflows/
│   └── blank.yml              # Build Vodafone Numbers APK (JDK 21, Gradle 9.3.1, فك keystore, اختبار, بناء, رفع Artifact)
├── app/
│   ├── build.gradle.kts       # إعدادات التطبيق والاعتماديات والتوقيع
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt
│       │   │   ├── RedCounterApp.kt          # نقطة الدخول + AppContainer + النسخ/الاسترجاع التلقائي + قاعدة التوثيق
│       │   │   ├── data/                     # Room, DataStore, محرك جلب العداد, سكربتات WebView (بما فيها VodafoneReserveScript)
│       │   │   ├── model/                    # MonitorModels
│       │   │   ├── notifications/            # AlarmAlertSoundPlayer, NotificationHelper, NotificationActionReceiver
│       │   │   ├── service/                  # RedMonitorService, FloatingCounterOverlayService, QuickTile, Receivers
│       │   │   ├── ui/
│       │   │   │   ├── MonitorViewModel.kt
│       │   │   │   ├── RedCounterAppShell.kt # يشمل منطق handleReserveNumber
│       │   │   │   ├── components/           # TelemetrySparkline, TelemetryChartCanvas, ChartFilterComponents, FullscreenChartDialog...
│       │   │   │   ├── icons/                # AppIcons
│       │   │   │   ├── navigation/           # AppNavigationModels
│       │   │   │   ├── screens/              # Dashboard, History, LiveWebView, Settings (بما فيها SettingsUsersSection)
│       │   │   │   ├── theme/                # Color, Theme, Type
│       │   │   │   └── vip/                  # Extract, Registry, AddedAfterSurgeDialog, Families, FamilyExplorerSection, Stats, Vault, Overlay...
│       │   │   ├── util/                     # Clipboard, Backup, AlertToneStorageHelper, PermissionReturnWatcher, StartupPermissionFlow, QuietHours, ReserveUsersStore, Crypto...
│       │   │   ├── vip/                      # SpecAnalyzer, VipMetricsCalculator, VipModels, Stores, Reports...
│       │   │   └── widget/                   # Providers, Updater, ActionReceiver
│       │   └── res/values/strings.xml
│       └── test/java/com/example/            # 14 ملف اختبار (110 اختبار وحدة وRobolectric)
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/gradle-wrapper.properties
├── AGENTS.md                  # تعليمات إلزامية بتحديث README.md مع كل تعديل وحماية ملفات التوقيع
├── debug.keystore             # مُستبعد في .gitignore (يُفَكّ من debug.keystore.base64)
├── debug.keystore.base64      # مُتتبَّع في Git عبر !debug.keystore.base64 لضمان ثبات البصمة
├── gradle.properties
├── metadata.json
├── README.md
└── settings.gradle.kts
```

---

## 6. البناء والاختبار محلياً وعبر GitHub Actions

```bash
# 1) فك ملف التوقيع الموحد إذا لم يكن موجوداً
if [ ! -f debug.keystore ]; then base64 -d debug.keystore.base64 > debug.keystore; fi

# 2) تشغيل جميع اختبارات الوحدة وRobolectric (110 اختبار)
./gradlew :app:testDebugUnitTest

# 3) بناء ملف APK (Debug الموقّع بـ debugConfig)
./gradlew :app:assembleDebug
```

**سير العمل الفعلي في GitHub Actions (`.github/workflows/blank.yml`):**
- الاسم: `Build Vodafone Numbers APK`
- يعمل عند كل `push` أو تشغيل يدوي `workflow_dispatch` أو جدول `schedule: - cron: '0 3 */5 * *'` (لتجديد كاش مفتاح التوقيع كل 5 أيام قبل مهلة 7 أيام).
- مهمة `keep-keystore-cache` (`if: github.event_name == 'schedule'`): تستدعي `actions/cache/restore@v5` فقط لإبقاء `.ci-cache/debug.keystore` حيّاً بمفتاح `vodafone-numbers-debug-keystore-v1`.
- مهمة `build` (`if: github.event_name != 'schedule'`):
  - تُعدّ **JDK 21 (Temurin)** و**Gradle 9.3.1**.
  - تستعيد `.ci-cache/debug.keystore` عبر `actions/cache/restore@v5` بمفتاح `vodafone-numbers-debug-keystore-v1`.
  - تنسخ `.env.example` إلى `.env` إن وُجد الأول وغاب الثاني.
  - تحلّ `debug.keystore` بالترتيب الحتمي: (1) `secrets.DEBUG_KEYSTORE_BASE64` ← (2) `debug.keystore.base64` ← (3) `.ci-cache/debug.keystore` ← (4) توليد مرة واحدة (`PKCS12` / `RSA 2048` / `10000` يوم / `CN=Android Debug,O=Android,C=US`) مع الحفظ عبر `actions/cache/save@v5` فقط عند `save_cache == 'true'`.
  - تفصل الفحص الصارم (`keytool -list >/dev/null`) عن طباعة البصمة العامة (`keytool -list -v | grep -E 'Alias name:|SHA256:' || true`) لتجنّب فشل `pipefail` الكاذب.
  - تشغّل `:app:testDebugUnitTest --no-daemon` وتبني `:app:assembleDebug --no-daemon` دون `continue-on-error`.
  - تنسخ الناتج إلى `dist/Vodafone-Numbers.apk` ويرفعه كـ Artifact باسم `Vodafone-Numbers-APK` لمدة `31` يوماً.

---

## 7. ملاحظات تقنية صغيرة وتحذيرات معروفة (الهفوات والتفاصيل الدقيقة)

1. **تحذير `ChartFilterComponents.kt:129` (تم الإصلاح):** أُزيل الشرط المكرر `if (!isValidValue || parsedValue == null)` واستُبدل بـ `if (parsedValue == null || parsedValue !in 1..selectedUnit.maxValue)` لإزالة تحذير `Condition is always 'false'`.
2. **خطأ `AWT-EventQueue-0 NullPointerException` من KSP على `stderr` (تم الإصلاح):** كان يظهر في `KSP 2.3.5` بسبب `BinaryFileTypeDecompilers.lambda$notifyDecompilerSetChange$1` عند تشغيل Gradle في بيئة headless؛ تم إصلاحه جذرياً بترقية `googleDevtoolsKsp` إلى **`2.3.6`** في `gradle/libs.versions.toml` واختفى تماماً من مخرجات البناء والاختبارات.
3. **رسالة `E/chromium: variations_seed_loader.cc(37) Seed missing signature.` و`aw_browser_terminator.cc(154) Renderer process crash detected (code -1)` و`simple_backend_impl.cc(79) Failed to create directory: .../Code Cache/js`:** الأولى رسالة داخلية غير ضارة من محرك Chromium في بيئات أندرويد/المحاكي ولا يمكن كتمها من شيفرة التطبيق؛ أما الثانية فتم تقليص أسبابها وحماية التطبيق منها عبر جعل `WebView.disposeSafely(...)` غير متكررة (`WeakHashMap`) وإزالة الاستدعاء المتداخل داخل `SafeTeardownWebViewClient.onRenderProcessGone`، ورفع أولوية `CounterFetcher.parkWebViewIdle(...)` من `RENDERER_PRIORITY_WAIVED` إلى `RENDERER_PRIORITY_BOUND` دون إعادة تشغيل/إيقاف غير ضرورية بين محاولات القراءة، وتعطيل `waivedWhenNotVisible` أثناء بقاء `VipNumbersOverlay` و`LiveWebViewScreen` معروضتَين، وتجاهل إعادة التوليد بعد `onDispose` في `LiveWebViewScreen`. كما تُنشأ مجلدات كاش Chromium مسبقاً عبر `ensureWebViewCacheDirs(...)`.
4. **تنبيهات `DEPRECATION` في WebView والنظام:** أُزيل إعداد `databaseEnabled = false` المهمل من `CounterFetcher.kt` و`VipNumbersOverlay.kt`، وتبقى تنبيهات `DEPRECATION` الضرورية للنظام مغطّاة بـ `@Suppress("DEPRECATION")` في `CounterFetcher.kt`, `VipNumbersOverlay.kt`, `LiveWebViewScreen.kt`, `FloatingCounterOverlayService.kt`, `RedMonitorService.kt`, `AlarmAlertSoundPlayer.kt`.
5. **معاملات غير مستخدمة محفوظة عمداً:** أُزيلت المعاملات غير المستخدمة من `SettingsBatteryBackupSection.kt` (`countersCount`) و`DashboardComponents.kt` (`accentColor`) و`FloatingOverlayCustomizerCard.kt` (`activeCounterKey`, `activeCounterName`) و`Theme.kt` (`accentColor`, `themePalette`) و`SettingsAppearanceSystemSection.kt` / `SettingsScreen.kt` (`onThemePaletteChange`)، كما أُزيل `@Suppress("UNUSED_PARAMETER")` من `SettingsJsonCodec.kt` بعد تفعيل حفظ `scalePercent` و`opacityPercent`. وتبقى معاملات `setThemePalette` محفوظة عمداً في `SettingsDataStore.kt` لضمان توافق النسخ الاحتياطية القديمة.
5.1 **تحذيرات `?.` و`!!` (تم الإصلاح):** أُصلح الاستدعاء غير الضروري `foregroundWatchJob?.cancel()` في `CounterFetcher.kt` واستُبدل `uri.path!!` بفحص آمن `val filePath = uri?.path` في `SettingsAlertsSection.kt`.
6. **نافذة Google Play Protect («ننصح بفحص التطبيق»):** صادرة من إعدادات نظام أندرويد عند التثبيت الجانبي ولا يمكن إخفاؤها من شيفرة التطبيق؛ يتم تجاوزها بالضغط على «التثبيت بدون فحص» أو تعطيل فحص Play Protect للتطبيقات الخارجية على الجهاز.
7. **تصحيح توثيق سابق في `README.md`:** كان الملف السابق يشير بالخطأ إلى `.github/workflows/android-apk.yml` وإلى JDK 17؛ المسار الفعلي هو `.github/workflows/blank.yml` والإصدار الفعلي في CI هو **JDK 21** و**Gradle 9.3.1**.
8. **عدم إخفاء `testTag` للتمييز في الاختبارات:** ملف `VipReserveAndFamiliesTest.kt` يحتوي على اختبارات تغطي السجل، العائلات (بما فيها إخفاء `(0)` وزر التبديل بين المقبولة فقط وكل الأرقام)، الإحصاءات (العادية ومربعات السلاسل/الأزواج + شارة العدد `2` بدلاً من `4`)، الخزنة (إخفاء زر الحجز للأرقام غير المتوفرة)، سكربت `VodafoneReserveScript` (تسريع `350ms` / `250ms` والتوقف عند «لنفسي» دون ضغط تلقائي `WAITING_USER_MYSELF`، وسكربت الرصد للقراءة فقط `buildDetectMyselfSelectedJs`، و`buildFillUserDetailsJs`، وسكربت السلة والدفع `buildCheckoutStepJs` للضغط على «المتابعة إلى الدفع» وتوسيط «إتمام عملية الشراء» دون ضغطها)، ومخزن المستخدمين المشفّر `ReserveUsersStore`.
9. **تذكير خاص بأرقام العائلات في اختبارات الوحدة:** عند اختبار أزواج بفارق `100`، تأكد أن الأرقام لا تكوّن بالصدفة سلسلة بفارق `1000`، لأن محرك العائلات يستبعد أعضاء أي سلسلة من جميع الأزواج.
10. **احتياط خاص بملفات الاختبار والاعتماديات:** في `app/build.gradle.kts` تبقى بعض اعتماديات القالب معلّقة (`// implementation(...)`) لتقليل حجم الـ APK مع إبقاء إمكانية تفعيلها لاحقاً.
11. **إدارة المفاتيح:** يحتوي `metadata.json` على `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` ويجب عدم حذفه لأن منصة AI Studio تعتمد عليه.
12. **استقبال بث أزرار الصوت في الخلفية:** يستخدم `AlarmAlertSoundPlayer` راية `ContextCompat.RECEIVER_EXPORTED` لاستقبال بث النظام `android.media.VOLUME_CHANGED_ACTION` على Android 13–16، مع مهلة حماية `450ms` لئلا يلغي رفع الصوت البرمجي الأولي جلسة الرنين.
13. **تشغيل نغمات `file://` الداخلية:** يستخدم كل من `AlarmAlertSoundPlayer` ومعاينة النغمة في `CounterAlertToneRow` (تحت بطاقتَي فودافون ريد وفودافون فليكس) فتح `FileInputStream.fd` لتمرير FileDescriptor إلى `MediaPlayer` عند تشغيل النغمات المحفوظة داخلياً، بينما يعود `NotificationHelper.resolveToneUri` للنغمة الافتراضية لقناة ملخص الصباح فقط لأن `system_server` لا يستطيع قراءة ملفات التطبيق الخاصة (أما إنذارات الزيادة و«تجربة التنبيه» فتُشغَّل مباشرة داخل التطبيق عبر `AlarmAlertSoundPlayer`).
14. **النسخ القديمة بدون `alertToneData`:** إذا استُوردت نسخة قديمة أُنشئت قبل تضمين الصوت وكانت تحمل رابط `content://` لم يعد قابلاً للقراءة بعد إعادة التثبيت، يحتفظ التطبيق بالنغمة الحالية القابلة للتشغيل إن وُجدت، وإلا يفعّل `needsAlertToneSelection` لإرشاد المستخدم لإعادة اختيارها مرة واحدة فقط ليتم تضمينها تلقائياً في جميع النسخ اللاحقة.
15. **العودة من شاشات النظام على Android 10+:** يعمل الرجوع التلقائي فور تفعيل «السماح بظهور التطبيق فوق التطبيقات الأخرى» فوراً على جميع إصدارات أندرويد (7–16) لأن النظام يستثني التطبيق الحاصل على `SYSTEM_ALERT_WINDOW` من قيود التشغيل بالخلفية. أما الشاشات الأخرى (مثل «إيقاف نشاط التطبيق مؤقتاً عند عدم استخدامه») فتُحاول العودة فوراً وتنجح مباشرةً إذا كان إذن العرض فوق التطبيقات مفعلاً أو على الإصدارات/الواجهات الداعمة، وإلا تنتقل إلى الرئيسية تلقائياً لحظة العودة للتطبيق (`ON_RESUME`).
16. **الحد الأدنى للقراءة الصالحة (`MIN_VALID_COUNT = 50L`):** تُعامل أي قراءة أقل من `50` (من `0` إلى `49` أو سالبة) كقراءة غير صالحة (`ERROR`) لا تُحفظ ولا تُرسم في الرسم البياني ولا تُحتسب الزيادة التي تليها كـ «ضخ مفاجئ» حتى لو تخللها مهلة اتصال، بينما تُعد القراءة `50` فما فوق صالحة. عند استعادة نسخ احتياطية قديمة تحتوي قراءات أقل من `50` يتم تحويلها تلقائياً إلى `ERROR` وإعادة حساب سلسلة العداد والإحصاءات.
17. **تحذير `DEPRECATION` غير مؤثّر في `PermissionReturnWatcher.kt:114`:** الثابت `ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED` مُشار إليه كـ deprecated على API 36، لكنه يظل مدعوماً ومطلوباً لضمان إرسال `PendingIntent` من الخلفية على Android 14–16 فور تفعيل إذن العرض فوق التطبيقات.

18. **حجم ملف APK والتعبئة التزايدية (`app-debug.apk`) + `ui-test-manifest`:** لوحظ سابقاً أن التعبئة التزايدية لـ Gradle تركت فراغ حشو غير مضغوط بحجم ~`4.4 MB` قبل `classes.dex`؛ بعد إعادة حزم `app-debug.apk` انخفض الحجم الفعلي من **`8.9 MB`** إلى **`4.65 MB` (`~4.7 MB`)** بانخفاض **`47.5%`**. كما تبقى مكتبة `androidx.compose.ui:ui-test-manifest` ضمن `debugImplementation` لأن اختبارات Compose تحت Robolectric تعتمد على `ComponentActivity` داخل الـ Manifest المدمج لنسخة `debug`.
19. **ضغط المكتبات الأصلية (`useLegacyPackaging = true`) ونسخة `Release`:** تم تفعيل ضغط ملفات `.so` داخل APK مع الإبقاء على جميع المعماريات الأربع (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) لتوفير `~33 KB` من حجم التحميل مقابل زيادة `~60 KB` فقط على الجهاز بعد التثبيت. كما أن الفارق الأكبر في الحجم بين `app-debug.apk` (**`4.700 MB`**) ونسخة `Release` (**`1.819 MB`** قبل التوقيع) ناتج عن تعطيل تحسينات وإخفاء R8 تلقائياً عند `isDebuggable = true`. لبناء `app-release.apk` موقّع، يجب توفير `my-upload-key.jks` ومتغيرات `STORE_PASSWORD` و`KEY_PASSWORD`.

---

## 8. سجل التغييرات التفصيلي (Changelog)

### 2026-12-23
- **تحصين دورة حياة `WebView` ومنع القتل المتكرر لعملية العرض (`SafeWebViewTeardown.kt`، `CounterFetcher.kt`، `VipNumbersOverlay.kt`، `LiveWebViewScreen.kt`):**
  - جعل `WebView.disposeSafely(...)` محمية ضد التدمير المزدوج عبر `WeakHashMap` متزامن وإزالة الاستدعاء المتداخل `view?.disposeSafely()` من داخل `SafeTeardownWebViewClient.onRenderProcessGone` (الاكتفاء بإزالة العرض وإرجاع `true`).
  - تغيير `parkWebViewIdle(...)` في `CounterFetcher.kt` من `RENDERER_PRIORITY_WAIVED` إلى `RENDERER_PRIORITY_BOUND` حتى لا يبادر النظام بقتل عملية العرض بين دورات الفحص، والاكتفاء بـ `stopLoading()` بين مراحل إعادة المحاولة طالما نفس `WebView` ما زال حياً بدلاً من نقله إلى `about:blank` وإعادة تفعيله.
  - ضبط `waivedWhenNotVisible = false` أثناء بقاء `VipNumbersOverlay` و`LiveWebViewScreen` معروضتَين لمنع قتل عملية العرض أثناء الاستخراج الخلفي أو عند ظهور نوافذ فوق الصفحة الحية، وحماية `LiveWebViewScreen.onRenderProcessGone` بحارس `wasAlive` لمنع زيادة `webViewGeneration` بعد التخلص من العرض.
- **إلغاء الضغط التلقائي على «لنفسي» والتوقف مع إرشادات + استكمال تلقائي + الضغط على «المتابعة إلى الدفع» وتوسيط «إتمام عملية الشراء» (`VodafoneReserveScript.kt`، `LiveWebViewScreen.kt`، `strings.xml`، `VipReserveAndFamiliesTest.kt`، حذف `MyselfSelectionStrategy.kt`):**
  - **إزالة منطق اختيار «لنفسي» التلقائي بالكامل:** حذف ملف `MyselfSelectionStrategy.kt` وإزالة معامل `preferredMyselfStrategy` وجميع دوال الضغط أو تعديل DOM التلقائي على خيار «لنفسي» (`selectNativeOption`، `findMyselfOptionInPopup`، `invokeReactPropsHandler`، `dispatchPointerMouseClick`، `dispatchKey`، `selectPopupMyselfOption`، إلخ) وإزالة تقرير التشخيص من البطاقة العلوية.
  - **التوقف عند «لنفسي» والاستكمال التلقائي بعد اختيار المستخدم:** عند الوصول إلى قسم «بتشتري لمين؟»، يمرّر السكربت الصفحة مرة واحدة إليه ويتوقف فوراً عند `WAITING_USER_MYSELF` مع بطاقة إرشادية واضحة بالأعلى (*«اختر «لنفسي» ثم سأستكمل الحجز تلقائياً»*). وبالتوازي يعمل سكربت قراءة فقط (`buildDetectMyselfSelectedJs`) كل `200ms` بدون أي تمرير أو نقر لرصد اختيار المستخدم لـ«لنفسي» واستكمال تعبئة البيانات والضغط على «التالي» وإثبات الدفع والإقرار و«الذهاب للدفع» تلقائياً (مع الإبقاء على زر «متابعة الآن» كبديل يدوي).
  - **الضغط التلقائي على «المتابعة إلى الدفع» في عربة التسوق وتوسيط «إتمام عملية الشراء»:** إضافة `buildCheckoutStepJs(...)` ومراحل `CHECKOUT_PHASE_CART_PROCEED` و`CHECKOUT_PHASE_CENTER_COMPLETE_PURCHASE` محفوظة في حالة Kotlin (`checkoutPhase`) لتصمد أمام إعادة تحميل الصفحة أو التنقل داخل SPA. بعد الضغط على «الذهاب للدفع»، ينتظر التطبيق ظهور الزر المثبّت **«المتابعة إلى الدفع»** في أسفل صفحة عربة التسوق ويضغط عليه تلقائياً (مع استبعاد «الذهاب للدفع» و«سلة المشتريات»)، ثم بعد تحميل الصفحة التالية ينزل لأسفلها ويضبط موضع زر **«اتمام عملية الشراء» / «إتمام عملية الشراء»** ليكون في منتصف الشاشة رأسياً (بالتحقق على مرحلتين باستخدام `scrollIntoView({ behavior: "auto", block: "center" })` و`visualViewport`) **دون الضغط عليه** ليضغطه المستخدم بنفسه.
  - **تحديث الجولة التعريفية والاختبارات:** تحديث نصوص الخطوة الثانية في `strings.xml` وتحديث `VipReserveAndFamiliesTest.kt` للتحقق من غياب أي ضغط تلقائي على «لنفسي»، وكون `buildDetectMyselfSelectedJs` للقراءة فقط، ودقة `buildCheckoutStepJs` في الضغط على «المتابعة إلى الدفع» وتوسيط «اتمام عملية الشراء» دون النقر عليه.
- **استبدال جميع عبارات «ضخ مفاجئ» / «ضخة» / «الضخ» بعبارة «زيادة كبيرة» في كامل التطبيق (`strings.xml`، `SnapshotRowCard.kt`، `DropHeatmapCard.kt`):**
  - تحديث مفتاح المخطط (`chart_sudden_increase`) ورسائل تأكيد الحذف ونصوص جولة التعريف في `strings.xml`.
  - تحديث وصف أيقونة التنبيه في `SnapshotRowCard.kt` وجميع العناوين والإحصاءات والرسائل الفارغة وتوقع الموعد القادم في `DropHeatmapCard.kt` لتصبح موحّدة بمصطلح **«زيادة كبيرة»**.
- **تحسين تخطيط الشاشة الرئيسية والرسم البياني (`RedCounterAppShell.kt`، `DashboardScreen.kt`، `DashboardComponents.kt`، `TelemetrySparkline.kt`، `TelemetryChartCanvas.kt`، `ChartZoomHelper.kt`):**
  - **رفع عنوان «عداد أرقام ريد» وتقليل الفراغ أسفله:** استبدال `CenterAlignedTopAppBar` (بارتفاع `64.dp`) بترويسة مدمجة تحافظ على `TopAppBarDefaults.windowInsets` وتستخدم `PlatformTextStyle(includeFontPadding = false)` مع تقليص الحشوة العلوية في `DashboardScreen` إلى `2.dp` وتقليل المسافات بين العناصر إلى `10.dp`.
  - **ضغط ارتفاع مربعات الإحصاءات الأربعة:** دمج صفي `آخر فحص` / `آخر زيادة أو نقص` و`مقدار الزيادة الأخيرة` / `آخر زيادة كبيرة` بفاصل `8.dp`، وتقليص الحشوة الداخلية (`horizontal = 12.dp, vertical = 7.dp`) والفاصل بين العنوان والقيمة إلى `2.dp` مع ضبط `includeFontPadding = false` و`lineHeight` متوازن.
  - **تعريض الرسم البياني لأقصى حد وتصغير أرقام المحور الرأسي دون قص:** تقليص الهوامش الجانبية لـ `DashboardScreen` إلى `8.dp` وإزالة الحشوة الجانبية الزائدة داخل `TelemetrySparklineCard` (إبقاء `2.dp` فقط حول اللوحة و`10.dp` لبقية العناصر)، وتقليص هوامش `PrecisionTelemetryCanvas` (`leftPad = maxLabelWidthPx + 6.5.dp`, `rightPad = 4.dp`)، وتصغير خط أرقام المحور الرأسي (`8.sp` `SemiBold`) وشارة القيمة المحددة (`7.8.sp` `Bold`) مع ضمان عدم قص الرقم الأول من اليسار وإبقاء تاريخ/وقت المحور الأفقي داخل الحدود.
  - **مواءمة ارتفاع زر «توسيع» مع شريط التكبير:** ضبط صف `ChartZoomControlBar` بـ `height(IntrinsicSize.Min)` وتطبيق `fillMaxHeight()` و`heightIn(min = 48.dp)` على كل من شريط التكبير وزر `توسيع` ليكونا بنفس الارتفاع تماماً.
- **حذف زر حجم الخط وملحقاته + تكبير الأرقام تلقائياً لأقصى حد في سطر واحد مع تقريب أزرار الإجراءات (`VipNumbersOverlay.kt`، `AppIcons.kt`، `VipSpecPreferencesStore.kt`، `VipNumbersViewModel.kt`، `LocalBackupHelper.kt`، `MonitorBackupHelper.kt`، `VisualAnatomy.kt`، `RegistryCards.kt`، `FamilyExplorerSection.kt`، `VaultTabScreen.kt`، `VipReserveAndFamiliesTest.kt`):**
  - حذف ملف `VipNumberFontSizeSheet.kt` وأيقونة `AppIcons.Filled.FormatSize` وزر `vip_font_size_button` و`LocalVipNumberFontScale` وحقل `numberFontScale` من `VipSpecPreferencesStore` و`VipNumbersViewModel` وملفات النسخ الاحتياطي (`LocalBackupHelper` و`MonitorBackupHelper`)، وإزالة وضع عرض الرقم في سطر مستقل.
  - تقريب أزرار **`حجز`** و**النجمة** و**النسخ** في `RegistryCards.kt` (ضغط عرض النجمة والنسخ إلى `26.dp` مع إبقاء ارتفاع اللمس `48.dp`، وتقليص حشوة زر `حجز` الأفقية إلى `6.dp`، وتقليص حشوة البطاقة الأفقية) لإفساح أكبر مساحة ممكنة للرقم على **سطر واحد دائماً**.
  - **إزالة الإطار حول مجموعات السلاسل والأزواج واستبداله بخط فاصل واضح (`FamilyExplorerSection.kt`، `StatsTabScreen.kt`):** تحويل `FamilyGroupCard` إلى `Column` بعرض كامل بدون `border` أو حشوة جانبية (`0.dp`)، وإضافة `FamilyGroupSeparator` (`HorizontalDivider` بسمك `2.dp` ولون `primary` بشفافية `0.6f`) بين كل سلسلة وأخرى وبين كل زوج وآخر لإعطاء الرقم أقصى عرض ممكن في قسمَي العائلات وتفاصيل الإحصاءات.
  - تطوير `VisualNumberAnatomyRow(compact = true)` لاستخدام `onSizeChanged` و`TextMeasurer` (بدلاً من `BoxWithConstraints` لتجنّب تعارض `SubcomposeLayout` مع `IntrinsicSize.Min`) لحساب أقصى حجم خط ممكن (`11.sp..26.sp` بخطوات `0.5.sp` مع `PlatformTextStyle(includeFontPadding = false)` وملاءمة `lineHeight`) دون أي التفاف أو قص، ورفع حجم النص الاحتياطي في الخزنة إلى `20.sp`.
  - الإبقاء على المزايا الأخرى دون تغيير (عدّاد الأرقام المعروضة بجوار `×`، خيارات ترتيب السجل، وتمييز الخانات المتغيرة في السلاسل والأزواج).
  - تحديث `VipReserveAndFamiliesTest.kt` لحذف اختبارات `normalizeVipNumberFontScale` والتحقق من غياب `vip_font_size_button` واستمرار تمييز شرائح السلاسل والأزواج.
- **تطوير واجهة الأرقام المميزة: عدّاد الأرقام المعروضة بجوار `×` + ترتيب السجل + تحكم احترافي بحجم خط الأرقام + تمييز الخانات المتغيرة في السلاسل والأزواج (`RegistryTabScreen.kt`، `RegistryCards.kt`، `VisualAnatomy.kt`، `VipColors.kt`، `FamilyExplorerSection.kt`، `VaultTabScreen.kt`، `VipNumbersOverlay.kt`، `VipNumberFontSizeSheet.kt`، `AppIcons.kt`، `VipSpecPreferencesStore.kt`، `VipNumbersViewModel.kt`، `LocalBackupHelper.kt`، `MonitorBackupHelper.kt`، `VipReserveAndFamiliesTest.kt`):**
  - **مربع إجمالي الأرقام المعروضة ونقل زر المسح (`RegistryTabScreen.kt`):** نقل علامة `×` (`registry_search_clear`) يساراً بمحاذاة الفاصل العمودي (مع الحفاظ على هدف لمس `48dp`) ووضع مربع عدّاد مباشر (`registry_displayed_count_badge`) يشبه مربع «حجز» بجوارها مباشرةً لعرض إجمالي الأرقام الظاهرة حالياً.
  - **خيارات ترتيب السجل لوضعَي «كل الأرقام» و«كل الأرقام الجديدة» (`RegistryTabScreen.kt`):** إضافة شريط `registry_sort_bar` بثلاثة خيارات: **`تصاعدي`** (`ASCENDING`)، **`المقبول أولاً`** (`ACCEPTED_FIRST` مع ترتيب المقبولة والمرفوضة تصاعدياً)، و**`المرفوض أولاً`** (`REJECTED_FIRST` مع ترتيب المرفوضة والمقبولة تصاعدياً).
  - **تحكم احترافي في حجم خط الأرقام (`VipNumberFontSizeSheet.kt`، `LocalVipNumberFontScale`، `VipSpecPreferencesStore.kt`، `LocalBackupHelper.kt`، `MonitorBackupHelper.kt`، `VipNumbersOverlay.kt`، `RegistryCards.kt`، `VaultTabScreen.kt`):** إضافة زر `FormatSize` أعلى قسم المميزة يفتح لوحة سفلية بمعاينة حية و4 أوضاع (`85%`–`130%`) ومنزلق بخطوات `5%` وزري `A-`/`A+` وزر إعادة الضبط، مع حفظ الإعداد في DataStore والنسخ الاحتياطي وتكييف تخطيط البطاقات تلقائياً (عرض الرقم في سطر مستقل عند `> 1.08x`) في السجل والإحصاءات والعائلات والخزنة.
  - **تمييز احترافي للخانات المتغيرة في السلاسل والأزواج (`VisualAnatomy.kt`، `FamilyExplorerSection.kt`، `VipColors.kt`):** حساب مواضع الأرقام المتغيرة (`computeVaryingDigitIndices`) وتمييز الشرائح المتغيرة بتدرّج مرجاني دافئ وإطار واضح وشريط سفلي رفيع محاذٍ للحافة السفلية مع إبراز الخانة المتغيرة داخل الشريحة بوزن ولون أقوى عن الخانة الثابتة (ينطبق تلقائياً في تبويب العائلات وتفاصيل السلاسل/الأزواج في الإحصاءات).
  - **الاختبارات:** إضافة اختبارات في `VipReserveAndFamiliesTest.kt` تغطي عدّاد الأرقام المعروضة، خيارات الترتيب الثلاثة، دالة `computeVaryingDigitIndices`، تقييد مقياس الخط، وتمييز شرائح السلاسل والأزواج.
- **مربع التصفية الموحّد في السجل + توحيد شكل البطاقات + شارة مقبول/مرفوض + بحث بأسلوب فودافون + نغمة مستقلة لكل عداد (`RegistryTabScreen.kt`، `RegistryCards.kt`، `MonitorModels.kt`، `AlertToneStorageHelper.kt`، `SettingsJsonCodec.kt`، `SettingsDataStore.kt`، `LocalBackupHelper.kt`، `MonitorBackupHelper.kt`، `MonitorRepository.kt`، `MonitorViewModel.kt`، `CounterAlertToneRow.kt`، `SettingsMonitoringSection.kt`، `SettingsAlertsSection.kt`، `SettingsScreen.kt`، `RedCounterAppShell.kt`، `RedCounterApp.kt`، `VipReserveAndFamiliesTest.kt`، `ChartAndLifecycleFeaturesTest.kt`):**
  - **مربع تصفية موحّد أعلى تبويب السجل:** استبدال الأزرار المنفصلة وزر/نافذة «الأرقام الزائدة عن الجولة السابقة» بمربع واحد موحّد يتيح التبديل الفوري: **4 أزرار** في أول جولة بعد الزيادة (**`كل الأرقام`**، **`كل الأرقام الجديدة`**، **`كل الأرقام المقبولة`**، **`الأرقام الجديدة المقبولة`**)، و**زرّين فقط** في الجولات العادية (**`كل الأرقام`**، **`الأرقام المقبولة فقط`**).
  - **توحيد تنسيق البطاقات وإضافة شارة مقبول/مرفوض:** عرض جميع الأوضاع الأربعة بنفس شكل البطاقات المسطّح والموحّد (`AnalyzedNumberCard`) دون اختلاف بين أوضاع التجميع والعرض المسطّح، وإظهار شارة **`مقبول`** أو **`مرفوض`** داخل كل بطاقة عند اختيار **`كل الأرقام`** أو **`كل الأرقام الجديدة`** مع أولوية إطار وشريط الخطأ للأرقام المرفوضة حتى لو كانت جديدة الآن.
  - **مربع بحث بأسلوب فودافون تحت أزرار التصفية:** حقل رقمي بنص **`اكتب رقم`** مع زر مسح وتحويل تلقائي للأرقام العربية (`٠-٩`)، وقائمة منسدلة لاختيار نمط البحث: **`الرقم يشمل`**، **`الرقم يبدأ بـ`**، أو **`الرقم ينتهي بـ`**.
  - **نغمة تنبيه مخصّصة مستقلة لكل عداد (ريد / فليكس):** إضافة مكون `CounterAlertToneRow` داخل بطاقتَي **فودافون ريد** و**فودافون فليكس** في الإعدادات (مع إزالة اختيار النغمة من الإعدادات العامة)، وحفظ/تصدير/استعادة نغمة كل عداد في ملف داخلي مستقل مع دعم الوراثة الثلاثية (`null` يرث القديمة، `""` الافتراضية، وغير الفارغة نغمة مخصصة) دون فقدان النغمة عند تغيير مدة الفحص.
  - **الاختبارات:** تحديث اختبارات `VipReserveAndFamiliesTest` و`ChartAndLifecycleFeaturesTest` وإضافة اختبارات البحث بأسلوب فودافون والوراثة الثلاثية للنغمة لكل عداد.
- **إصلاح فشل بناء GitHub Actions (#20) بسبب تعذّر تنزيل حزمة Robolectric من Maven Central (`blank.yml`، `app/build.gradle.kts`):**
  - **سبب الفشل:** فشل `Run Unit Tests` في جميع فصول Robolectric السبعة (`AlarmAlertSoundPlayerTest`, `ChartAndLifecycleFeaturesTest`, `ExampleRobolectricTest`, `FullBackupRestoreTest`, `LegendaryFeaturesTest`, `SecurityAndHardeningTest`, `VipReserveAndFamiliesTest`) بخطأ `MavenArtifactFetcher` / `java.io.IOException at HttpURLConnection.java:2034` أثناء محاولة Robolectric `4.16.1` تنزيل ملف `android-all-instrumented-16-robolectric-13921718-i7.jar` (`204 MB`) مباشرةً بلا كاش أو إعادة محاولة، بينما نجحت جميع الاختبارات الوحدوية الأخرى وترجمة التطبيق بالكامل.
  - **الحل المنفّذ:**
    - إضافة خطوات كاش لملف SDK الخاص بـ Robolectric (`~/.m2/repository/org/robolectric` بمفتاح `robolectric-sdk-4.16.1-api36-v1`) مع خطوة تحميل مسبق (`Prefetch and Verify Robolectric SDK (API 36)`) تستخدم `curl --retry 4 --retry-all-errors` عبر 3 مرايا Maven Central متتابعة والتحقق الصارم من بصمتَي `SHA-512` لملفَي `.jar` و`.pom` قبل الحفظ في الكاش.
    - تمرير خيارات `-Drobolectric.offline=true` و`-Drobolectric.dependency.dir=...` في `app/build.gradle.kts` (داخل `testOptions.unitTests.all` دون المساس بـ `signingConfigs`) وفي `.github/workflows/blank.yml` لتشغيل جميع اختبارات Robolectric محلياً دون أي اتصال شبكي أثناء الاختبار.
  - **التحقق:** نجاح إعادة تشغيل جميع الاختبارات (`--rerun-tasks`) بالوضع غير المتصل (`robolectric.offline=true`) ونجاح `compile_applet`.
- **تكبير أرقام الهواتف قليلاً في السجل والإحصاءات والعائلات والخزنة (`VisualAnatomy.kt`، `VaultTabScreen.kt`):**
  - رفع مقاس الخط الموحّد في الوضع المدمج (`VisualNumberAnatomyRow(compact = true)`) من `11.5.sp` إلى **`13.sp`** (مع إبقاء `letterSpacing = 0.sp` وصف أفقي واحد `Row` وحشوة `3.dp` لتفادي الالتفاف داخل بطاقات السلاسل/الأزواج)، وتحديث الخط الاحتياطي للرقم غير المحلّل في الخزنة من `15.sp` إلى **`16.sp`**.
- **إصلاح التمرير لأعلى ومنع حجب لقطات الشاشة في قسم المستخدمين بالإعدادات + تسريع المسار السريع للاستخراج (`AndroidManifest.xml`، `SettingsScreen.kt`، `SettingsUsersSection.kt`، `VipBatchScrollScript.kt`، `VipNumbersViewModel.kt`، `CounterFetcher.kt`):**
  - **إصلاح التمرير لأعلى عند فتح لوحة الأرقام وبعد إدخال الرقم السري:** إضافة `android:windowSoftInputMode="adjustResize"` على `MainActivity` في `AndroidManifest.xml`، وإضافة `.imePadding()` على `LazyColumn` في `SettingsScreen.kt`، وتفعيل إغلاق لوحة المفاتيح وتصفير التركيز تلقائياً (`dismissKeyboard()`) عند نجاح إنشاء/فتح الرقم السري أو قفل القسم مع دعم `ImeAction` / `KeyboardActions` وإضافة `verticalScroll` داخل نافذتَي تعديل المستخدم وتغيير الرقم السري.
  - **إصلاح منع أخذ لقطات الشاشة في قسم المستخدمين:** تغيير نوع لوحة المفاتيح في `PinOutlinedTextField` من `KeyboardType.NumberPassword` إلى **`KeyboardType.Number`** (مع إبقاء إخفاء الأرقام بصرياً عبر `PasswordVisualTransformation()`) وإضافة `DialogProperties(securePolicy = SecureFlagPolicy.SecureOff)` على النوافذ الثلاث في `SettingsUsersSection.kt`.
  - **تسريع آمن للمسار السريع للاستخراج والفرز دون إعادة مشكلة التوقف عند `28 / 1000`:** خفض الفواصل التكيّفية السريعة فقط عند تدفّق النتائج بنجاح في `VipBatchScrollScript.kt` (`computeAdaptiveThrottleMs`: `8/18/32ms` للوضع الخفيف و`12/24/40ms` للعادي، إيقاظ fetch/XHR بعد `4ms`، `fastGapMs` `16/24ms`، `gainIdleWindowMs` `28/65ms`، `pollStepMs` `20/35ms`) وتخفيض `preScrollDelayMs` إلى `600L` في `VipNumbersViewModel.kt` و`500L` في `CounterFetcher.kt`، مع الحفاظ التام على سقوف الأمان (`adaptiveCeiling` `450–1800ms`، مهلة الشبكة `2400–3600ms`، ارتداد التمرير غير المتزامن `80ms`، `characterData: true`، مقارنة `__vipScannedText`، وتجاهل المؤشرات المخفية).
- **قائمة اختيار مدد الفحص مباشرةً من أعلى يمين البطاقة العلوية في الرئيسية (`DashboardHeroCard.kt`، `DashboardScreen.kt`، `RedCounterAppShell.kt`، `MonitorViewModel.kt`):**
  - تحويل شارة الحالة/المدة أعلى يمين البطاقة الداكنة (`hero_interval_pill` — مثل «يفحص كل ساعة» أو «مراقبة متوقفة») إلى زر تفاعلي مع أيقونة سهم صغيرة يفتح قائمة `DropdownMenu` (`hero_interval_menu`) تعرض مدد الفحص المتاحة للعداد النشط (`ريد` أو `فليكس`) مع علامة صح بجانب المدة الحالية (`hero_interval_option_<seconds>`).
  - تحديث `MonitorViewModel.updateCounterConfig(...)` لإعادة حساب موعد الفحص القادم (`computeNextLoopDelayMs()`) وإعادة جدولة خدمة `RedMonitorService` فوراً إذا كان العداد قيد المراقبة، وإزالة الاستدعاء الآمن الزائد على `onSelectInterval`.
- **إيقاظ الشاشة والعرض فوق شاشة القفل عند الزيادة الكبيرة + إصلاح اختفاء عداد الفحص القادم (`AndroidManifest.xml`، `MainActivity.kt`، `NotificationHelper.kt`، `MonitorRepository.kt`، `RedMonitorService.kt`، `ChartAndLifecycleFeaturesTest.kt`):**
  - **إيقاظ الشاشة وفتح فرز الأرقام المميزة تلقائياً فوق شاشة القفل (بالواجهات الرسمية لنظام أندرويد):**
    - إضافة إذن `USE_FULL_SCREEN_INTENT` في `AndroidManifest.xml`.
    - إضافة `EXTRA_WAKE_OVER_LOCK_SCREEN` في `MainActivity.kt` لتفعيل `setShowWhenLocked(true)` و`setTurnScreenOn(true)` (أو الرايات القديمة قبل API 27) فقط عند الإطلاق من تنبيه زيادة داخلية موثّق بـ `InternalLaunchGuard`، ثم تعطيلهما في `onStop()` لحماية التطبيق عند الفتح العادي.
    - تحديث `NotificationHelper.showFlashDropAlert(...)` لإرفاق `setFullScreenIntent(..., true)` و`VISIBILITY_PUBLIC` عند التنبيه الحقيقي (`!isTest`) مع إيقاظ مؤقت للشاشة عبر `WakeLock` (`5_000L` مللي ثانية) ومحاولة فتح `MainActivity` مباشرةً على تبويب المميز مع `EXTRA_AUTO_START_VIP = true` لبدء الفحص والاستخراج تلقائياً. *(ملاحظة أمان أندرويد: يمنع نظام أندرويد أي تطبيق من فتح أو تجاوز رمز PIN/النمط/كلمة المرور للجهاز، لذا يُعرض التطبيق فوق شاشة القفل فقط دون إزالة قفل الجهاز.)*
  - **إصلاح اختفاء عداد «الفحص القادم» في البطاقة العلوية بعد تشغيل المراقبة من الزر:**
    - **سبب المشكلة:** كان `setServiceRunning(true)` يمسح `nextCheckTimestampMs` إلى `null` عند استدعائه بلا قيمة، كما لم تكن `setCounterMonitoringEnabled(key, true)` تحسب `nextCheckTimestampByCounter` فوراً، وكان `RedMonitorService.ACTION_START` يعود مبكراً عند `monitorLoopJob?.isActive == true` (مثلاً أثناء عمل مراقبة فليكس).
    - **الحل:** الحفاظ على `nextCheckTimestampMs` داخل `setServiceRunning(true)` عند عدم تمرير قيمة جديدة، وحساب `nextCheckTimestampByCounter[key]` و`nextCheckTimestampMs` فوراً عند تفعيل أي عداد، وإعادة جدولة `monitorLoopJob` فوراً في `ACTION_START` و`ACTION_STOP_COUNTER` مع استدعاء `computeNextLoopDelayMs()` قبل دورة الفحص.
  - **الاختبارات:** توسيع اختبار دورة الخدمة في `ChartAndLifecycleFeaturesTest.kt` للتحقق من ظهور `nextCheckTimestampMs` فوراً بعد التفعيل وبقائه بعد `setServiceRunning(true)`.
- **إصلاح توقف الاستخراج عند `28 / 1000` ومؤشر التأخير المصغّر (`178ms`) (`VipBatchScrollScript.kt`، `VipNumbersViewModel.kt`، `CounterFetcher.kt`، `ExampleUnitTest.kt`):**
  - **سبب المشكلة:** خفض مهلات الانتظار التكيّفية في تحسين السرعة السابق إلى `180ms` كحد أقصى (`rollingLatencyMs = 18` وفواصل `1–2ms` و`4–8ms` ومهلة تحميل أولي `12ms` و`preScrollDelayMs = 0L`) مع ارتداد تمرير متزامن في نفس الإطار (`scrollTop = maxTop - 96; scrollTop = maxTop;`) لا يُطلق أحداث التمرير/`IntersectionObserver` في Chromium، واستبعاد `<p>` المُعاد تدويرها أو المعدَّلة نصياً عبر `WeakSet` و`__vipScannedLen`، واعتبار عناصر `.loader`/`.spinner` المخفية نشطة مما يعطل زر «عرض المزيد».
  - **الحل المنفّذ:**
    - رفع `rollingLatencyMs` الابتدائي إلى `120ms` وسقف القياس إلى `1200ms`، وتوسيع `adaptiveCeiling` إلى `450ms–1800ms` ومهلة الشبكة إلى `2400ms` (تمتد حتى `3600ms`) وفجوة التمرير السريعة إلى `35–50ms`، وتهيئة `waitForInitialNumbers` على `60ms` (حتى 12 ثانية)، وتحديث عتبات تسميات السرعة (`توربو سريع` / `تكيّفي متوازن` / `تكيّفي دقيق`).
    - تحويل `__scrollOverNumbersUpward()` إلى دالة `async` تنفّذ ارتداد تمرير فعلي (للأعلى `220px` ثم انتظار `80ms` ثم للأسفل وإطلاق `scroll` و`wheel`)، وتصفير `cachedScrollTarget` وتوسيع البحث عن زر «عرض المزيد» (مع استبعاد `header/nav/footer`) عند `stagnant >= 2`.
    - مراقبة `characterData: true` في `MutationObserver`، واستبدال مقارنة الطول `__vipScannedLen` بمقارنة النص `__vipScannedText` وإعادة تعيين `scannedNodes` عند التوقف/إعادة التدوير، وإضافة `isElementDisplayed()` لتجاهل المؤشرات المخفية داخل `hasActiveLoader()`.
    - ضبط `preScrollDelayMs` على `1200ms` ورفع مهلة `batch2WatchdogJob` إلى `12000ms` في `VipNumbersViewModel.kt`، و`preScrollDelayMs = 800ms` في `CounterFetcher.kt`.
  - **الاختبارات:** إصلاح استيراد `shouldResumeFromSelectedArea` وإضافة اختبار `vipBatchScrollScript_usesSafeAdaptiveSettleWindowAndRescansMutatedNodes` في `ExampleUnitTest.kt`، ونقل تأكيد `STAGE_AFTER_CARD_CLICKED` إلى `VipReserveAndFamiliesTest.kt` (نجاح جميع الاختبارات `131/131` وبناء التطبيق عبر `compile_applet`).
- **حذف زر إبقاء الشاشة + استكمال الحجز من «الأرقام المختارة» + حذف إعداد تنبيه المجموعة 1 + نسخة احتياطية عند كل فتح (`LiveWebViewScreen.kt`، `VodafoneReserveScript.kt`، `RedCounterApp.kt`، `MonitorModels.kt`، `SettingsDataStore.kt`، `LocalBackupHelper.kt`، `MonitorRepository.kt`، `MonitorViewModel.kt`، `SettingsAlertsSection.kt`، `SettingsScreen.kt`، `RedCounterAppShell.kt`، `VipNumbersViewModel.kt`، `NotificationHelper.kt`، `strings.xml`، `ExampleUnitTest.kt`، `VipReserveAndFamiliesTest.kt`):**
  - **حذف زر «إبقاء الشاشة» اليدوي في الصفحة الحية:** إزالة زر `live_keep_screen_on_toggle` وحالة التحكم اليدوي من `LiveWebViewScreen.kt` (مع تنظيف الاستيرادات غير المستخدمة `CircleShape` و`navigationBarsPadding`) مع الإبقاء على إبقاء الشاشة مضاءة تلقائياً أثناء جلسات الحجز النشطة (`effectiveKeepScreenOn = isReserveRunnerActive || showChooseMyselfPrompt`).
  - **رصد رقم داخل «الأرقام المختارة» واستكمال الحجز من هذه المرحلة:** إضافة الثابت `STAGE_AFTER_CARD_CLICKED = "AFTER_CARD_CLICKED"` وتحديث `buildDetectSearchInputPhoneJs()` بـ `findSelectedNumberInBox()` ليرصد وجود رقم (`01\d{9}`) تحت عنوان «الأرقام المختارة» / «الرقم المختار» (حتى لو كان حقل البحث مخفياً أو خارج الشاشة، مع استبعاد `0 / N` وحارس `بتشتري لمين`) وإرجاع `hasSelectedNumber` و`selectedNumberDigits`. عند التحقق عبر `shouldResumeFromSelectedArea(...)` يطلق `LiveWebViewScreen.kt` مسار الحجز مباشرةً من مرحلة ما بعد اختيار البطاقة (الضغط على «إختر هذا الخط» وفتح اختيار المشتري بالتوازي أو تحديده صامتاً).
  - **حذف إعداد «تنبيه عند وجود أرقام المجموعة ١ الجديدة»:** إزالة `alertOnGroup1NewNumbers` من النموذج و`SettingsDataStore` و`LocalBackupHelper` (مع تجاهل آمن للحقل إن وُجد في نسخ JSON قديمة) و`MonitorRepository` و`MonitorViewModel` وواجهة الإعدادات (`switch_group1_alert`)، وإزالة منطق الإرسال من `VipNumbersViewModel.kt` ودالة `showGroup1VipAlert` من `NotificationHelper.kt`.
  - **نسخة احتياطية محلية تلقائية عند كل فتح للتطبيق:** جدولة `scheduleAutoBackup(immediate = true)` في `RedCounterApp.onActivityStarted` عند عودة التطبيق من الخلفية، وكذلك في `onCreate()` فور انتهاء `attemptAutoRestoreOnLaunch()` إذا كان التطبيق في الواجهة الأمامية (لتفادي الكتابة فوق النسخ السابقة عند التثبيت الجديد قبل الاستعادة).
  - **مواءمة نصوص الجولة التعريفية والاختبارات:** تحديث نصوص `strings.xml` للجولة التعريفية لإزالة الإشارة إلى زر إبقاء الشاشة وتنبيه المجموعة 1 وإبراز استكمال الحجز من «الأرقام المختارة» والنسخ التلقائي عند الفتح، وإضافة اختبارات `shouldResumeFromSelectedArea(...)` في `ExampleUnitTest.kt` و`STAGE_AFTER_CARD_CLICKED` في `VipReserveAndFamiliesTest.kt`.
- **شارة «زيادة كبيرة» في رؤوس الأيام والفترات بالسجل + تحديث الجولة التعريفية (`HistoryGrouping.kt`، `HistoryScreen.kt`، `OnboardingDialog.kt`، `strings.xml`، `ExampleUnitTest.kt`، `ChartAndLifecycleFeaturesTest.kt`):**
  - **شارة «زيادة كبيرة» بجانب اليوم والفترة في السجل:**
    - إضافة `largeIncreaseCount` و`hasLargeIncrease` داخل `HistoryPeriodBucket` و`HistoryDayGroup` في `HistoryGrouping.kt`، وتوسيع `groupSnapshotsByDayAndPeriod(...)` بـ `minAlertDelta` و`excludedSurgeTimestampsMs` (محسوبة عبر `MonitorChainAnalytics.findPostZeroReadingTimestamps(counterSnapshots)` لاستبعاد القراءات التالية لأي خطأ `< 50`).
    - إضافة `HistoryLargeIncreaseBadge` داخل `HistoryScreen.kt` بجوار عنوان اليوم (مثل `اليوم (39)`) وعنوان الفترة (مثل `المساء (6م – 12ص) (13)`) مباشرةً بتصميم كبسولة زمردية عالية التباين (تتكيّف مع الوضع الفاتح والداكن) مع أيقونة الجرس `NotificationsActive` ونص **`زيادة كبيرة`** (أو **`زيادة كبيرة (N)`** عند تعدّد القفزات)، مع `testTag` مستقل لليوم (`history_day_surge_badge_<dateKey>`) وللفترة (`history_period_surge_badge_<bucketKey>`).
  - **تحديث الجولة التعريفية (`OnboardingDialog.kt` و`strings.xml`):**
    - تحديث نصوص الخطوات الخمس بالكامل (مع الحفاظ على معرّفات الموارد والتوافق مع اختبارات الجولة) لتعكس حالة التطبيق الفعلية: المسمّيات الجديدة في الرئيسية وفترات الفحص (`30د` لريد و`3س/12س` لفليكس) والعداد العائم (الحجم والشفافية والالتصاق بالحافة)، والصفحة الحية والحجز التلقائي والبحث اليدوي وإبقاء الشاشة مضاءة، والمخطط الافتراضي `آخر زيادة` مع `مخصص` حتى `100` زيادة كبيرة وزر `كل الزيادات الكبيرة` والسجل القابل للطي مع شارة `زيادة كبيرة`، وتبويبات المميزة الخمسة (`الاستخراج`، `السجل`، `العائلات`، `الإحصاءات`، `الخزنة`) وفلاتر ما بعد الزيادة وزر الحجز، وتنبيهات تخطي الصامت وإيقافها بأزرار الصوت وقسم المستخدمين المشفّر والنسخ الاحتياطي كل ساعة المضمّن بالنغمة والمستخدمين.
    - مواءمة أيقونات الخطوتين الثانية والثالثة في `OnboardingDialog.kt` مع المحتوى المحدّث.
  - **الاختبارات:** إضافة اختبار `historyGrouping_countsLargeIncreasesAndExcludesPostZeroSurges` في `ExampleUnitTest.kt` واختبار Compose `history screen shows large increase badge on day and period headers only when qualifying surge exists` في `ChartAndLifecycleFeaturesTest.kt`.
- **تثبيت وتقرير طريقة اختيار «لنفسي» الناجحة + إصلاح خطأ الراديو + تسريع صاروخي للاستخراج والفرز (`MyselfSelectionStrategy.kt`، `VodafoneReserveScript.kt`، `LiveWebViewScreen.kt`، `VipBatchScrollScript.kt`، `VipNumbersViewModel.kt`، `HtmlParagraphExtractor.kt`، `SpecAnalyzer.kt`، `CounterFetcher.kt`، `VipReserveAndFamiliesTest.kt`، `SmartFeaturesTest.kt`، `LegendaryFeaturesTest.kt`):**
  - **تثبيت وتقرير الطريقة الناجحة تلقائياً (`MyselfSelectionStrategyStore`):** إضافة مخزن `SharedPreferences` يحفظ الطريقة الفائزة (`pinned_strategy`) وعدد مرات نجاحها وتقرير المحاولات (`last_attempt_report`) ويُمرِّر `preferredMyselfStrategy` في كل حجز تالٍ لتعمل الطريقة المثبتة أولاً، مع عرض اسم الطريقة المثبتة في شريط الحالة فور نجاح `MYSELF_SELECTED` وعرض تقرير الطرق المجرّبة في البطاقة البديلة إن تعذّر الاختيار التلقائي.
  - **توسيع وتحصين استراتيجيات اختيار «لنفسي» (7 آليات متدرّجة):**
    - إصلاح خطأ جوهري اكتشفته محاكاة DOM الفعلية كان يجعل `findCustomDropdownUnderLabel` يعتبر `<label>لنفسي</label>` غير المحدّد أو عناصر `<li>` دليلاً خاطئاً على اختيار «لنفسي».
    - فصل النقر النظيف (`dispatchSimpleClick`) عن محاكاة `pointerdown / mousedown / pointerup / mouseup / click` (`dispatchPointerMouseClick`) لمنع فتح القائمة وإغلاقها في نفس اللحظة.
    - إضافة استدعاء معالجات React الداخلية مباشرةً (`invokeReactPropsHandler` لـ `__reactProps$` / `__reactEventHandlers$`)، وبحث تسميات `<label>` داخل Shadow DOM (`findLabelForElement`)، ومتابعة `aria-controls` / `aria-owns` ومكوّنات `mat-select` / `ng-select` / `p-dropdown` / `vf-dropdown` / `vf-select`.
    - تصحيح إحداثيات اللمسة الحقيقية `isTrusted` (`getViewportTapPoint`) لتشمل إزاحة إطارات `iframe` و`visualViewport`، ورفع سقف المحاولات إلى `28` محاولة وتقليل مهلة اللمس الحقيقي في Android من `160ms` إلى `120ms`.
    - **التحقق بالمحاكاة عبر Node.js (`v22.24.0`):** نجاح فحص الصياغة الكامل لملفات JS الثلاثة (`reserveJs`, `fillJs`, `scrollJs`) ونجاح جميع محاكيات DOM الستة: `NATIVE_SELECT`، `POPUP_CLEAN_CLICK`، `POPUP_POINTER_MOUSE`، `REACT_PROPS_DIRECT`، `RADIO_DIRECT`، و`REAL_OS_TAP` داخل `iframe` بإحداثيات `(90, 270)`.
  - **تسريع صاروخي للاستخراج والفرز (2x–5x):**
    - **`VipBatchScrollScript.kt`:** تتبّع العقد المفحوصة بـ `WeakSet` وطابور `pendingAddedParagraphs` من `MutationObserver` لتحويل الفحص إلى O(الجديد فقط)، وقراءة `firstChild.nodeValue` مباشرة، ومسار سريع بلا تعبيرات نمطية للأرقام الصافية (`11` رقم ASCII)، وتقصير `<p>` الناتج إلى `<p>010xxxxxxxx</p>` لتقليص بيانات IPC، وتخزين مؤقت لفحص `hasActiveLoader()` (`45ms`)، وإخفاء `img, video, picture` بـ `display: none` في الوضع الخفيف لضم أرقام أكثر بكل شاشة، والقفز المباشر من أول تمرير، وتقليص فجوات التهدئة إلى `1ms–8ms` (مع تقليل تكرار `reportProgress` إلى كل 4 سحبات). مع إبقاء الثابت `PRE_SCROLL_DELAY_MS = 3_000L` لتوافق الاختبارات.
    - **`VipNumbersViewModel.kt` و`CounterFetcher.kt`:** بدء الفرز التلقائي عند `85%` (بدلاً من `95%`) وبمهلة `150ms` (بدلاً من `1000ms`)، وإلغاء أي انتظار مسبق (`preScrollDelayMs = 0L`) في الاستخراج اليدوي والخلفي، وخنق تحديثات `analysisTelemetry` إلى `75ms`.
    - **`HtmlParagraphExtractor.kt`:** استبدال `PARAGRAPH_REGEX` المكلِف بمسح خطي عبر `indexOf` (وحذف التعبير النمطي غير المستخدم)، وإضافة مسار سريع بلا Regex لفقرات `<p>010xxxxxxxx</p>` وتخطي تعبيرات الحروف غير المرئية والمسافات عند عدم وجودها.
    - **`SpecAnalyzer.kt`:** رفع سقف الخيوط المتوازية من `6` إلى `8` أنوية، والتخصيص الكسول لقوائم `p3`/`p4`/`p5` و`matched` لتفادي حجز الذاكرة للأرقام المرفوضة، وإزالة إنشاء `Sequence` غير الضروري في `finalizeAnalysis`.
  - **الاختبارات والتحقق:** إضافة اختبار `MyselfSelectionStrategyStore` وتوسيع تأكيدات `VodafoneReserveScript` في `VipReserveAndFamiliesTest.kt`، وإضافة اختبار التحسينات والمسار السريع لـ `HtmlParagraphExtractor` في `SmartFeaturesTest.kt`، وتحديث تأكيد CSS للوضع الخفيف في `LegendaryFeaturesTest.kt`. نجاح جميع اختبارات الوحدة (`127/127`) ونجاح بناء التطبيق عبر `compile_applet`.
- **تسريع جذري لتدفق حجز الرقم والاختيار التلقائي لخيار «لنفسي» بـ 6 استراتيجيات (`VodafoneReserveScript.kt`، `LiveWebViewScreen.kt`، `VipReserveAndFamiliesTest.kt`):**
  - **تسريع التوقيتات والتمرير والاستقصاء:** خفض `POST_CARD_CLICK_DELAY_MS` من `2000ms` إلى **`350ms`**، و`PRE_NEXT_CLICK_DELAY_MS` من `1200ms` إلى **`250ms`**، واستبدال التمرير السلس (`smooth`) بالفوري (`auto` / `scrollBy(0, 480)`) في سكربتَي الحجز والتعبئة، وتسريع رصد البحث اليدوي من `500ms` إلى **`250ms`**، وتحويل حلقتَي الحجز والتعبئة إلى استقصاء تكيّفي سريع (`110ms–220ms` للحجز و`100ms–170ms` للتعبئة بحد أقصى `150` دورة) مع إعادة النقر على شريحة الخط عند تأخر الزر السفلي.
  - **الاختيار التلقائي لخيار «لنفسي» دون تدخل يدوي:** توسيع `queryAllDeep` ليشمل Open Shadow DOM وsame-origin `iframe`، وإضافة `setFrameworkValue` لإعادة تعيين `_valueTracker` في React، ورفع `dispatchTapClick` لإطلاق `TouchEvent` + `PointerEvent` + `MouseEvent` + `.click()`. تنفيذ اختيار «لنفسي» بـ 6 طبقات متدرّجة: (1) فحص التأكيد المسبق (`isMyselfConfirmedInDom`)، (2) تعديل `<select>` الأصلي مباشرةً دون فتح نافذة نظام Android (`selectNativeOption`)، (3) الضغط على خيار/زر/تبويب «لنفسي» الظاهر (`findMyselfOptionInPopup` / `selectPopupMyselfOption` مع استبعاد «لغيري»/«لشخص آخر»/«هدية»)، (4) فتح القائمة المخصّصة وإعادة الفحص الفوري في نفس الدورة، (5) لمسة نظام أصلية `isTrusted` عبر `WebView.dispatchTouchEvent(MotionEvent)` (`dispatchRealWebViewTap` باستخدام `needsRealTap` و`viewportW`/`viewportH`)، (6) محاكاة لوحة المفاتيح (`dispatchKey`: `Space` / `ArrowDown` / `Enter`). لا يظهر طلب الاختيار اليدوي `WAITING_USER_MYSELF` إلا بعد استنفاد 12 محاولة.
  - **تجربة اختيار المشتري فقط بالتوازي:** عند وجود عدة مستخدمين تُفتح نافذة اختيار صاحب الخط بالتوازي فور الضغط على بطاقة الخط، وعند وجود مستخدم واحد يُحدَّد صامتاً، وفور تأكيد `MYSELF_SELECTED` يُشغَّل `LaunchedEffect(pendingAutoFillUser)` لإكمال التعبئة والتالي وإثبات الدفع والموافقة والذهاب للدفع تلقائياً.
  - **الاختبارات:** تحديث اختبارَي `VodafoneReserveScript` في `VipReserveAndFamiliesTest.kt` للتحقق من التوقيتات الجديدة (`350ms` / `250ms`) وحالات وآليات الاختيار التلقائي (`MYSELF_SELECTED`, `DROPDOWN_OPENED_WAITING_MYSELF`, `VERIFYING_MYSELF_SELECTION`, `selectNativeOption(`, `findMyselfOptionInPopup(`, `needsRealTap`, `setFrameworkValue`, `dispatchKey`, `WAITING_USER_MYSELF`).
- **تنفيذ حزمة التحسينات والمزايا المختارة من الفحص الثاني (البنود 3، 4، 5، 7، 10، 12، 15، 16، 20):**
  - **تنظيف المعاملات غير المستخدمة وتوحيد الألوان والتدرجات (3، 4، 5، 7):**
    - إزالة المعاملات غير المستخدمة `accentColor` و`themePalette` من `Theme.kt` (وتحديث `MainActivity.kt`) و`onThemePaletteChange` من `SettingsAppearanceSystemSection.kt` و`SettingsScreen.kt` و`RedCounterAppShell.kt` و`ChartAndLifecycleFeaturesTest.kt` مع الإبقاء على حفظ `themePalette` في DataStore والنسخ الاحتياطي لتوافق النسخ السابقة.
    - استبدال الألوان الثابتة `DecreaseRed` و`UnchangedDashBg` في `SnapshotRowCard.kt` بألوان `MaterialTheme.colorScheme` الدلالية (`error`, `surfaceVariant`, `onSurfaceVariant`).
    - توحيد ألوان النجمة (`StarGoldLight`/`StarGoldDark` ودالة `VipColors.starGold()`) وقطع تحليل الأرقام (`Anatomy*Light/Dark`) داخل `VipColors.kt` وتطبيقها في `RegistryCards.kt` و`VisualAnatomy.kt`.
    - تكييف خلفيات وحدود وتدرجات البطاقة العلوية في الرئيسية (`DashboardHeroCard.kt`) وواجهة الاستخراج (`ExtractTabScreen.kt`) مع أوضاع `OLED` والداكن والفاتح (`LocalOledProMode` / `LocalIsDarkTheme`).
  - **نسخ ومشاركة المجموعات داخل العائلات والإحصاءات (10) (`FamilyExplorerSection.kt`):** إضافة زرَّي نسخ (`*_copy_group`) ومشاركة (`*_share_group`) مباشرة في ترويسة `FamilyGroupCard` المشتركة بين تبويبَي العائلات والإحصاءات مع مؤشر صح فوري بعد النسخ لمدة `1.8s` وتوافق هدف لمس `48.dp`.
  - **إبقاء الشاشة مضاءة في الصفحة الحية (12) (`LiveWebViewScreen.kt`):** إضافة زر عائم سفلي (`live_keep_screen_on_toggle`) للتحكم اليدوي في `keepScreenOn`، مع تفعيل إبقاء الشاشة مضاءة تلقائياً أثناء جلسات الحجز النشطة (`isReserveRunnerActive` / `showChooseMyselfPrompt`) وإيقافها بأمان في `onDispose`.
  - **حفظ موضع العداد العائم والالتصاق التلقائي بالحافة (15، 16) (`FloatingCounterOverlayService.kt`):** حفظ الحافة (`is_right`) والنسبة العمودية (`y_fraction`) في `SharedPreferences("floating_overlay_pos")` لاستعادة مكان الفقاعة بعد إعادة التشغيل، مع حركة التفاف سلسة (`ValueAnimator`, `220ms`, `DecelerateInterpolator`) نحو أقرب حافة عند إفلات السحب بهامش `8.dp`.
  - **تنبيه مخصّص عند رصد أرقام جديدة من المجموعة 1 (20) (`MonitorModels.kt`، `SettingsDataStore.kt`، `LocalBackupHelper.kt`، `MonitorRepository.kt`، `MonitorViewModel.kt`، `NotificationHelper.kt`، `VipNumbersViewModel.kt`، `SettingsAlertsSection.kt`، `SettingsScreen.kt`، `RedCounterAppShell.kt`):** إضافة مفتاح `switch_group1_alert` («تنبيه عند أرقام المجموعة 1 الجديدة»، مفعّل افتراضياً ومحفوظ في DataStore والنسخ الاحتياطي)، وإرسال إشعار عالي الأولوية (`showGroup1VipAlert`) يحترم ساعات الهدوء ونغمة التنبيه والاهتزاز عند ظهور أرقام مقبولة جديدة ضمن `ClassificationGroup.GROUP_1` بعد الفرز، ويفتح تبويب VIP مباشرةً دون إعادة تشغيل الفرز التلقائي.
  - **التحقق:** نجاح جميع اختبارات الوحدة `./gradlew :app:testDebugUnitTest --no-daemon` (`125/125`).
- **إصلاح خطأ إنشاء مجلدات كاش Chromium للـ WebView (`simple_backend_impl.cc(79)`) (`SafeWebViewTeardown.kt`، `RedCounterApp.kt`، `CounterFetcher.kt`، `VipNumbersOverlay.kt`، `LiveWebViewScreen.kt`، `ExampleUnitTest.kt`):**
  - إضافة دالة `ensureWebViewCacheDirs(...)` المتزامنة لتهيئة مجلدات `WebView/Default/HTTP Cache/Code Cache/js` و`wasm` و`Cache_Data` مسبقاً قبل تهيئة أي `WebView`، مع إزالة أي ملف عادي يعترض مسار المجلدات وإعادة المحاولة بأمان.
  - استدعاء الدالة مبكراً عند الإقلاع في `RedCounterApp.onCreate()` (على `Dispatchers.IO`) وقبل إنشاء كل `WebView` في `CounterFetcher` و`VipNumbersOverlay` و`LiveWebViewScreen`.
  - إضافة اختبار وحدة في `ExampleUnitTest.kt` يتحقق من إنشاء المجلدات المتداخلة والتعافي من وجود ملف يحجب المسار.
- **تنفيذ حزمة الإصلاحات والتنظيف والمزايا العملية المختارة (البنود 1–17، 21، 25، 27):**
  - **الإعدادات والأذونات والمستخدمون (`SettingsBatteryBackupSection.kt`، `SettingsUsersSection.kt`، `SettingsAlertsSection.kt`، `AppIcons.kt`):**
    - إصلاح علامة الصح المعكوسة في زر «بيانات غير مقيدة»، وتحويل صفوف الأذونات الممنوحة إلى شارات حالة زمردية مدمجة («مفعّل»)، وإبقاء زر «تغيير مجلد النسخ الاحتياطي التلقائي» ظاهراً بعد الربط، وتنسيق عدد سجلات القراءات عبر `CountFormatter.formatCount(...)`.
    - إضافة نافذة تأكيد قبل حذف أي مستخدم محفوظ (`reserve_user_confirm_delete_button`)، وتغيير أيقونة القفل إلى `AppIcons.Filled.LockOpen` عند فتح قسم المستخدمين.
    - استبدال `uri.path!!` بفحص آمن `val filePath = uri?.path` في `SettingsAlertsSection.kt`.
  - **تنظيف التكرارات والتحذيرات (`DashboardScreen.kt`، `DashboardComponents.kt`، `RedCounterAppShell.kt`، `CounterFetcher.kt`، `VipNumbersOverlay.kt`، `ExtractTabScreen.kt`):**
    - إزالة بطاقة «ربط مجلد النسخ الاحتياطي» المكرّرة من الصفحة الرئيسية، وحذف رسائل `Toast` الخمس المكرّرة المتعارضة مع شاشة الترحيب، وحذف زر الإيقاف المكرّر (`vip_banner_stop_button`) من صف التقدّم في الاستخراج.
    - إزالة `databaseEnabled = false` المهمل من `CounterFetcher.kt` و`VipNumbersOverlay.kt`، وتصحيح `foregroundWatchJob?.cancel()` إلى `foregroundWatchJob.cancel()`.
    - إزالة المعاملات غير المستخدمة (`countersCount`، `accentColor`، `activeCounterKey`، `activeCounterName`).
  - **تطوير الخزنة والسجل والاستخراج والصفحة الحية (`VaultTabScreen.kt`، `RegistryTabScreen.kt`، `ExtractTabScreen.kt`، `LiveWebViewScreen.kt`):**
    - تفعيل إضافة وتعديل ومسح الملاحظات داخل الخزنة، وإضافة شريط بحث وفلاتر التوافر (`الكل` / `متاح` / `غير متاح`) وأزرار النسخ الفردي مع مؤشر نجاح ومشاركة قائمة الأرقام، وتحسين حجم الخط الاحتياطي إلى `15.sp` ومطابقة ألوان البطاقات غير المتاحة مع السمة.
    - جعل الضغط على شريط «عرض الجديدة» في السجل يفعّل/يلغي تصفية الأرقام الجديدة فعلياً مع توسيع المجموعات.
    - توحيد ألوان بطاقات أرشيف الاستخراج مع ألوان السمة الفاتحة والداكنة وOLED.
    - إضافة زر «إضافة مستخدم» داخل شريط التنبيه في الصفحة الحية (`live_add_user_button`) للانتقال والتمرير تلقائياً إلى قسم المستخدمين في الإعدادات (`scrollToUsersToken`).
  - **تحكم مدمج بالعداد العائم: الحجم والشفافية (`MonitorModels.kt`، `SettingsJsonCodec.kt`، `LocalBackupHelper.kt`، `FloatingCounterOverlayService.kt`، `FloatingOverlayCustomizerCard.kt`، `SettingsMonitoringSection.kt`، `SettingsScreen.kt`):**
    - إلغاء الإشعار المؤقت الذي يظهر 3 ثوانٍ أعلى الشاشة وتحويله إلى بطاقة مدمجة هادئة تظهر أسفل مفتاح «العداد العائم» مباشرةً.
    - إضافة خيارَي **الحجم (`75%–135%`)** و**الشفافية (`40%–100%`)** مع معاينة حية وزر «إعادة الضبط»، وحفظهما في DataStore والنسخ الاحتياطي وتطبيقهما فورياً على الفقاعة العائمة.
  - **الاختبارات (`ChartAndLifecycleFeaturesTest.kt`):** تحديث اختبارات العداد العائم وبيانات الخلفية غير المقيدة وزر تغيير مجلد النسخ الاحتياطي لتتوافق مع السلوك الجديد.
- **منع إظهار شارة «تم رصد…» وبدء الحجز قبل التأكد من وجود الخط فعلياً (`VodafoneReserveScript.kt`، `LiveWebViewScreen.kt`، `ExampleUnitTest.kt`، `VipReserveAndFamiliesTest.kt`):**
  - توسيع `buildDetectSearchInputPhoneJs()` ليتحقق من وجود شريحة خط ظاهرة مطابقة أعلى العداد مع عدم ظهور عبارة «لا توجد أرقام» وأن قيمة `عدد الخطوط` ليست `0`، وإرجاع الحقول `hasMatchingLine` و`noNumbers` و`counterValue`.
  - إضافة دالة `shouldStartManualReserve(...)` في `LiveWebViewScreen.kt` لمنع تشغيل الحجز اليدوي أو إظهار أي شارة ما لم يتأكد وجود الخط فعلياً.
  - إضافة `parseCounterCount` و`isNoNumbersText` و`getLineAvailabilityState` في `buildReserveNumberJs()` لإرجاع `LINE_NOT_FOUND` ومنع `findLineChipAboveCounter()` من اختيار عنصر خاطئ عند غياب الأرقام أو تساوي العداد `0` (ومنع اختيار عناصر أسفل العداد).
  - إبقاء شارة الحالة مخفية (`null`) أثناء الانتظار حتى يُعثر على بطاقة الخط ويُضغط عليها فعلياً، وإيقاف المحاولة تلقائياً عند `LINE_NOT_FOUND` (بعد محاولتين يدوياً أو 6 محاولات للطلب الخارجي لمنح الصفحة مهلة تحميل) مع إعادة ضبط آخر رقم للسماح بإعادة المحاولة لاحقاً.
  - تحديث `ExampleUnitTest.kt` و`VipReserveAndFamiliesTest.kt` لتغطية شروط التحقق الجديدة.
- **تحسين وتقليل حجم ملف APK دون أي تغيير بصري أو وظيفي (`app/build.gradle.kts`، `app/proguard-rules.pro`، `AppIcons.kt`، صور `res/drawable` و`res/mipmap-*`):**
  - تحويل جميع صور PNG الـ 11 (`ic_launcher_vodafone_badge.png` وأيقونات `mipmap-*`) إلى **Lossless WebP** (`AE = 0` — تطابق بكسلي تام 100%) مع تقليص حجم الصور المصدرية من `216,530` إلى `137,546` بايت (`-36.5%`).
  - استبعاد بيانات Kotlin الوصفية غير المطلوبة أثناء التشغيل (`**/*.kotlin_builtins` و`**/*.kotlin_module`) من `packaging.resources.excludes` مع الإبقاء على `META-INF/services/*` الخاصة بـ `kotlinx.coroutines`.
  - تفعيل `packaging.jniLibs.useLegacyPackaging = true` لضغط ملفات `.so` داخل الـ APK مع الإبقاء على المعماريات الأربع كافة (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).
  - تنظيف قواعد `app/proguard-rules.pro` (إزالة التكرار الزائد وإضافة `-repackageclasses ''` و`-renamesourcefileattribute SourceFile`) مع الحفاظ على جميع قواعد `JavascriptInterface` و`RoomDatabase` و`@Entity`.
  - حذف أيقونة `AppIcons.Filled.Timer` غير المستخدمة من `AppIcons.kt`.
  - **النتائج المقاسة:** انخفض `app-debug.apk` من **`5,123,412`** إلى **`4,927,973` بايت** (`-190.9 KB` / `-3.81%`)، وانخفضت حزمة `Release` غير الموقّعة من **`2,018,191`** إلى **`1,907,825` بايت** (`-107.8 KB` / `-5.47%`؛ أي **`-62.8%`** مقارنةً بـ `app-debug.apk` الأصلي).
  - نجاح جميع الاختبارات (`124` اختباراً، `0` فشل) و`apksigner verify` و`zipalign -c 4` لملف `app-debug.apk` والتحقق من احتفاظ R8 بكل مكونات `JS Bridge` و`Room` والخدمات والويدجت.
- **إصلاح خطأ ترجمة في `VipNumbersViewModel.kt` عند الاستيراد:**
  - نقل استدعاء `autoLoadLatestArchivedRunIfNeeded(activeSourceAfterUpdate)` وحساب `activeSourceAfterUpdate` إلى خارج كتلة `_uiState.update { ... }` في كتلة `init` بحيث تُرجع اللامبدا كائن `VipNumbersUiState` المطلوب بدلاً من `Unit`، ثم التحقق من نجاح `compile_applet` و`./gradlew :app:testDebugUnitTest`.
- **إضافة فترات فحص جديدة (30 د لريد، و3 س و12 س لفليكس) + العرض التلقائي لآخر جولة فرز محفوظة (`MonitorModels.kt` و`SettingsMonitoringSection.kt` و`VipNumbersViewModel.kt` و`SniperAndBackupTest.kt` و`ChartAndLifecycleFeaturesTest.kt`):**
  - إضافة خيار **`30 د`** (`1800` ثانية) في نفس السطر داخل إعدادات **فودافون ريد** (`1 د` • `3 د` • `5 د` • `15 د` • `30 د` • `1 س`) مع تصغير المسافة وحجم الخط قليلاً عند 6 أزرار (`spacedBy(4.dp)` و`labelSmall` و`softWrap = false`) لضمان عرضها كاملةً في سطر واحد دون قصّ.
  - إضافة خياري **`3 س`** (`10_800` ثانية) و**`12 س`** (`43_200` ثانية) في نفس السطر داخل إعدادات **فودافون فليكس** (`1 س` • `3 س` • `6 س` • `12 س` • `1 ي`).
  - إضافة `autoLoadLatestArchivedRunIfNeeded(...)` داخل `VipNumbersViewModel` لتحميل **أحدث جولة فرز مؤرشفة تحتوي أرقاماً مقبولة** تلقائياً فور فتح قسم المميزة أو التبديل بين ريد وفليكس أو الانتقال إلى تبويبات السجل والعائلات والإحصاءات والخزنة متى كانت النتيجة الحالية فارغة أو بلا أرقام مقبولة (دون تغيير التبويب المفتوح).
  - منع نتائج الفرز الفارغة أو ذات `0` أرقام مقبولة في `runHtmlAnalysis` من استبدال آخر جولة صالحة أو تحويل المستخدم إلى سجل فارغ («لا يوجد» / `0` / «لا توجد أرقام مطابقة.»)، مع تحديث `deleteArchivedRun` لإعادة تحميل أحدث جولة متبقية تلقائياً عند حذف الجولة المعروضة.
  - تحديث اختبارات `SniperAndBackupTest.kt` و`ChartAndLifecycleFeaturesTest.kt` لتغطية الفترات الجديدة.
- **صيغة العد التنازلي + اختصار عنوان المربع + مربعا تصفية السجل بعد الزيادة + طي مجموعات العائلات وتقسيم الأرقام + توحيد خط السطر الواحد (`IntervalDurationHelper.kt` و`strings.xml` و`RegistryTabScreen.kt` و`FamilyExplorerSection.kt` و`FamiliesTabScreen.kt` و`VisualAnatomy.kt` و`VaultTabScreen.kt` و`ExampleUnitTest.kt` و`SpecEngineTest.kt` و`VipReserveAndFamiliesTest.kt`):**
  - تعديل `IntervalDurationHelper.formatCountdownArabic` لإزالة المسافات بين الأرقام والحروف (`3س و 45د و 6ث`، `3د و 34ث`، `4د و 30ث`، `5د`، `2س`، `43ث`) مع حذف الوحدات الصفرية.
  - حذف عبارة **`وكم نقصت`** من `stat_decreased_since_sudden` في `strings.xml` ليصبح العنوان **`مقدار الزيادة الأخيرة`**.
  - إضافة مربعي **`كل الأرقام المقبولة`** (يمين — `registry_filter_all_accepted`) و**`الأرقام الجديدة فقط`** (يسار — `registry_filter_new_only`) أعلى تبويب السجل عند عرض **«أول فرز بعد الزيادة»** فقط (`isFirstRunAfterIncrease == true`) مع إعادة ضبط التصفية تلقائياً عند تغيير الحالة.
  - تحويل عناوين مجموعات **السلاسل** و**الأزواج** في تبويب العائلات إلى صفوف قابلة للفتح والإغلاق (`ExpandLess`/`ExpandMore`) فقط عند توفر عناصر بداخلها، مع حفظ حالة كل قسم في `FamiliesTabScreen`.
  - إضافة `segmentTailDigits` داخل `VisualAnatomyBuilder` لتقسيم الأرقام غير المقسّمة (المرفوضة عند عرض «من كل الأرقام») إلى وحدات ملونة مطابقة للسجل مثل `[010] [3] [999] [1] [55] [9]`.
  - تصغير وتوحيد مقاس الخط في الوضع المدمج داخل `VisualNumberAnatomyRow` (`11.5.sp`، `letterSpacing = 0.sp`، حشوة `3.dp`، مسافة `1.5.dp`) وإبقائه في صف أفقي واحد (`Row`) وتطبيقه في **الخزنة** (`compact = true` + تقليص حشوة البطاقة وتوحيد الخط الاحتياطي) و**السجل** و**الإحصاءات** و**العائلات**.
  - إضافة اختبارات وحدوية وRobolectric Compose تغطي صيغة العد التنازلي ومربعي السجل وطي أقسام العائلات وتقسيم الأرقام المرفوضة.
- **تعديل نص زر الأرقام الزائدة في السجل + زر «كل الزيادات الكبيرة» في خريطة الساعات الذهبية + إخفاء بطاقة خطأ تحميل الصفحة في الاستخراج (`RegistryTabScreen.kt` و`DropHeatmapCard.kt` و`ExtractTabScreen.kt` و`VipReserveAndFamiliesTest.kt` و`ChartAndLifecycleFeaturesTest.kt`):**
  - حذف عبارة **«عرض كل»** من نص الزر أعلى تبويب السجل ليصبح **`الأرقام الزائدة عن الجولة السابقة (N)`** حتى يظهر كاملاً دون اقتطاع.
  - إضافة زر **`كل الزيادات الكبيرة (N)`** (`drop_heatmap_view_all_button`) أسفل شبكة الساعات الـ 24 داخل بطاقة **«خريطة الساعات الذهبية»** (أعلى سطر «أقوى ساعة للضخ»)، واستخراج `DropEventsBreakdownDialog` المشتركة لفتح نافذة مطابقة لنافذة الساعة المنفردة تعرض جميع أحداث الضخ المفاجئ عبر كل الساعات (مع دعم لقطات الشاشة `SecureFlagPolicy.SecureOff`).
  - إزالة بطاقة عرض الخطأ الحمراء (`extract_error`) أسفل البطاقة الغامقة في تبويب الاستخراج حتى لا تظهر أخطاء تحميل الصفحة المؤقتة مثل `net::ERR_CONNECTION_RESET` في ذلك المكان.
- **تعزيز استقرار محرك WebView والتعامل الآمن مع تعطل عملية العرض (`Renderer process crash code -1`) (`SafeWebViewTeardown.kt` و`CounterFetcher.kt` و`VipNumbersOverlay.kt` و`LiveWebViewScreen.kt`):**
  - إنشاء `SafeTeardownWebViewClient` ودالة `WebView.disposeSafely(...)` داخل `SafeWebViewTeardown.kt` لاستبدال `WebViewClient()` العاري أثناء التخلص من الـ WebView أو تعطل عملية العرض، بما يضمن امتصاص أي حدث `onRenderProcessGone` متأخر ومنع إنهاء التطبيق، مع فك الارتباط من الـ `ViewGroup` الأب وإزالة جسور JavaScript بأمان.
  - خفض أولوية محرك العرض للـ WebView الخامل في `CounterFetcher.parkWebViewIdle(...)` إلى `RENDERER_PRIORITY_WAIVED` مع `waivedWhenNotVisible = true` وتفعيل `onResume()` وأولوية `IMPORTANT` عند إعادة الاستخدام لتخفيف ضغط الذاكرة وتقليل أخطاء قتل عملية العرض.
  - تفعيل `waivedWhenNotVisible = true` في `VipNumbersOverlay.kt` و`LiveWebViewScreen.kt`، وإلغاء `fillDetailsJob` وتدمير الـ WebView المتعطل بأمان داخل `onRenderProcessGone` مع عرض رسالة إعادة المحاولة عند استنفاد المحاولات.
- **زر عرض جميع الأرقام الزائدة (المقبولة وغير المقبولة) أعلى سجل «أول فرز بعد الزيادة» (`VipRunArchiveStore.kt` و`VipNumbersViewModel.kt` و`RegistryCards.kt` و`AddedAfterSurgeDialog.kt` و`RegistryTabScreen.kt` و`VipNumbersOverlay.kt` و`LegendaryFeaturesTest.kt` و`VipReserveAndFamiliesTest.kt`):**
  - إضافة `VipRunArchiveSerializer.findPreviousRunBefore(...)` لاختيار **الجولة السابقة زمنياً** بدقة عند استعراض جولة مؤرشفة قديمة أو حديثة (مع تجاهل العنصر المدمج `ALL_RUNS_MERGED_ID`).
  - إضافة `VipRunArchiveSerializer.computeAllAddedSincePreviousRun(...)` لحساب **كل** الأرقام الزائدة (المقبولة وغير المقبولة معاً) مقارنةً بالجولة التي قبلها، وتحديث `VipRunArchiveStore.loadArchivedResult(...)` لتحميل `uniqueNumbers` الكاملة لجميع الجولات المؤرشفة عند توفرها.
  - إضافة `isActiveRunFirstAfterIncrease` و`allAddedAfterIncreaseNumbers` و`previousRunForDiffHasAllUnique` في `VipNumbersUiState` وتمريرها إلى `RegistryTabScreen`، وإضافة `showStatusBadge` اختيارياً في `AnalyzedNumberCard`.
  - إضافة زر **`عرض كل الأرقام الزائدة عن الجولة السابقة (N)`** أعلى `RegistryTabScreen` يظهر حصراً في **«أول فرز بعد الزيادة»** ويفتح نافذة `AddedAfterSurgeNumbersDialog` (`SecureFlagPolicy.SecureOff`) بفلاتر **`الكل`** و**`مقبولة`** و**`غير مقبولة`** وتنبيه صريح إذا كانت الجولة السابقة من أرشيف قديم يحفظ الأرقام المقبولة فقط.
  - إضافة اختباري وحدة وRobolectric Compose في `LegendaryFeaturesTest.kt` و`VipReserveAndFamiliesTest.kt`.
- **تبديل موضع مربعي «آخر زيادة كبيرة» و«آخر فحص» ودمج «آخر زيادة أو نقص» مع «آخر فحص» عند تطابقهما وتوحيد صيغة الوقت (`DashboardScreen.kt` و`DashboardComponents.kt` و`TimeFormatter.kt` و`ExampleUnitTest.kt`):**
  - نقل مربع **`آخر فحص`** ليكون بجوار **`آخر زيادة أو نقص`** في الصف العلوي أسفل البطاقة الغامقة، ونقل **`آخر زيادة كبيرة`** إلى الصف الثاني بجوار **`مقدار الزيادة الأخيرة وكم نقصت`**.
  - دمج مربعي **`آخر زيادة أو نقص`** و**`آخر فحص`** تلقائياً في مستطيل واحد بعرض الصف بعنوان **`آخر فحص`** متى تطابقت القيمة المعروضة بداخلهما (`shouldMergeChangeAndCheckCards`).
  - توحيد عرض المدة الزمنية في المربعات الثلاثة عبر `TimeFormatter.formatArabicUnifiedElapsed(...)`: كلمة كاملة بعد الرقم عند عرض وحدة واحدة (`منذ 43 ثانية`، `منذ 5 دقائق`، `منذ 4 ساعات`، `منذ 1 يوم`)، وحروف مختصرة عند عرض وحدتين (`منذ 3د و 56ث`، `منذ 5س و 34د`، `منذ 3ي و 12س`)، وتحديث الاختبارات الوحدوية.
  - تحديد المربعات الأربعة (والبطاقة المدمجة عند التطابق) بإطار خفيف وواضح موحّد عبر `dashboardStatCardBorder()` (`1.dp` بلون `onSurfaceVariant` بشفافية `0.28f`) بدلاً من `outline` الباهت.
- **نسخة احتياطية على رأس كل ساعة + فصل فلاتر السجل وتبويباته القابلة للطي + استكمال الحجز اليدوي + رفع حد الزيادات الكبيرة (`HourlyBackupScheduler.kt` و`HourlyBackupReceiver.kt` و`MonitorBootReceiver.kt` و`RedCounterApp.kt` و`HistoryScreen.kt` و`HistoryGrouping.kt` و`TelemetrySparkline.kt` و`ChartFilterComponents.kt` و`VodafoneReserveScript.kt` و`LiveWebViewScreen.kt` و`strings.xml` و`AndroidManifest.xml` و`ExampleUnitTest.kt`):**
  - **نسخة احتياطية على رأس كل ساعة:** إضافة `HourlyBackupScheduler.computeNextTopOfHourMs` و`syncHourlyBackupAlarm` و`HourlyBackupReceiver` (مسجَّل في `AndroidManifest.xml`) واستدعاؤها من `RedCounterApp.onCreate` و`MonitorBootReceiver` لتشغيل `runHourlyAutoBackup()` تلقائياً عند `HH:00:00` وإعادة جدولة الساعة التالية.
  - **فصل أزرار فلتر تبويب السجل:** فصل `الأخطاء والثوابت` إلى زرين مستقلين بترتيب RTL: **`الثوابت`** على اليمين (`filter_unchanged_chip`) و**`الأخطاء`** على الشمال (`filter_error_chip`).
  - **تبويبات قابلة للفتح والإغلاق داخل السجل:** إضافة `HistoryGrouping.kt` وتنظيم قراءات العدادات في مجموعات يومية رئيسية قابلة للطي (`اليوم`، `أمس`، `أول أمس`، والتواريخ السابقة) وفترات زمنية فرعية داخل كل يوم (`المساء`، `الظهيرة والعصر`، `الصباح`، `بعد منتصف الليل`) بنفس تصميم السجل الخاص باستخراج الأرقام المميزة.
  - **رفع حد «زيادة كبيرة» في تخصيص عرض المخطط وإصلاح التداخل:** رفع `CustomChartFilterUnit.LARGE_INCREASES.maxValue` من `10` إلى **`100`** (مع إبقاء الاختيارات السريعة `1` إلى `10`) واستخدام لواحق قصيرة (`زيادة` / `يوم` / `قراءة`) في `OutlinedTextField` لمنع اصطدام النص بزر `+`.
  - **استكمال الحجز تلقائياً عند إدخال رقم هاتف في الصفحة الحية:** إضافة `VodafoneReserveScript.buildDetectSearchInputPhoneJs()` ومراقب ذكي داخل `LiveWebViewScreen.kt` يلتقط الرقم المكتوب أو الملصق في خانة `الرقم يشمل` / `اكتب رقم` (يدعم الأرقام العربية `٠-٩` والغربية `0-9`، مع debounce `450ms` لـ 11 رقماً أو الحد الأقصى للحقل و`1200ms` لـ 8–10 أرقام) ويستكمل تلقائياً نفس خطوات الحجز حتى بطاقة «اختر «لنفسي» ثم اضغط هنا».
  - إضافة اختبارات وحدوية جديدة في `ExampleUnitTest.kt` تغطي جدولة رأس الساعة وتجميع السجل والحد الأعلى للزيادات الكبيرة ومساعدات الحجز اليدوي.
- **إعادة تنظيم بطاقة «مخطط العداد» ودمج أزرار التنظيف بداخلها وتلوين إطارها (`TelemetrySparkline.kt` و`SnapshotCleanupCard.kt` و`DashboardScreen.kt` و`ChartAndLifecycleFeaturesTest.kt`):**
  - حذف سطر التلميح النصي (`chart_hint_default` / `chart_hint_zoomed`) من أسفل شريط التكبير والتصغير.
  - نقل سطر دلالة الألوان (`LegendDot`: زيادة • تناقص • ضخ مفاجئ • ثابت) ليظهر بين الرسم البياني وأزرار التكبير والتصغير (`ChartZoomControlBar`).
  - استخراج `SnapshotCleanupButtonsRow` من `SnapshotCleanupCard` (مع بقاء `SnapshotCleanupCard` لشاشة السجل) ودمج أزرار التنظيف الأربعة مباشرةً داخل بطاقة «مخطط العداد» في الشاشة الرئيسية بدلاً من بطاقة مستقلة.
  - توحيد شكل وارتفاع الأزرار الأربعة عبر `IntrinsicSize.Min` و`fillMaxHeight()` ووضع كل كلمة في سطر مستقل داخلها (بما فيها **`حذف` / `الكل`**).
  - توضيح إطار بطاقة «مخطط العداد» بلون أزرق مميز (`GeminiSapphire.copy(alpha = 0.50f)` وسمك `1.dp`) بنفس وضوح إطار بطاقة «خريطة الساعات الذهبية».
  - تحديث اختبار `TelemetrySparklineCard` في `ChartAndLifecycleFeaturesTest.kt` للتمرير قبل النقر على زر التوسيع والتحقق من حذف سطر التلميح ووجود دلالة الألوان أعلى شريط التكبير.
- **تعيين العرض التلقائي للرسم البياني وتحسين الأعمدة الرأسية وتمركز التسميات (`DashboardScreen.kt` و`TelemetrySparkline.kt` و`TelemetryChartCanvas.kt` و`ChartPrecisionMath.kt` و`ExampleUnitTest.kt`):**
  - تغيير العرض الافتراضي للمخطط عند فتح التطبيق إلى **`آخر زيادة`** (`ChartTimeWindow.SINCE_LAST_SURGE`) مع بقاء **`فواصل الأيام`** (`true`) و**`بدون نقاط`** (`true`) مفعّلتين افتراضياً.
  - إضافة `computeAdaptiveXAxisColumnCount(visibleSpanMs)` لضبط عدد الأعمدة الرأسية ديناميكياً بين **`6` و`12` عموداً** حسب المدة المعروضة.
  - توضيح الأعمدة الرأسية (خط متصل `1.0.dp` بلون أوضح وشرطة سفلية `5.dp`) وزيادة وضوح وحجم أرقام التاريخ والوقت أسفلها (`7.2.sp` / `6.8.sp` بتباين أعلى).
  - إضافة `computeCenteredAxisLabelPositions(...)` مع ضبط `rightPad` لنصف عرض التسمية ليتوسط كل رقم عموده الرأسي تماماً دون إزاحة أو تداخل، وإضافة اختبارات وحدوية لها في `ExampleUnitTest.kt`.
- **تغيير عنوان مربع «آخر زيادة» إلى «آخر زيادة كبيرة» واعتماد الصيغة الزمنية المختصرة (`TimeFormatter.kt` و`strings.xml` و`ExampleUnitTest.kt`):**
  - تغيير `stat_last_increase` إلى **`آخر زيادة كبيرة`**.
  - تحديث `TimeFormatter.formatArabicElapsedForIncrease(...)` ليعرض المدة بالنمط المختصر: `منذ 43ث`، `منذ 1د`، `منذ 3د و 56ث`، `منذ 5س`، `منذ 5س و 34د`، `منذ 1ي`، `منذ 3ي و 12س` (مع حذف الدوال المساعدة غير المستخدمة `formatArabicHoursPhrase` و`formatArabicDayUnit` و`formatArabicHourUnit`).
- **تحديث خيارات نافذة «مخصص» في الرسم البياني (`TelemetrySparkline.kt` و`ChartFilterComponents.kt` و`DashboardScreen.kt` و`strings.xml` و`ExampleUnitTest.kt`):**
  - استبدال وحدة **«الساعات»** بوحدة **«زيادة كبيرة»** (`CustomChartFilterUnit.LARGE_INCREASES`، الافتراضي الجديد بقيمة `1`) مع اختيارات `1` إلى `10` (`maxValue = 10`) لعرض القراءات بدءاً من الزيادة الكبيرة رقم `N` من الأحدث، وإعادة استخدام الدالة الجديدة `findSuddenSurgeIndices(...)` لضمان تطابق المنطق مع زر «آخر زيادة».
  - تحديث اختيارات **«الأيام»** إلى: `1, 2, 3, 5, 7, 10, 15, 20` مع تنسيق `يوم واحد` للرقم `1`.
  - تحديث اختيارات **«عدد القراءات»** إلى: `5, 10, 20, 50, 100, 150, 250, 500, 750, 1000`.
  - تمرير `minAlertDelta` و`excludedSurgeTimestampsMs` إلى `CustomChartFilterDialog` لتطابق المعاينة (`المطابق حالياً: ... قراءة`) مع المخطط الفعلي، وتحديث الاختبارات الوحدوية لتغطية `LARGE_INCREASES` وقوائم الاختيارات الجديدة.
- **جعل زر «حذف الكل» ينفّذ التنظيف بشكل متكرر حتى تتصفر الأزرار الثلاثة (الزيادات - الأخطاء - الثابت) (`MonitorRepository.kt` و`ExampleRobolectricTest.kt`):**
  - تحويل `deleteAllCleanupSnapshotsByCounterKey(...)` من تمريرة واحدة إلى حلقة متعددة التمريرات تعيد حساب سلسلة القراءات (`recalculateCounterChainAndStatsLocked`) بعد كل دفعة حذف وتواصل تلقائياً حتى تصل عدادات `unchangedCount` و`errorCount` و`smallIncreasesCount` جميعاً إلى **`0`** (مع تحديث المراقبين والنسخ الاحتياطي التلقائي مرة واحدة فقط في النهاية)، وإضافة اختبار Robolectric متسلسل يؤكد تصفير الأزرار الثلاثة.
- **تحديث مربع «المدة منذ آخر تغيير» إلى «آخر زيادة أو نقص» بنفس تنسيق مربع «آخر فحص» (`DashboardComponents.kt` و`TimeFormatter.kt` و`strings.xml`):**
  - تغيير العنوان إلى **`آخر زيادة أو نقص`** (`stat_last_change`) واستخدام نفس مكون وتنسيق `StatTile` المطابق لمربع «آخر فحص» مع الحفاظ على مكانه الأصلي.
  - إضافة `TimeFormatter.formatArabicElapsedForChange(...)` لعرض المدة بصيغة `منذ كذا ثانية` أو `منذ كذا دقيقة وكذا ثانية` (وإخفاء الثواني عند الصفر)، وإضافة اختبارات لها في `ExampleUnitTest.kt`.
- **نقل شريط التكبير/التصغير ونص الإرشاد أسفل الرسم البياني مباشرةً (`TelemetrySparkline.kt`):**
  - نقل `ChartZoomControlBar` (أزرار التكبير والتصغير و«توسيع») ونص التلميح (`chart_hint_default` / `chart_hint_zoomed`) ليظهرا مباشرةً أسفل `PrecisionTelemetryCanvas` وفوق شريط دلالة الألوان (`LegendDot`) مع تباعد `8.dp` / `6.dp` / `10.dp`.

### 2026-12-22
- **تحديث محتوى وعناوين المربعات أسفل البطاقة الغامقة في الرئيسية مع الحفاظ التام على أماكنها الأصلية (`DashboardComponents.kt` و`DashboardScreen.kt` و`TimeFormatter.kt` و`MonitorChainAnalytics.kt` و`MonitorRepository.kt` و`MonitorViewModel.kt` و`strings.xml`):**
  - الإبقاء على نفس شبكة `2×2` بنفس الترتيب والأماكن الأصلية دون تحريك أي مربع:
    - الصف الأول (يمين): **`المدة منذ آخر تغيير`** (كما هو).
    - الصف الأول (يسار): **`آخر زيادة`** بصيغة زمنية عربية حيّة (`منذ ثانية / دقيقة / ساعة / يوم و ساعة`) عبر `TimeFormatter.formatArabicElapsedForIncrease(...)`.
    - الصف الثاني (يمين): **`آخر فحص`** بصيغة عربية حيّة (`منذ ثانية / دقيقة`) عبر `TimeFormatter.formatArabicElapsedForCheck(...)` مع إبقاء مؤقّت الثواني يعمل عند توفر `lastCompletedCheckTimestampMs`.
    - الصف الثاني (يسار): **`مقدار الزيادة الأخيرة وكم نقصت`** ويعرض بصيغة RTL صريحة: `[مقدار آخر ضخ مفاجئ]` على اليمين باللون الأخضر (`SignalEmerald`) ثم `/` ثم `[النقص منذ آخر ضخ مفاجئ]` على اليسار بلون مختلف (`SignalAmber`).
  - إضافة `lastSuddenIncreaseDelta: Long?` داخل `ActiveCounterSnapshotMetrics` و`MonitorUiState` وحسابه في `MonitorChainAnalytics.computeActiveCounterMetrics(...)`، وإضافة اختبارات التحقق في `ExampleUnitTest.kt` و`ChartAndLifecycleFeaturesTest.kt`.
- **تهيئة توقيع GitHub Actions الحتمي رباعي المراحل مع الكاش التلقائي والتجديد الدوري (`.github/workflows/blank.yml` و`.gitignore`):**
  - تطبيق الترتيب الحتمي لـ `debug.keystore`: (1) `secrets.DEBUG_KEYSTORE_BASE64` ← (2) `debug.keystore.base64` ← (3) استعادة `.ci-cache/debug.keystore` عبر `actions/cache/restore@v5` بمفتاح `vodafone-numbers-debug-keystore-v1` ← (4) توليد مرة واحدة (`PKCS12`, `RSA 2048`, `10000` يوم, `CN=Android Debug,O=Android,C=US`) وحفظه عبر `actions/cache/save@v5` عند `save_cache == 'true'`.
  - إضافة `schedule: - cron: '0 3 */5 * *'` ومهمة `keep-keystore-cache` (`if: github.event_name == 'schedule'`) لتنفيذ `actions/cache/restore@v5` فقط وتجديد الكاش قبل 7 أيام، وحراسة مهمة `build` بـ `if: github.event_name != 'schedule'`.
  - فصل فحص `keytool -list >/dev/null` عن طباعة البصمة العامة (`grep -E 'Alias name:|SHA256:' || true`) وتفعيل `set -eo pipefail`، وإضافة `.ci-cache/` إلى `.gitignore` مع إبقاء `!debug.keystore.base64`.
  - محاكاة السكربت في مجلد مؤقت (`cache miss` ← `save_cache=true` ثم `cache hit` ← `save_cache=false`) مع تطابق `SHA256`، والتحقق من خلو ملف YAML من `Tab` واستخدام `LF`، والتحقق من توافق Gradle `9.3.1` / JDK `21` / AGP `9.1.1` / Kotlin `2.4.21` / KSP `2.3.6` دون أي `continue-on-error`.
  - الإبقاء على `applicationId` (`com.aistudio.redcounter.vfnmrx`) و`namespace` (`com.example`) و`versionCode` (`1`) و`signingConfigs` دون أي تعديل ودون نشر أي أسرار أو قيم Base64 خام.
- **تحديث اسم التطبيق إلى `Vodafone Numbers` في المشروع والمنصة وCI، وإلى `أرقام فودافون` على شاشة المستخدم:**
  - ضبط `metadata.json` (`"name": "Vodafone Numbers"`) و`settings.gradle.kts` (`rootProject.name = "Vodafone Numbers"`) ومسار العمل `.github/workflows/blank.yml` (`Build Vodafone Numbers APK` و`dist/Vodafone-Numbers.apk` و`Vodafone-Numbers-APK`)، وتحديث ترويسة `RedCounterApp.kt`.
  - ضبط اسم التطبيق الظاهر للمستخدم في `app/src/main/res/values/strings.xml` (`app_name` و`quick_tile_label` وتسميات الويدجت المدمج/الكبير/الشامل)، وفي `MonitorQuickTileService.kt`، و`MonitorMorningSummaryHelper.kt` إلى **`أرقام فودافون`**.
  - تحديث اختبار `ExampleRobolectricTest.kt` (`read app name from context`) لتوقّع `"أرقام فودافون"`.
  - الإبقاء على `applicationId` (`com.aistudio.redcounter.vfnmrx`) و`namespace` (`com.example`) و`versionCode` (`1`) ومجلد النسخ الاحتياطي الحالي `BACKUP_FOLDER_NAME = "عداد الأرقام"` كما هي لحماية التحديث فوق النسخة القديمة وعدم كسر اكتشاف النسخ الاحتياطية السابقة.
- **إصلاح خطأ KSP وخطوة التحقق من التوقيع في GitHub Actions (`.github/workflows/blank.yml` و`gradle/libs.versions.toml`):**
  - ترقية `googleDevtoolsKsp` من `2.3.5` إلى **`2.3.6`** في `gradle/libs.versions.toml` (دون أي تكرار أو تعارض في التعريفات)، مما أصلح جذرياً خطأ `AWT-EventQueue-0 NullPointerException` (`ApplicationManager.getApplication() is null` في `BinaryFileTypeDecompilers.lambda$notifyDecompilerSetChange$1`)؛ وتأكّد اختفاؤه تماماً عند إعادة تشغيل `:app:kspDebugKotlin` و`:app:kspDebugUnitTestKotlin` و`:app:testDebugUnitTest --no-daemon`.
  - تحسين خطوة `Prepare Build Environment` في `.github/workflows/blank.yml`: إعطاء الأولوية لسر GitHub `DEBUG_KEYSTORE_BASE64` مع تنظيف المسافات/الأسطر الجديدة قبل فك الترميز، والإبقاء على `debug.keystore.base64` كخيار بديل لحماية التحديث فوق النسخة السابقة، وإلغاء توليد مفتاح عشوائي مع إصدار `::error::` صريح عند غياب كلا المصدرين، والتحقق من سلامة مخزن المفاتيح عبر `keytool -list`.
  - التحقق من جميع اختبارات الوحدة وRobolectric (`14` ملفات / `113` اختباراً — `0` فشل، `0` أخطاء، `0` متخطّى) وبناء `app/build/outputs/apk/debug/app-debug.apk` بنجاح (`4.9M`).
- **تحديث شعار التطبيق (الأيقونة التكيفية ونسخ الكثافات) بتدرج سماوي مع وردي بأسلوب «أنا فودافون»:**
  - تحديث خلفية الأيقونة التكيفية (`app/src/main/res/drawable/ic_launcher_background.xml`) إلى تدرج خطي قطري (`angle="315"`) من السماوي (`#12CFFF`) مروراً بـ `#8A9CEE` إلى الوردي (`#FC5EB4`) بدلاً من الأحمر الثابت (`#C80201`).
  - استبدال `ic_launcher_vodafone_badge.webp` بملف `ic_launcher_vodafone_badge.png` (خلفية شفافة مع ظل ناعم وشارة بيضاء لامعة تحتوي على رمز القطرة/الموجات المتدرج بين السماوي والوردي بدون هالات أو حواف)، وضبط `ic_launcher_foreground.xml` على `108dp × 108dp` مع بقاء الشارة داخل المنطقة الآمنة (`~56.5dp` ضمن `66dp`).
  - توليد أيقونات PNG الاحتياطية لجميع الكثافات (`mipmap-mdpi` إلى `xxxhdpi`) لملفي `ic_launcher.png` و`ic_launcher_round.png` (مقصوصة دائرياً بحواف شفافة ناعمة) وحذف ملفات `.webp` القديمة من مجلدات `mipmap-*`.
- **إضافة زر إظهار/إخفاء الرقم السري أثناء الكتابة (`SettingsUsersSection.kt` و`AppIcons.kt`):**
  - إضافة أيقونتَي `Visibility` و`VisibilityOff` داخل `AppIcons.Filled` وتوحيد حقول الرقم السري الستة (إنشاء الرقم السري وتأكيده، فتح قسم المستخدمين، وتغيير الرقم السري) عبر المكون المشترك `PinOutlinedTextField` مع زر عين تفاعلي (`*_visibility_toggle`) بمساحة لمس قياسية `48.dp` لإظهار وإخفاء الأرقام أثناء الكتابة.
- **السماح الصريح بأخذ لقطات الشاشة في أي جزء من التطبيق:**
  - التحقق من عدم وجود `FLAG_SECURE` في أي ملف من المشروع أو البيان، وإضافة `allowScreenshots()` داخل `MainActivity.kt` (`onCreate` و`onResume`) لمسح `WindowManager.LayoutParams.FLAG_SECURE` صراحةً وتفعيل `setRecentsScreenshotEnabled(true)` على Android 13+.
  - ضبط `securePolicy = SecureFlagPolicy.SecureOff` في `OnboardingDialog.kt` و`FullscreenChartDialog.kt` (مع `clearFlags(FLAG_SECURE)` لنافذة الرسم البياني بملء الشاشة).
- **الرجوع خطوة بخطوة أثناء رحلة الحجز فقط (`LiveWebViewScreen.kt` و`RedCounterAppShell.kt`):**
  - إضافة حالة `isReserveSessionActive` في `RedCounterAppShell.kt` تُفعَّل حصرياً عند الضغط على زر **«حجز»** وتُصفَّر عند التنقل اليدوي بين التبويبات أو الخروج من الرحلة.
  - إضافة `BackHandler` داخل `LiveWebViewScreen.kt` ومنطق `ReserveBackAction` / `resolveReserveBackAction(...)`: أثناء الحجز فقط، يُغلق اختيار المستخدم أولاً إن كان مفتوحاً، ثم ينفّذ `webView.goBack()` خطوة بخطوة (مع إلغاء `fillDetailsJob` وإخفاء بطاقة «لنفسي»)، ولا يعود إلى التطبيق إلا عند نفاد سجل WebView. عند فتح الصفحة الحية مباشرةً يبقى الرجوع المباشر إلى الرئيسية.
  - إضافة اختبار وحدة لـ `resolveReserveBackAction` في `VipReserveAndFamiliesTest.kt` (إجمالي `113` اختباراً).
- **تحسين الاحترافية والأداء وتنظيف الدوال والملفات غير المستخدمة وتقليص حجم APK (`8.9 MB` ← `4.65 MB`):**
  - **حذف الكود والموارد غير المستخدمة:** حذف الملف غير المستخدم `SettingsFloatingSection.kt`، وحذف الدوال غير المستخدمة `RegistryStatPill` (`RegistryCards.kt`)، و`removeCounterConfig`/`restoreCounterStats` (`SettingsDataStore.kt`)، و`tryAutoRestoreFromJson` (`MonitorViewModel.kt`) مع استيراد `LocalBackupHelper` غير المستخدم، و`resolveBackupFolderDocUri`/`openBackupFolder`/`readLatestBackupJsonFromInternalRoot`/`readLatestBackupJsonFromTree` (`BackupStorageHelper.kt`)، و8 ألوان قديمة غير مستخدمة (`Obsidian*`/`Alabaster*` في `Color.kt`)، والنص غير المستخدم `settings_open_backup_folder` (`strings.xml`)، و3 أيقونات متجهة غير مستخدمة (`EditNote`, `Restore`, `FactCheck` في `AppIcons.kt`).
  - **تقليص حجم APK:** إزالة ملف `app/build/outputs/apk/debug/app-debug.apk` القديم الذي كان يحتوي فجوة حشو تزايدي بحجم `~4.4 MB` وإعادة حزمه ليصبح **`4.65 MB` (`4,877,287` بايت)** بدلاً من `8.9 MB`.
  - **تعزيز السلاسة والأداء وتنظيم الواجهة:** إزالة `animateColorAsState` الثابتة من `Theme.kt`، وإيقاف حركة نبض الرادار (`rememberInfiniteTransition`) في `DashboardHeroCard.kt` عند توقف المراقبة أو انقطاع الإنترنت لتوفير البطارية والـ GPU مع توحيد ألوان التباين الثانوي، وإضافة `remember` لـ `activeProfile`/`activeAccentColor` ووسوم `contentType` في `LazyColumn` داخل `DashboardScreen.kt` و`HistoryScreen.kt` و`SettingsScreen.kt`، وتسطيح `Column` الزائد في `HistoryScreen.kt`، وتنعيم انتقال التبويبات (`Crossfade` إلى `140ms`) مع إبراز عنوان التبويب النشط بخط عريض في `RedCounterAppShell.kt`، وإصلاح تحذير المترجم في `ChartFilterComponents.kt:129`.
- **وضع علامة صح على مربع الإقرار والضغط على زر «الذهاب للدفع» في نهاية رحلة الحجز (`VodafoneReserveScript.kt` و`LiveWebViewScreen.kt`):**
  - توسيع `VodafoneReserveScript.buildFillUserDetailsJs(...)` بخطوتين إضافيتين بعد تأكيد خيار «بيانات دعم الدفع»: البحث عن مربع الاختيار الخاص بنص **«أقر على مشاركة بياناتي مع فوداوفن بعد استلام خطي لتأكيد الهوية إلكترونيا…»** (مع دعم الإملاء الفعلي `فوداوفن` وكذلك `فودافون` والاعتماد على `label`/السلف/مجاورة زر الدفع كبدائل آمنة) والنقر عليه مباشرةً دون فتح روابط الخصوصية أو الشروط، مع بديل native setter و`input`/`change` والتحقق من تحديده (`WAITING_CONSENT_CHECKBOX` ← `VERIFYING_CONSENT_CHECKBOX`).
  - بعد تأكيد تحديد مربع الإقرار، يبحث السكربت عن زر **«الذهاب للدفع»** أسفل الصفحة ويضغطه (`WAITING_GO_TO_PAYMENT` ← `DONE`) مع تمرير لطيف فقط عند عدم ظهور مربع الإقرار أو الزر في نطاق العرض.
  - تحديث حلقة `startFillingUserDetails` في `LiveWebViewScreen.kt` (رفع الحد إلى `60` محاولة، تتبّع `consentDone` و`goToPaymentDone`، وإضافة رسائل الحالة الجديدة)، وتوسيع اختبار `buildFillUserDetailsJs` في `VipReserveAndFamiliesTest.kt` (إجمالي `112` اختباراً).
- **إصلاح الرجوع التلقائي بعد تفعيل «السماح بظهور التطبيق فوق التطبيقات الأخرى» + تأجيل جولة التعريف لبعد استيراد جميع النسخ الاحتياطية:**
  - تحديث `PermissionReturnWatcher.kt`: إزالة الراية المتعارضة `FLAG_ACTIVITY_REORDER_TO_FRONT` من `buildReturnToMainIntent`، وإضافة مراقبة فورية عبر `AppOpsManager.OnOpChangedListener` مع فحص مزدوج (`canDrawOverlays` و`AppOpsManager`)، وإطلاق العودة قبل تشغيل خدمة الزر العائم، مع إعادة محاولة عبر `PendingIntent` (`MODE_BACKGROUND_ACTIVITY_START_ALLOWED` على Android 14+) وزيادة مهلة المراقبة إلى 120 ثانية.
  - تحديث `RedCounterAppShell.kt`: فتح إعدادات «إظهار فوق التطبيقات الأخرى» مباشرةً بـ `startActivity` بدلاً من `StartActivityForResult` وحذف `overlayPermissionLauncher` غير المستخدم.
  - إضافة `StartupPermissionFlow.shouldShowOnboardingDialog(...)` وتتبّع حالات `freshInstallImportCheckCompleted` و`pendingFolderPickerForImport` و`isImportingAllBackups` داخل `RedCounterAppShell.kt` لمنع ظهور جولة التعريف (`OnboardingDialog`) أو شاشات الأذونات التلقائية قبل اكتمال فحص/اختيار مجلد النسخ الاحتياطي واستيراد جميع النسخ منه.
  - تحديث اختبار `PermissionReturnWatcher` وإضافة اختبار `shouldShowOnboardingDialog` في `ChartAndLifecycleFeaturesTest.kt` (إجمالي `112` اختباراً).
- **حفظ واستعادة بيانات المستخدمين والرقم السري ضمن النسخة الاحتياطية (`BACKUP_VERSION = 6`):**
  - إضافة `ReserveUsersPinBackup` ودوال `hasAnyData` و`exportPinBackup` و`restorePinBackup` و`mergeUsers` و`combineBatchUsers` ومستمع التغييرات في `ReserveUsersStore.kt`.
  - تحديث `LocalBackupHelper.kt` (`BACKUP_VERSION = 6`) و`BackupSummary` و`BackupImportSelection` (`includeReserveUsers`) لتضمين وقراءة `reserveUsers` و`reserveUsersPin` وتحديث `exportManifest`.
  - ربط `ReserveUsersStore` داخل `AppContainer` (`RedCounterApp.kt`) و`MonitorRepository.kt` و`MonitorBackupHelper.kt` لدعم التصدير والاستيراد المفرد والمتعدد والاسترجاع التلقائي (وضع `REPLACE` و`MERGE` وتوافق النسخ الأقدم التي لا تحوي `reserveUsers`).
  - تحديث `MonitorViewModel.kt` (`PendingBatchBackupPreview`) وإضافة خيار **«بيانات المستخدمين»** في `BackupImportDialogs.kt` (`backup_cat_users` / `batch_backup_cat_users`)، وتحديث `SettingsUsersSection.kt` لتحديث العرض تلقائياً عند الاستيراد وجدولة النسخ الاحتياطي التلقائي عند تعديل المستخدمين أو الرقم السري.
  - تحديث `SecurityHardeningJvmTest.kt` وإضافة اختبار شامل لنسخ واستعادة المستخدمين والرقم السري في `FullBackupRestoreTest.kt` (إجمالي `111` اختباراً).
- **إلغاء التمرير لأسفل بعد إدخال البيانات والانتظار لحظة ثم الضغط على «التالي» (`VodafoneReserveScript.kt` و`LiveWebViewScreen.kt`):**
  - إزالة `window.scrollBy` و`nextBtn.scrollIntoView` بعد تعبئة حقول الرقم القومي والاسم الأول والاسم الأخير وأثناء انتظار قسم «بيانات دعم الدفع»، وإضافة تأخير وجيز `PRE_NEXT_CLICK_DELAY_MS = 1_200L` (`fieldsFilledAt`) قبل الضغط على زر «التالى» مباشرةً.
  - تحديث رسالة الحالة في `LiveWebViewScreen.kt` وتأكيدات اختبار `buildFillUserDetailsJs` في `VipReserveAndFamiliesTest.kt`.
- **الفتح التلقائي التسلسلي لأذونات البطارية والزر العائم ومنع إيقاف النشاط عند بدء التشغيل:**
  - إنشاء `StartupPermissionFlow.kt` لتحديد الخطوة التالية الناقصة بالترتيب: **استثناء البطارية** ← **إظهار فوق التطبيقات الأخرى** ← **منع إيقاف نشاط التطبيق مؤقتاً**، مع تتبّع الخطوات المعروضة لمنع التكرار أو الحلقات اللانهائية.
  - تحديث `RedCounterAppShell.kt` لتشغيل التسلسل تلقائياً عند بدء التشغيل بعد استقرار الاسترجاع التلقائي وإذن الإشعارات والتعريف/مجلد النسخ الاحتياطي، مع انتظار `ON_RESUME` بين كل شاشة وأخرى.
  - تحديث `SystemSettingsHelper.requestBatteryOptimizationExemption` و`requestOverlayPermission` لإرجاع `Boolean` يمنع توقف التسلسل عند تعذر فتح نافذة نظام.
  - إضافة اختبار وحدة لـ `StartupPermissionFlow` في `ChartAndLifecycleFeaturesTest.kt` (إجمالي `110` اختباراً).
- **الضغط على «التالى» + بند «بيانات دعم الدفع» لكل مستخدم («تقديم أحد المستندات» / «دفع مبلغ التأمين»):**
  - إضافة `PaymentProofOption` (`DOCUMENTS` / `DEPOSIT`) داخل `ReserveUsersStore.kt` مع حفظ متوافق مع المستخدمين المحفوظين سابقاً (الافتراضي `DOCUMENTS`).
  - إضافة خيار الاختيار بين **«تقديم أحد المستندات»** و**«دفع مبلغ التأمين»** داخل نافذة إضافة/تعديل المستخدم في `SettingsUsersSection.kt` وعرضه على بطاقة كل مستخدم وفي نافذة اختيار المستخدم عند الحجز (`LiveWebViewScreen.kt`).
  - توسيع `VodafoneReserveScript.buildFillUserDetailsJs(...)` لينزل لأسفل بعد ملء البيانات ويضغط **«التالى»**، ثم ينتظر فتح قسم **«بيانات دعم الدفع»** ويحدد خيار الـ Radio المطابق للمستخدم المختار مع التحقق الفعلي من التحديد (`VERIFYING_PAYMENT_OPTION` → `DONE`)، وتحديث حلقة `startFillingUserDetails` في `LiveWebViewScreen.kt`.
  - تحديث اختبارات `buildFillUserDetailsJs` و`ReserveUsersStore` في `VipReserveAndFamiliesTest.kt` للتحقق من حفظ واسترجاع `PaymentProofOption` وخطوات «التالي» و«بيانات دعم الدفع» (إجمالي `109` اختباراً).
- **دمج بطاقة الصلاحيات بالرئيسية + التفعيل التلقائي للزر العائم عند فتح التطبيق:**
  - دمج بطاقتَي `SystemPermissionsStrip` و`NotificationsAndOverlayPermissionsStrip` في بطاقة واحدة موحّدة `UnifiedPermissionsStrip` (`unified_permissions_strip`) في `DashboardComponents.kt` و`DashboardScreen.kt` تعرض مجتمعةً: **«الزر العائم»**، **«استثناء البطارية»**، **«العمل في الخلفية»** (عند تقييد الخلفية على Android 9+ عبر `SystemSettingsHelper.isBackgroundRestricted`)، و**«منع إيقاف النشاط»** (إضافةً لبيانات الخلفية والإشعارات عند غيابها).
  - تحديث `PermissionReturnWatcher.watchAppDetailsSettings` و`RedCounterAppShell.kt` لمراقبة تحرير تقييد الخلفية والعودة التلقائية للرئيسية.
  - جعل `floatingOverlayEnabled` مفعَّلاً افتراضياً (`true`) في `MonitorModels.kt` و`SettingsDataStore.kt` وبديل `LocalBackupHelper.kt`، وتشغيل `FloatingCounterOverlayService` تلقائياً داخل `MonitorViewModel.checkOnAppOpen()` وفور منح إذن الظهور فوق التطبيقات الأخرى في `ON_RESUME`.
  - إضافة اختبار في `ChartAndLifecycleFeaturesTest.kt` للتحقق من البطاقة الموحّدة والقيمة الافتراضية `floatingOverlayEnabled = true` (إجمالي `109` اختباراً).
- **إيقاف الاختيار التلقائي لـ «لنفسي» + بطاقة «إتمام العملية» + قسم «المستخدمون» المحمي برقم سري:**
  - تعديل `VodafoneReserveScript.kt` لإزالة الانتظار والاختيار التلقائي لخيار «لنفسي» بعد الضغط على «إختر» تحت «بتشتري لمين؟»، وإعادة `WAITING_USER_MYSELF` ليتولى المستخدم اختيار «لنفسي» يدوياً.
  - إضافة `VodafoneReserveScript.buildFillUserDetailsJs(nationalId, firstName, lastName)` لملء حقول **الرقم القومي** (مع استبعاد حقول المصنع/السيريال ومطابقة `maxLength === 14`)، **الاسم الأول**، و**الاسم الأخير** عبر `shadowRoot` (`queryAllDeep`) وأحداث `input`/`change`/`blur`.
  - إضافة بطاقة عائمة في `LiveWebViewScreen.kt` بعنوان **«اختر «لنفسي» ثم اضغط هنا»** وزر **«إتمام العملية»**، تملأ البيانات مباشرة عند وجود مستخدم واحد، أو تعرض نافذة اختيار عند وجود أكثر من مستخدم، مع إلغاء `fillDetailsJob` داخل `onDispose`.
  - إنشاء مخزن `ReserveUsersStore.kt` (تشفير AES-256-GCM عبر `SecurePrefsCrypto`، قفل برقم سري 4–8 أرقام ببصمة `SHA-256` مملّحة 12,000 دورة وتحقق ثابت الزمن، واستخدام `android.util.Base64` لتوافق API 24+) وقسم **«المستخدمون»** في `SettingsUsersSection.kt` داخل `SettingsScreen.kt` مع قفل تلقائي عند الخروج من الإعدادات.
  - تحديث اختبار `VodafoneReserveScript` وإضافة اختبارين لـ `buildFillUserDetailsJs` و`ReserveUsersStore` في `VipReserveAndFamiliesTest.kt` (إجمالي `108` اختباراً).
- **إضافة انتظار ثانيتين (`2000ms`) قبل الضغط على «لنفسي» (`VodafoneReserveScript.kt` و`LiveWebViewScreen.kt`):**
  - إضافة `PRE_MYSELF_CLICK_DELAY_MS = 2_000L` وحالة `DROPDOWN_OPENED_WAITING_DELAY` للانتظار ثانيتين بعد فتح قائمة «إختر» (أو الوصول إلى قسم «بتشتري لمين؟» في القوائم الأصلية `<select>`) قبل اختيار «لنفسي»، مع تأخير إعادة فتح القائمة إلى `preMyselfDelayMs + 2600ms`.
  - تحديث رسالة الحالة والتوقيت في `LiveWebViewScreen.kt` وإضافة تأكيدات في `VipReserveAndFamiliesTest.kt`.
- **إصلاح اختيار «لنفسي» بعد فتح قائمة «إختر» في صفحة الملخص (`VodafoneReserveScript.kt` و`LiveWebViewScreen.kt`):**
  - دعم الوصول إلى عناصر `<select>` الأصلية حتى لو كانت مخفية (`opacity: 0`) خلف زر مخصص باستخدام `HTMLSelectElement.prototype.value` setter وأحداث `input`/`change` (`composed: true`) لمنع فتح قائمة Android الأصلية غير القابلة للنقر برمجياً، وعدم التعامل مع أي `<select>` كزر فتح مخصص.
  - إضافة `queryAllDeep` لاجتياز `shadowRoot` داخل مكونات Vodafone الويب (`vf-*`)، وتوسيع مطابقة «لنفسي» وعدم تجاهل العناصر الداخلية التي تحمل `pointer-events: none`.
  - فتح القائمة المخصصة بنقرة واحدة نظيفة (`dispatchSimpleClick`) لمنع الإغلاق المزدوج، والضغط على خيار «لنفسي» بدون `scrollIntoView`/`focus` لمنع إغلاق القائمة قبل استلام النقرة، وتأخير إعادة فتح القائمة إلى `2600ms` بدلاً من `1400ms`.
  - إضافة خطوة تحقق فعلية (`isMyselfConfirmedInDom` وحالة `VERIFYING_MYSELF_SELECTION`) تتأكد من اختيار «لنفسي» أو ظهور حقل «أدخل الرقم القومى» قبل إنهاء العملية، وتوسيع اختبار `VipReserveAndFamiliesTest.kt`.
- **استكمال تسلسل الحجز التلقائي (اختيار الباقة + «بتشتري لمين؟» ← «لنفسي»):**
  - توسيع `VodafoneReserveScript.kt` بخطوتين إضافيتين بعد الضغط على «إختر هذا الخط»: انتظار صفحة الباقات والضغط على **«إختار باقة»** (مع تفضيل بطاقة `RED+ ESSENTIAL`)، ثم التمرير في صفحة الملخص إلى **«بتشتري لمين؟»** وفتح قائمة **«إختر»** (أصلية `<select>` أو مخصصة) واختيار **«لنفسي»**.
  - إضافة تتبع `resumeStage` (`START` → `AFTER_LINE_CHOSEN` → `AFTER_PLAN_CHOSEN`) في `LiveWebViewScreen.kt` مع رفع حد المحاولات إلى `90` لضمان إكمال الخطوات حتى عند بطء الشبكة أو إعادة تحميل الصفحة، وتحديث رسائل الحالة.
  - توسيع اختبار `VodafoneReserveScript` في `VipReserveAndFamiliesTest.kt` للتحقق من خطوتي الباقة و«بتشتري لمين؟» و«لنفسي» و`AFTER_PLAN_CHOSEN`.
- **تطوير تسلسل الحجز التلقائي في الصفحة الحية (`VodafoneReserveScript.kt` و`LiveWebViewScreen.kt`):**
  - اعتماد تسلسل من 4 خطوات متتابعة لكل محاولة حجز (مع مفتاح حالة مرتبط بـ `attemptNonce`): لصق الرقم مرة واحدة دون تكرار (مع دعم صيغة 9 أرقام مثل `039991655` عند اقتطاع الموقع لـ `01`)، ثم الضغط على بطاقة الخط الموجودة مباشرة أعلى العداد (`عدد الخطوط`)، ثم **انتظار ثانيتين (`2000ms`)**، ثم الضغط على زر **«إختر هذا الخط»** المثبّت أسفل الصفحة.
  - توسيع البحث عن زر «إختر هذا الخط» ليشمل كامل `document` بدلاً من الاقتصار على `vf-lines-pool`، مع تطبيع الهمزات العربية (`إ/أ/آ` → `ا`) وتفضيل الأزرار `fixed`/`sticky` أسفل الشاشة، وإرسال أحداث `pointerdown`/`mousedown`/`pointerup`/`mouseup`/`click`.
  - تحديث رسائل الحالة والتوقيت التكيّفي في `LiveWebViewScreen.kt` وتوسيع اختبار `VodafoneReserveScript` في `VipReserveAndFamiliesTest.kt`.
- **توضيح عناوين مجموعات السلاسل والأزواج في قسمي العائلات والإحصاءات (`FamilyExplorerSection.kt` و`StatsTabScreen.kt`):**
  - تحويل عنوان كل مربع في `FamilyGroupCard` من نص أخضر مباشر منخفض التباين إلى **شريط عنوان عالي التباين** (`primaryContainer` مع خط عريض `titleSmall` بلون `onPrimaryContainer` وأيقونة `Layers`) وإطار خارجي أوضح (`1.2.dp`)، مع تقوية عناوين الأقسام إلى `titleMedium` (`ExtraBold`، `onSurface`).
  - استبدال الصياغة المبهمة `(طول 3)` / `(طول 4)` بشارة عدد عربية بارزة داخل شريط العنوان (`رقمان`، `3 أرقام`، `4 أرقام`، ...)، وتغيير ملاحظة «طول ≥ 3» في جدول الإحصاءات إلى «3 أرقام أو أكثر».
  - تحديث اختبارات `VipReserveAndFamiliesTest.kt` للتحقق من ظهور شارتَي «رقمان» و«3 أرقام» واختفاء «طول 3».
- **رفض أي قراءة أقل من 50 كقراءة غير صالحة ومنع احتساب الزيادة بعدها كضخ مفاجئ:**
  - إضافة الثابت المركزي `MonitorTarget.MIN_VALID_COUNT = 50L` واستخدامه في التحليل والجلب والتخزين (`CounterTextParser` مع `parseInvalidLowCount`، `WebViewCounterFetcher` برمز `LOW_COUNT:<n>`، `MonitorRepository`، `LiveWebViewScreen`، `SettingsDataStore`، `SettingsStatsHelper`، و`CounterWidgetUpdater`).
  - توسيع `MonitorChainAnalytics` لاعتبار أي قراءة `< 50` (سواء كانت `0` أو `1..49` أو قراءة قديمة من نسخة احتياطية) خطأً (`ERROR`)، واستبعاد أول قراءة صالحة تليها (حتى بعد مهلات أو أخطاء وسيطة) من التنبيهات الفورية و`lastSuddenIncreaseTimestampMs` ومن تمييز الضخ المفاجئ في الرسم البياني (`TelemetrySparkline`) وخريطة الساعات (`DropHeatmapCard`) ومحلل الوتيرة (`DropCadenceAnalyzer`) وقسم الأرقام المميزة (`VipNumbersViewModel`)، مع ضمان عدم رسم أي نقطة `< 50` في الرسم البياني (بما في ذلك نقطة الارتكاز الابتدائية).
  - تحديث `LocalBackupHelper.parse` لتحويل قراءات النسخ الاحتياطية القديمة `< 50` إلى `ERROR` وتحديث `MonitorBackupHelper` لإعادة حساب السلسلة والإحصاءات عند استبدال البيانات بنسخة تحوي قراءات غير صالحة.
  - تحديث اختبارات `CounterTextParserTest` و`SecurityAndHardeningTest` وإضافة اختبارات شاملة للحد `49`/`50` والرسوم البيانية والضخ المفاجئ والنسخ الاحتياطي في `ExampleRobolectricTest` (إجمالي `106` اختباراً).
- **الرجوع التلقائي إلى الشاشة الرئيسية عند ضبط صلاحيات النظام:**
  - إضافة `PermissionReturnWatcher.kt` لمراقبة تغيّر أذونات «إظهار فوق التطبيقات الأخرى» و«إيقاف نشاط التطبيق مؤقتاً عند عدم استخدامه» و«معلومات عن التطبيق» واستثناء البطارية والبيانات غير المقيدة (فحص خفيف كل `250ms` بحد أقصى 60 ثانية ويُلغى فوراً عند `ON_RESUME`).
  - فور تفعيل الإذن/تعطيل القيد، يعيد التطبيق فتح `MainActivity` مباشرةً على الشاشة الرئيسية (`AppTab.DASHBOARD`) مع رمز الحماية الداخلي `InternalLaunchGuard`، وإضافة اختبار وحدة في `ChartAndLifecycleFeaturesTest.kt`.
  - ربط المراقب داخل `SystemSettingsHelper.kt` و`RedCounterAppShell.kt` مع توجيه `ON_RESUME` للرئيسية عند تغيّر الحالة.
- **الإعدادات والنسخ الاحتياطي (حذف زر فتح المجلد وإعادة تسمية زر الاستيراد):**
  - حذف زر «فتح مجلد النسخ الاحتياطية» عند ربط المجلد في `SettingsBatteryBackupSection.kt` وتنظيف معالج `onChangeBackupFolder` في `RedCounterAppShell.kt`.
  - تغيير نص زر «استيراد عدة نسخ» إلى «استيراد» وموازنة عرض زري «تصدير» و«استيراد».
  - تحديث اختبارات `ChartAndLifecycleFeaturesTest.kt` للتحقق من حذف زر فتح المجلد واعتماد اسم «استيراد».
- **الاستيراد التلقائي لجميع النسخ بعد التثبيت:**
  - تحديث `RedCounterApp.attemptAutoRestoreOnLaunch()` لاستيراد ودمج **جميع** ملفات النسخ الاحتياطية داخل المجلد زمنياً (بوضع `REPLACE`) مباشرةً بعد التثبيت بدلاً من الاكتفاء بأحدث ملف فقط، وإتاحة `initialAutoRestoreCompleted`.
  - إضافة تلميح ربط المجلد لمرة واحدة بعد التثبيت (`fresh_install_import_prompted`) على Android 11+ عند غياب صلاحية القراءة المباشرة، مع قراءة واستيراد جميع النسخ من المجلد فور اختياره عبر `mergeMultipleBackupImportsDirectly(..., replaceExisting = true)`.
- **تضمين واسترجاع نغمة التنبيه الصوتية المخصصة في النسخ الاحتياطية:**
  - إنشاء `AlertToneStorageHelper.kt` لنسخ النغمة المختارة داخلياً في `filesDir/alert_tones/` وتضمينها داخل JSON كـ `alertToneData` (Base64 بحد أقصى 10 MB) واسترجاعها والتحقق من قابليتها للتشغيل.
  - تحديث `LocalBackupHelper.kt` و`SettingsDataStore.kt` و`MonitorBackupHelper.kt` و`MonitorRepository.kt` لتضمين الصوت عند التصدير، واسترجاعه في الاستيراد المفرد والمتعدد (مع أخذ أحدث نسخة تحتوي `alertToneData` داخل الدفعة)، ومنع الكتابة فوق `alertToneUri` المستعاد من `rawMonitorPreferences`، وضبط `needsAlertToneSelection` بدقة.
  - تحديث `AlarmAlertSoundPlayer.kt` و`SettingsAlertsSection.kt` لتشغيل ملفات `file://` الداخلية عبر `FileInputStream.fd` في `MediaPlayer` عند تجربة التنبيه والإنذارات والمعاينة، وتحديث `NotificationHelper.resolveToneUri` لتجنّب تمرير `file://` خاص إلى `system_server`.
  - إضافة اختبار شامل في `FullBackupRestoreTest.kt` يتحقق من التصدير المضمَّن ومسح البيانات/الملف الخارجي ثم الاستيراد المفرد والمتعدد واستعادة بايتات الصوت المطابقة.
- **الاستيراد والنسخ الاحتياطي:** جعل زر «استيراد كل النسخ في المجلد» يدمج السجلات والبيانات مباشرة بدون شاشة معاينة.
- **التنبيهات الصوتية والاهتزاز:**
  - إضافة `AlarmAlertSoundPlayer` (`USAGE_ALARM`) وضبط `setBypassDnd(true)` لتشغيل صوت الضخ المفاجئ حتى في الوضع الصامت وعدم الإزعاج (مع احترام ساعات الهدوء/وضع النوم)، وإضافة `MODIFY_AUDIO_SETTINGS`.
  - إيقاف الرنين والاهتزاز فوراً عند الضغط على زر رفع الصوت أو خفض الصوت (في المقدمة عبر `MainActivity.dispatchKeyEvent` وفي الخلفية عبر `android.media.VOLUME_CHANGED_ACTION` مع حماية `450ms` ضد التغيير البرمجي الأولي).
  - إصلاح عدم عمل الاهتزاز عند تفعيله في الإعدادات عبر تشغيل الاهتزاز مباشرة بـ `VibratorManager`/`Vibrator` (`USAGE_ALARM`) عند تفعيل `vibrationEnabled` وإيقافه مع الصوت، وتمرير `vibrationEnabled` من `NotificationHelper.showFlashDropAlert`.
  - إضافة اختبارات `AlarmAlertSoundPlayerTest.kt` للتحقق من أزرار الصوت ومهلة الحماية.
- **الإعدادات:**
  - نقل زر تفعيل الزر العائم إلى أقصى أسفل مربع «فودافون ريد».
  - حذف مربع معاينة الزر العائم وتوضيح الضغط من قائمة الإعدادات (`settings_floating`)، وجعل محتواه (`FloatingOverlayCustomizerCard`) يظهر فقط كإشعار علوي مؤقت لمدة **3 ثوانٍ** (`floating_overlay_hint_notice`) عند تفعيل الزر العائم، مع إزالته عند إيقافه.
- **الرسم البياني في الصفحة الرئيسية:**
  - إزالة الأيقونات من «مخصص» و«بدون نقاط»، تغيير «منذ آخر زيادة» إلى «آخر زيادة» وتبديل مكانه مع «مخصص»، وإضافة زر «فواصل الأيام» الأخضر لإظهار/إخفاء الخطوط الخضراء الفاصلة بين الأيام.
  - تعديل مقدار الزيادة الافتراضية المبدئية في بداية الرسم البياني (`MonitorChainAnalytics.BASELINE_ANCHOR_OFFSET`) من `15` إلى **`10`** (مثلاً قراءة البداية `921` تبدأ من `911` بدلاً من `906`)، وتحديث اختبارات `ChartAndLifecycleFeaturesTest.kt` تبعاً لذلك.
- **التوقيع والتثبيت فوق النسخة القديمة:** التحقق الكامل من تطابق `debug.keystore` و`debug.keystore.base64` وتثبيت قاعدة عدم حذف/تغيير `debug.keystore.base64` أو `applicationId` أو `signingConfigs`.
- **قسم العائلات:**
  - عرض كل سلسلة أو زوج داخل مربع مستقل (`FamilyGroupCard`) بنفس تصميم وبطاقات وأزرار قسم السجل.
  - إخفاء `(0)` من عناوين البنود الفارغة والاكتفاء بعبارة «لا يوجد».
  - تحويل شريط أزرار الفلتر (`الكل`، `+1`، `+10`، `+100`، `+1000`) إلى صف متكامل باستخدام `CenteredChartChip` بدون قصّ، مطابق لتصميم أزرار الرسم البياني بالصفحة الرئيسية.
  - إضافة زر تبديل أسفل أزرار الفلتر بعرض الصف الكامل: **«من المقبولة فقط»** ↔ **«من كل الأرقام»** لاستخراج السلاسل والأزواج من المقبولة فقط أو من جميع الأرقام الفريدة المستخرجة.
  - إزالة المعاملين المؤقتين `fillWidth` و`horizontalPadding` من `CenteredChartChip` بعد توحيد التصميم على العرض الكامل.
- **زر «حجز» المباشر:** إضافته بجانب كل رقم في السجل والعائلات والإحصاءات والخزنة (وإخفاؤه للأرقام غير المتوفرة في السجل داخل الخزنة)، وربطه بـ `VodafoneReserveScript` لنسخ الرقم وفتح الصفحة الحية وإلصاقه والضغط على «اختر هذا الخط».
- **قسم الإحصاءات:** عند فتح أي بند سلسلة أو زوج (الحالية أو المستقبلية)، يُعرض كل زوج أو سلسلة في مربع مستقل (`FamilyGroupCard`) وتعرض شارة العدد العلوية **عدد الأزواج/السلاسل** بدلاً من عدد الأرقام المنفردة (مثال: `2` بدلاً من `4`).
- **التوثيق الإلزامي:**
  - تحديث `README.md` بكامل التفاصيل الفنية، وبصمات التوقيع الفعلية (`SHA-1`، `SHA-256`، `sha256sum`)، وسجل الهفوات/التحذيرات، وسجل التغييرات.
  - إنشاء `AGENTS.md` وإضافة ترويسة قاعدة التوثيق داخل `RedCounterApp.kt` لإلزام تحديث `README.md` مباشرة عند أي تغيير مستقبلي.
  - توسيع `VipReserveAndFamiliesTest.kt` ليغطي مربعات السلاسل/الأزواج، عداد الهيدر `2` مقابل `4`، إخفاء `(0)`، وزر التبديل بين المقبولة فقط وكل الأرقام.
