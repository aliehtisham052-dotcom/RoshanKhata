package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-1416 (16 Dec 2026): every chip Hudhud shows is a sentence he must read back as its own meaning, in each of the nine languages.
 * The Farsi abilities chip, reworded to the polite plural ("چه کارهایی می‌توانید بکنید؟"), answered the day's card instead of the list
 * of what he can do (CI's on-device HudhudOnDeviceTest.heSaysWhatHeCanDoAndHowHeIs). The chip-to-meaning map is
 * [AnswerBook.chipLabel]'s; the chips that need a man or a product beside them (details, when he pays, suppliers, buyers, sold, cover)
 * are not read alone. Each chip string is read by the rules ([Hudhud.byRules]) AND under the shipped sense (lesson 163): a chip that only a sense
 * at 0.99 reads right is re-rolled by every retrain.
 */
class HudhudChipStringsTest {

    private val shipped = requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }

    /** Each standalone chip's string name and the meaning it stands for ([AnswerBook.chipLabel]). */
    private val chips: List<Pair<String, Ask>> = listOf(
        "hudhud_chip_abilities" to Ask.Abilities,
        "hudhud_chip_today" to Ask.Today,
        "hudhud_chip_backup" to Ask.BackupStatus,
        "hudhud_chip_drawer" to Ask.Drawer,
        "hudhud_chip_likely" to Ask.WhenPays(emptyList()),
        "hudhud_chip_who" to Ask.Chat(Hudhud.Talk.WHO_ARE_YOU),
        "hudhud_chip_my_name" to Ask.About(Hudhud.AboutTopic.OWNER_NAME),
        "hudhud_chip_maker" to Ask.About(Hudhud.AboutTopic.MAKER),
        "hudhud_chip_privacy" to Ask.About(Hudhud.AboutTopic.PRIVACY),
        "hudhud_chip_tawheed" to Ask.About(Hudhud.AboutTopic.TAWHEED),
        "hudhud_chip_hamd" to Ask.About(Hudhud.AboutTopic.HAMD),
        "hudhud_chip_risalat" to Ask.About(Hudhud.AboutTopic.RISALAT),
        "hudhud_chip_story" to Ask.About(Hudhud.AboutTopic.HOOPOE_STORY),
        "hudhud_chip_published" to Ask.About(Hudhud.AboutTopic.APP_PUBLISHED),
        "hudhud_chip_hudhud_added" to Ask.About(Hudhud.AboutTopic.HUDHUD_ADDED),
        "hudhud_chip_history" to Ask.About(Hudhud.AboutTopic.APP_JOURNEY),
        "hudhud_chip_shop_phone" to Ask.Shop(Hudhud.ShopFacet.PHONE),
        "hudhud_chip_shop" to Ask.Shop(Hudhud.ShopFacet.ALL),
        "hudhud_chip_someone" to Ask.NeedName(null),
        "hudhud_chip_cashbook" to Ask.Cashbook(null),
        "hudhud_chip_returns" to Ask.Returns(null),
        "hudhud_chip_date" to Ask.Clock,
    )

    private fun unwrap(a: Ask): Ask = when (a) {
        is Ask.Guessed -> unwrap(a.ask)
        is Ask.Now -> unwrap(a.ask)
        else -> a
    }

    /** The same meaning: a NeedName of any facet is "someone", a WhenPays of nobody "likely to pay", a Chat by its talk. */
    private fun same(want: Ask, got: Ask): Boolean = when (want) {
        is Ask.NeedName -> got is Ask.NeedName
        is Ask.Chat -> got is Ask.Chat && got.talk == want.talk
        is Ask.Cashbook -> got is Ask.Cashbook
        is Ask.Returns -> got is Ask.Returns
        else -> got == want
    }

    @Test fun `every chip string of every language reads its own meaning, by the rules and under the shipped sense`() {
        val bad = mutableListOf<String>()
        try {
            for (lang in HudhudRealPages.LANGUAGES) {
                val strings = HudhudRealPages.strings(HudhudRealPages.folderOf(lang))
                val pages = HudhudRealPages.forApp(lang)
                for ((key, want) in chips) {
                    val s = strings[key] ?: continue
                    for ((mode, model) in listOf("rules" to null, "shipped sense" to shipped)) {
                        HudhudSense.use(model)
                        // The rules' own reading ([Hudhud.byRules]); the whole reading under the shipped sense.
                        val got = unwrap(if (model == null) Hudhud.byRules(s, emptyList(), pages, lang, emptyList())
                            else Hudhud.understand(s, emptyList(), pages, lang, emptyList(), null, emptyList()))
                        if (!same(want, got)) bad += "$mode [$lang] $key \"$s\" -> $got (want $want)"
                    }
                }
            }
        } finally {
            HudhudSense.use(shipped)
        }
        assertTrue(bad.joinToString("\n", "chips that do not read their own meaning (${bad.size}):\n"), bad.isEmpty())
    }
}
