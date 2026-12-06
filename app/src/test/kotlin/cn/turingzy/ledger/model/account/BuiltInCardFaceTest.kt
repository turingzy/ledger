package cn.turingzy.ledger.model.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInCardFaceTest {
    @Test
    fun builtInFacesAreIdentifiedByTheirFixedIds() {
        val builtIns = BuiltInCardFace.entries.map { it.asTemplate() }

        assertEquals(listOf(-104L, -101L), builtIns.map { it.id })
        assertEquals(BuiltInCardFace.entries, builtIns.map(BuiltInCardFace::forTemplate))
        assertEquals(null, BuiltInCardFace.forTemplate(builtIns.first().copy(id = 1L)))
        assertEquals(null, BuiltInCardFace.forTemplate(builtIns.first().copy(isDeleted = true)))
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
    fun onlyUnassignedAccountsUseTheEditedDefaultAppearance() {
        val default = BuiltInCardFace.IridescentLight.asTemplate().copy(textColor = "#FF665544")
        val deepSea = BuiltInCardFace.PearlDark.asTemplate().copy(name = "我的珠光")
        val templates = listOf(default, deepSea)

        assertEquals(default, null.resolveBuiltInAppearance(templates))
        assertEquals(deepSea, deepSea.resolveBuiltInAppearance(templates))
        assertEquals(null, null.resolveBuiltInAppearance(listOf(default.copy(isDeleted = true))))
    }
}
