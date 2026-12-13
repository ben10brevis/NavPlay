package com.nuvio.app.features.profiles

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NavPlayDefaultAvatarsTest {
    @Test
    fun builtInAvatarsHaveUniqueIdsAndNames() {
        val ids = NavPlayDefaultAvatars.presets.map { it.id }.toSet()
        val names = NavPlayDefaultAvatars.presets.map { it.displayName }.toSet()
        assertEquals(20, NavPlayDefaultAvatars.presets.size)
        assertEquals(20, ids.size)
        assertEquals(20, names.size)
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
        assertTrue(catalog.size >= 20)
        assertEquals(NavPlayDefaultAvatars.catalog.map { it.id }, catalog.take(20).map { it.id })
    }
}
