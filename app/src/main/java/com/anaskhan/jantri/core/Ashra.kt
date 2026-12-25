package com.anaskhan.jantri.core

/** Something to do, and where it is narrated. */
data class Deed(val text: String, val source: String)

/** One of the three tens of Ramadan. */
data class Ashra(
    val number: Int, val name: String, val meaning: String, val days: IntRange,
    val why: String, val whySource: String, val deeds: List<Deed>, val duas: List<String>, val printed: String?,
)

object Ashras {
    const val HONEST = "The names Mercy, Forgiveness and Freedom from the Fire come from a narration in Sahih Ibn Khuzaymah (1887) " +
        "that many hadith scholars grade weak. No sahih hadith sets a separate dua for each ten days. The duas here are sound ones that suit the theme."

    val all = listOf(
        Ashra(
            1, "Mercy", "Rahmah", 1..10,
            "When Ramadan comes, the gates of Paradise are opened, the gates of Hell are closed and the devils are chained.",
            "Sahih al-Bukhari 3277",
            listOf(
                Deed("Fast with faith, hoping for the reward. Past sins are forgiven.", "Sahih al-Bukhari 1901"),
                Deed("Eat sehri, even a little. There is blessing in it.", "Sahih al-Bukhari 1923"),
                Deed("Read Quran every day and give freely. The Prophet ﷺ went over the Quran with Jibril each night of Ramadan, and was at his most generous then.", "Sahih al-Bukhari 1902"),
            ),
            listOf("mercy"), null,
        ),
        Ashra(
            2, "Forgiveness", "Maghfirah", 11..20,
            "Whoever stands in prayer in Ramadan with faith, hoping for the reward, has their past sins forgiven.",
            "Sahih al-Bukhari 2009",
            listOf(
                Deed("Keep up the night prayer when the first days' energy fades.", "Sahih al-Bukhari 2009"),
                Deed("Guard your tongue. If someone picks a quarrel, say that you are fasting.", "Sahih al-Bukhari 1904"),
                Deed("Ask forgiveness morning and evening with the words the Prophet ﷺ called the best for it.", "Sahih al-Bukhari 6306"),
            ),
            listOf("istighfar"), "secondprinted",
        ),
        Ashra(
            3, "Freedom from the Fire", "Najat", 21..30,
            "When the last ten began, the Prophet ﷺ worked his hardest, prayed through the night and woke his family.",
            "Sahih al-Bukhari 2024",
            listOf(
                Deed("Look for Laylat al-Qadr on the odd nights: 21, 23, 25, 27 and 29.", "Sahih al-Bukhari 2017"),
                Deed("Stand in prayer on that night with faith. Past sins are forgiven.", "Sahih al-Bukhari 1901"),
                Deed("Stay in the masjid for i'tikaf if you can. The Prophet ﷺ did so in the last ten every year.", "Sahih al-Bukhari 2026"),
            ),
            listOf("qadr", "good"), "thirdprinted",
        ),
    )

    fun of(day: Int): Ashra = all.first { day in it.days }

    /** Nights come before their days: the 21st night is the evening after the 20th fast. */
    fun oddNight(day: Int): Boolean = day in 21..29 && day % 2 == 1
}
