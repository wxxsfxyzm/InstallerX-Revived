// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.installer

import kotlin.test.Test
import kotlin.test.assertEquals

class ApkVersionHashTest {
    @Test
    fun freshInstallAppendsOnlyEightCharacters() {
        val hashes = ApkVersionHashes(incoming = "ba7816bf8f01cfea", installed = null)
        assertEquals("1.2.4 (101) [ba7816bf]", hashes.incomingVersion("1.2.4 (101)"))
    }

    @Test
    fun reinstallWithIdenticalVersionsRetainsBothDigests() {
        val hashes = ApkVersionHashes(incoming = "ba7816bf", installed = "e3b0c442")
        val version = "1.2.4 (101)"
        assertEquals("1.2.4 (101) [e3b0c442]", hashes.installedVersion(version))
        assertEquals("1.2.4 (101) [ba7816bf]", hashes.incomingVersion(version))
        assertEquals("101 [e3b0c442]", hashes.installedVersion("101"))
        assertEquals("101 [ba7816bf]", hashes.incomingVersion("101"))
    }

    @Test
    fun eachSideFallsBackIndependently() {
        val missingInstalled = ApkVersionHashes(incoming = "ba7816bf", installed = null)
        assertEquals("100 []", missingInstalled.installedVersion("100"))
        assertEquals("101 [ba7816bf]", missingInstalled.incomingVersion("101"))
        val missingIncoming = ApkVersionHashes(incoming = null, installed = "e3b0c442")
        assertEquals("100 [e3b0c442]", missingIncoming.installedVersion("100"))
        assertEquals("101 []", missingIncoming.incomingVersion("101"))
    }
}
