package com.anaskhan.jantri.print

/** One line from a sahih hadith. [arabic] is cut straight from the published text, [english] is a plain rendering of the same words. */
data class Line(val arabic: String, val english: String, val source: String)

object Lines {
    val YEAR = listOf(
        Line("إِنَّمَا الْأَعْمَالُ بِالنِّيَّاتِ", "Actions are judged by their intentions.", "Sahih al-Bukhari 1"),
        Line("خَيْرُكُمْ مَنْ تَعَلَّمَ الْقُرْآنَ وَعَلَّمَهُ", "The best of you are those who learn the Quran and teach it.", "Sahih al-Bukhari 5027"),
        Line("لا يُؤْمِنُ أَحَدُكُمْ حَتَّى يُحِبَّ لأَخِيهِ مَا يُحِبُّ لِنَفْسِهِ", "None of you truly believes until he loves for his brother what he loves for himself.", "Sahih al-Bukhari 13"),
        Line("وَالْكَلِمَةُ الطَّيِّبَةُ صَدَقَةٌ", "A good word is charity.", "Sahih al-Bukhari 2989"),
        Line("إِنَّمَا الشَّدِيدُ الَّذِي يَمْلِكُ نَفْسَهُ عِنْدَ الْغَضَبِ", "The strong one is he who controls himself when angry.", "Sahih al-Bukhari 6114"),
        Line("مَا نَقَصَتْ صَدَقَةٌ مِنْ مَالٍ", "Charity does not decrease wealth.", "Sahih Muslim 2588"),
        Line("لاَ يَرْحَمُ اللَّهُ مَنْ لاَ يَرْحَمُ النَّاسَ", "Allah shows no mercy to one who shows no mercy to people.", "Sahih al-Bukhari 7376"),
        Line("إِنَّ اللَّهَ رَفِيقٌ يُحِبُّ الرِّفْقَ فِي الأَمْرِ كُلِّهِ", "Allah is gentle and loves gentleness in every matter.", "Sahih al-Bukhari 6927"),
        Line("الْمُؤْمِنُ لِلْمُؤْمِنِ كَالْبُنْيَانِ يَشُدُّ بَعْضُهُ بَعْضًا", "Believers are to one another like a building, each part supporting the other.", "Sahih Muslim 2585"),
        Line("الْيَدُ الْعُلْيَا خَيْرٌ مِنَ الْيَدِ السُّفْلَى", "The hand that gives is better than the hand that takes.", "Sahih al-Bukhari 1429"),
        Line("الطُّهُورُ شَطْرُ الإِيمَانِ", "Purity is half of faith.", "Sahih Muslim 223"),
        Line("مَنْ كَانَ يُؤْمِنُ بِاللَّهِ وَالْيَوْمِ الآخِرِ فَلْيَقُلْ خَيْرًا أَوْ لِيَصْمُتْ", "Whoever believes in Allah and the Last Day, let him speak good or stay silent.", "Sahih al-Bukhari 6018"),
    )
    val RAMADAN = listOf(
        Line("مَنْ صَامَ رَمَضَانَ إِيمَانًا وَاحْتِسَابًا غُفِرَ لَهُ مَا تَقَدَّمَ مِنْ ذَنْبِهِ", "Whoever fasts Ramadan with faith, hoping for reward, his past sins are forgiven.", "Sahih al-Bukhari 38"),
        Line("تَسَحَّرُوا فَإِنَّ فِي السَّحُورِ بَرَكَةً", "Eat sehri, for in sehri there is blessing.", "Sahih al-Bukhari 1923"),
        Line("لاَ يَزَالُ النَّاسُ بِخَيْرٍ مَا عَجَّلُوا الْفِطْرَ", "People will remain in good as long as they hasten to break the fast.", "Sahih al-Bukhari 1957"),
    )
}
