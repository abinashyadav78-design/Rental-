package com.example

import com.example.data.model.SubscriptionRecord
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TrialAccessPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrialAccessPolicyTest {

    private val dayMillis = 24L * 60L * 60L * 1000L
    private val baseRegisteredMillis = 1_700_000_000_000L

    @Test
    fun regularUserWithin30DayTrialHasFullAccess() {
        val day0 = TrialAccessPolicy.evaluate(
            userEmail = "tenant.owner@example.com",
            registeredAtMillis = baseRegisteredMillis,
            activeSubscription = null,
            nowMillis = baseRegisteredMillis
        )
        assertFalse(day0.isLockedForPayment)
        assertTrue(day0.isTrialActive)
        assertFalse(day0.isOwnerExempt)
        assertEquals(30, day0.trialDaysRemaining)

        val day15 = TrialAccessPolicy.evaluate(
            userEmail = "tenant.owner@example.com",
            registeredAtMillis = baseRegisteredMillis,
            activeSubscription = null,
            nowMillis = baseRegisteredMillis + 15L * dayMillis
        )
        assertFalse(day15.isLockedForPayment)
        assertTrue(day15.isTrialActive)
        assertEquals(15, day15.trialDaysRemaining)

        val day29 = TrialAccessPolicy.evaluate(
            userEmail = "tenant.owner@example.com",
            registeredAtMillis = baseRegisteredMillis,
            activeSubscription = null,
            nowMillis = baseRegisteredMillis + 29L * dayMillis + 12L * 60L * 60L * 1000L
        )
        assertFalse(day29.isLockedForPayment)
        assertTrue(day29.isTrialActive)
        assertEquals(1, day29.trialDaysRemaining)
    }

    @Test
    fun regularUserAfter30DaysWithoutSubscriptionIsLockedForPayment() {
        val exactDay30 = TrialAccessPolicy.evaluate(
            userEmail = "landlord@example.com",
            registeredAtMillis = baseRegisteredMillis,
            activeSubscription = null,
            nowMillis = baseRegisteredMillis + 30L * dayMillis
        )
        assertTrue(exactDay30.isLockedForPayment)
        assertFalse(exactDay30.isTrialActive)
        assertFalse(exactDay30.isSubscribed)
        assertEquals(0, exactDay30.trialDaysRemaining)

        val day45 = TrialAccessPolicy.evaluate(
            userEmail = "landlord@example.com",
            registeredAtMillis = baseRegisteredMillis,
            activeSubscription = null,
            nowMillis = baseRegisteredMillis + 45L * dayMillis
        )
        assertTrue(day45.isLockedForPayment)
        assertFalse(day45.isTrialActive)
    }

    @Test
    fun ownerEmailIsPermanentlyExemptEvenYearsLater() {
        val oneYearLater = baseRegisteredMillis + 365L * dayMillis
        val status = TrialAccessPolicy.evaluate(
            userEmail = "abinashyadav78@gmail.com",
            registeredAtMillis = baseRegisteredMillis,
            activeSubscription = null,
            nowMillis = oneYearLater
        )
        assertTrue(status.isOwnerExempt)
        assertFalse(status.isLockedForPayment)

        val upperCaseStatus = TrialAccessPolicy.evaluate(
            userEmail = "  ABINASHYADAV78@GMAIL.COM  ",
            registeredAtMillis = baseRegisteredMillis,
            activeSubscription = null,
            nowMillis = oneYearLater
        )
        assertTrue(upperCaseStatus.isOwnerExempt)
        assertFalse(upperCaseStatus.isLockedForPayment)
    }

    @Test
    fun paidActiveOrAuthenticatedSubscriptionUnlocksAfterTrialExpires() {
        val day60 = baseRegisteredMillis + 60L * dayMillis
        val activeSub = SubscriptionRecord(
            status = SubscriptionStatus.ACTIVE.name,
            autoPayEnabled = true,
            currentPeriodEndMillis = day60 + 30L * dayMillis
        )
        val activeStatus = TrialAccessPolicy.evaluate(
            userEmail = "landlord@example.com",
            registeredAtMillis = baseRegisteredMillis,
            activeSubscription = activeSub,
            nowMillis = day60
        )
        assertTrue(activeStatus.isSubscribed)
        assertFalse(activeStatus.isLockedForPayment)

        val authSub = SubscriptionRecord(
            status = SubscriptionStatus.AUTHENTICATED.name,
            autoPayEnabled = true,
            currentPeriodEndMillis = 0L
        )
        val authStatus = TrialAccessPolicy.evaluate(
            userEmail = "landlord@example.com",
            registeredAtMillis = baseRegisteredMillis,
            activeSubscription = authSub,
            nowMillis = day60
        )
        assertTrue(authStatus.isSubscribed)
        assertFalse(authStatus.isLockedForPayment)
    }

    @Test
    fun nonEntitledOrExpiredSubscriptionRemainsLockedAfterTrial() {
        val day60 = baseRegisteredMillis + 60L * dayMillis
        val nonEntitledStatuses = listOf(
            SubscriptionStatus.CREATED,
            SubscriptionStatus.PENDING,
            SubscriptionStatus.PAUSED,
            SubscriptionStatus.HALTED,
            SubscriptionStatus.CANCELLED,
            SubscriptionStatus.EXPIRED
        )
        for (status in nonEntitledStatuses) {
            val evaluated = TrialAccessPolicy.evaluate(
                userEmail = "landlord@example.com",
                registeredAtMillis = baseRegisteredMillis,
                activeSubscription = SubscriptionRecord(
                    status = status.name,
                    autoPayEnabled = true,
                    currentPeriodEndMillis = day60 + 15L * dayMillis
                ),
                nowMillis = day60
            )
            assertTrue("Status $status should keep expired trial locked", evaluated.isLockedForPayment)
            assertFalse(evaluated.isSubscribed)
        }

        val lapsedActiveSub = TrialAccessPolicy.evaluate(
            userEmail = "landlord@example.com",
            registeredAtMillis = baseRegisteredMillis,
            activeSubscription = SubscriptionRecord(
                status = SubscriptionStatus.ACTIVE.name,
                autoPayEnabled = true,
                currentPeriodEndMillis = day60 - 1_000L
            ),
            nowMillis = day60
        )
        assertTrue(lapsedActiveSub.isLockedForPayment)
        assertFalse(lapsedActiveSub.isSubscribed)
    }

    @Test
    fun missingRegistrationTimestampDoesNotFalselyLockWhileLoading() {
        val loadingStatus = TrialAccessPolicy.evaluate(
            userEmail = "landlord@example.com",
            registeredAtMillis = 0L,
            activeSubscription = null,
            nowMillis = baseRegisteredMillis + 90L * dayMillis
        )
        assertFalse(loadingStatus.isLockedForPayment)
        assertTrue(loadingStatus.isTrialActive)
    }
}
