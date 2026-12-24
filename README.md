# أرقام فودافون (Vodafone Numbers)

تطبيق أندرويد بلغة **Kotlin** و**Jetpack Compose (Material 3)** لمراقبة العدادات الإجمالية لأرقام فودافون، واستخراج وفرز الأرقام المميزة، مع تنبيهات فورية تتخطى الصامت وعدم الإزعاج (عدا ساعات الهدوء)، وخرائط الساعات الذهبية، ومراقبة تلقائية ذكية لعداد ريد، وزر عائم، وويدجت، ونسخ احتياطي تلقائي ويدوي.

> قواعد العمل والتوثيق في [`AGENTS.md`](AGENTS.md)، وسجل التغييرات الكامل في [`CHANGELOG.md`](CHANGELOG.md).

## 1. هوية التطبيق والتثبيت

| البند | القيمة |
|---|---|
| الاسم الظاهر (`app_name`) | أرقام فودافون |
| اسم المنصة / المشروع | Vodafone Numbers |
| `applicationId` | `com.aistudio.redcounter.vfnmrx` |
| `namespace` | `com.example` |
| `versionCode` / `versionName` | `1` / `1.0` |
| `minSdk` / `targetSdk` / `compileSdk` | `24` / `36` (`minorApiLevel = 1`) |
| JDK / Gradle / AGP / Kotlin / KSP | `21` (CI) / `9.3.1` / `9.1.1` / `2.4.21` / `2.3.6` |
| اللغات (`localeFilters`) | `ar`, `en` |

## 2. بصمات التوقيع الرسمية (`debug.keystore.base64`)

- **النوع / الاسم المستعار:** `PKCS12` / `androiddebugkey` (`CN=Android Debug, O=Android, C=US`)
- **الرقم التسلسلي:** `653077d2e52228e7467d431f31a22386` (صالح حتى `May 09 2054`)
- **SHA-1:** `9F:89:E8:28:25:26:7A:59:64:0F:3F:98:5D:28:91:9B:A8:85:9F:48`
- **SHA-256:** `A3:A4:6E:70:C3:55:CB:5D:FE:B4:CE:EC:42:0C:4F:F0:0E:C2:09:46:D2:61:C0:8A:A8:73:BB:6E:5F:4A:77:83`
- **`sha256sum debug.keystore`:** `daea2f106374c1e70ab359b24c48c4118e772174710125c1c679764fd7b3f555`
- **`sha256sum debug.keystore.base64`:** `efe3f1ec8ec47d2c3f3ccc49a09adfb23eb45b113f7687ea5a1acf0b4d73425a`

> للحفاظ على التحديث فوق النسخة المثبّتة دون حذف: لا تغيّر الهوية أو التوقيع، واستخدم السر `DEBUG_KEYSTORE_BASE64` أو الملف المتتبَّع `debug.keystore.base64`.

```bash
TMPKS=$(mktemp) && base64 -d debug.keystore.base64 > "$TMPKS"
keytool -list -v -keystore "$TMPKS" -storepass android -alias androiddebugkey
rm -f "$TMPKS"
```

## 3. المزايا الأساسية

- **المراقبة والخلفية:** `RedMonitorService` (`dataSync`) و`FloatingCounterOverlayService` (`specialUse`)، و`MonitorQuickTileService`، و5 ويدجت شاشة رئيسية، و`RedAutoMonitorScheduler` لجدولة عداد ريد الذكية (4 مراحل حسب الزمن من آخر زيادة كبيرة وساعات الذروة ±30 دقيقة).
- **التنبيهات والصوت:** `AlarmAlertSoundPlayer` عبر `USAGE_ALARM` لتجاوز الصامت وعدم الإزعاج (مع احترام ساعات الهدوء) والإيقاف الفوري بأزرار الصوت والاهتزاز المباشر.
- **الرسم البياني والساعات الذهبية:** `TelemetrySparkline` و`DropHeatmapCard` مع تصفية الفترات الزمنية (15–120 يوماً / الكل)، التبديل بين إجمالي الأرقام وعدد المرات، ومقارنة أيام الأسبوع السبعة.
- **الأرقام المميزة (VIP):** الاستخراج، السجل (مع اختيار «كل الأرقام الجديدة» والمقبول أولاً في أول جولة بعد الزيادة)، العائلات، الإحصاءات (رقم فقط بدون أزرار)، الخزنة (رقم وزر حذف فقط مع تصفية بلا أعداد)، وتأكيد مزدوج للعمليات الخطرة.
- **النسخ الاحتياطي:** حفظ واستعادة تلقائية ويدوية مع تشفير بيانات المستخدمين (`ReserveUsersStore`).

## 4. هيكل المشروع

```text
app/src/main/java/com/example/
├── MainActivity.kt / RedCounterApp.kt   # نقطة الدخول وAppContainer والنسخ التلقائي
├── data/                                # Room, DataStore, MonitorRepository, web/
├── model/                               # MonitorModels
├── notifications/                       # AlarmAlertSoundPlayer, NotificationHelper
├── service/                             # RedMonitorService, FloatingCounterOverlayService, QuickTile, Receivers
├── ui/
│   ├── components/                      # الرسم البياني، DropHeatmapCard/Calculator/Dialogs، Onboarding
│   ├── icons/ / navigation/ / theme/
│   ├── screens/                         # Dashboard, History (+Headers), LiveWebView, Settings (+UsersDialogs)
│   └── vip/                             # Extract, Registry, Families, Stats, Vault (+Dialogs), Overlay
├── util/                                # RedAutoMonitorScheduler, Backup, QuietHours, Crypto, Stores
├── vip/                                 # SpecAnalyzer, VipModels, VipRunArchiveStore, VipVaultStore
└── widget/                              # 5 مزوّدات ويدجت وCounterWidgetUpdater
app/src/test/java/com/example/           # 15 ملف اختبار (141 اختبار وحدة وRobolectric)
.github/workflows/blank.yml              # Build Vodafone Numbers APK (JDK 21 / Gradle 9.3.1)
```

## 5. البناء والاختبار

```bash
if [ ! -f debug.keystore ]; then base64 -d debug.keystore.base64 > debug.keystore; fi
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

- ناتج GitHub Actions: `dist/Vodafone-Numbers.apk` (Artifact: `Vodafone-Numbers-APK`).
- تُبنى نسخة `debug` بـ `isMinifyEnabled = true` المعطّل عملياً عند `isDebuggable = true` مع `useLegacyPackaging = true` لضغط `.so`.

## 6. ثوابت تقنية مهمة

- الحد الأدنى للقراءة الصالحة `MIN_VALID_COUNT = 50L`؛ القراءات الأصغر تُعامل كـ `ERROR`.
- أبقِ `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` داخل `metadata.json` لتوافق منصة AI Studio.
- تبقى `androidx.compose.ui:ui-test-manifest` ضمن `debugImplementation` لدعم اختبارات Compose عبر Robolectric.
- لا تُستخدم `local.properties` لإدارة الأسرار أو المفاتيح.

## 7. سجل التغييرات

راجع [`CHANGELOG.md`](CHANGELOG.md) للسجل التاريخي الكامل.
