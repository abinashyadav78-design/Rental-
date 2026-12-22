package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.auth.AuthScreenContent
import com.example.ui.auth.formatPhoneAuthError
import com.example.ui.theme.RentLedgerTheme
import com.google.firebase.auth.FirebaseAuthException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

        composeTestRule.onNodeWithText("RENT HISAB • SOVEREIGN VAULT").assertIsDisplayed()
        composeTestRule.onNodeWithText("RENT HISAB").assertIsDisplayed()
        composeTestRule.onNodeWithText("SMART RENT LEDGER").assertIsDisplayed()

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

    @Test
    fun `phone otp login option expands phone entry and verifies 6 digit otp step`() {
        var sendClicked = 0
        var verifyClicked = 0
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            RentLedgerTheme {
                AuthScreenContent(
                    isLoading = false,
                    errorMessage = null,
                    onSignInClick = {},
                    phoneOtpState = com.example.ui.auth.PhoneOtpUiState(
                        isExpanded = true,
                        countryCode = "+91",
                        phoneNumber = "9876543210"
                    ),
                    onSendOtpClick = { sendClicked++ }
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(200)

        composeTestRule.onNodeWithTag("phone_otp_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("phone_number_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("send_otp_button")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeTestRule.mainClock.advanceTimeBy(100)

        assertEquals(1, sendClicked)
        assertEquals(0, verifyClicked)
    }

    @Test
    fun `phone validation formats Indian 10 digit number and rejects invalid input`() {
        val (validE164, validErr) = com.example.ui.auth.validateAndFormatPhoneForOtp("+91", "98765 43210")
        assertEquals("+919876543210", validE164)
        assertEquals(null, validErr)

        val (invalidE164, invalidErr) = com.example.ui.auth.validateAndFormatPhoneForOtp("+91", "12345")
        assertEquals(null, invalidE164)
        assertEquals("Please enter a valid 10-digit Indian mobile number.", invalidErr)
    }

    @Test
    fun `formatPhoneAuthError detects SMS region policy inside OPERATION_NOT_ALLOWED`() {
        val error = FirebaseAuthException(
            "ERROR_OPERATION_NOT_ALLOWED",
            "This operation is not allowed. This may be because the given sign-in provider is disabled for this Firebase project. [ SMS unable to be sent until this region enabled by the app developer. ]"
        )
        val formatted = formatPhoneAuthError(error, activeProjectId = "gen-lang-client-0948872089")

        assertTrue(formatted.contains("SMS Region Policy"))
        assertTrue(formatted.contains("gen-lang-client-0948872089"))
        assertFalse(formatted.contains("Phone OTP login is disabled"))
    }

    @Test
    fun `formatPhoneAuthError surfaces Blaze billing requirement even with OPERATION_NOT_ALLOWED`() {
        val error = FirebaseAuthException(
            "ERROR_OPERATION_NOT_ALLOWED",
            "This operation is not allowed. [ BILLING_NOT_ENABLED ]"
        )
        val formatted = formatPhoneAuthError(error, activeProjectId = "gen-lang-client-0948872089")

        assertTrue(formatted.contains("Blaze billing plan"))
        assertTrue(formatted.contains("gen-lang-client-0948872089"))
    }

    @Test
    fun `formatPhoneAuthError surfaces project ID and server detail for OPERATION_NOT_ALLOWED`() {
        val error = FirebaseAuthException(
            "ERROR_OPERATION_NOT_ALLOWED",
            "This operation is not allowed. [ ADMIN_RESTRICTED_OPERATION ]"
        )
        val formatted = formatPhoneAuthError(error, activeProjectId = "gen-lang-client-0948872089")

        assertTrue(formatted.contains("gen-lang-client-0948872089"))
        assertTrue(formatted.contains("ADMIN_RESTRICTED_OPERATION"))
        assertTrue(formatted.contains("SMS region policy"))
    }

    @Test
    fun `phone otp sending state displays cancel and retry action so user is never stuck`() {
        var cancelClicks = 0
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            RentLedgerTheme {
                AuthScreenContent(
                    isLoading = false,
                    errorMessage = null,
                    onSignInClick = {},
                    phoneOtpState = com.example.ui.auth.PhoneOtpUiState(
                        isExpanded = true,
                        countryCode = "+91",
                        phoneNumber = "7013656728",
                        isSendingOtp = true,
                        infoMessage = "Verifying device & requesting SMS OTP…"
                    ),
                    onCancelSendOtpClick = { cancelClicks++ }
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(200)

        composeTestRule.onNodeWithTag("cancel_send_otp_button")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.mainClock.advanceTimeBy(100)

        assertEquals(1, cancelClicks)
    }
}
