package com.nuvio.app.features.profiles

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NavPlayDefaultAvatarsTest {
    @Test
    fun builtInAvatarsHaveUniqueIdsAndNames() {
        val ids = NavPlayDefaultAvatars.presets.map { it.id }.toSet()
        val names = NavPlayDefaultAvatars.presets.map { it.displayName }.toSet()
        assertEquals(12, NavPlayDefaultAvatars.presets.size)
        assertEquals(12, ids.size)
        assertEquals(12, names.size)
    }

    @Test
    fun profileIndicesOneToSixReceiveUniqueDefaultAvatars() {
        val assigned = (1..6).map { NavPlayDefaultAvatars.defaultPresetForProfileIndex(it).id }.toSet()
        assertEquals(6, assigned.size)
    }

    @Test
    fun availableCatalogIncludesBuiltInAvatarsWhenRemoteCatalogIsEmpty() {
        val catalog = availableAvatarCatalog(
            standardCatalog = emptyList(),
            memberCatalog = emptyList(),
            hasMemberAccess = false,
        )
        assertTrue(catalog.size >= 12)
        assertEquals(NavPlayDefaultAvatars.catalog.map { it.id }, catalog.take(12).map { it.id })
    }
}
