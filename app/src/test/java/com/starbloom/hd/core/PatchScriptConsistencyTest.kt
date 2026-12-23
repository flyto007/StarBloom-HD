package com.starbloom.hd.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards against drift between the pure-Kotlin blueprint and the shell daemon
 * that actually performs the writes on-device.
 */
class PatchScriptConsistencyTest {

    private fun scriptText(): String {
        val candidates = listOf(
            File("src/main/assets/patchd.sh"),
            File("app/src/main/assets/patchd.sh")
        )
        val file = candidates.firstOrNull { it.exists() }
        assertNotNull("patchd.sh asset must be present", file)
        return file!!.readText(Charsets.UTF_8)
    }

    @Test
    fun daemonContainsExactGuardWordsAndPatchedBranchWords() {
        val script = scriptText()
        for (token in listOf("29400b01", "b9411261", "291d5696")) {
            assertTrue("missing original guard $token", script.contains(token))
        }
        for (token in listOf("140d9908", "140d9903", "142de683")) {
            assertTrue("missing patched branch verification $token", script.contains(token))
        }
    }

    @Test
    fun daemonContainsEveryBlueprintOffset() {
        val script = scriptText()
        for (offset in listOf(
            "0x15b3d40", "0x15b3d94", "0xda0874", "0x191a160", "0x191a1a0", "0x191a280"
        )) {
            assertTrue("missing offset $offset", script.contains(offset))
        }
    }

    @Test
    fun daemonWritesCavesFirstThenBranchesAndReadsBack() {
        val script = scriptText()
        // Simpler robust ordering by unique payload marker positions in the write block.
        val caveWrite = script.indexOf("wrN \"\$PP\" \"\$CA\" \"\$CA_PAYLOAD\"")
        val caveBWrite = script.indexOf("wrN \"\$PP\" \"\$CB\" \"\$CB_PAYLOAD\"")
        val caveCWrite = script.indexOf("wrN \"\$PP\" \"\$CC\" \"\$CC_PAYLOAD\"")
        val branchAWrite = script.indexOf("wrN \"\$PP\" \"\$SA\" '\\x08\\x99\\x0d\\x14'")
        val branchBWrite = script.indexOf("wrN \"\$PP\" \"\$SB\" '\\x03\\x99\\x0d\\x14'")
        val branchCWrite = script.indexOf("wrN \"\$PP\" \"\$SC\" '\\x83\\xe6\\x2d\\x14'")
        assertTrue("cave A write missing", caveWrite >= 0)
        assertTrue("cave B write missing", caveBWrite > caveWrite)
        assertTrue("cave C write missing", caveCWrite > caveBWrite)
        assertTrue("branch A must come after caves", branchAWrite > caveCWrite)
        assertTrue("branch B missing", branchBWrite > branchAWrite)
        assertTrue("branch C missing", branchCWrite > branchBWrite)
        val readback = script.indexOf("mem_hex \"\$PP\" \"\$CA\" 28")
        assertTrue("readback must happen after branches", readback > branchCWrite)
        assertTrue(script.contains("mem_hex \"\$PP\" \"\$CB\" 28"))
        assertTrue(script.contains("mem_hex \"\$PP\" \"\$CC\" 16"))
    }

    @Test
    fun daemonIsResolutionOnlyAndDoesNotContainFrameRatePatchLogic() {
        val script = scriptText()
        assertFalse("must not reference FPS data offset", script.contains("19a2fd0"))
        assertFalse("must not contain fps.conf writes", script.contains("fps.conf"))
        assertFalse("must not contain patch_fps routine", script.contains("patch_fps"))
        assertFalse("must not contain FPS target values", script.contains("144|165|185"))
        assertTrue(script.contains("fingerprint_mismatch"))
        assertTrue(script.contains("applied_already"))
    }

    @Test
    fun daemonValidatesConfigBeforeWriting() {
        val script = scriptText()
        assertTrue(script.contains("read_config"))
        assertTrue(script.contains("[ \"\$RW\" -ge 480 ]"))
        assertTrue(script.contains("[ \"\$RH\" -le 7680 ]"))
        assertTrue(script.contains("[ \$((RW % 2)) -eq 0 ]"))
        assertFalse(script.contains("eval "))
    }
}
