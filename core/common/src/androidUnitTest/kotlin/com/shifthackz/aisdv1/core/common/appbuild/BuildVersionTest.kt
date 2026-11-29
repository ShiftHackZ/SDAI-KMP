package com.shifthackz.aisdv1.core.common.appbuild

import org.junit.Assert
import org.junit.Test

class BuildVersionTest {

    @Test
    fun `Parse 1_0_0, expected success`() {
        val raw = "1.0.0"
        val version = BuildVersion(raw)
        Assert.assertEquals(true, raw == "$version")
    }

    @Test
    fun `Parse 1_0_0-alpha, expected success`() {
        val raw = "1.0.0-alpha"
        val version = BuildVersion(raw)
        Assert.assertEquals(true, raw == "$version")
    }

    @Test
    fun `Compare 1_0_0 and 1_0_0, expect equal`() {
        val version1 = BuildVersion(1, 0, 0)
        val version2 = BuildVersion(1, 0, 0)
        Assert.assertEquals(true, version1 == version2)
        Assert.assertEquals(0, version1.compareTo(version2))
    }

    @Test
    fun `Compare 1_0_0 and 1_0_1, expect 1_0_0 less than 1_0_1`() {
        val version1 = BuildVersion(1, 0, 0)
        val version2 = BuildVersion(1, 0, 1)
        Assert.assertEquals(true, version1 != version2)
        Assert.assertEquals(true, version1 < version2)
    }

    @Test
    fun `Compare 1_0_0 and 1_1_0, expect 1_0_0 less than 1_1_0`() {
        val version1 = BuildVersion(1, 0, 0)
        val version2 = BuildVersion(1, 1, 0)
        Assert.assertEquals(true, version1 != version2)
        Assert.assertEquals(true, version1 < version2)
    }

    @Test
    fun `Compare 1_0_0 and 2_0_0, expect 1_0_0 less than 2_0_0`() {
        val version1 = BuildVersion(1, 0, 0)
        val version2 = BuildVersion(2, 0, 0)
        Assert.assertEquals(true, version1 != version2)
        Assert.assertEquals(true, version1 < version2)
    }

    @Test
    fun `given app version metadata is absent or blank, the version is parsed, expected the same numeric default`() {
        // Given
        val inputs = listOf(null, "", "   ")

        // When
        val versions = inputs.map { BuildVersion(it) }

        // Then
        Assert.assertEquals(listOf("0.0.0", "0.0.0", "0.0.0"), versions.map(BuildVersion::toString))
        Assert.assertTrue(versions.all { it == BuildVersion() })
    }

    @Test
    fun `given version metadata has missing or invalid components, version strings are parsed, expected valid numeric parts and the channel retained`() {
        // Given
        val inputs = listOf("1", "2.3", "2.invalid.17-beta", "none.9.3")

        // When
        val versions = inputs.map { BuildVersion(it) }

        // Then
        Assert.assertEquals(
            listOf("1.0.0", "2.3.0", "2.0.17-beta", "0.9.3"),
            versions.map(BuildVersion::toString),
        )
    }

    @Test
    fun `given releases differ by major minor or patch, candidates are sorted newest first, expected numeric order regardless of rest of the version`() {
        // Given
        val versions = listOf("2.0.0", "1.9.8", "1.9.9", "1.10.0", "2.0.1")
            .map { BuildVersion(it) }

        // When
        val latestFirst = versions.sortedDescending()

        // Then
        Assert.assertEquals(
            listOf("2.0.1", "2.0.0", "1.10.0", "1.9.9", "1.9.8"),
            latestFirst.map(BuildVersion::toString),
        )
        Assert.assertTrue(BuildVersion("2.0.1") > BuildVersion("2.0.0"))
        Assert.assertTrue(BuildVersion("1.10.0") > BuildVersion("1.9.9"))
        Assert.assertTrue(BuildVersion("2.0.0") > BuildVersion("1.10.0"))
    }

    @Test
    fun `given equal numeric releases have separate distribution tags, version identity is compared, expected one key and unchanged display labels`() {
        // Given
        val stable = BuildVersion("1.3.0")
        val development = BuildVersion("1.3.0-dev")
        val other = BuildVersion("1.3.1-dev")

        // When
        val distinct = setOf(stable, development, other)

        // Then
        Assert.assertEquals(2, distinct.size)
        Assert.assertEquals(0, stable.compareTo(development))
        Assert.assertEquals(stable.hashCode(), development.hashCode())
        Assert.assertTrue(stable.equals(stable))
        Assert.assertFalse(stable.equals("1.3.0"))
        Assert.assertEquals("1.3.0-dev", development.toString())
    }
}
