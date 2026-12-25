package com.anaskhan.jantri.core

/** How sure we can be that the words are his ﷺ. */
enum class Grade(val label: String, val sound: Boolean) {
    QURAN("Quran", true),
    SAHIH("Sahih", true),
    HASAN("Hasan", true),
    WEAK("Weak", false),
    NOT_HADITH("Not a hadith", false),
}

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
)

/**
 * Each wording was compared with the published text of the source named beside it.
 * Where scholars disagree on a grading, the note says so instead of picking a side.
 */
object Duas {
    val all = listOf(
        Dua(
            "iftar", "After breaking the fast", "At iftar, after the first bite or sip",
            "ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ وَثَبَتَ الْأَجْرُ إِنْ شَاءَ اللَّهُ",
            "Dhahaba az-zama'u wabtallatil-'uruqu wa thabatal-ajru in sha' Allah",
            "The thirst is gone, the veins are wet again, and the reward is certain, if Allah wills.",
            Grade.HASAN, "Sunan Abi Dawud 2357",
        ),
        Dua(
            "quarrel", "If someone picks a quarrel", "While fasting, instead of answering back",
            "إِنِّي امْرُؤٌ صَائِمٌ",
            "Inni-mru'un sa'im",
            "I am a person who is fasting.",
            Grade.SAHIH, "Sahih al-Bukhari 1904",
        ),
        Dua(
            "host", "For the people who feed you", "After iftar at someone's home",
            "أَفْطَرَ عِنْدَكُمُ الصَّائِمُونَ وَأَكَلَ طَعَامَكُمُ الْأَبْرَارُ وَصَلَّتْ عَلَيْكُمُ الْمَلَائِكَةُ",
            "Aftara 'indakumus-sa'imun, wa akala ta'amakumul-abrar, wa sallat 'alaykumul-mala'ikah",
            "May fasting people break their fast with you, may the good eat your food, and may the angels pray for you.",
            Grade.SAHIH, "Sunan Abi Dawud 3854",
        ),
        Dua(
            "mercy", "Asking for mercy", "Any time",
            "رَبِّ اغْفِرْ وَارْحَمْ وَأَنْتَ خَيْرُ الرَّاحِمِينَ",
            "Rabbighfir warham wa anta khayrur-rahimin",
            "My Lord, forgive and have mercy. You are the best of those who show mercy.",
            Grade.QURAN, "Surah al-Mu'minun 23:118",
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
        ),
        Dua(
            "qadr", "For Laylat al-Qadr", "On the last ten nights, above all the odd ones",
            "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي",
            "Allahumma innaka 'afuwwun tuhibbul-'afwa fa'fu 'anni",
            "O Allah, You pardon and You love to pardon, so pardon me.",
            Grade.SAHIH, "Sunan Ibn Majah 3850, also Jami at-Tirmidhi 3513",
            "Graded sahih by at-Tirmidhi and al-Albani. Zubair Ali Zai graded the chain weak.",
        ),
        Dua(
            "good", "Good in both worlds, and safety from the Fire", "Any time",
            "اللَّهُمَّ رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
            "Allahumma Rabbana atina fid-dunya hasanah, wa fil-akhirati hasanah, wa qina 'adhaban-nar",
            "O Allah, our Lord, give us good in this world and good in the next, and keep us from the punishment of the Fire.",
            Grade.SAHIH, "Sahih al-Bukhari 4522, close to Quran 2:201",
        ),
        Dua(
            "crescent", "On seeing the new moon", "The evening a month begins",
            "اللَّهُمَّ أَهْلِلْهُ عَلَيْنَا بِالْيُمْنِ وَالْإِيمَانِ وَالسَّلَامَةِ وَالْإِسْلَامِ رَبِّي وَرَبُّكَ اللَّهُ",
            "Allahumma ahlilhu 'alayna bil-yumni wal-iman, was-salamati wal-islam. Rabbi wa rabbukallah",
            "O Allah, bring it over us with blessing and faith, safety and Islam. My Lord and your Lord is Allah.",
            Grade.HASAN, "Jami at-Tirmidhi 3451",
            "At-Tirmidhi called it hasan and al-Albani sahih. Zubair Ali Zai graded it weak.",
        ),
        Dua(
            "niyyah", "Intention printed on timetables", "At sehri",
            "وَبِصَوْمِ غَدٍ نَوَيْتُ مِنْ شَهْرِ رَمَضَانَ",
            "Wa bi sawmi ghadin nawaytu min shahri Ramadan",
            "I intend to fast tomorrow in the month of Ramadan.",
            Grade.NOT_HADITH, "Printed on many timetables",
            "The intention is in the heart. Waking for sehri meaning to fast is enough.",
        ),
        Dua(
            "iftarprinted", "Iftar dua printed on timetables", "At iftar",
            "اللَّهُمَّ لَكَ صُمْتُ وَعَلَى رِزْقِكَ أَفْطَرْتُ",
            "Allahumma laka sumtu wa 'ala rizqika aftartu",
            "O Allah, for You I fasted, and with what You provided I break my fast.",
            Grade.WEAK, "Sunan Abi Dawud 2358",
            "Timetables often add “wa bika amantu wa 'alayka tawakkaltu”. Those words are not in this narration.",
        ),
        Dua(
            "secondprinted", "Second ashra dua printed on timetables", "Days 11 to 20",
            "أَسْتَغْفِرُ اللَّهَ رَبِّي مِنْ كُلِّ ذَنْبٍ وَأَتُوبُ إِلَيْهِ",
            "Astaghfirullaha Rabbi min kulli dhanbin wa atubu ilayh",
            "I ask Allah, my Lord, to forgive every sin, and I turn back to Him.",
            Grade.NOT_HADITH, "Printed on many timetables",
            "A good meaning, but we found no hadith that sets it for these ten days.",
        ),
        Dua(
            "thirdprinted", "Third ashra dua printed on timetables", "Days 21 to 30",
            "اللَّهُمَّ أَجِرْنِي مِنَ النَّارِ",
            "Allahumma ajirni minan-nar",
            "O Allah, protect me from the Fire.",
            Grade.WEAK, "Sunan Abi Dawud 5079",
            "Narrated for after Fajr and Maghrib, not for Ramadan. Al-Albani graded it weak, Zubair Ali Zai hasan.",
        ),
    )

    fun of(id: String): Dua = all.first { it.id == id }
}
