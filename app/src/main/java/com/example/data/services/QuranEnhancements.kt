package com.example.data.services

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

object QiblaCalculator {
    private const val KAABA_LAT = 21.422487
    private const val KAABA_LON = 39.826206

    /**
     * Returns bearing angle in degrees [0, 360) clockwise from True North toward the Kaaba.
     */
    fun bearingToKaabaDegrees(latitude: Double, longitude: Double): Double {
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(KAABA_LAT)
        val dLon = Math.toRadians(KAABA_LON - longitude)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val brng = Math.toDegrees(atan2(y, x))
        return (brng + 360.0) % 360.0
    }

    fun directionLabelAr(bearingDeg: Double): String {
        val norm = (bearingDeg + 360.0) % 360.0
        return when {
            norm < 22.5 || norm >= 337.5 -> "الشمال"
            norm < 67.5 -> "الشمال الشرقي"
            norm < 112.5 -> "الشرق"
            norm < 157.5 -> "الجنوب الشرقي"
            norm < 202.5 -> "الجنوب"
            norm < 247.5 -> "الجنوب الغربي"
            norm < 292.5 -> "الغرب"
            else -> "الشمال الغربي"
        }
    }
}

data class DhikrItem(
    val id: String,
    val category: String,
    val arabicText: String,
    val repeatCount: Int,
    val reference: String
)

object AdhkarCatalog {
    val categories = listOf("أذكار الصباح", "أذكار المساء", "بعد الصلاة", "أذكار النوم", "أدعية يومية")

    val items: List<DhikrItem> = listOf(
        DhikrItem(
            id = "m1",
            category = "أذكار الصباح",
            arabicText = "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ.",
            repeatCount = 1,
            reference = "مسلم"
        ),
        DhikrItem(
            id = "m2",
            category = "أذكار الصباح",
            arabicText = "اللَّهُمَّ بِكَ أَصْبَحْنَا، وَبِكَ أَمْسَيْنَا، وَبِكَ نَحْيَا، وَبِكَ نَمُوتُ، وَإِلَيْكَ النُّشُورُ.",
            repeatCount = 1,
            reference = "الترمذي"
        ),
        DhikrItem(
            id = "m3",
            category = "أذكار الصباح",
            arabicText = "بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ وَهُوَ السَّمِيعُ الْعَلِيمُ.",
            repeatCount = 3,
            reference = "أبو داود والترمذي"
        ),
        DhikrItem(
            id = "m4",
            category = "أذكار الصباح",
            arabicText = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ.",
            repeatCount = 100,
            reference = "متفق عليه"
        ),
        DhikrItem(
            id = "e1",
            category = "أذكار المساء",
            arabicText = "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ.",
            repeatCount = 1,
            reference = "مسلم"
        ),
        DhikrItem(
            id = "e2",
            category = "أذكار المساء",
            arabicText = "اللَّهُمَّ بِكَ أَمْسَيْنَا، وَبِكَ أَصْبَحْنَا، وَبِكَ نَحْيَا، وَبِكَ نَمُوتُ، وَإِلَيْكَ الْمَصِيرُ.",
            repeatCount = 1,
            reference = "الترمذي"
        ),
        DhikrItem(
            id = "e3",
            category = "أذكار المساء",
            arabicText = "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ.",
            repeatCount = 3,
            reference = "مسلم"
        ),
        DhikrItem(
            id = "p1",
            category = "بعد الصلاة",
            arabicText = "أَسْتَغْفِرُ اللَّهَ (ثلاثاً)، اللَّهُمَّ أَنْتَ السَّلَامُ وَمِنْكَ السَّلَامُ، تَبَارَكْتَ يَا ذَا الْجَلَالِ وَالْإِكْرَامِ.",
            repeatCount = 1,
            reference = "مسلم"
        ),
        DhikrItem(
            id = "p2",
            category = "بعد الصلاة",
            arabicText = "سُبْحَانَ اللَّهِ (٣٣) • الْحَمْدُ لِلَّهِ (٣٣) • اللَّهُ أَكْبَرُ (٣٣) ثم: لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ.",
            repeatCount = 1,
            reference = "مسلم"
        ),
        DhikrItem(
            id = "p3",
            category = "بعد الصلاة",
            arabicText = "قراءة آية الكرسي: اللَّهُ لَا إِلَهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ...",
            repeatCount = 1,
            reference = "النسائي"
        ),
        DhikrItem(
            id = "s1",
            category = "أذكار النوم",
            arabicText = "بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا.",
            repeatCount = 1,
            reference = "البخاري"
        ),
        DhikrItem(
            id = "s2",
            category = "أذكار النوم",
            arabicText = "بِاسْمِكَ رَبِّي وَضَعْتُ جَنْبِي، وَبِكَ أَرْفَعُهُ، فَإِنْ أَمْسَكْتَ نَفْسِي فَارْحَمْهَا، وَإِنْ أَرْسَلْتَهَا فَاحْفَظْهَا بِمَا تَحْفَظُ بِهِ عِبَادَكَ الصَّالِحِينَ.",
            repeatCount = 1,
            reference = "متفق عليه"
        ),
        DhikrItem(
            id = "d1",
            category = "أدعية يومية",
            arabicText = "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ.",
            repeatCount = 1,
            reference = "سورة البقرة: 201"
        ),
        DhikrItem(
            id = "d2",
            category = "أدعية يومية",
            arabicText = "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْهُدَى وَالتُّقَى وَالْعَفَافَ وَالْغِنَى.",
            repeatCount = 1,
            reference = "مسلم"
        ),
        DhikrItem(
            id = "d3",
            category = "أدعية يومية",
            arabicText = "يَا مُقَلِّبَ الْقُلُوبِ ثَبِّتْ قَلْبِي عَلَى دِينِكَ.",
            repeatCount = 1,
            reference = "الترمذي"
        ),
        DhikrItem(
            id = "d4",
            category = "أدعية يومية",
            arabicText = "رَبِّ اشْرَحْ لِي صَدْرِي وَيَسِّرْ لِي أَمْرِي وَاحْلُلْ عُقْدَةً مِنْ لِسَانِي يَفْقَهُوا قَوْلِي.",
            repeatCount = 1,
            reference = "سورة طه: 25-28"
        )
    )
}
