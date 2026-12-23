package com.starbloom.hd.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchStatusParserTest {

    @Test
    fun disabledProbeWithNoGameProcess() {
        val raw = """
            ALIVE=0
            CONFIG=0
            LIVE_GAME_PID=
            LIVE_GAME_PKG=
        """.trimIndent()
        val status = PatchStatusParser.parse(raw)
        assertFalse(status.alive)
        assertFalse(status.configPresent)
        assertFalse(status.enabled)
        assertFalse(status.gameRunning)
        assertNull(status.pid)
        assertNull(status.gamePackage)
        assertEquals(PatchRunState.DISABLED, status.state)
    }

    @Test
    fun enabledDaemonWaitingForGame() {
        val raw = """
            ALIVE=1
            CONFIG=1
            TARGET_W=2560
            TARGET_H=1600
            LIVE_GAME_PID=
            LIVE_GAME_PKG=
            DAEMON=1
            ENABLED=1
            TARGET_W=2560
            TARGET_H=1600
            GAME_RUNNING=0
            PID=
            GAME_PKG=
            UBASE=
            PATCH=waiting_for_game
            DETAIL=game_not_running
            UPDATED=1797932983
        """.trimIndent()
        val status = PatchStatusParser.parse(raw)
        assertTrue(status.alive)
        assertTrue(status.configPresent)
        assertTrue(status.matchedTarget)
        assertEquals(2560, status.targetWidth)
        assertEquals(1600, status.targetHeight)
        assertFalse(status.gameRunning)
        assertNull(status.pid)
        assertEquals(PatchRunState.WAITING_GAME, status.state)
        assertEquals("game_not_running", status.detail)
        assertEquals(1797932983L, status.updatedEpochSeconds)
    }

    @Test
    fun livePidProbeOverridesStatusFileAndReportsApplied() {
        val raw = """
            ALIVE=1
            CONFIG=1
            TARGET_W=3200
            TARGET_H=2000
            LIVE_GAME_PID=4321
            LIVE_GAME_PKG=com.miHoYo.Planet
            DAEMON=1
            ENABLED=1
            TARGET_W=3200
            TARGET_H=2000
            GAME_RUNNING=1
            PID=4321
            GAME_PKG=com.miHoYo.Planet
            UBASE=0x7a12000000
            PATCH=applied
            DETAIL=caves_and_branches_verified
            UPDATED=1797933000
        """.trimIndent()
        val status = PatchStatusParser.parse(raw)
        assertTrue(status.alive)
        assertEquals(3200, status.targetWidth)
        assertEquals(2000, status.targetHeight)
        assertTrue(status.gameRunning)
        assertEquals(4321, status.pid)
        assertEquals("com.miHoYo.Planet", status.gamePackage)
        assertEquals("0x7a12000000", status.libunityBase)
        assertEquals(PatchRunState.APPLIED, status.state)
        assertEquals("caves_and_branches_verified", status.detail)
        assertTrue(status.enabled)
    }

    @Test
    fun staleStatusFileCannotMakeStoppedDaemonLookAlive() {
        // Probe says ALIVE=0, while the old daemon status underneath still says DAEMON=1/applied.
        val raw = """
            ALIVE=0
            CONFIG=1
            TARGET_W=2560
            TARGET_H=1600
            LIVE_GAME_PID=
            LIVE_GAME_PKG=
            DAEMON=1
            ENABLED=1
            TARGET_W=2560
            TARGET_H=1600
            GAME_RUNNING=1
            PID=1111
            GAME_PKG=com.miHoYo.Planet
            UBASE=0x7a12000000
            PATCH=applied
            DETAIL=caves_and_branches_verified
            UPDATED=1797933000
        """.trimIndent()
        val status = PatchStatusParser.parse(raw)
        assertFalse(status.alive)
        assertTrue(status.configPresent)
        assertFalse("live probe is authoritative over stale status", status.gameRunning)
        assertNull(status.pid)
    }

    @Test
    fun freshAliveDaemonPidIsUsedWhenLiveProbeCannotSeeOtherApps() {
        // Some restricted root helpers can read the daemon's status but their pidof
        // cannot inspect another app. A fresh daemon status with ALIVE=1 is trusted.
        val raw = """
            ALIVE=1
            CONFIG=1
            TARGET_W=2560
            TARGET_H=1600
            LIVE_GAME_PID=
            LIVE_GAME_PKG=
            DAEMON=1
            ENABLED=1
            TARGET_W=2560
            TARGET_H=1600
            GAME_RUNNING=1
            PID=9176
            GAME_PKG=com.miHoYo.Planet
            UBASE=7100000000
            PATCH=applied_already
            DETAIL=pid_already_patched
            UPDATED=1797948012
        """.trimIndent()
        val status = PatchStatusParser.parse(raw)
        assertTrue(status.alive)
        assertTrue(status.gameRunning)
        assertEquals(9176, status.pid)
        assertEquals("com.miHoYo.Planet", status.gamePackage)
        assertEquals("7100000000", status.libunityBase)
        assertEquals(PatchRunState.ALREADY, status.state)
    }

    @Test
    fun fingerprintMismatchIsReportedAsAmberState() {
        val raw = """
            ALIVE=1
            CONFIG=1
            TARGET_W=2560
            TARGET_H=1600
            LIVE_GAME_PID=987
            LIVE_GAME_PKG=com.miHoYo.Planet
            PATCH=fingerprint_mismatch
            DETAIL=guard_word_mismatch
            PID=987
            GAME_PKG=com.miHoYo.Planet
            UBASE=0x55aa000000
        """.trimIndent()
        val status = PatchStatusParser.parse(raw)
        assertEquals(PatchRunState.MISMATCH, status.state)
        assertEquals("已拦截 · 游戏版本不匹配", status.state.label)
        assertEquals("guard_word_mismatch", status.detail)
        assertTrue(status.gameRunning)
        assertEquals(987, status.pid)
    }

    @Test
    fun parserIgnoresNoiseAndRoundTripsFormattedStatus() {
        val original = PatchStatus(
            alive = true,
            configPresent = true,
            targetWidth = 2880,
            targetHeight = 1800,
            gameRunning = true,
            pid = 2222,
            gamePackage = "com.HoYoverse.Planet",
            libunityBase = "0x7123400000",
            state = PatchRunState.ALREADY,
            detail = "pid_already_patched",
            updatedEpochSeconds = 42
        )
        val noisy = "noise without equals\nBAD KEY=1\n\n" + PatchStatusParser.format(original) + "\nlog line"
        assertEquals(original, PatchStatusParser.parse(noisy))
    }

    @Test
    fun unknownWireStateFallsBackSafely() {
        val status = PatchStatusParser.parse("CONFIG=1\nPATCH=some_future_state\n")
        assertEquals(PatchRunState.UNKNOWN, status.state)
        assertEquals(PatchRunState.UNKNOWN, PatchRunState.fromWire("nonsense"))
        assertEquals(PatchRunState.WRITE_FAILED, PatchRunState.fromWire("write_failed"))
    }
}
