package cn.turingzy.ledger.model.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInCardFaceTest {
    @Test
    fun oldTemplatesDoNotChangeWhichBuiltInFacesAreAvailable() {
        val legacy = CardTemplate(
            id = 1L,
            name = "经典深蓝",
            coverUri = "res://drawable/card_classic_blue",
            isSystem = true,
        )
        val builtIns = BuiltInCardFace.entries.map { it.asTemplate() }
        val deleted = legacy.copy(isDeleted = true)

        assertEquals(listOf(-104L, -101L), builtIns.map { it.id })
        assertEquals(builtIns, (builtIns + legacy).selectableCardTemplates())
        assertEquals(builtIns, (builtIns + deleted).selectableCardTemplates())
        assertEquals(BuiltInCardFace.entries, builtIns.map(BuiltInCardFace::forTemplate))
        assertEquals(BuiltInCardFace.PearlDark, BuiltInCardFace.forTemplate(legacy))
    }

    @Test
    fun customisedLegacyTemplatesRemainSelectable() {
        val legacy = CardTemplate(
            id = 1L,
            name = "经典深蓝",
            coverUri = "res://drawable/card_classic_blue",
            isSystem = true,
        )
        val modifications = listOf(
            legacy.copy(name = "我的银行卡"),
            legacy.copy(coverUri = "file:///card.png"),
            legacy.copy(textColor = "#FF220044"),
        )

        assertTrue(BuiltInCardFace.PearlDark.isLegacyDefault(legacy))
        for (template in modifications) {
            assertFalse(BuiltInCardFace.PearlDark.isLegacyDefault(template))
            assertEquals(listOf(template), listOf(template).selectableCardTemplates())
        }
    }

    @Test
    fun savingAppearanceKeepsCardIdentityAndReplacementImage() {
        val face = BuiltInCardFace.PearlDark
        val default = face.asTemplate()
        val appearance = default.copy(
            name = "我的珠光",
            textColor = "#FF223344",
            coverUri = "file:///different.png",
            isSystem = false,
        )

        val saved = face.asTemplate(appearance)
        assertEquals(appearance.copy(isSystem = true), saved)
        assertTrue(face.asTemplate(appearance.copy(isDeleted = true)).isDeleted)
        assertEquals(face, BuiltInCardFace.forTemplate(saved))
        assertTrue(face.hasDefaultName(default))
        assertFalse(face.hasDefaultName(saved))
    }

    @Test
    fun unassignedAccountsAndPristineLegacyFacesUseTheEditedBuiltInAppearance() {
        val default = BuiltInCardFace.IridescentLight.asTemplate().copy(textColor = "#FF665544")
        val deepSea = BuiltInCardFace.PearlDark.asTemplate().copy(name = "我的珠光")
        val legacy = CardTemplate(
            id = 1L,
            name = "经典深蓝",
            coverUri = "res://drawable/card_classic_blue",
            isSystem = true,
        )
        val templates = listOf(default, deepSea)

        assertEquals(default, null.resolveBuiltInAppearance(templates))
        assertEquals(deepSea, legacy.resolveBuiltInAppearance(templates))
        val custom = legacy.copy(textColor = "#FF665544")
        assertEquals(custom, custom.resolveBuiltInAppearance(templates))
    }
}
