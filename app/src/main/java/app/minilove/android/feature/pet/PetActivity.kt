package app.minilove.android.feature.pet

/** What Mini Hachim wears on his head. */
enum class PetOutfit { NONE, BAND, GLASSES, MASK }

/** Things Mini Hachim does, and what he says meanwhile. His words stay in Tunisian in every language. */
enum class PetActivity(val prop: String?, val outfit: PetOutfit, val lines: List<String>) {
    REST(null, PetOutfit.NONE, listOf("Chnowa 7walek?", "Mrigel lahna", "9a3ed nertah", "Ma tchoufnich!")),
    BALL("⚽", PetOutfit.BAND, listOf("Kif Messi!", "Chouf el technique!")),
    GUITAR("🎸", PetOutfit.NONE, listOf("Zid fil mousi9a!", "Ya salem, el jaw!")),
    TEA("🍵", PetOutfit.NONE, listOf("Tay b na3na3", "Aaah, bnin!")),
    PIZZA("🍕", PetOutfit.NONE, listOf("Pizza! Bnina!")),
    BOOK("📖", PetOutfit.GLASSES, listOf("Na9ra chwaya", "9issa mezyena")),
    ROPE(null, PetOutfit.BAND, listOf("Nna99ez bel 7bal!", "Wa7ed... thnin...", "Tes3a... 3achra!")),
    PARTY("🎉", PetOutfit.NONE, listOf("Yalla bina!", "Hedhi likom!")),
    SLEEP("💤", PetOutfit.MASK, listOf("Tosba7 3la khir")),
    HELD(null, PetOutfit.NONE, listOf("Ey! Nazzelni!", "Habet habet!", "Nitla3 lel fou9!"));

    companion object {
        /** The next thing to do. Never the same twice in a row, and sleep only at night. */
        fun next(current: PetActivity, hour: Int, pick: (Int) -> Int): PetActivity {
            val night = hour >= 23 || hour < 7
            val choices = entries.filter { it != HELD && it != current && (it != SLEEP || night) }
            return choices[pick(choices.size)]
        }
    }
}
