package com.example.data

import com.example.data.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

enum class PlanTier {
    GRACE,
    FREE,
    PREMIUM;

    companion object {
        fun parse(raw: String?): PlanTier {
            return when (raw?.trim()?.uppercase(Locale.US)) {
                "PREMIUM" -> PREMIUM
                "FREE" -> FREE
                else -> GRACE
            }
        }
    }
}

data class PlanEntitlementStatus(
    val tier: PlanTier,
    val graceEndsAtMillis: Long,
    val daysRemaining: Int,
    val daysElapsed: Int,
    val isInGracePeriod: Boolean,
    val isGraceEnded: Boolean,
    val showEndingSoonNotice: Boolean,
    val isPremiumUnlocked: Boolean,
    val billingEnabled: Boolean
) {
    val progressFraction: Float
        get() = (daysElapsed.toFloat() / PlanEntitlementHelper.GRACE_PERIOD_DAYS.toFloat())
            .coerceIn(0f, 1f)
}

/**
 * Pure helper computing 60-day grace period status and plan entitlement.
 * While [UserProfile.billingEnabled] is false, all features stay unlocked with no auto-charge.
 */
object PlanEntitlementHelper {
    const val GRACE_PERIOD_DAYS = 60
    const val REMINDER_WINDOW_DAYS = 7
    val GRACE_PERIOD_MILLIS: Long = TimeUnit.DAYS.toMillis(GRACE_PERIOD_DAYS.toLong())

    private val eatTimeZone: TimeZone = TimeZone.getTimeZone("Africa/Dar_es_Salaam")

    fun resolveGraceEndsAtMillis(
        cloudGraceEndsAtMillis: Long = 0L,
        createdAtMillis: Long? = null,
        existingLocalGraceEndsAtMillis: Long = 0L,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        if (cloudGraceEndsAtMillis > 0L) return cloudGraceEndsAtMillis
        if (createdAtMillis != null && createdAtMillis > 0L) {
            return createdAtMillis + GRACE_PERIOD_MILLIS
        }
        if (existingLocalGraceEndsAtMillis > 0L) return existingLocalGraceEndsAtMillis
        return nowMillis + GRACE_PERIOD_MILLIS
    }

    fun evaluate(
        profile: UserProfile,
        nowMillis: Long = System.currentTimeMillis()
    ): PlanEntitlementStatus {
        val rawTier = PlanTier.parse(profile.planTier)
        val effectiveGraceEnd = when {
            profile.graceEndsAtMillis > 0L -> profile.graceEndsAtMillis
            profile.termsAcceptedAtMillis > 0L -> profile.termsAcceptedAtMillis + GRACE_PERIOD_MILLIS
            else -> nowMillis + GRACE_PERIOD_MILLIS
        }
        val remainingMillis = (effectiveGraceEnd - nowMillis).coerceAtLeast(0L)
        val daysRemaining = if (remainingMillis <= 0L) {
            0
        } else {
            ceil(remainingMillis.toDouble() / TimeUnit.DAYS.toMillis(1).toDouble()).toInt()
        }
        val daysElapsed = (GRACE_PERIOD_DAYS - daysRemaining).coerceIn(0, GRACE_PERIOD_DAYS)
        val isInGrace = rawTier == PlanTier.GRACE && remainingMillis > 0L
        val isGraceEnded = rawTier != PlanTier.PREMIUM && remainingMillis <= 0L
        val effectiveTier = if (rawTier == PlanTier.GRACE && isGraceEnded) PlanTier.FREE else rawTier
        val isPremiumUnlocked = !profile.billingEnabled || rawTier == PlanTier.PREMIUM || isInGrace
        val showEndingSoonNotice = isInGrace && daysRemaining <= REMINDER_WINDOW_DAYS

        return PlanEntitlementStatus(
            tier = effectiveTier,
            graceEndsAtMillis = effectiveGraceEnd,
            daysRemaining = daysRemaining,
            daysElapsed = daysElapsed,
            isInGracePeriod = isInGrace,
            isGraceEnded = isGraceEnded,
            showEndingSoonNotice = showEndingSoonNotice,
            isPremiumUnlocked = isPremiumUnlocked,
            billingEnabled = profile.billingEnabled
        )
    }

    fun formatGraceEndDate(graceEndsAtMillis: Long, isSw: Boolean): String {
        if (graceEndsAtMillis <= 0L) return ""
        val locale = if (isSw) Locale.forLanguageTag("sw-TZ") else Locale.US
        val sdf = SimpleDateFormat("MMM d, yyyy", locale).apply {
            timeZone = eatTimeZone
        }
        return sdf.format(Date(graceEndsAtMillis))
    }
}
