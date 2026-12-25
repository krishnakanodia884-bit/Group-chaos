package com.groupchaos.app.calendar

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import com.groupchaos.app.cards.CardConfidence
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.db.ScheduleCardEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CardCalendarLogicTest {

    private val istZone: ZoneId = ZoneId.of("Asia/Kolkata")

    @Test
    fun evaluateEligibilityDisablesUnconfirmedMissingInvalidCancelledDismissedAndMergedCards() {
        val missingDate = baseCard(eventDate = null)
        assertFalse(CardCalendarLogic.evaluateEligibility(missingDate).canAddToCalendar)
        assertEquals("Confirm date & time first", CardCalendarLogic.evaluateEligibility(missingDate).disabledReason)

        val invalidDate = baseCard(eventDate = "tomorrow")
        assertFalse(CardCalendarLogic.evaluateEligibility(invalidDate).canAddToCalendar)
        assertEquals("Confirm date & time first", CardCalendarLogic.evaluateEligibility(invalidDate).disabledReason)

        val badCalendarDate = baseCard(eventDate = "2026-02-30")
        assertFalse(CardCalendarLogic.evaluateEligibility(badCalendarDate).canAddToCalendar)

        val missingTime = baseCard(eventTime = null)
        assertFalse(CardCalendarLogic.evaluateEligibility(missingTime).canAddToCalendar)
        assertEquals("Confirm date & time first", CardCalendarLogic.evaluateEligibility(missingTime).disabledReason)

        val unparseableTime = baseCard(eventTime = "2 baje")
        assertFalse(CardCalendarLogic.evaluateEligibility(unparseableTime).canAddToCalendar)
        assertEquals("Confirm date & time first", CardCalendarLogic.evaluateEligibility(unparseableTime).disabledReason)

        val outOfRangeTime = baseCard(eventTime = "25:15")
        assertFalse(CardCalendarLogic.evaluateEligibility(outOfRangeTime).canAddToCalendar)
        assertFalse(CardCalendarLogic.evaluateEligibility(baseCard(eventTime = "24:00")).canAddToCalendar)
        assertTrue(CardCalendarLogic.evaluateEligibility(baseCard(eventTime = "9:30")).canAddToCalendar)

        val unconfirmedStatus = baseCard(status = CardStatus.UNCONFIRMED.name)
        assertFalse(CardCalendarLogic.evaluateEligibility(unconfirmedStatus).canAddToCalendar)
        assertEquals("Confirm date & time first", CardCalendarLogic.evaluateEligibility(unconfirmedStatus).disabledReason)

        val needsReview = baseCard(status = CardStatus.NEEDS_REVIEW.name)
        assertFalse(CardCalendarLogic.evaluateEligibility(needsReview).canAddToCalendar)
        assertEquals("Confirm card first", CardCalendarLogic.evaluateEligibility(needsReview).disabledReason)

        val cancelled = baseCard(status = CardStatus.CANCELLED.name)
        assertFalse(CardCalendarLogic.evaluateEligibility(cancelled).canAddToCalendar)
        assertEquals("Cancelled", CardCalendarLogic.evaluateEligibility(cancelled).disabledReason)

        val dismissed = baseCard(status = CardStatus.DISMISSED.name)
        assertFalse(CardCalendarLogic.evaluateEligibility(dismissed).canAddToCalendar)
        assertEquals("Dismissed", CardCalendarLogic.evaluateEligibility(dismissed).disabledReason)

        val merged = baseCard(mergedIntoCardId = 99L)
        assertFalse(CardCalendarLogic.evaluateEligibility(merged).canAddToCalendar)
        assertNotNull(CardCalendarLogic.evaluateEligibility(merged).disabledReason)
    }

    @Test
    fun buildEventPayloadComputesDurationTitlePrefixLocationAndDescription() {
        val scheduleCard = baseCard(
            type = CardType.SCHEDULE.name,
            title = "Quiz 2",
            subject = "DBMS",
            eventDate = "2026-03-15",
            eventTime = "14:15",
            venue = "  LT-2  "
        )
        val eligibility = CardCalendarLogic.evaluateEligibility(scheduleCard)
        assertTrue(eligibility.canAddToCalendar)
        assertNull(eligibility.disabledReason)

        val schedulePayload = CardCalendarLogic.buildEventPayload(scheduleCard, istZone)
        assertNotNull(schedulePayload)
        val expectedStart = ZonedDateTime.of(LocalDate.of(2026, 3, 15), LocalTime.of(14, 15), istZone)
            .toInstant()
            .toEpochMilli()
        assertEquals(expectedStart, schedulePayload!!.beginMillis)
        assertEquals(expectedStart + 60L * 60_000L, schedulePayload.endMillis)
        assertEquals("[DBMS] Quiz 2", schedulePayload.title)
        assertEquals("LT-2", schedulePayload.location)
        assertTrue(schedulePayload.description.contains("CS301 DBMS"))
        assertTrue(schedulePayload.description.contains("DBMS"))
        assertTrue(schedulePayload.description.contains("Prof Nair"))
        assertTrue(schedulePayload.description.contains("Quiz 2 in LT-2 at 2:15 PM"))

        val deadlineCard = baseCard(
            type = CardType.DEADLINE.name,
            title = "[DBMS] Assignment 3",
            subject = "DBMS",
            eventDate = "2026-03-16",
            eventTime = "23:59",
            venue = "   "
        )
        val deadlinePayload = CardCalendarLogic.buildEventPayload(deadlineCard, istZone)
        assertNotNull(deadlinePayload)
        val deadlineStart = ZonedDateTime.of(LocalDate.of(2026, 3, 16), LocalTime.of(23, 59), istZone)
            .toInstant()
            .toEpochMilli()
        assertEquals(deadlineStart, deadlinePayload!!.beginMillis)
        assertEquals(deadlineStart + 30L * 60_000L, deadlinePayload.endMillis)
        assertEquals("[DBMS] Assignment 3", deadlinePayload.title)
        assertNull(deadlinePayload.location)

        val alreadyWordPrefixed = baseCard(title = "DBMS Lab", subject = "DBMS")
        assertEquals("DBMS Lab", CardCalendarLogic.buildEventPayload(alreadyWordPrefixed, istZone)!!.title)

        val unprefixedNoSubject = baseCard(title = "Project Demo", subject = "")
        val noSubjectPayload = CardCalendarLogic.buildEventPayload(unprefixedNoSubject, istZone)!!
        assertEquals("Project Demo", noSubjectPayload.title)
        assertFalse(noSubjectPayload.description.contains("Subject:"))

        assertNull(CardCalendarLogic.buildEventPayload(baseCard(eventTime = null), istZone))
    }

    @Test
    fun buildInsertIntentAndOpenInsertEventPopulateCalendarContractExtrasAndFlags() {
        val card = baseCard(
            type = CardType.SCHEDULE.name,
            title = "Quiz 2",
            subject = "DBMS",
            eventDate = "2026-03-15",
            eventTime = "14:15",
            venue = "LT-2"
        )
        val intent = CalendarIntentLauncher.buildInsertIntent(card, istZone)
        assertNotNull(intent)
        assertEquals(Intent.ACTION_INSERT, intent!!.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, intent.data)

        val expectedBegin = ZonedDateTime.of(LocalDate.of(2026, 3, 15), LocalTime.of(14, 15), istZone)
            .toInstant()
            .toEpochMilli()
        assertEquals(expectedBegin, intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, -1L))
        assertEquals(expectedBegin + 60L * 60_000L, intent.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, -1L))
        assertEquals("[DBMS] Quiz 2", intent.getStringExtra(CalendarContract.Events.TITLE))
        assertEquals("LT-2", intent.getStringExtra(CalendarContract.Events.EVENT_LOCATION))
        val description = intent.getStringExtra(CalendarContract.Events.DESCRIPTION)
        assertNotNull(description)
        assertTrue(description!!.contains("Prof Nair"))

        val cardNoVenue = baseCard(venue = null)
        val intentNoVenue = CalendarIntentLauncher.buildInsertIntent(cardNoVenue, istZone)!!
        assertFalse(intentNoVenue.hasExtra(CalendarContract.Events.EVENT_LOCATION))

        assertNull(CalendarIntentLauncher.buildInsertIntent(baseCard(status = CardStatus.UNCONFIRMED.name), istZone))

        // Non-Activity context adds FLAG_ACTIVITY_NEW_TASK
        val app = ApplicationProvider.getApplicationContext<Application>()
        val appResult = CalendarIntentLauncher.openInsertEvent(app, card, istZone)
        assertEquals(CalendarLaunchResult.Launched, appResult)
        val appStartedIntent = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(appStartedIntent)
        assertEquals(Intent.ACTION_INSERT, appStartedIntent.action)
        assertTrue((appStartedIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)

        // Activity context launches directly without FLAG_ACTIVITY_NEW_TASK
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val activityResult = CalendarIntentLauncher.openInsertEvent(activity, card, istZone)
        assertEquals(CalendarLaunchResult.Launched, activityResult)
        val activityStartedIntent = Shadows.shadowOf(activity).nextStartedActivity
        assertNotNull(activityStartedIntent)
        assertTrue((activityStartedIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) == 0)

        // Invalid date/time returns InvalidDateTime without calling startActivity
        val invalidResult = CalendarIntentLauncher.openInsertEvent(app, baseCard(eventDate = null), istZone)
        assertEquals(CalendarLaunchResult.InvalidDateTime, invalidResult)
        assertNull(Shadows.shadowOf(app).nextStartedActivity)

        // Missing calendar app or security rejection returns NoCalendarApp safely
        val noCalendarContext = object : ContextWrapper(app) {
            override fun startActivity(intent: Intent?) {
                throw ActivityNotFoundException("No calendar")
            }
        }
        assertEquals(
            CalendarLaunchResult.NoCalendarApp,
            CalendarIntentLauncher.openInsertEvent(noCalendarContext, card, istZone)
        )

        val securityDeniedContext = object : ContextWrapper(app) {
            override fun startActivity(intent: Intent?) {
                throw SecurityException("Blocked")
            }
        }
        assertEquals(
            CalendarLaunchResult.NoCalendarApp,
            CalendarIntentLauncher.openInsertEvent(securityDeniedContext, card, istZone)
        )
    }

    @Test
    fun evaluateStalenessDetectsChangesAndClearsWhenUnchangedOrReverted() {
        val today = LocalDate.of(2026, 3, 14)

        val neverAdded = baseCard(calendarAddedAt = null)
        val neverAddedState = CardCalendarLogic.evaluateStaleness(neverAdded, today)
        assertFalse(neverAddedState.isOutdated)
        assertTrue(neverAddedState.changedLabels.isEmpty())
        assertFalse(neverAddedState.wasCancelled)
        assertNull(neverAddedState.summaryText)

        val addedSnapshotCard = baseCard(
            title = "Quiz 2",
            eventDate = "2026-03-14",
            eventTime = "10:00",
            venue = "LT-1",
            status = CardStatus.CONFIRMED.name,
            calendarAddedAt = 1_700_000_100_000L,
            calendarSnapshotTitle = "Quiz 2",
            calendarSnapshotDate = "2026-03-14",
            calendarSnapshotTime = "10:00",
            calendarSnapshotVenue = "LT-1",
            calendarSnapshotStatus = CardStatus.CONFIRMED.name
        )
        val matchingState = CardCalendarLogic.evaluateStaleness(addedSnapshotCard, today)
        assertFalse(matchingState.isOutdated)
        assertTrue(matchingState.changedLabels.isEmpty())
        assertFalse(matchingState.wasCancelled)
        assertNull(matchingState.summaryText)

        // Blank vs null venue normalization should not produce false positives
        val nullVsBlankVenue = addedSnapshotCard.copy(
            venue = "   ",
            calendarSnapshotVenue = null
        )
        assertFalse(CardCalendarLogic.evaluateStaleness(nullVsBlankVenue, today).isOutdated)

        // Date, time, venue, and title changes
        val updatedCard = addedSnapshotCard.copy(
            title = "DBMS Mid-Quiz 2",
            eventDate = "2026-03-15",
            eventTime = "15:00",
            venue = "LT-2"
        )
        val updatedState = CardCalendarLogic.evaluateStaleness(updatedCard, today)
        assertTrue(updatedState.isOutdated)
        assertFalse(updatedState.wasCancelled)
        assertTrue("Date -> Tomorrow" in updatedState.changedLabels)
        assertTrue("Time -> 3:00 PM" in updatedState.changedLabels)
        assertTrue("Venue -> LT-2" in updatedState.changedLabels)
        assertTrue("Title" in updatedState.changedLabels)
        assertNotNull(updatedState.summaryText)
        val updatedSummary = updatedState.summaryText!!
        assertTrue(updatedSummary.contains("3:00 PM"))
        assertTrue(updatedSummary.contains("LT-2"))

        // Cancellation
        val cancelledCard = addedSnapshotCard.copy(status = CardStatus.CANCELLED.name)
        val cancelledState = CardCalendarLogic.evaluateStaleness(cancelledCard, today)
        assertTrue(cancelledState.isOutdated)
        assertTrue(cancelledState.wasCancelled)
        assertTrue("Cancelled" in cancelledState.changedLabels)
        assertNotNull(cancelledState.summaryText)
        assertTrue(cancelledState.summaryText!!.contains("cancelled", ignoreCase = true))

        // Reverted back to snapshot values -> no longer outdated
        val revertedCard = updatedCard.copy(
            title = "Quiz 2",
            eventDate = "2026-03-14",
            eventTime = "10:00",
            venue = "LT-1",
            status = CardStatus.CONFIRMED.name
        )
        val revertedState = CardCalendarLogic.evaluateStaleness(revertedCard, today)
        assertFalse(revertedState.isOutdated)
        assertTrue(revertedState.changedLabels.isEmpty())
        assertFalse(revertedState.wasCancelled)
        assertNull(revertedState.summaryText)
    }

    @Test
    fun mergedManifestHasNoCalendarOrInternetPermissions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }
        val requested = packageInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(Manifest.permission.READ_CALENDAR in requested)
        assertFalse(Manifest.permission.WRITE_CALENDAR in requested)
        assertFalse(Manifest.permission.INTERNET in requested)
    }

    private fun baseCard(
        id: Long = 1L,
        type: String = CardType.SCHEDULE.name,
        title: String = "Quiz 2",
        eventDate: String? = "2026-03-15",
        eventTime: String? = "14:15",
        venue: String? = "LT-2",
        status: String = CardStatus.CONFIRMED.name,
        subject: String = "DBMS",
        mergedIntoCardId: Long? = null,
        calendarAddedAt: Long? = null,
        calendarSnapshotTitle: String? = null,
        calendarSnapshotDate: String? = null,
        calendarSnapshotTime: String? = null,
        calendarSnapshotVenue: String? = null,
        calendarSnapshotStatus: String? = null
    ) = ScheduleCardEntity(
        id = id,
        type = type,
        title = title,
        eventDate = eventDate,
        eventTime = eventTime,
        venue = venue,
        status = status,
        subject = subject,
        groupId = 10L,
        groupName = "CS301 DBMS",
        confidence = CardConfidence.HIGH.name,
        isCompleted = false,
        sourceSender = "Prof Nair",
        sourceTime = 1_700_000_000_000L,
        sourceExcerpt = "Quiz 2 in LT-2 at 2:15 PM",
        mergedIntoCardId = mergedIntoCardId,
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L,
        calendarAddedAt = calendarAddedAt,
        calendarSnapshotTitle = calendarSnapshotTitle,
        calendarSnapshotDate = calendarSnapshotDate,
        calendarSnapshotTime = calendarSnapshotTime,
        calendarSnapshotVenue = calendarSnapshotVenue,
        calendarSnapshotStatus = calendarSnapshotStatus
    )
}
