package com.example

import com.example.data.model.AccountVaultSummary
import com.example.data.model.UserAccountProfile
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date

class UserAccountProfileTest {

    @Test
    fun effectiveRegisteredAtMillis_prefersStoredDayOneMillis() {
        val dayOneMillis = 1_700_000_000_000L
        val laterTimestamp = Timestamp(Date(1_750_000_000_000L))
        val profile = UserAccountProfile(
            userId = "uid_123",
            email = "owner@example.com",
            registeredAtMillis = dayOneMillis,
            registeredAt = laterTimestamp,
            createdAt = laterTimestamp,
            loginCount = 5L
        )
        assertEquals(dayOneMillis, profile.effectiveRegisteredAtMillis)
    }

    @Test
    fun effectiveRegisteredAtMillis_fallsBackToServerTimestampWhenMillisMissing() {
        val serverMillis = 1_710_000_000_000L
        val profile = UserAccountProfile(
            userId = "uid_123",
            email = "owner@example.com",
            registeredAtMillis = 0L,
            registeredAt = Timestamp(Date(serverMillis))
        )
        assertEquals(serverMillis, profile.effectiveRegisteredAtMillis)
    }

    @Test
    fun effectiveLastLoginAtMillis_prefersStoredLastLoginMillis() {
        val lastLoginMillis = 1_760_000_000_000L
        val profile = UserAccountProfile(
            userId = "uid_123",
            email = "owner@example.com",
            lastLoginAtMillis = lastLoginMillis,
            lastLoginAt = Timestamp(Date(1_700_000_000_000L))
        )
        assertEquals(lastLoginMillis, profile.effectiveLastLoginAtMillis)
    }

    @Test
    fun accountVaultSummary_sumsAllRecordsSinceDayOne() {
        val summary = AccountVaultSummary(
            propertiesCount = 2,
            unitsCount = 12,
            cashFlowsCount = 45,
            expensesCount = 18,
            pastTenantsCount = 4,
            maintenanceRequestsCount = 6,
            monthlyBillsCount = 24
        )
        assertEquals(111, summary.totalRecordsCount)
    }
}
