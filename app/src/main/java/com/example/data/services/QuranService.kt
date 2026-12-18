package com.example.data.services

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SurahInfo(
    val number: Int,
    val arabicName: String,
    val frenchName: String,
    val englishName: String,
    val ayahCount: Int,
    val revelationPlace: String // Makki / Madani
)

data class QuranVerse(
    val numberInSurah: Int,
    val arabicText: String,
    val translationText: String,
    val audioUrl: String
)

enum class QuranReciter(val editionId: String, val displayName: String) {
    ALAFASY("ar.alafasy", "Mishary Rashid Al-Afasy"),
    ABDUL_BASIT("ar.abdulbasitmurattal", "Abdul Basit Abdus Samad"),
    HUSARY("ar.husary", "Mahmoud Khalil Al-Husary")
}

object QuranIndexCatalog {
    val surahs: List<SurahInfo> = listOf(
        SurahInfo(1, "الفاتحة", "Al-Fatiha (L'Ouverture)", "The Opener", 7, "Mecque"),
        SurahInfo(2, "البقرة", "Al-Baqara (La Vache)", "The Cow", 286, "Médine"),
        SurahInfo(3, "آل عمران", "Al-Imran (La Famille d'Imran)", "Family of Imran", 200, "Médine"),
        SurahInfo(4, "النساء", "An-Nisa (Les Femmes)", "The Women", 176, "Médine"),
        SurahInfo(5, "المائدة", "Al-Ma'ida (La Table Servie)", "The Table Spread", 120, "Médine"),
        SurahInfo(6, "الأنعام", "Al-An'am (Les Bestiaux)", "The Cattle", 165, "Mecque"),
        SurahInfo(7, "الأعراف", "Al-A'raf", "The Heights", 206, "Mecque"),
        SurahInfo(8, "الأنفال", "Al-Anfal (Le Butin)", "The Spoils of War", 75, "Médine"),
        SurahInfo(9, "التوبة", "At-Tawba (Le Repentir)", "The Repentance", 129, "Médine"),
        SurahInfo(10, "يونس", "Yunus (Jonas)", "Jonah", 109, "Mecque"),
        SurahInfo(11, "هود", "Hud", "Hud", 123, "Mecque"),
        SurahInfo(12, "يوسف", "Yusuf (Joseph)", "Joseph", 111, "Mecque"),
        SurahInfo(13, "الرعد", "Ar-Ra'd (Le Tonnerre)", "The Thunder", 43, "Médine"),
        SurahInfo(14, "إبراهيم", "Ibrahim (Abraham)", "Abraham", 52, "Mecque"),
        SurahInfo(15, "الحجر", "Al-Hijr", "The Rocky Tract", 99, "Mecque"),
        SurahInfo(16, "النحل", "An-Nahl (Les Abeilles)", "The Bee", 128, "Mecque"),
        SurahInfo(17, "الإسراء", "Al-Isra (Le Voyage Nocturne)", "The Night Journey", 111, "Mecque"),
        SurahInfo(18, "الكهف", "Al-Kahf (La Caverne)", "The Cave", 110, "Mecque"),
        SurahInfo(19, "مريم", "Maryam (Marie)", "Mary", 98, "Mecque"),
        SurahInfo(20, "طه", "Ta-Ha", "Ta-Ha", 135, "Mecque"),
        SurahInfo(21, "الأنبياء", "Al-Anbiya (Les Prophètes)", "The Prophets", 112, "Mecque"),
        SurahInfo(22, "الحج", "Al-Hajj (Le Pèlerinage)", "The Pilgrimage", 78, "Médine"),
        SurahInfo(23, "المؤمنون", "Al-Mu'minun (Les Croyants)", "The Believers", 118, "Mecque"),
        SurahInfo(24, "النور", "An-Nur (La Lumière)", "The Light", 64, "Médine"),
        SurahInfo(25, "الفرقان", "Al-Furqan (Le Discernement)", "The Criterion", 77, "Mecque"),
        SurahInfo(26, "الشعراء", "Ash-Shu'ara (Les Poètes)", "The Poets", 227, "Mecque"),
        SurahInfo(27, "النمل", "An-Naml (Les Fourmis)", "The Ant", 93, "Mecque"),
        SurahInfo(28, "القصص", "Al-Qasas (Le Récit)", "The Stories", 88, "Mecque"),
        SurahInfo(29, "العنكبوت", "Al-Ankabut (L'Araignée)", "The Spider", 69, "Mecque"),
        SurahInfo(30, "الروم", "Ar-Rum (Les Romains)", "The Romans", 60, "Mecque"),
        SurahInfo(31, "لقمان", "Luqman", "Luqman", 34, "Mecque"),
        SurahInfo(32, "السجدة", "As-Sajda (La Prosternation)", "The Prostration", 30, "Mecque"),
        SurahInfo(33, "الأحزاب", "Al-Ahzab (Les Coalisés)", "The Combined Forces", 73, "Médine"),
        SurahInfo(34, "سبأ", "Saba", "Sheba", 54, "Mecque"),
        SurahInfo(35, "فاطر", "Fatir (Le Créateur)", "Originator", 45, "Mecque"),
        SurahInfo(36, "يس", "Ya-Sin", "Ya Sin", 83, "Mecque"),
        SurahInfo(37, "الصافات", "As-Saffat", "Those who set the Ranks", 182, "Mecque"),
        SurahInfo(38, "ص", "Sad", "The Letter Saad", 88, "Mecque"),
        SurahInfo(39, "الزمر", "Az-Zumar (Les Groupes)", "The Troops", 75, "Mecque"),
        SurahInfo(40, "غافر", "Ghafir (Le Pardonneur)", "The Forgiver", 85, "Mecque"),
        SurahInfo(41, "فصلت", "Fussilat", "Explained in Detail", 54, "Mecque"),
        SurahInfo(42, "الشورى", "Ash-Shura (La Consultation)", "The Consultation", 53, "Mecque"),
        SurahInfo(43, "الزخرف", "Az-Zukhruf (L'Ornement)", "The Ornaments of Gold", 89, "Mecque"),
        SurahInfo(44, "الدخان", "Ad-Dukhan (La Fumée)", "The Smoke", 59, "Mecque"),
        SurahInfo(45, "الجاثية", "Al-Jathiya (L'Agenouillée)", "The Crouching", 37, "Mecque"),
        SurahInfo(46, "الأحقاف", "Al-Ahqaf", "The Wind-Curved Sandhills", 35, "Mecque"),
        SurahInfo(47, "محمد", "Muhammad", "Muhammad", 38, "Médine"),
        SurahInfo(48, "الفتح", "Al-Fath (La Victoire Éclatante)", "The Victory", 29, "Médine"),
        SurahInfo(49, "الحجرات", "Al-Hujurat (Les Appartements)", "The Rooms", 18, "Médine"),
        SurahInfo(50, "ق", "Qaf", "The Letter Qaf", 45, "Mecque"),
        SurahInfo(51, "الذاريات", "Adh-Dhariyat", "The Winnowing Winds", 60, "Mecque"),
        SurahInfo(52, "الطور", "At-Tur (Le Mont)", "The Mount", 49, "Mecque"),
        SurahInfo(53, "النجم", "An-Najm (L'Étoile)", "The Star", 62, "Mecque"),
        SurahInfo(54, "القمر", "Al-Qamar (La Lune)", "The Moon", 55, "Mecque"),
        SurahInfo(55, "الرحمن", "Ar-Rahman (Le Tout Miséricordieux)", "The Beneficent", 78, "Médine"),
        SurahInfo(56, "الواقعة", "Al-Waqi'a (L'Événement)", "The Inevitable", 96, "Mecque"),
        SurahInfo(57, "الحديد", "Al-Hadid (Le Fer)", "The Iron", 29, "Médine"),
        SurahInfo(58, "المجادلة", "Al-Mujadila (La Discussion)", "The Pleading Woman", 22, "Médine"),
        SurahInfo(59, "الحشر", "Al-Hashr (L'Exode)", "The Exile", 24, "Médine"),
        SurahInfo(60, "الممتحنة", "Al-Mumtahina (L'Éprouvée)", "She that is to be examined", 13, "Médine"),
        SurahInfo(61, "الصف", "As-Saff (Le Rang)", "The Ranks", 14, "Médine"),
        SurahInfo(62, "الجمعة", "Al-Jumu'a (Le Vendredi)", "The Congregation", 11, "Médine"),
        SurahInfo(63, "المنافقون", "Al-Munafiqun (Les Hypocrites)", "The Hypocrites", 11, "Médine"),
        SurahInfo(64, "التغابن", "At-Taghabun (La Grande Perte)", "The Mutual Disillusion", 18, "Médine"),
        SurahInfo(65, "الطلاق", "At-Talaq (Le Divorce)", "The Divorce", 12, "Médine"),
        SurahInfo(66, "التحريم", "At-Tahrim (L'Interdiction)", "The Prohibition", 12, "Médine"),
        SurahInfo(67, "الملك", "Al-Mulk (La Royauté)", "The Sovereignty", 30, "Mecque"),
        SurahInfo(68, "القلم", "Al-Qalam (La Plume)", "The Pen", 52, "Mecque"),
        SurahInfo(69, "الحاقة", "Al-Haqqa (Celle qui montre la vérité)", "The Reality", 52, "Mecque"),
        SurahInfo(70, "المعارج", "Al-Ma'arij (Les Voies d'Ascension)", "The Ascending Stairways", 44, "Mecque"),
        SurahInfo(71, "نوح", "Nuh (Noé)", "Noah", 28, "Mecque"),
        SurahInfo(72, "الجن", "Al-Jinn (Les Djinns)", "The Jinn", 28, "Mecque"),
        SurahInfo(73, "المزمل", "Al-Muzzammil (L'Enveloppé)", "The Enshrouded One", 20, "Mecque"),
        SurahInfo(74, "المدثر", "Al-Muddaththir (Le Revêtu d'un Manteau)", "The Cloaked One", 56, "Mecque"),
        SurahInfo(75, "القيامة", "Al-Qiyama (La Résurrection)", "The Resurrection", 40, "Mecque"),
        SurahInfo(76, "الإنسان", "Al-Insan (L'Homme)", "The Man", 31, "Médine"),
        SurahInfo(77, "المرسلات", "Al-Mursalat (Les Envoyés)", "The Emissaries", 50, "Mecque"),
        SurahInfo(78, "النبأ", "An-Naba (La Nouvelle)", "The Tidings", 40, "Mecque"),
        SurahInfo(79, "النازعات", "An-Nazi'at", "Those who drag forth", 46, "Mecque"),
        SurahInfo(80, "عبس", "Abasa (Il s'est renfrogné)", "He Frowned", 42, "Mecque"),
        SurahInfo(81, "التكوير", "At-Takwir (L'Obscurcissement)", "The Overthrowing", 29, "Mecque"),
        SurahInfo(82, "الانفطار", "Al-Infitar (La Rupture)", "The Cleaving", 19, "Mecque"),
        SurahInfo(83, "المطففين", "Al-Mutaffifin (Les Fraudeurs)", "The Defrauding", 36, "Mecque"),
        SurahInfo(84, "الانشقاق", "Al-Inshiqaq (La Déchirure)", "The Sundering", 25, "Mecque"),
        SurahInfo(85, "البروج", "Al-Buruj (Les Constellations)", "The Mansions of the Stars", 22, "Mecque"),
        SurahInfo(86, "الطارق", "At-Tariq (L'Astre Nocturne)", "The Nightcommer", 17, "Mecque"),
        SurahInfo(87, "الأعلى", "Al-A'la (Le Très-Haut)", "The Most High", 19, "Mecque"),
        SurahInfo(88, "الغاشية", "Al-Ghashiya (L'Enveloppante)", "The Overwhelming", 26, "Mecque"),
        SurahInfo(89, "الفجر", "Al-Fajr (L'Aube)", "The Dawn", 30, "Mecque"),
        SurahInfo(90, "البلد", "Al-Balad (La Cité)", "The City", 20, "Mecque"),
        SurahInfo(91, "الشمس", "Ash-Shams (Le Soleil)", "The Sun", 15, "Mecque"),
        SurahInfo(92, "الليل", "Al-Layl (La Nuit)", "The Night", 21, "Mecque"),
        SurahInfo(93, "الضحى", "Ad-Duha (Le Jour Montant)", "The Morning Hours", 11, "Mecque"),
        SurahInfo(94, "الشرح", "Ash-Sharh (L'Ouverture)", "The Relief", 8, "Mecque"),
        SurahInfo(95, "التين", "At-Tin (Le Figuier)", "The Fig", 8, "Mecque"),
        SurahInfo(96, "العلق", "Al-Alaq (L'Adhérence)", "The Clot", 19, "Mecque"),
        SurahInfo(97, "القدر", "Al-Qadr (La Destinée)", "The Power", 5, "Mecque"),
        SurahInfo(98, "البينة", "Al-Bayyina (La Preuve)", "The Clear Proof", 8, "Médine"),
        SurahInfo(99, "الزلزلة", "Az-Zalzala (La Secousse)", "The Earthquake", 8, "Médine"),
        SurahInfo(100, "العاديات", "Al-Adiyat (Les Coursiers)", "The Courser", 11, "Mecque"),
        SurahInfo(101, "القارعة", "Al-Qari'a (Le Fracas)", "The Calamity", 11, "Mecque"),
        SurahInfo(102, "التكاثر", "At-Takathur (La Course aux Richesses)", "The Rivalry in world increase", 8, "Mecque"),
        SurahInfo(103, "العصر", "Al-Asr (Le Temps)", "The Declining Day", 3, "Mecque"),
        SurahInfo(104, "الهمزة", "Al-Humaza (Les Calomniateurs)", "The Traducer", 9, "Mecque"),
        SurahInfo(105, "الفيل", "Al-Fil (L'Éléphant)", "The Elephant", 5, "Mecque"),
        SurahInfo(106, "قريش", "Quraysh", "Quraysh", 4, "Mecque"),
        SurahInfo(107, "الماعون", "Al-Ma'un (L'Ustensile)", "The Small kindnesses", 7, "Mecque"),
        SurahInfo(108, "الكوثر", "Al-Kawthar (L'Abondance)", "The Abundance", 3, "Mecque"),
        SurahInfo(109, "الكافرون", "Al-Kafirun (Les Infidèles)", "The Disbelievers", 6, "Mecque"),
        SurahInfo(110, "النصر", "An-Nasr (Le Secours)", "The Divine Support", 3, "Médine"),
        SurahInfo(111, "المسد", "Al-Masad (Les Fibres)", "The Palm Fiber", 5, "Mecque"),
        SurahInfo(112, "الإخلاص", "Al-Ikhlas (Le Monothéisme Pur)", "The Sincerity", 4, "Mecque"),
        SurahInfo(113, "الفلق", "Al-Falaq (L'Aube Naissante)", "The Daybreak", 5, "Mecque"),
        SurahInfo(114, "الناس", "An-Nas (Les Hommes)", "Mankind", 6, "Mecque")
    )
}

class QuranService(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchSurahWithRecitation(
        surahNumber: Int,
        reciter: QuranReciter,
        translationLangCode: String
    ): Result<List<QuranVerse>> = withContext(Dispatchers.IO) {
        try {
            val transEdition = when (translationLangCode.lowercase()) {
                "en" -> "en.sahih"
                else -> "fr.hamidullah"
            }
            val url = "https://api.alquran.cloud/v1/surah/$surahNumber/editions/quran-uthmani,$transEdition,${reciter.editionId}"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "RokhouDigitalPro/3.0")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("API Coran HTTP ${resp.code}"))
                }
                parseSurahEditionsJson(resp.body?.string().orEmpty())
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseSurahEditionsJson(jsonText: String): Result<List<QuranVerse>> {
        return try {
            val root = JSONObject(jsonText)
            val dataArr = root.optJSONArray("data")
                ?: return Result.failure(IllegalStateException("Données sourate absentes"))
            if (dataArr.length() < 3) {
                return Result.failure(IllegalStateException("Éditions Coran incomplètes"))
            }
            val arabicAyahs = dataArr.getJSONObject(0).getJSONArray("ayahs")
            val transAyahs = dataArr.getJSONObject(1).getJSONArray("ayahs")
            val audioAyahs = dataArr.getJSONObject(2).getJSONArray("ayahs")

            val verses = buildList {
                for (i in 0 until arabicAyahs.length()) {
                    val arObj = arabicAyahs.getJSONObject(i)
                    val trObj = transAyahs.optJSONObject(i)
                    val auObj = audioAyahs.optJSONObject(i)
                    add(
                        QuranVerse(
                            numberInSurah = arObj.optInt("numberInSurah", i + 1),
                            arabicText = arObj.optString("text"),
                            translationText = trObj?.optString("text").orEmpty(),
                            audioUrl = auObj?.optString("audio").orEmpty()
                        )
                    )
                }
            }
            Result.success(verses)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
