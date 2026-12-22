package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.PropertyUnitType
import com.example.ui.RentLedgerViewModel
import com.example.ui.screens.FirstPropertyOnboardingScreen
import com.example.ui.theme.RentLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirstPropertyOnboardingTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `needsInitialPropertySetup is true for brand new user with empty or default placeholder property`() {
        assertTrue(
            RentLedgerViewModel.needsInitialPropertySetup(
                properties = emptyList(),
                flats = emptyList(),
                expenses = emptyList(),
                cashFlows = emptyList()
            )
        )

        val defaultPlaceholder = PropertyConfig(
            id = "prop_default",
            userId = "new_user",
            name = "My Property",
            subTitle = "Primary Building",
            address = "Tap to configure property & targets",
            monthlyBudget = 0L,
            rentTarget = 0L,
            upiId = ""
        )
        assertTrue(
            RentLedgerViewModel.needsInitialPropertySetup(
                properties = listOf(defaultPlaceholder),
                flats = emptyList(),
                expenses = emptyList(),
                cashFlows = emptyList()
            )
        )
    }

    @Test
    fun `needsInitialPropertySetup is false after user configures property or has existing data`() {
        val configuredProperty = PropertyConfig(
            id = "prop_default",
            userId = "existing_user",
            name = "Sai Krupa Residency",
            subTitle = "Block A",
            address = "Madhapur, Hyderabad",
            monthlyBudget = 25000L,
            rentTarget = 120000L,
            upiId = "owner@okicici",
            propertyUnitType = PropertyUnitType.RESIDENTIAL_ONLY.name
        )
        assertFalse(
            RentLedgerViewModel.needsInitialPropertySetup(
                properties = listOf(configuredProperty),
                flats = emptyList(),
                expenses = emptyList(),
                cashFlows = emptyList()
            )
        )

        // Even if the user literally keeps "My Property" with blank address, placeholder text is cleared
        val minimalSaved = PropertyConfig(
            id = "prop_default",
            userId = "existing_user",
            name = "My Property",
            subTitle = "Primary Building",
            address = ""
        )
        assertFalse(
            RentLedgerViewModel.needsInitialPropertySetup(
                properties = listOf(minimalSaved),
                flats = emptyList(),
                expenses = emptyList(),
                cashFlows = emptyList()
            )
        )

        // Existing user who already added a flat should never be blocked by onboarding
        val untouchedPlaceholder = PropertyConfig(id = "prop_default", userId = "legacy_user")
        val existingFlat = FlatUnit(id = "flat_101", propertyId = "prop_default", flatNumber = "101")
        assertFalse(
            RentLedgerViewModel.needsInitialPropertySetup(
                properties = listOf(untouchedPlaceholder),
                flats = listOf(existingFlat),
                expenses = emptyList(),
                cashFlows = emptyList()
            )
        )
    }

    @Test
    fun `onboarding screen validates required name and submits selected property category and details`() {
        var savedName: String? = null
        var savedSubTitle: String? = null
        var savedAddress: String? = null
        var savedBudget: Long? = null
        var savedTarget: Long? = null
        var savedUpi: String? = null
        var savedUnitType: PropertyUnitType? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                FirstPropertyOnboardingScreen(
                    ownerDisplayName = "Ramesh Kumar",
                    onSaveProperty = { name, subTitle, address, budget, target, upi, unitType ->
                        savedName = name
                        savedSubTitle = subTitle
                        savedAddress = address
                        savedBudget = budget
                        savedTarget = target
                        savedUpi = upi
                        savedUnitType = unitType
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Headline & all 3 category options are visible
        composeTestRule.onNodeWithText("Add New Property").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_property_type_residential_only").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_property_type_commercial_only").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_property_type_both").assertIsDisplayed()

        // Submitting empty form shows validation error and does not invoke callback
        composeTestRule.onNodeWithTag("onboarding_save_property_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertNull(savedName)
        composeTestRule.onNodeWithText("Please enter your property or building name")
            .performScrollTo()
            .assertIsDisplayed()

        // Select Commercial Only and fill in details
        composeTestRule.onNodeWithTag("onboarding_property_type_commercial_only")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("onboarding_property_name_input")
            .performScrollTo()
            .performTextInput("Lakshmi Plaza")
        composeTestRule.onNodeWithTag("onboarding_property_subtitle_input")
            .performScrollTo()
            .performTextInput("Ground Floor Complex")
        composeTestRule.onNodeWithTag("onboarding_property_address_input")
            .performScrollTo()
            .performTextInput("Madhapur, Hyderabad")
        composeTestRule.onNodeWithTag("onboarding_budget_input")
            .performScrollTo()
            .performTextInput("30000")
        composeTestRule.onNodeWithTag("onboarding_rent_target_input")
            .performScrollTo()
            .performTextInput("150000")
        composeTestRule.onNodeWithTag("onboarding_upi_input")
            .performScrollTo()
            .performTextInput("lakshmiplaza@okhdfcbank")

        // Electricity board auto-detection badge appears for Hyderabad
        composeTestRule.onNodeWithTag("onboarding_detected_discom_badge")
            .performScrollTo()
            .assertIsDisplayed()

        // Submit valid form
        composeTestRule.onNodeWithTag("onboarding_save_property_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals("Lakshmi Plaza", savedName)
        assertEquals("Ground Floor Complex", savedSubTitle)
        assertEquals("Madhapur, Hyderabad", savedAddress)
        assertEquals(30000L, savedBudget)
        assertEquals(150000L, savedTarget)
        assertEquals("lakshmiplaza@okhdfcbank", savedUpi)
        assertEquals(PropertyUnitType.COMMERCIAL_ONLY, savedUnitType)
    }
}
