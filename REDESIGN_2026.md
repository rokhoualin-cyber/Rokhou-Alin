# Rokhou-Alin (ROKHOU WORLD LAUNCHER) — « Saffron Sky » (2026-12)

## الهوية البصرية
- **المفهوم:** سماء زعفران فوق أقواس صحراوية تحت حلقات أسطرلاب — ليل `#050B1A`، ياقوت `#11295C`/`#1E4FC2`، زعفران `#F2B33D`/`#FFE3A6`، مندرين `#FF8A3D`، زبد البحر `#7FD8C4`، غيم `#EAF1F6`.
- **الشعار الأصلي «Astrolabe Star + R/Play»:** نجمة ثمانية الرؤوس داخل حلقتي أسطرلاب بعلامات تدريج، وفي المركز ميدالية ليلية تحمل حرف R هندسياً مع مثلث تشغيل (play) بلون زبد البحر، وأقواس صحراوية صغيرة عند الأفق. أصول: `design/rokhou-alin/logo.svg`، `logo-round.svg`، `logo.png`، `logo.webp`، ونُسخ التطبيق: `ic_rokhou_3d_r_mark.png` (256)، `ic_launcher_rokhou_emblem.png` (432 أمامية شفافة)، `ic_launcher_rokhou_3d_*.webp` و`ic_rokhou_royal_luminous_*.webp` و`ic_rokhou_royal_*.webp` (1024 WebP).
- **الخلفيات (WebP جديدة، 1600×900 / 1080×1920):**
  - شاشة الانطلاق `img_splash_luxury_3d_1797931299472.webp` (1080×1920): شمس زعفران منخفضة، حلقات أسطرلاب سماوية، صف أقواس صحراوية، كثبان بخطوط حافة زعفرانية.
  - الغلاف/الهيرو `img_splash_cover_fullbleed_1797875042236.webp` وغلاف الجدار `img_wall_gold_obsidian_1797931298647.webp` (1600×900، دون نص): أسطرلاب ضخم + شمس + أقواس + كثبان.
  - اللافتة `img_tv_banner_rokhou_1797931297594.webp` و`drawable-xhdpi/tv_banner.png` (1280×720): «ROKHOU — SAFFRON SKY · WORLD LAUNCHER» مع عبارة «سماء الزعفران • مشغّل الترفيه الشامل».
  - 18 مشهداً عالماً/خلفية معاد رسمها بالكامل بأسلوب Saffron Sky واستبدال JPG الثقيلة بـ WebP أخف بكثير: أسطرلاب، قلعة أقواس، واحة، فوانيس رمضان، كثبان، سينما، بهو، مرصد، عالم رقمي (لملفات `img_spectral_*`، `img_bg_*`، `img_*_royal_*`، `royal_*_backdrop_*`).
- **أيقونات النظام:** `mipmap-mdpi → xxxhdpi` (legacy + round) جديدة، خلفية متكيفة `ic_launcher_background.xml` بتدرّج ياقوتي، `values/colors.xml` بلوحة Saffron Sky.

## ما تم تغييره
- `ui/theme/Color.kt`: إعادة كتابة قيم الألوان بالكامل مع **الإبقاء على كل أسماء الرموز** (`RoyalBlue`, `RoyalGold`, `RoyalBlood`, `Cinema*`, `Silver*`, `SubtleGold`, `RoyalGradients`, ...) لتجنب كسر أي شاشة أو اختبار؛ اللوحة أصبحت ياقوت/زعفران/زبد بحر/غيم.
- `ui/components/RokhouChrome.kt`: شاشة الانطلاق تستخدم خلفية Saffron Sky الجديدة مع تخفيف طبقة التعتيم لإبرازها، تدرّج شريط التقدّم زعفران→زبد بحر، عنوان «SAFFRON SKY» بدل «GOLDEN EDITION»، وتحديث ألوان النصوص.
- `ui/components/RoyalEmblems.kt`: إعادة رسم `RokhouGoldenCrownIcon` بالكامل بـ Canvas (حلقة أسطرلاب + نجمة ثمانية + ميدالية R + مثلث Play)، وتحديث `contentDescription` والعنوان الفرعي.
- إعادة تعيين 248 قيمة لونية حرفية في 10 ملفات (`SpectralDesign.kt` و`RokhouChrome.kt` و`RoyalEmblems.kt` و`LuxuryOverlays.kt` و`LuxuryScreensaver.kt` و`HomeScreen.kt` و`LiveTvScreen.kt` و`QuranScreen.kt` و`AiHubScreen.kt` و`SettingsSupportAdminScreens.kt`) من أزرق/ذهبي/بنفسجي قديم إلى عائلة Saffron Sky (ياقوت/زعفران/مندري/زبد بحر) مع الحفاظ على التباين. ألوان منصات البث (`StreamingPlatformLogos.kt`) لم تُمس احتراماً لهوياتها.
- `WallpaperCatalog.kt`/`SpectralDesign.kt` تشيران تلقائياً إلى الأصول الجديدة عبر نفس أسماء الموارد.

## الوظائف المحفوظة
- لا تغيير في منطق المشغّل، القنوات، الأفلام، المسلسلات، الرياضة، الأطفال، الراديو، القرآن/المواقيت، الذكاء الاصطناعي، الاشتراكات، المشغّل الخارجي، `.m3u`/Stalker/Xtream، القسم الإسلامي، الإعدادات، النسخ الاحتياطي، أو أي واجهة برمجية عامة.
- أسماء الموارد، `applicationId`، اسم التطبيق «ROKHOU WORLD LAUNCHER» (مُختبَر)، التوقيع، وكل الاختبارات كما هي دون تعديل.

## التحقق
- فحص توازن الأقواس لكل ملفات Kotlin المعدّلة (محلياً).
- **الاختبارات (193 اختبار Robolectric) + بناء APK:** عبر GitHub Actions `.github/workflows/build-android-apk.yml` على `redesign/premium-2026-12` ثم `main`. لا يمكن تشغيل Gradle محلياً (ذاكرة 7.9GB).
- **جهاز حقيقي:** لم يُنفَّذ اختبار بصري على جهاز/تلفاز فعلي بعد؛ لوحة الهوية `redesign-2026/screenshots/Rokhou-Alin/identity_preview.png` تعرض الشعار واللافتة وشاشة الانطلاق و6 مشاهد.
- ملاحظة: بعض الاختبارات الشبكية (SilverVpnStalkerTest) قد تتأثر بضغط Maven في CI؛ إن ظهر فشل شبكي عابر يُعاد التشغيل ويُوثَّق بصدق.
