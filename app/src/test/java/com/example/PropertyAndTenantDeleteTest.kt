package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.ui.RentLedgerDashboardData
import com.example.ui.TenantFilterTab
import com.example.ui.components.PropertySwitcherSheet
import com.example.ui.screens.TenantsScreen
import com.example.ui.theme.RentLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class PropertyAndTenantDeleteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleDashboardData(
        properties: List<PropertyConfig>,
        flats: List<FlatUnit>
    ): RentLedgerDashboardData {
        val active = properties.first()
        return RentLedgerDashboardData(
            properties = properties,
            activeProperty = active,
            flats = flats,
            expenses = emptyList(),
            cashFlows = emptyList(),
            pastTenants = emptyList(),
            availableCycleMonths = listOf(active.cycleMonth),
            showAllCycles = false,
            occupiedCount = flats.count { it.flatStatusEnum != FlatStatus.VACANT },
            vacantCount = flats.count { it.flatStatusEnum == FlatStatus.VACANT },
            totalCollected = 0L,
            paidFlatsCount = flats.count { it.flatStatusEnum == FlatStatus.PAID || it.flatStatusEnum == FlatStatus.ADVANCE },
            totalExpenses = 0L,
            expenseCount = 0,
            verifiedExpenseCount = 0,
            netBalance = 0L,
            netMarginPercent = 0,
            budgetStatusLabel = "On Track",
            pendingRentTotal = flats.sumOf { it.pendingAmount },
            pendingFlatsCount = flats.count { it.pendingAmount > 0L },
            rentTargetPercent = 0,
            utilitiesTotal = 0L,
            maintenanceTotal = 0L,
            staffTotal = 0L,
            miscTotal = 0L,
            readyToSendCount = flats.size,
            sentAndPaidCount = 0,
            failedCount = 0
        )
    }

    @Test
    fun propertySwitcherSheet_showsDeleteOptionAndConfirmsDeletion() {
        val prop1 = PropertyConfig(id = "prop_1", userId = "u1", name = "Emerald Heights", address = "Hyderabad")
        val prop2 = PropertyConfig(id = "prop_2", userId = "u1", name = "Sunrise Plaza", address = "Bengaluru")
        var deletedProperty: PropertyConfig? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                PropertySwitcherSheet(
                    properties = listOf(prop1, prop2),
                    activeProperty = prop1,
                    onSelectProperty = {},
                    onCreateProperty = { _, _, _, _, _, _, _ -> },
                    onUpdatePropertyDetails = { _, _, _, _, _, _, _, _, _ -> },
                    onDismiss = {},
                    onDeleteProperty = { deletedProperty = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Tap delete on second property -> cancel first
        composeTestRule.onNodeWithTag("delete_property_prop_2").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_delete_property_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cancel_delete_property_button").performClick()
        composeTestRule.waitForIdle()
        assertNull(deletedProperty)

        // Tap delete again -> confirm deletion
        composeTestRule.onNodeWithTag("delete_property_prop_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_delete_property_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("prop_2", deletedProperty?.id)
    }

    @Test
    fun tenantsScreen_menuShowsDeleteAfterVacateTenantForPendingAndPaidCards() {
        val prop = PropertyConfig(id = "prop_1", userId = "u1", name = "Emerald Heights")
        val pendingFlat = FlatUnit(
            id = "f_101",
            propertyId = prop.id,
            flatNumber = "101",
            tenantName = "Ramesh Sharma",
            status = FlatStatus.PENDING.name,
            monthlyRent = 15000L,
            pendingAmount = 15000L,
            unitCategory = UnitCategory.RESIDENTIAL.name
        )
        val paidFlat = FlatUnit(
            id = "f_102",
            propertyId = prop.id,
            flatNumber = "102",
            tenantName = "Ananya Rao",
            status = FlatStatus.PAID.name,
            monthlyRent = 18000L,
            pendingAmount = 0L,
            unitCategory = UnitCategory.RESIDENTIAL.name
        )
        var deletedFlat: FlatUnit? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                TenantsScreen(
                    data = sampleDashboardData(listOf(prop), listOf(pendingFlat, paidFlat)),
                    searchQuery = "",
                    activeFilter = TenantFilterTab.ALL,
                    onSearchQueryChange = {},
                    onFilterChange = {},
                    onSyncPortalNow = {},
                    onOpenReceiveModal = {},
                    onOpenVacateModal = {},
                    onOpenTsspdclModal = {},
                    onOpenAddFlatModal = {},
                    onDeleteFlat = { deletedFlat = it },
                    onShareBill = {},
                    onSendWhatsApp = {},
                    onOpenPastTenants = {},
                    onOpenStatement = {},
                    onSwitchPropertyClick = {},
                    activeCategory = UnitCategory.RESIDENTIAL
                )
            }
        }
        composeTestRule.waitForIdle()

        // Pending card menu -> Vacate Tenant and Delete Flat both present
        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasTestTag("tenant_menu_101"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tenant_menu_101").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_vacate_flat_101").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_delete_flat_101").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Confirm delete dialog triggers onDeleteFlat
        composeTestRule.onNodeWithTag("confirm_delete_flat_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_delete_flat_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("f_101", deletedFlat?.id)

        // Paid card menu -> Vacate Tenant and Delete Flat both present
        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasTestTag("tenant_menu_102"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tenant_menu_102").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_vacate_flat_102").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_delete_flat_102").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("confirm_delete_flat_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("f_102", deletedFlat?.id)
    }

    @Test
    fun tenantsScreen_vacantShopMenuAndButtonSupportDeleteWithConfirmation() {
        val prop = PropertyConfig(id = "prop_1", userId = "u1", name = "Emerald Heights")
        val vacantShop = FlatUnit(
            id = "s_01",
            propertyId = prop.id,
            flatNumber = "S-01",
            tenantName = "",
            status = FlatStatus.VACANT.name,
            monthlyRent = 24000L,
            unitCategory = UnitCategory.COMMERCIAL.name
        )
        var deletedFlat: FlatUnit? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                TenantsScreen(
                    data = sampleDashboardData(listOf(prop), listOf(vacantShop)),
                    searchQuery = "",
                    activeFilter = TenantFilterTab.ALL,
                    onSearchQueryChange = {},
                    onFilterChange = {},
                    onSyncPortalNow = {},
                    onOpenReceiveModal = {},
                    onOpenVacateModal = {},
                    onOpenTsspdclModal = {},
                    onOpenAddFlatModal = {},
                    onDeleteFlat = { deletedFlat = it },
                    onShareBill = {},
                    onSendWhatsApp = {},
                    onOpenPastTenants = {},
                    onOpenStatement = {},
                    onSwitchPropertyClick = {},
                    activeCategory = UnitCategory.COMMERCIAL
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasTestTag("tenant_menu_S-01"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tenant_menu_S-01").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_delete_flat_S-01").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Delete Shop S-01?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_delete_flat_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("s_01", deletedFlat?.id)
    }
}
