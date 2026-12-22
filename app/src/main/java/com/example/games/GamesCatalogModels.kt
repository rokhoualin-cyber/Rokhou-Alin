package com.example.games

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class GameCategory(val labelAr: String) {
    ALL("الكل"),
    TV_QUIZ("مسابقات تلفزيونية"),
    WORD_LANGUAGE("كلمات ولغة"),
    LOGIC_STRATEGY("منطق وذكاء")
}

enum class GameDifficulty(val labelAr: String, val multiplier: Int) {
    EASY("سهل", 1),
    MEDIUM("متوسط", 2),
    HARD("صعب", 3),
    EXPERT("خبير", 4)
}

enum class GameId(
    val titleAr: String,
    val subtitleAr: String,
    val howToPlayAr: String,
    val category: GameCategory,
    val supportsDifficulty: Boolean = true
) {
    MILLIONAIRE(
        "من سيربح المليون",
        "15 سؤالاً متدرج الصعوبة مع سلم جوائز ووسائل مساعدة",
        "أجب عن 15 سؤالاً متتالية للوصول إلى المليون. يمكنك استخدام وسائل المساعدة: حذف إجابتين (50:50)، رأي الجمهور، أو التخطي.",
        GameCategory.TV_QUIZ
    ),
    SPEED_QUIZ(
        "تحدي السرعة",
        "أجب عن أكبر عدد من الأسئلة خلال 60 ثانية",
        "كل إجابة صحيحة تضيف نقاطاً وتزيد سلسلة التتالي (Streak). لديك 60 ثانية فقط لتحقيق أعلى رقم قياسي.",
        GameCategory.TV_QUIZ
    ),
    CULTURE_QUIZ(
        "مسابقة الثقافة العامة",
        "تاريخ، جغرافيا، علوم، رياضة، تقنية، أدب، فنون، وعواصم",
        "اختر التخصص الذي تفضله واختبر معرفتك عبر أسئلة متنوعة مع تصحيح فوري وشرح مختصر.",
        GameCategory.TV_QUIZ
    ),
    SYNONYMS_ANTONYMS(
        "المترادفات والأضداد",
        "اختبر ثروتك اللغوية العربية بين المعاني والأضداد",
        "اقرأ الكلمة المطلوبة واختر المرادف أو الضد الصحيح لها بأسرع وقت.",
        GameCategory.WORD_LANGUAGE
    ),
    ODD_ONE_OUT(
        "الكلمة المختلفة",
        "اكتشف الكلمة التي لا تنتمي إلى المجموعة",
        "أمامك 4 كلمات، ثلاث منها يجمعها رابط مشترك وواحدة مختلفة. اختر المختلفة.",
        GameCategory.WORD_LANGUAGE
    ),
    CROSSWORD(
        "الكلمات المتقاطعة",
        "شبكة عربية تفاعلية مع تلميحات أفقية وعمودية",
        "اضغط على أي خانة في الشبكة واختر الحرف المناسب لإكمال الكلمات حسب التلميحات.",
        GameCategory.WORD_LANGUAGE,
        supportsDifficulty = false
    ),
    WORD_SEARCH(
        "البحث عن الكلمات",
        "اعثر على الكلمات المخفية داخل مصفوفة الحروف",
        "اضغط على الحروف التي تشكّل الكلمة المطلوبة من القائمة؛ عند التحديد الصحيح تُميّز الكلمة باللون الذهبي.",
        GameCategory.WORD_LANGUAGE,
        supportsDifficulty = false
    ),
    WORD_SCRAMBLE(
        "ترتيب الحروف",
        "رتّب الحروف المبعثرة لتكوين الكلمة الصحيحة",
        "اضغط على الحروف بالترتيب الصحيح لبناء الكلمة المطلوبة مستعيناً بالتلميح.",
        GameCategory.WORD_LANGUAGE
    ),
    GUESS_WORD(
        "خمّن الكلمة",
        "اكتشف الكلمة السرية قبل نفاد المحاولات",
        "اختر الحروف من لوحة المفاتيح العربية لكشف الكلمة المخفية قبل خسارة جميع القلوب.",
        GameCategory.WORD_LANGUAGE
    ),
    SUDOKU(
        "سودوكو",
        "شبكة حقيقية بمستويات 4×4 و 6×6 و 9×9 مع التحقق الفوري",
        "املأ الخانات الفارغة بحيث لا يتكرر أي رقم في نفس الصف أو العمود أو المربع الفرعي.",
        GameCategory.LOGIC_STRATEGY
    ),
    NUMBER_SEQUENCE(
        "المتتاليات الرقمية",
        "اكتشف النمط الرياضي واستنتج الرقم المفقود",
        "حلّل العلاقة بين الأرقام المتتالية واختر الرقم الصحيح لإكمال النمط.",
        GameCategory.LOGIC_STRATEGY
    ),
    MENTAL_MATH(
        "تحدي الحساب الذهني",
        "عمليات ذهنية سريعة بمستويات متدرجة الصعوبة",
        "أجب عن مسائل الجمع والطرح والضرب بأسرع ما يمكن لتحقيق أعلى رصيد.",
        GameCategory.LOGIC_STRATEGY
    ),
    MEMORY_MATCH(
        "مطابقة البطاقات",
        "درّب ذاكرتك البصرية عبر مستويات متزايدة",
        "اقلب بطاقتين في كل مرة للعثور على الأزواج المتطابقة بأقل عدد من المحاولات.",
        GameCategory.LOGIC_STRATEGY
    ),
    SLIDING_PUZZLE(
        "لغز ترتيب الأرقام",
        "رتّب البلاطات بالتسلسل الصحيح بتحريك الفراغ",
        "اضغط على أي بلاطة مجاورة للفراغ لتحريكها حتى تصبح الأرقام مرتبة من 1 إلى النهاية.",
        GameCategory.LOGIC_STRATEGY
    ),
    LOGIC_RIDDLES(
        "ألغاز المنطق والاستنتاج",
        "ألغاز تفكير نقدي للكبار مع تفسير الحل",
        "اقرأ اللغز بعناية وحلّله منطقياً قبل اختيار الإجابة الصحيحة.",
        GameCategory.LOGIC_STRATEGY
    )
}

data class GameHistoryEntry(
    val gameId: String,
    val titleAr: String,
    val score: Int,
    val difficulty: String,
    val timestampMs: Long
)

data class GamesHubStats(
    val bestScores: Map<String, Int> = emptyMap(),
    val playsCount: Map<String, Int> = emptyMap(),
    val history: List<GameHistoryEntry> = emptyList()
)

class GamesProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("rokhou_adult_games_hub", Context.MODE_PRIVATE)

    fun load(): GamesHubStats {
        val raw = prefs.getString(KEY_STATS, null) ?: return GamesHubStats()
        return runCatching {
            val obj = JSONObject(raw)
            val bestObj = obj.optJSONObject("best") ?: JSONObject()
            val playsObj = obj.optJSONObject("plays") ?: JSONObject()
            val histArr = obj.optJSONArray("history") ?: JSONArray()

            val best = buildMap {
                bestObj.keys().forEach { k -> put(k, bestObj.optInt(k, 0)) }
            }
            val plays = buildMap {
                playsObj.keys().forEach { k -> put(k, playsObj.optInt(k, 0)) }
            }
            val history = buildList {
                for (i in 0 until histArr.length()) {
                    val h = histArr.optJSONObject(i) ?: continue
                    add(
                        GameHistoryEntry(
                            gameId = h.optString("gameId"),
                            titleAr = h.optString("titleAr"),
                            score = h.optInt("score"),
                            difficulty = h.optString("difficulty"),
                            timestampMs = h.optLong("ts")
                        )
                    )
                }
            }
            GamesHubStats(best, plays, history)
        }.getOrDefault(GamesHubStats())
    }

    fun recordResult(gameId: GameId, score: Int, difficulty: GameDifficulty): GamesHubStats {
        val cur = load()
        val prevBest = cur.bestScores[gameId.name] ?: 0
        val newBest = cur.bestScores.toMutableMap().apply {
            this[gameId.name] = maxOf(prevBest, score)
        }
        val newPlays = cur.playsCount.toMutableMap().apply {
            this[gameId.name] = (this[gameId.name] ?: 0) + 1
        }
        val entry = GameHistoryEntry(
            gameId = gameId.name,
            titleAr = gameId.titleAr,
            score = score,
            difficulty = difficulty.labelAr,
            timestampMs = System.currentTimeMillis()
        )
        val newHistory = (listOf(entry) + cur.history).take(25)

        val root = JSONObject().apply {
            put("best", JSONObject(newBest as Map<*, *>))
            put("plays", JSONObject(newPlays as Map<*, *>))
            put("history", JSONArray().apply {
                newHistory.forEach { e ->
                    put(JSONObject().apply {
                        put("gameId", e.gameId)
                        put("titleAr", e.titleAr)
                        put("score", e.score)
                        put("difficulty", e.difficulty)
                        put("ts", e.timestampMs)
                    })
                }
            })
        }
        prefs.edit().putString(KEY_STATS, root.toString()).apply()
        return GamesHubStats(newBest, newPlays, newHistory)
    }

    companion object {
        private const val KEY_STATS = "stats_json"
    }
}

data class TriviaQuestion(
    val topicAr: String,
    val promptAr: String,
    val options: List<String>,
    val correctIndex: Int,
    val difficulty: GameDifficulty = GameDifficulty.EASY,
    val explanationAr: String = ""
)

object GamesQuestionBank {
    val topics = listOf("الكل", "تاريخ", "جغرافيا", "علوم", "رياضة", "تقنية", "أدب", "فنون", "عواصم")

    val trivia: List<TriviaQuestion> = listOf(
        TriviaQuestion("عواصم", "ما هي عاصمة المغرب؟", listOf("الدار البيضاء", "الرباط", "فاس", "طنجة"), 1, GameDifficulty.EASY),
        TriviaQuestion("عواصم", "ما هي عاصمة كندا؟", listOf("تورونتو", "مونتريال", "أوتاوا", "فانكوفر"), 2, GameDifficulty.MEDIUM),
        TriviaQuestion("عواصم", "ما هي عاصمة أستراليا؟", listOf("سيدني", "ملبورن", "كانبرا", "بيرث"), 2, GameDifficulty.MEDIUM),
        TriviaQuestion("عواصم", "ما هي عاصمة كازاخستان الحالية؟", listOf("ألماتي", "أستانا", "باكو", "طشقند"), 1, GameDifficulty.HARD),
        TriviaQuestion("جغرافيا", "ما هو أطول نهر في العالم؟", listOf("الأمازون", "النيل", "اليانغتسي", "المسيسيبي"), 1, GameDifficulty.EASY),
        TriviaQuestion("جغرافيا", "ما هي أعمق نقطة في محيطات الأرض؟", listOf("خندق بورتوريكو", "خندق ماريانا", "خندق تونغا", "خندق جاوة"), 1, GameDifficulty.MEDIUM),
        TriviaQuestion("جغرافيا", "أي مضيق يفصل بين قارتي أوروبا وأفريقيا؟", listOf("مضيق هرمز", "مضيق جبل طارق", "مضيق باب المندب", "مضيق البوسفور"), 1, GameDifficulty.EASY),
        TriviaQuestion("جغرافيا", "ما هي أكبر صحراء حارة في العالم؟", listOf("الربع الخالي", "الصحراء الكبرى", "صحراء غوبي", "كالاهاري"), 1, GameDifficulty.EASY),
        TriviaQuestion("علوم", "ما هو الرمز الكيميائي للذهب؟", listOf("Ag", "Au", "Fe", "Gd"), 1, GameDifficulty.EASY),
        TriviaQuestion("علوم", "أي كوكب يُعرف بالكوكب الأحمر؟", listOf("الزهرة", "المريخ", "المشتري", "عطارد"), 1, GameDifficulty.EASY),
        TriviaQuestion("علوم", "كم عدد الكروموسومات في الخلية البشرية الطبيعية؟", listOf("23", "44", "46", "48"), 2, GameDifficulty.MEDIUM),
        TriviaQuestion("علوم", "ما هو العضو المسؤول عن إنتاج الأنسولين في الجسم؟", listOf("الكبد", "البنكرياس", "الطحال", "الكلية"), 1, GameDifficulty.MEDIUM),
        TriviaQuestion("علوم", "ما وحدة قياس المقاومة الكهربائية؟", listOf("فولت", "أمبير", "أوم", "واط"), 2, GameDifficulty.HARD),
        TriviaQuestion("علوم", "ما اسم الظاهرة التي ينحني فيها الضوء عند انتقاله بين وسطين؟", listOf("الانعكاس", "الانكسار", "الحيود", "التشتت"), 1, GameDifficulty.HARD),
        TriviaQuestion("تاريخ", "في أي عام فُتحت القسطنطينية؟", listOf("1453", "1492", "1258", "1517"), 0, GameDifficulty.MEDIUM),
        TriviaQuestion("تاريخ", "من هو العالم المسلم مؤسس علم الجبر؟", listOf("ابن سينا", "الخوارزمي", "ابن الهيثم", "البيروني"), 1, GameDifficulty.EASY),
        TriviaQuestion("تاريخ", "في أي مدينة وُجدت مكتبة بيت الحكمة الشهيرة؟", listOf("دمشق", "قرطبة", "بغداد", "القاهرة"), 2, GameDifficulty.EASY),
        TriviaQuestion("تاريخ", "أي حضارة بنت مدينة ماتشو بيتشو في بيرو؟", listOf("الأزتيك", "المايا", "الإنكا", "الأولمك"), 2, GameDifficulty.HARD),
        TriviaQuestion("رياضة", "كم عدد لاعبي فريق كرة اليد داخل الملعب في الفريق الواحد؟", listOf("5", "6", "7", "9"), 2, GameDifficulty.MEDIUM),
        TriviaQuestion("رياضة", "في أي دولة أُقيمت أول بطولة لكأس العالم لكرة القدم عام 1930؟", listOf("البرازيل", "إيطاليا", "الأوروغواي", "فرنسا"), 2, GameDifficulty.MEDIUM),
        TriviaQuestion("رياضة", "كم يبلغ طول سباق الماراثون الرسمي تقريباً؟", listOf("40.5 كم", "42.195 كم", "45 كم", "38.2 كم"), 1, GameDifficulty.HARD),
        TriviaQuestion("رياضة", "من أول دولة أفريقية تصل إلى نصف نهائي كأس العالم؟", listOf("السنغال", "غانا", "المغرب", "الكاميرون"), 2, GameDifficulty.EASY),
        TriviaQuestion("تقنية", "ماذا تعني الاختصار CPU؟", listOf("وحدة المعالجة المركزية", "وحدة الذاكرة العشوائية", "وحدة الطاقة", "بطاقة الرسوميات"), 0, GameDifficulty.EASY),
        TriviaQuestion("تقنية", "أي لغة برمجة تُستخدم أساسياً لتطوير تطبيقات أندرويد الحديثة؟", listOf("Swift", "Kotlin", "Ruby", "PHP"), 1, GameDifficulty.EASY),
        TriviaQuestion("تقنية", "كم بايت يساوي الكيلوبايت الثنائي (KiB)؟", listOf("1000", "1024", "512", "2048"), 1, GameDifficulty.MEDIUM),
        TriviaQuestion("تقنية", "أي بروتوكول يُستخدم لتشفير تصفح المواقع؟", listOf("HTTP", "FTP", "HTTPS", "SMTP"), 2, GameDifficulty.EASY),
        TriviaQuestion("أدب", "من مؤلف كتاب «مقدمة ابن خلدون»؟", listOf("ابن بطوطة", "عبد الرحمن بن خلدون", "ابن رشد", "الجاحظ"), 1, GameDifficulty.EASY),
        TriviaQuestion("أدب", "من كاتب رواية «موسم الهجرة إلى الشمال»؟", listOf("نجيب محفوظ", "الطيب صالح", "غسان كنفاني", "إحسان عبد القدوس"), 1, GameDifficulty.HARD),
        TriviaQuestion("أدب", "من مؤلف رواية «أولاد حارتنا»؟", listOf("نجيب محفوظ", "طه حسين", "يوسف إدريس", "توفيق الحكيم"), 0, GameDifficulty.MEDIUM),
        TriviaQuestion("فنون", "من رسم لوحة «ليلة النجوم» الشهيرة؟", listOf("بيكاسو", "فان جوخ", "دا فينشي", "مونيه"), 1, GameDifficulty.EASY),
        TriviaQuestion("فنون", "كم عدد أوتار آلة العود العربية التقليدية غالباً (مزدوجة)؟", listOf("4 أوتار", "5 إلى 6 مسارات", "8 مسارات", "3 مسارات"), 1, GameDifficulty.HARD),
        TriviaQuestion("فنون", "في أي مدينة يوجد متحف اللوفر الشهير؟", listOf("روما", "مدريد", "باريس", "لندن"), 2, GameDifficulty.EASY),
        TriviaQuestion("علوم", "ما هو أسرع حيوان بري على وجه الأرض؟", listOf("الأسد", "الفهد الصياد", "الغزال", "النمر"), 1, GameDifficulty.EASY),
        TriviaQuestion("جغرافيا", "ما اسم أكبر محيط في العالم؟", listOf("الأطلسي", "الهندي", "الهادئ", "المتجمد الشمالي"), 2, GameDifficulty.EASY),
        TriviaQuestion("تاريخ", "متى انتهت الحرب العالمية الثانية؟", listOf("1941", "1943", "1945", "1948"), 2, GameDifficulty.MEDIUM),
        TriviaQuestion("تقنية", "من يُعد أول مبرمجة في التاريخ لخوارزمية آلة باباج؟", listOf("آدا لوفليس", "ماري كوري", "غريس هوبر", "هيدي لامار"), 0, GameDifficulty.EXPERT)
    )

    val millionaireLadder = listOf(
        100, 200, 300, 500, 1_000,
        2_000, 4_000, 8_000, 16_000, 32_000,
        64_000, 125_000, 250_000, 500_000, 1_000_000
    )

    val synonymsAntonyms: List<TriviaQuestion> = listOf(
        TriviaQuestion("مرادف", "ما مرادف كلمة «شجاعة»؟", listOf("جُبن", "إقدام", "تردد", "خمول"), 1, GameDifficulty.EASY),
        TriviaQuestion("ضد", "ما ضد كلمة «الوفاء»؟", listOf("الإخلاص", "الغدر", "الصدق", "الكرم"), 1, GameDifficulty.EASY),
        TriviaQuestion("مرادف", "ما مرادف كلمة «باهر»؟", listOf("مُدهش", "باهت", "ضعيف", "عادي"), 0, GameDifficulty.EASY),
        TriviaQuestion("ضد", "ما ضد كلمة «مُتقن»؟", listOf("محكم", "متهاون", "رديء", "صحيح"), 2, GameDifficulty.MEDIUM),
        TriviaQuestion("مرادف", "ما مرادف كلمة «استنبط»؟", listOf("استنتج", "رفض", "نسي", "أهمل"), 0, GameDifficulty.MEDIUM),
        TriviaQuestion("ضد", "ما ضد كلمة «السخاء»؟", listOf("الجود", "الشُّح والبخل", "العطاء", "الرحمة"), 1, GameDifficulty.EASY),
        TriviaQuestion("مرادف", "ما مرادف كلمة «حصيف»؟", listOf("أحمق", "ذو رأي سديد", "سريع الغضب", "متسرع"), 1, GameDifficulty.HARD),
        TriviaQuestion("ضد", "ما ضد كلمة «الإيجاز»؟", listOf("الاختصار", "الإطناب والإطالة", "البلاغة", "الوضوح"), 1, GameDifficulty.HARD)
    )

    val oddOneOut: List<TriviaQuestion> = listOf(
        TriviaQuestion("منطق لغوي", "اختر الكلمة المختلفة:", listOf("تفاح", "برتقال", "موز", "جزر"), 3, GameDifficulty.EASY, "الجزر من الخضراوات بينما الباقي فواكه."),
        TriviaQuestion("منطق لغوي", "اختر الكلمة المختلفة:", listOf("الرياض", "القاهرة", "باريس", "الإسكندرية"), 3, GameDifficulty.MEDIUM, "الإسكندرية ليست عاصمة دولة."),
        TriviaQuestion("منطق لغوي", "اختر الكلمة المختلفة:", listOf("الحديد", "النحاس", "الأكسجين", "الألمنيوم"), 2, GameDifficulty.EASY, "الأكسجين غاز بينما الباقي معادن."),
        TriviaQuestion("منطق لغوي", "اختر الكلمة المختلفة:", listOf("المشتري", "زحل", "القمر", "المريخ"), 2, GameDifficulty.EASY, "القمر تابع وليس كوكباً."),
        TriviaQuestion("منطق لغوي", "اختر الكلمة المختلفة:", listOf("مثلث", "مربع", "دائرة", "مكعب"), 3, GameDifficulty.MEDIUM, "المكعب مجسم ثلاثي الأبعاد بينما الباقي أشكال مسطحة."),
        TriviaQuestion("منطق لغوي", "اختر الكلمة المختلفة:", listOf("Kotlin", "Java", "Python", "Photoshop"), 3, GameDifficulty.EASY, "Photoshop برنامج تصميم وليس لغة برمجة.")
    )

    val scrambleWords: List<Pair<String, String>> = listOf(
        "الجزائر" to "بلد عربي في شمال أفريقيا",
        "الحاسوب" to "جهاز إلكتروني لمعالجة البيانات",
        "المجرة" to "تجمع هائل من النجوم والكواكب",
        "القرطاجي" to "نسبة إلى حضارة قديمة في تونس",
        "الخوارزمية" to "مجموعة خطوات لحل مشكلة برمجية",
        "الفلسفة" to "حب الحكمة والتفكير العميق",
        "الصحراء" to "بيئة قاحلة واسعة الرمال",
        "الهندسة" to "علم التصميم والبناء والرياضيات"
    )

    val logicRiddles: List<TriviaQuestion> = listOf(
        TriviaQuestion("لغز", "ما هو الشيء الذي كلما أخذت منه كَبُر؟", listOf("الجبل", "الحفرة", "الوقت", "الظل"), 1, GameDifficulty.EASY, "الحفرة تزداد اتساعاً كلما أخذت منها تراباً."),
        TriviaQuestion("لغز", "له أسنان كثيرة ولا يستطيع العضّ، ما هو؟", listOf("المنشار", "المشط", "المفتاح", "السلّم"), 1, GameDifficulty.EASY, "المشط له أسنان ولا يعضّ."),
        TriviaQuestion("لغز", "يسير بلا أرجل ويبكي بلا عيون، ما هو؟", listOf("الريح", "السحاب", "النهر", "البحر"), 1, GameDifficulty.MEDIUM, "السحاب يتحرك في السماء ويمطر."),
        TriviaQuestion("لغز", "إذا كان أمس الخميس، فما هو اليوم بعد غد؟", listOf("السبت", "الأحد", "الاثنين", "الثلاثاء"), 1, GameDifficulty.MEDIUM, "اليوم هو الجمعة، وغداً السبت، وبعد غد الأحد."),
        TriviaQuestion("لغز", "أب لديه 5 بنات، لكل بنت أخ واحد، كم عدد أولاد الأب؟", listOf("10", "6", "5", "7"), 1, GameDifficulty.EASY, "البنات الخمس يشتركن في أخ واحد فقط؛ المجموع 6."),
        TriviaQuestion("لغز", "سباق جري، تجاوزتَ المتسابق الذي في المركز الثاني، ما مركزك الآن؟", listOf("الأول", "الثاني", "الثالث", "الرابع"), 1, GameDifficulty.MEDIUM, "عندما تتجاوز صاحب المركز الثاني تصبح مكانه (الثاني).")
    )
}
