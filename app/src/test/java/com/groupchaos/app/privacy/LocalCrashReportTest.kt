package com.groupchaos.app.privacy

import android.content.Context
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LocalCrashReportTest {
    @Test
    fun reportExcludesExceptionContentAndCanBeDeleted() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        var delegated = false
        try {
            LocalCrashReport.clear(context)
            Thread.setDefaultUncaughtExceptionHandler { _, _ -> delegated = true }
            LocalCrashReport.install(context, "test-version")
            Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(
                Thread.currentThread(),
                IllegalStateException("private group and message")
            )
            val report = LocalCrashReport.read(context)
            assertNotNull(report)
            assertTrue(report!!.contains("test-version"))
            assertFalse(report.contains("private group and message"))
            assertTrue(delegated)
            LocalCrashReport.clear(context)
            assertNull(LocalCrashReport.read(context))
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(originalHandler)
            LocalCrashReport.clear(context)
        }
    }
}
