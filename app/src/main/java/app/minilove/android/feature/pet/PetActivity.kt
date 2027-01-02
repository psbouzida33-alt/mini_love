package app.minilove.android.feature.pet

/** What a character wears on the head. */
enum class PetOutfit { NONE, BAND, GLASSES, MASK }

/** Things the characters do, and what they say meanwhile. Their words stay in Tunisian in every language. */
enum class PetActivity(val outfit: PetOutfit, val lines: List<String>) {
    REST(PetOutfit.NONE, listOf("Mrigel lahna", "9a3ed nertah", "Ma tchoufnich!")),
    WAVE(PetOutfit.NONE, listOf("Chnowa 7walek?", "Ey, ena lahna!")),
    WALK(PetOutfit.NONE, listOf("Yalla bina!", "Nitmacha chwaya")),
    LAPTOP(PetOutfit.GLASSES, listOf("Nekhdem, ma t9al9nich", "Code yemchi!", "D9i9a w nkammel")),
    COFFEE(PetOutfit.NONE, listOf("Aaah, bnin!", "9ahwa 9bal kol chay")),
    GYM(PetOutfit.BAND, listOf("Ya wa7ch!", "Thgila!", "Tes3a... 3achra!")),
    SELFIE(PetOutfit.NONE, listOf("Taswira 7louwa", "Taswira okhra barka")),
    BALL(PetOutfit.BAND, listOf("Kif Messi!", "Chouf el technique!")),
    GUITAR(PetOutfit.NONE, listOf("Zid fil mousi9a!", "Ya salem, el jaw!")),
    PIZZA(PetOutfit.NONE, listOf("Pizza! Bnina!")),
    BOOK(PetOutfit.GLASSES, listOf("Na9ra chwaya", "9issa mezyena")),
    ROPE(PetOutfit.BAND, listOf("Nna99ez bel 7bal!", "Wa7ed... thnin...")),
    PARTY(PetOutfit.NONE, listOf("Hedhi likom!", "Ya salem, el jaw!")),
    SLEEP(PetOutfit.MASK, listOf("Tosba7 3la khir")),
    HELD(PetOutfit.NONE, listOf("Ey! Nazzelni!", "Win heznni?", "Nitla3 lel fou9!"));

    companion object {
        /** The next thing to do. Never the same twice in a row, and sleep only at night. */
        fun next(current: PetActivity, hour: Int, pick: (Int) -> Int): PetActivity {
            val night = hour >= 23 || hour < 7
            val choices = entries.filter { it != HELD && it != current && (it != SLEEP || night) }
            return choices[pick(choices.size)]
        }
    }
}
