package com.groupchaos.app.learning

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.groupchaos.app.privacy.BackupSettingsSnapshot
import com.groupchaos.app.privacy.BackupWatchWordRecord
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in integration test. It deletes the explicitly supplied disposable account. */
@RunWith(AndroidJUnit4::class)
class CloudBackupDeviceTest {
    @Test fun disposableAccountCanSaveRestoreAndDelete() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val email = args.getString("cloudTestEmail") ?: ""
        val password = args.getString("cloudTestPassword") ?: ""
        val expectedId = args.getString("cloudTestUserId") ?: ""
        assumeTrue(email.endsWith("@example.invalid") && password.isNotEmpty() && expectedId.isNotEmpty())
        val session = CloudBackupService.signIn(email, password)
        assertEquals(expectedId, session.userId)
        val words = listOf(BackupWatchWordRecord("synthetic", "synthetic", true, false, 0L))
        CloudBackupService.save(session, CloudBackupCodec.encode(BackupSettingsSnapshot("dark", true, false), words))
        val restored = requireNotNull(CloudBackupService.load(session))
        assertEquals("dark", restored.theme)
        assertEquals("synthetic", restored.words.single().word)
        CloudBackupService.deleteAccount(session)
    }
}
