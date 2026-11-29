package me.watchy.tv

import android.content.pm.PackageInstaller
import me.watchy.tv.Updater.Step
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

class UpdaterTest {
    @Test fun newerComparesVersions() {
        assertTrue(Updater.newer("v2.2.1", "2.2.0"))
        assertTrue(Updater.newer("2.10.0", "2.9.9"))
        assertFalse(Updater.newer("v2.2.0", "2.2.0"))
        assertFalse(Updater.newer("2.1.9", "2.2.0"))
    }

    @Test fun permissionGrantedInSettingsResumesTheChosenUpdate() {
        // Back from Settings with the permission on: install straight away, no second Update.
        assertEquals(Step.INSTALL_PENDING, Updater.nextStep(hasFailure = false, installing = false, hasPending = true, canInstall = true))
        // Still off: ask again instead of dropping the update silently.
        assertEquals(Step.ASK_PERMISSION_AGAIN, Updater.nextStep(hasFailure = false, installing = false, hasPending = true, canInstall = false))
    }

    @Test fun anInstallInProgressIsNeverInterrupted() {
        assertEquals(Step.WAIT, Updater.nextStep(hasFailure = true, installing = true, hasPending = true, canInstall = true))
    }

    @Test fun aHeldInstallerPromptOpensOnReturn() {
        // The prompt arrived while Watchy was in the background: open it as soon as we're back.
        assertEquals(Step.SHOW_CONFIRM, Updater.nextStep(hasFailure = false, installing = true, hasPending = false, canInstall = true, hasConfirm = true))
    }

    @Test fun aFailureWhileAwayIsShownOnReturn() {
        assertEquals(Step.SHOW_FAILURE, Updater.nextStep(hasFailure = true, installing = false, hasPending = false, canInstall = true))
        assertEquals(Step.CHECK, Updater.nextStep(hasFailure = false, installing = false, hasPending = false, canInstall = true))
    }

    @Test fun copyReportsEachPercentOnceAndCopiesEverything() {
        val data = ByteArray(300_000) { (it % 251).toByte() }
        val out = ByteArrayOutputStream()
        val seen = mutableListOf<Int>()
        val n = Updater.copyWithProgress(ByteArrayInputStream(data), out, data.size.toLong()) { seen += it }
        assertEquals(data.size.toLong(), n)
        assertArrayEquals(data, out.toByteArray())
        assertEquals(100, seen.last())
        assertEquals(seen, seen.distinct())
        assertEquals(seen, seen.sorted())
    }

    @Test fun copyWithUnknownLengthReportsNothing() {
        val seen = mutableListOf<Int>()
        Updater.copyWithProgress(ByteArrayInputStream(ByteArray(10)), ByteArrayOutputStream(), -1) { seen += it }
        assertTrue(seen.isEmpty())
    }

    @Test fun downloadErrorsExplainWhatHappened() {
        assertTrue(Updater.downloadErrorText(Updater.HttpError(404)).contains("HTTP 404"))
        assertTrue(Updater.downloadErrorText(IOException("reset")).contains("internet"))
    }

    @Test fun installerFailuresGetTheirOwnText() {
        val generic = Updater.failureText(PackageInstaller.STATUS_FAILURE)
        assertNotEquals(generic, Updater.failureText(PackageInstaller.STATUS_FAILURE_STORAGE))
        assertNotEquals(generic, Updater.failureText(PackageInstaller.STATUS_FAILURE_CONFLICT))
        assertNotEquals(generic, Updater.failureText(PackageInstaller.STATUS_FAILURE_BLOCKED))
    }
}
