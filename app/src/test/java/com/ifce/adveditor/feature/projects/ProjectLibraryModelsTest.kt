package com.ifce.adveditor.feature.projects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectLibraryModelsTest {

    @Test
    fun matchesVideoAndAdvByBaseNameIgnoringCase() {
        val advFiles = setOf("AULA-01.ADV", "outro-video.adv")

        assertTrue(hasSavedAdv("aula-01.mp4", advFiles))
    }

    @Test
    fun doesNotMatchDifferentBaseName() {
        val advFiles = setOf("aula-02.adv")

        assertFalse(hasSavedAdv("aula-01.mp4", advFiles))
    }

    @Test
    fun derivesDisplayNameWithoutChangingNamesWithoutExtension() {
        assertEquals("Aula introdutória", projectDisplayName("Aula introdutória.mp4"))
        assertEquals("Projeto", projectDisplayName("Projeto"))
    }
}
