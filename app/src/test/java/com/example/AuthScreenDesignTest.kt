package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.auth.AuthScreenContent
import com.example.ui.theme.RentLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class AuthScreenDesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `estate ledger login design displays brand identity, trust badges, footer and sign in CTA`() {
        var clickCount = 0
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            RentLedgerTheme {
                AuthScreenContent(
                    isLoading = false,
                    errorMessage = null,
                    onSignInClick = { clickCount++ }
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(100)

        composeTestRule.onNodeWithText("BHARAT RENTAL KHATA • SOVEREIGN VAULT").assertIsDisplayed()
        composeTestRule.onNodeWithText("ESTATE LEDGER").assertIsDisplayed()
        composeTestRule.onNodeWithText("EXECUTIVE TENANCY INTELLIGENCE").assertIsDisplayed()
        composeTestRule.onNodeWithText("PRO-EDITION").assertIsDisplayed()

        composeTestRule.onNodeWithText("Electricity Meter & Tariff").assertIsDisplayed()
        composeTestRule.onNodeWithText("UIDAI E-Stamping").assertIsDisplayed()
        composeTestRule.onNodeWithText("256-Bit Encrypted").assertIsDisplayed()

        composeTestRule.onNodeWithText("Securing Vault & Syncing Portfolios…").assertIsDisplayed()
        composeTestRule.onNodeWithText("Made with pride in India").assertIsDisplayed()
        composeTestRule.onNodeWithText("100% Indian Stamp Act Compliant").assertIsDisplayed()

        composeTestRule.onNodeWithTag("google_sign_in_button")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeTestRule.mainClock.advanceTimeBy(100)

        assertEquals(1, clickCount)
    }

    @Test
    fun `login screen disables sign in button while authenticating and surfaces auth errors`() {
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            RentLedgerTheme {
                AuthScreenContent(
                    isLoading = true,
                    errorMessage = "No Google account found on this device.",
                    onSignInClick = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(100)

        composeTestRule.onNodeWithText("Authenticating with Google Vault…").assertIsDisplayed()
        composeTestRule.onNodeWithText("Signing in…").assertIsDisplayed()
        composeTestRule.onNodeWithText("No Google account found on this device.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").assertIsNotEnabled()
    }
}
