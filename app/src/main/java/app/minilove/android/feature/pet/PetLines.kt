package app.minilove.android.feature.pet

/** What the character says, by what it is doing. Ported from Mini Hachim. `%s` is the name of an app. */
internal val PetLines: Map<String, List<String>> = mapOf(
    "work" to listOf("Nekhdem, ma t9al9nich", "Code yemchi!", "D9i9a w nkammel"),
    "train" to listOf("Wa7ed... thnin...", "Ya wa7ch!", "Mazel mazel"),
    "selfie" to listOf("Cheeese!", "Taswira 7louwa"),
    "wave" to listOf("3aslema!", "Chnowa 7walek?"),
    "sleep" to listOf("Tosba7 3la khir"),
    "dance" to listOf("Yalla bina!", "Zid fil mousi9a!"),
    "hang" to listOf("Ena m3alla9!", "Nal3ab 3o9la"),
    "sit" to listOf("Mrigel lahna", "9a3ed nertah"),
    "hold" to listOf("Ey! Nazzelni!", "Chwaya chwaya!"),
    "ride" to listOf("Rakeb fou9 %s!", "Wassa3 el thniya!"),
    "fly" to listOf("Ntir b %s!", "Ya salem, el jaw!"),
    "juggle" to listOf("Nla3ab %s!", "Chouf el technique!"),
    "carry" to listOf("Win n7ott %s?", "Thgila %s!"),
    "box" to listOf("Khoudh ya %s!", "Barka men %s!"),
    "spin" to listOf("%s tdour!", "Chouf hedhi!"),
    "fish" to listOf("Sayyadt %s!", "Osskot, taw tji..."),
    "ball" to listOf("Goool!", "Kif Messi!"),
    "guitar" to listOf("La la la...", "Hedhi likom!"),
    "tea" to listOf("Tay b na3na3", "Aaah, bnin!"),
    "eat" to listOf("Pizza! Bnina!", "Jo3t..."),
    "book" to listOf("Na9ra chwaya", "9issa mezyena"),
    "scroll" to listOf("Vidéo okhra barka", "Hahaha!"),
    "rope" to listOf("Nna99ez bel 7bal!", "Tes3a... 3achra!"),
    "run" to listOf("El7a9ni!", "Mazroub!"),
    "zen" to listOf("Rkah...", "Hdou2..."),
    "flip" to listOf("Hoppa!"),
    "chute" to listOf("Habet habet!", "Weeee!"),
    "wall" to listOf("Nitla3 lel fou9!", "Spider mini!"),
    "peek" to listOf("Ma tchoufnich!", "Ghommayma!"),
    "party" to listOf("Wiiii!", "Mabrouk!"),
    "chat" to listOf("Smé3t chnowa sar?", "Bjed?!", "Hahaha!", "Ey ey, s7i7"),
    "land" to listOf("Ay!", "Mrigel!"),
)

/** Everything a person can ask for, with Mini Hachim's own button names. */
val PetActs: List<Pair<String, String>> = listOf(
    "ball" to "Koura", "guitar" to "Guitare", "tea" to "Tay", "eat" to "Pizza", "book" to "Ya9ra", "scroll" to "Scroll",
    "rope" to "7bal", "zen" to "Zen", "work" to "Yekhdem", "train" to "Sport", "dance" to "Yochta7", "selfie" to "Selfie",
    "wave" to "Ysallem", "sleep" to "Yor9ed", "party" to "7afla", "juggle" to "Yla3abha", "box" to "Boxe", "spin" to "Ydawwarha",
    "fish" to "Ysayyad", "walk" to "Yemchi", "run" to "Yejri", "jump" to "Yna99ez", "flip" to "Salto", "fly" to "Ytir",
    "ride" to "Yerkeb", "carry" to "Yhezzha", "chute" to "Parachute", "wall" to "Yitla3", "peek" to "Ghommayma",
    "hang" to "3o9la", "visit" to "3al icône",
)
