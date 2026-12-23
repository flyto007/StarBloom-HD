package com.starbloom.hd.core

/**
 * Byte-level description of the resolution-only runtime patch used by the
 * optional rooted engine. The offsets and mutation scheme follow the public
 * PlanetPerf v2.3 resolution logic (MIT, ShuimoqingzhuAql) and were rewritten
 * here as an auditable pure-Kotlin blueprint with read-back expectations.
 *
 * Nothing in this file touches a process; it only computes bytes.
 */
object PatchFingerprint {
    // Original instruction words (little-endian values as read by od -tx4).
    const val OFFSET_GUARD_A = 0x15b3d40L
    const val OFFSET_GUARD_B = 0x15b3d94L
    const val OFFSET_GUARD_C = 0xda0874L
    const val ORIGINAL_A: UInt = 0x29400B01u
    const val ORIGINAL_B: UInt = 0xB9411261u
    const val ORIGINAL_C: UInt = 0x291D5696u

    // New branch instructions written only after every guard matches.
    const val PATCHED_A: UInt = 0x140D9908u
    const val PATCHED_B: UInt = 0x140D9903u
    const val PATCHED_C: UInt = 0x142DE683u

    // Injected geometry routines.
    const val OFFSET_CAVE_A = 0x191a160L
    const val OFFSET_CAVE_B = 0x191a1a0L
    const val OFFSET_CAVE_C = 0x191a280L

    val guards: Map<Long, UInt> = linkedMapOf(
        OFFSET_GUARD_A to ORIGINAL_A,
        OFFSET_GUARD_B to ORIGINAL_B,
        OFFSET_GUARD_C to ORIGINAL_C
    )

    /** Returns true only when all three guard words equal the verified originals. */
    fun matches(readWord: (Long) -> UInt?): Boolean = guards.all { (offset, expected) ->
        readWord(offset) == expected
    }

    fun guardHex(offset: Long): String =
        (guards[offset] ?: 0u).toString(16).padStart(8, '0')
}

data class MemoryWrite(
    val offset: Long,
    val bytes: ByteArray
) {
    val words: List<UInt>
        get() = bytes.asList().chunked(4).map { chunk ->
            var value = 0u
            for (i in chunk.indices) {
                value = value or ((chunk[i].toUInt() and 0xFFu) shl (8 * i))
            }
            value
        }
}

/** Immutable payload for one target resolution. */
class ResolutionPatch private constructor(
    val width: Int,
    val height: Int,
    /** Order matters: code caves first, branch instructions last. */
    val writes: List<MemoryWrite>,
    /** Address -> exact 32-bit word expected after the patch. */
    val readback: Map<Long, UInt>
) {
    companion object {
        fun build(width: Int, height: Int): ResolutionPatch? {
            if (width !in 1..65535 || height !in 1..65535) return null
            val w8 = movSize(width, 8)
            val h9 = movSize(height, 9)
            val w1 = movSize(width, 1)
            val h2 = movSize(height, 2)

            val strW8 = 0xB9011268u
            val strH9 = 0xB9011669u

            val caveA = listOf(w8, strW8, h9, strH9, w1, h2, 0x17F266F3u)
            val caveB = listOf(w8, strW8, h9, strH9, w1, h2, 0x17F266F9u)
            val caveC = listOf(w8, h9, 0x291D2688u, 0x17D2197Bu)

            val writeA = MemoryWrite(PatchFingerprint.OFFSET_CAVE_A, caveA.toLittleEndianBytes())
            val writeB = MemoryWrite(PatchFingerprint.OFFSET_CAVE_B, caveB.toLittleEndianBytes())
            val writeC = MemoryWrite(PatchFingerprint.OFFSET_CAVE_C, caveC.toLittleEndianBytes())
            val branchA = MemoryWrite(PatchFingerprint.OFFSET_GUARD_A, PatchFingerprint.PATCHED_A.toLittleEndianBytes())
            val branchB = MemoryWrite(PatchFingerprint.OFFSET_GUARD_B, PatchFingerprint.PATCHED_B.toLittleEndianBytes())
            val branchC = MemoryWrite(PatchFingerprint.OFFSET_GUARD_C, PatchFingerprint.PATCHED_C.toLittleEndianBytes())

            val readback = linkedMapOf<Long, UInt>()
            for (write in listOf(writeA, writeB, writeC, branchA, branchB, branchC)) {
                write.words.forEachIndexed { index, word ->
                    readback[write.offset + index * 4L] = word
                }
            }
            return ResolutionPatch(
                width = width,
                height = height,
                writes = listOf(writeA, writeB, writeC, branchA, branchB, branchC),
                readback = readback
            )
        }

        /** ARM64 MOVZ Wd, #imm16 encoding for the lower 16 bits of [value]. */
        fun movSize(value: Int, reg: Int): UInt {
            val v = value and 0xFFFF
            val b0 = ((v and 7) shl 5) or (reg and 0x1F)
            val b1 = (v ushr 3) and 0xFF
            val b2 = 0x80 or (v ushr 11)
            val b3 = 0x52
            return (b0.toUInt()) or
                (b1.toUInt() shl 8) or
                (b2.toUInt() shl 16) or
                (b3.toUInt() shl 24)
        }

        private fun List<UInt>.toLittleEndianBytes(): ByteArray {
            val out = ByteArray(size * 4)
            forEachIndexed { index, word ->
                out[index * 4] = (word and 0xFFu).toByte()
                out[index * 4 + 1] = ((word shr 8) and 0xFFu).toByte()
                out[index * 4 + 2] = ((word shr 16) and 0xFFu).toByte()
                out[index * 4 + 3] = ((word shr 24) and 0xFFu).toByte()
            }
            return out
        }

        private fun UInt.toLittleEndianBytes(): ByteArray = listOf(this).toLittleEndianBytes()
    }
}
