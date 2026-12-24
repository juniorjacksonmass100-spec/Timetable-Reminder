package com.example

import com.example.cloud.CommunityHubsRepository
import com.example.cloud.PhoneAuthHelper
import com.example.data.BackupJsonCodec
import com.example.data.model.AcademicNotificationSettings
import com.example.data.model.AssignmentEntity
import com.example.data.model.DiaryEntryEntity
import com.example.data.model.TimetableItem
import com.example.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PhoneBackupCommunityTest {

    @Test
    fun strictTanzanianMobileAcceptsValidFormats() {
        assertEquals("+255712345678", PhoneAuthHelper.normalizeTanzanianMobile("0712 345 678"))
        assertEquals("+255682123456", PhoneAuthHelper.normalizeTanzanianMobile("0682-123-456"))
        assertEquals("+255754000111", PhoneAuthHelper.normalizeTanzanianMobile("255754000111"))
        assertEquals("+255784999888", PhoneAuthHelper.normalizeTanzanianMobile("+255 784 999 888"))
        assertEquals("+255621222333", PhoneAuthHelper.normalizeTanzanianMobile("00255621222333"))
        assertEquals("+255712345678", PhoneAuthHelper.normalizeTanzanianMobile("712345678"))
        assertNull(PhoneAuthHelper.tanzanianMobileValidationError("0712 345 678"))
    }

    @Test
    fun strictTanzanianMobileRejectsForeignLandlineAndMalformed() {
        val invalid = listOf(
            "",
            "   ",
            "+14155551234",
            "+254712345678",
            "00254712345678",
            "+447911123456",
            "0222112233",      // TZ landline
            "+255222112233",   // TZ landline with country code
            "0512345678",      // non-6/7 prefix
            "0812345678",      // non-6/7 prefix
            "07123456",        // too short
            "071234567890",    // too long
            "0712abc678",      // letters
            "user@gmail.com"   // email
        )
        invalid.forEach { sample ->
            assertNull("Expected rejection for '$sample'", PhoneAuthHelper.normalizeTanzanianMobile(sample))
            assertNotNull("Expected error message for '$sample'", PhoneAuthHelper.tanzanianMobileValidationError(sample))
        }
    }

    @Test
    fun legacySignInStillAcceptsEmailAndInternationalPhones() {
        val emailResult = PhoneAuthHelper.resolveSignInIdentifier("student@gmail.com")
        assertTrue(emailResult is PhoneAuthHelper.LoginIdentifier.Email)

        val intlPhone = PhoneAuthHelper.resolveSignInIdentifier("+254712345678")
        assertTrue(intlPhone is PhoneAuthHelper.LoginIdentifier.Phone)
        assertEquals("+254712345678", (intlPhone as PhoneAuthHelper.LoginIdentifier.Phone).normalizedE164)
    }

    @Test
    fun backupJsonV5RoundTripsIncludingDiaryEntries() {
        val encoded = BackupJsonCodec.encode(
            profile = UserProfile(name = "Asha", university = "IFM"),
            timetables = listOf(
                TimetableItem(
                    dayOfWeek = 1,
                    startTime = "08:00",
                    endTime = "10:00",
                    type = "Lecture",
                    courseCode = "FIN101",
                    courseName = "Finance Basics",
                    room = "Hall A",
                    lecturer = "Dr. Juma"
                )
            ),
            assignments = listOf(
                AssignmentEntity(
                    title = "Essay 1",
                    courseCode = "FIN101",
                    courseName = "Finance Basics",
                    dueDateTimeMillis = 1735689600000L
                )
            ),
            settings = AcademicNotificationSettings(notifyAfterLectureEnd = true),
            diaryEntries = listOf(
                DiaryEntryEntity(
                    id = "diary-1",
                    dateKey = "2026-12-23",
                    title = "Exam prep",
                    body = "Reviewed chapters 1-3"
                )
            ),
            nowMillis = 1735000000000L
        )

        val decoded = BackupJsonCodec.decode(encoded).getOrThrow()
        assertEquals(5, decoded.preview.version)
        assertEquals(1, decoded.preview.timetableCount)
        assertEquals(1, decoded.preview.assignmentCount)
        assertEquals(1, decoded.preview.diaryCount)
        assertTrue(decoded.preview.hasSettings)
        assertEquals("diary-1", decoded.diaryEntries.first().id)
        assertTrue(decoded.settingsPatch!!.notifyAfterLectureEnd)
    }

    @Test
    fun backupJsonDecodeSupportsLegacyV4AndRejectsGarbage() {
        val legacyV4 = """
            {
              "version": 4,
              "timestamp": 1700000000000,
              "profile": { "name": "Juma", "university": "UDSM" },
              "timetables": [],
              "assignments": [
                { "title": "Lab 1", "courseCode": "CS101", "courseName": "Intro CS", "dueDateTimeMillis": 1700100000000 }
              ]
            }
        """.trimIndent()
        val parsed = BackupJsonCodec.decode(legacyV4).getOrThrow()
        assertEquals(4, parsed.preview.version)
        assertEquals(1, parsed.preview.assignmentCount)
        assertEquals(0, parsed.preview.diaryCount)

        assertTrue(BackupJsonCodec.decode("").isFailure)
        assertTrue(BackupJsonCodec.decode("{not json}").isFailure)
        assertTrue(BackupJsonCodec.decode("""{"hello":"world"}""").isFailure)
    }

    @Test
    fun communityUrlAllowlistAcceptsOnlyOfficialHttpsWhatsAppAndTelegram() {
        assertTrue(CommunityHubsRepository.isSafeCommunityUrl("https://chat.whatsapp.com/AbCdEf123"))
        assertTrue(CommunityHubsRepository.isSafeCommunityUrl("https://whatsapp.com/channel/0029VaRealId"))
        assertTrue(CommunityHubsRepository.isSafeCommunityUrl("https://t.me/my_campus_hub"))
        assertTrue(CommunityHubsRepository.isSafeCommunityUrl("https://telegram.me/my_campus_hub"))

        assertFalse(CommunityHubsRepository.isSafeCommunityUrl("http://t.me/insecure"))
        assertFalse(CommunityHubsRepository.isSafeCommunityUrl("https://evil.example.com/chat.whatsapp.com"))
        assertFalse(CommunityHubsRepository.isSafeCommunityUrl(""))
        assertFalse(CommunityHubsRepository.isSafeCommunityUrl(null))
    }

    @Test
    fun resetRequestUsesActiveWhatsAppNumberOrFallsBackToRegisteredPhone() {
        val sameNumber = com.example.cloud.CloudPasswordResetRequestRow(
            id = "1",
            phoneNumber = "+255712345678",
            whatsappNumber = "",
            fullNameHint = "Asha",
            universityHint = "IFM",
            note = "",
            status = "PENDING",
            adminNote = "",
            createdAtMillis = 0L,
            resolvedAtMillis = null
        )
        assertEquals("+255712345678", sameNumber.effectiveWhatsAppPhone)

        val separateWhatsApp = sameNumber.copy(whatsappNumber = "+255688111222")
        assertEquals("+255688111222", separateWhatsApp.effectiveWhatsAppPhone)
    }

    @Test
    fun allThirteenLightGlassCardsStayTranslucentSoShadowBleedGuardTriggers() {
        com.example.ui.theme.AppThemeCatalog.allPresets.forEach { preset ->
            val palette = com.example.ui.theme.AppThemeCatalog.resolvePalette(
                selectedThemeId = preset.id,
                category = com.example.ui.theme.TimeCategory.MORNING,
                isDark = false,
                isGlassMode = true,
                legacyStyle = com.example.ui.theme.ThemeStyle.CLASSIC
            )
            // Any alpha < 0.99f triggers 0.dp shadow elevation across our cards (zero shadow bleed)
            assertTrue(
                "Expected ${preset.id} light glass cardBackground alpha < 0.99f, was ${palette.cardBackground.alpha}",
                palette.cardBackground.alpha < 0.99f
            )
            assertEquals(androidx.compose.ui.graphics.Color.Transparent, palette.cardBorder)
        }
    }
}
