package com.anaskhan.jantri.core

import com.anaskhan.jantri.R
/** How sure we can be that the words are his ﷺ. */
enum class Grade(val label: String) { QURAN("Quran"), SAHIH("Sahih") }

data class Dua(
    val id: String,
    val title: String,
    val whenToSay: String,
    val arabic: String,
    val transliteration: String,
    val translation: String,
    val grade: Grade,
    val source: String,
    val note: String? = null,
    /** A person reciting it, where a recording of these words exists. */
    val recitation: Int? = null,
)

/**
 * Only the Quran and hadith graded sahih. Each wording was compared with the published text of
 * its source, and a recording is attached only where the reciter says the same words.
 */
object Duas {
    val all = listOf(
        Dua(
            "niyyah", "Starting the fast: the niyyah", "In your heart, before the fast begins",
            "إِنَّمَا الْأَعْمَالُ بِالنِّيَّاتِ",
            "Innamal-a'malu bin-niyyat",
            "Actions are only by intentions.",
            Grade.SAHIH, "Sahih al-Bukhari 1",
            "This is the hadith about intention, not words to recite. Knowing in your heart that you will fast is the niyyah. " +
                "No sahih hadith gives set words for it.",
        ),
        Dua(
            "iftar", "Breaking the fast", "At sunset, before the first bite or sip",
            "بِسْمِ اللَّهِ",
            "Bismillah",
            "In the name of Allah.",
            Grade.SAHIH, "Sahih al-Bukhari 5376",
            "The Prophet ﷺ taught saying Allah’s name before eating, at any meal. The well-known iftar duas are not listed " +
                "because their chains are not graded sahih by most scholars.",
        ),
        Dua(
            "quarrel", "If someone picks a quarrel", "While fasting, instead of answering back",
            "إِنِّي صَائِمٌ، إِنِّي صَائِمٌ",
            "Inni sa'im, inni sa'im",
            "I am fasting, I am fasting.",
            Grade.SAHIH, "Sahih Muslim 1151",
            recitation = R.raw.dua_quarrel,
        ),
        Dua(
            "host", "For the people who feed you", "After iftar at someone's home",
            "أَفْطَرَ عِنْدَكُمُ الصَّائِمُونَ وَأَكَلَ طَعَامَكُمُ الْأَبْرَارُ وَصَلَّتْ عَلَيْكُمُ الْمَلَائِكَةُ",
            "Aftara 'indakumus-sa'imun, wa akala ta'amakumul-abrar, wa sallat 'alaykumul-mala'ikah",
            "May fasting people break their fast with you, may the good eat your food, and may the angels pray for you.",
            Grade.SAHIH, "Sunan Abi Dawud 3854",
            recitation = R.raw.dua_host,
        ),
        Dua(
            "mercy", "Asking for forgiveness and mercy", "In prayer, or any time",
            "اللَّهُمَّ إِنِّي ظَلَمْتُ نَفْسِي ظُلْمًا كَثِيرًا، وَلَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ، فَاغْفِرْ لِي مَغْفِرَةً مِنْ عِنْدِكَ، وَارْحَمْنِي، إِنَّكَ أَنْتَ الْغَفُورُ الرَّحِيمُ",
            "Allahumma inni zalamtu nafsi zulman kathiran, wa la yaghfirudh-dhunuba illa ant, faghfir li maghfiratan min 'indik, warhamni, innaka antal-Ghafurur-Rahim",
            "O Allah, I have wronged myself greatly, and no one forgives sins but You. Forgive me with a forgiveness from You and have mercy on me. You are the Forgiving, the Merciful.",
            Grade.SAHIH, "Sahih al-Bukhari 834",
            recitation = R.raw.dua_mercy,
        ),
        Dua(
            "istighfar", "The best way to ask forgiveness", "Morning and evening",
            "اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ خَلَقْتَنِي وَأَنَا عَبْدُكَ وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ وَأَبُوءُ لَكَ بِذَنْبِي فَاغْفِرْ لِي فَإِنَّهُ لَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ",
            "Allahumma anta Rabbi, la ilaha illa ant. Khalaqtani wa ana 'abduk, wa ana 'ala 'ahdika wa wa'dika mastata't. " +
                "A'udhu bika min sharri ma sana't. Abu'u laka bi ni'matika 'alayya, wa abu'u laka bi dhanbi, " +
                "faghfir li, fa innahu la yaghfirudh-dhunuba illa ant",
            "O Allah, You are my Lord. None is worthy of worship but You. You made me and I am Your servant, and I keep " +
                "Your covenant and promise as well as I can. I seek refuge in You from the harm I have done. I admit Your " +
                "favours to me and I admit my sin, so forgive me. No one forgives sins but You.",
            Grade.SAHIH, "Sahih al-Bukhari 6306",
            "The reciter follows Hisn al-Muslim, which leaves out the second “laka”.",
            recitation = R.raw.dua_istighfar,
        ),
        Dua(
            "qadr", "For Laylat al-Qadr", "On the last ten nights, above all the odd ones",
            "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي",
            "Allahumma innaka 'afuwwun tuhibbul-'afwa fa'fu 'anni",
            "O Allah, You pardon and You love to pardon, so pardon me.",
            Grade.SAHIH, "Sunan Ibn Majah 3850, also Jami at-Tirmidhi 3513",
            "Graded sahih by at-Tirmidhi and al-Albani.",
        ),
        Dua(
            "good", "Good in both worlds, and safety from the Fire", "Any time",
            "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
            "Rabbana atina fid-dunya hasanah, wa fil-akhirati hasanah, wa qina 'adhaban-nar",
            "Our Lord, give us good in this world and good in the next, and keep us from the punishment of the Fire.",
            Grade.QURAN, "Surah al-Baqarah 2:201",
            recitation = R.raw.dua_good,
        ),
        Dua(
            "worry", "When worry or debt weighs on you", "Any time",
            "اللَّهُمَّ إِنِّي أَعُوذُ بِكَ مِنَ الْهَمِّ وَالْحَزَنِ، وَالْعَجْزِ وَالْكَسَلِ، وَالْبُخْلِ وَالْجُبْنِ، وَضَلَعِ الدَّيْنِ وَغَلَبَةِ الرِّجَالِ",
            "Allahumma inni a'udhu bika minal-hammi wal-hazan, wal-'ajzi wal-kasal, wal-bukhli wal-jubn, wa dala'id-dayni wa ghalabatir-rijal",
            "O Allah, I seek refuge in You from worry and grief, from weakness and laziness, from miserliness and cowardice, from the weight of debt and from being overpowered by others.",
            Grade.SAHIH, "Sahih al-Bukhari 2893",
            recitation = R.raw.dua_worry,
        ),
        Dua(
            "praise", "Light on the tongue, heavy on the scale", "Any time, as often as you like",
            "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ",
            "Subhanallahi wa bihamdih, subhanallahil-'azim",
            "Glory and praise be to Allah. Glory be to Allah, the Almighty.",
            Grade.SAHIH, "Sahih al-Bukhari 6682",
            recitation = R.raw.dua_praise,
        ),
    )

    fun of(id: String): Dua = all.first { it.id == id }
}
