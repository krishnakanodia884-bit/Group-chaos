package com.groupchaos.app.learning

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CommunitySubmissionTest {
    @Test fun payloadContainsOnlyExplicitWordsAndRequestId() {
        val id = UUID.fromString("ba52a917-203b-4686-8e5e-0509c8bed052")
        val body = CommunityKeywords.submissionBody(listOf("seminar", "viva"), id)
        assertEquals(setOf("p_request_id", "p_words"), body.keys().asSequence().toSet())
        assertEquals(id.toString(), body.getString("p_request_id"))
        assertEquals("seminar", body.getJSONArray("p_words").getString(0))
        assertFalse(body.toString().contains("message"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsLinksOrFullMessages() {
        CommunityKeywords.submissionBody(listOf("https://example.com"), UUID.randomUUID())
    }
}
