package com.starbloom.hd.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchBlueprintTest {

    @Test
    fun guardOffsetsAndWordsMatchVerifiedUnityLibunityBuild() {
        // Verified against the public 1.0.0 (2020) arm64 libunity.so (SHA-256 74c9c663...2864a).
        assertEquals(0x15b3d40L, PatchFingerprint.OFFSET_GUARD_A)
        assertEquals(0x15b3d94L, PatchFingerprint.OFFSET_GUARD_B)
        assertEquals(0xda0874L, PatchFingerprint.OFFSET_GUARD_C)
        assertEquals(0x29400b01u, PatchFingerprint.ORIGINAL_A)
        assertEquals(0xb9411261u, PatchFingerprint.ORIGINAL_B)
        assertEquals(0x291d5696u, PatchFingerprint.ORIGINAL_C)
        assertEquals("29400b01", PatchFingerprint.guardHex(PatchFingerprint.OFFSET_GUARD_A))
        assertEquals("b9411261", PatchFingerprint.guardHex(PatchFingerprint.OFFSET_GUARD_B))
        assertEquals("291d5696", PatchFingerprint.guardHex(PatchFingerprint.OFFSET_GUARD_C))
        // od -tx4 output expected by the watcher script.
        assertEquals("b9411261", "%08x".format(PatchFingerprint.ORIGINAL_B.toLong()))
    }

    @Test
    fun fingerprintRequiresEveryGuardToMatch() {
        val words = PatchFingerprint.guards.toMutableMap()
        assertTrue(PatchFingerprint.matches { words[it] })
        words[PatchFingerprint.OFFSET_GUARD_B] = words.getValue(PatchFingerprint.OFFSET_GUARD_B) xor 1u
        assertFalse(PatchFingerprint.matches { words[it] })
        assertFalse(PatchFingerprint.matches { null })
    }

    @Test
    fun movSizeMatchesArm64MovzEncoding() {
        // Encoding produced by `mov_size 2560 8`, `mov_size 1600 9`, etc. in the original watcher.
        assertEquals(0x52814008u, ResolutionPatch.movSize(2560, 8))
        assertEquals(0x5280C809u, ResolutionPatch.movSize(1600, 9))
        assertEquals(0x52814001u, ResolutionPatch.movSize(2560, 1))
        assertEquals(0x5280C802u, ResolutionPatch.movSize(1600, 2))
        // Top byte is always MOVZ Wd opcode, bit pattern 0x52; low 5 bits hold the register.
        for (value in listOf(480, 960, 1080, 1200, 1600, 2000, 2160, 2560, 3200, 4096)) {
            for (reg in listOf(1, 2, 8, 9)) {
                val word = ResolutionPatch.movSize(value, reg)
                assertEquals(0x52u, word shr 24)
                assertEquals((reg and 0x1F).toUInt(), word and 0x1Fu)
            }
        }
    }

    @Test
    fun tabletPatchWritesThreeCavesThenThreeBranches() {
        val patch = ResolutionPatch.build(2560, 1600)
        assertNotNull(patch)
        patch!!
        assertEquals(listOf(0x191a160L, 0x191a1a0L, 0x191a280L, 0x15b3d40L, 0x15b3d94L, 0xda0874L), patch.writes.map { it.offset })
        assertEquals(listOf(28, 28, 16, 4, 4, 4), patch.writes.map { it.bytes.size })
        assertEquals(84, patch.writes.sumOf { it.bytes.size })
        assertEquals(84, patch.readback.size * 4)
        assertEquals(21, patch.readback.size)

        val w8 = 0x52814008u
        val h9 = 0x5280C809u
        val w1 = 0x52814001u
        val h2 = 0x5280C802u
        assertEquals(
            listOf(w8, 0xB9011268u, h9, 0xB9011669u, w1, h2, 0x17F266F3u),
            patch.writes[0].words
        )
        assertEquals(
            listOf(w8, 0xB9011268u, h9, 0xB9011669u, w1, h2, 0x17F266F9u),
            patch.writes[1].words
        )
        assertEquals(
            listOf(w8, h9, 0x291D2688u, 0x17D2197Bu),
            patch.writes[2].words
        )
        assertEquals(PatchFingerprint.PATCHED_A, patch.writes[3].words.single())
        assertEquals(PatchFingerprint.PATCHED_B, patch.writes[4].words.single())
        assertEquals(PatchFingerprint.PATCHED_C, patch.writes[5].words.single())
    }

    @Test
    fun branchByteLiteralsMatchOriginalWatcherExactly() {
        val patch = ResolutionPatch.build(2608, 1200)!!
        assertArrayEquals(byteArrayOf(0x08, 0x99.toByte(), 0x0d, 0x14), patch.writes[3].bytes)
        assertArrayEquals(byteArrayOf(0x03, 0x99.toByte(), 0x0d, 0x14), patch.writes[4].bytes)
        assertArrayEquals(byteArrayOf(0x83.toByte(), 0xe6.toByte(), 0x2d, 0x14), patch.writes[5].bytes)
        // The tail store instruction and the STR/MOV encodings are unchanged from PlanetPerf v2.3.
        assertArrayEquals(
            byteArrayOf(0x68, 0x12, 0x01, 0xb9.toByte()),
            patch.writes[0].bytes.copyOfRange(4, 8)
        )
        assertArrayEquals(
            byteArrayOf(0xf3.toByte(), 0x66, 0xf2.toByte(), 0x17),
            patch.writes[0].bytes.copyOfRange(24, 28)
        )
        assertArrayEquals(
            byteArrayOf(0x88.toByte(), 0x26, 0x1d, 0x29),
            patch.writes[2].bytes.copyOfRange(8, 12)
        )
    }

    @Test
    fun readbackMapMatchesEveryWrittenWord() {
        val patch = ResolutionPatch.build(1920, 1200)!!
        for (write in patch.writes) {
            write.words.forEachIndexed { index, word ->
                val address = write.offset + index * 4L
                assertEquals("readback at $address", word, patch.readback[address])
            }
        }
        // Different targets produce different geometry but identical branch words.
        val other = ResolutionPatch.build(3200, 2000)!!
        assertEquals(PatchFingerprint.PATCHED_A, other.readback[PatchFingerprint.OFFSET_GUARD_A])
        assertEquals(PatchFingerprint.PATCHED_B, other.readback[PatchFingerprint.OFFSET_GUARD_B])
        assertEquals(PatchFingerprint.PATCHED_C, other.readback[PatchFingerprint.OFFSET_GUARD_C])
        assertFalse(patch.readback[PatchFingerprint.OFFSET_CAVE_A] == other.readback[PatchFingerprint.OFFSET_CAVE_A])
    }

    @Test
    fun invalidDimensionsAreRejected() {
        assertNull(ResolutionPatch.build(0, 1600))
        assertNull(ResolutionPatch.build(2560, 0))
        assertNull(ResolutionPatch.build(-1, 1600))
        assertNull(ResolutionPatch.build(65536, 1600))
        assertNull(ResolutionPatch.build(2560, 65536))
        assertNotNull(ResolutionPatch.build(1, 1))
        assertNotNull(ResolutionPatch.build(65535, 65535))
    }
}
