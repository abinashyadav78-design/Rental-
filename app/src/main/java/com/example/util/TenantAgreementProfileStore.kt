package com.example.util

import android.content.Context
import androidx.core.content.edit
import com.example.data.model.UnitCategory
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TenantAgreementDetails(
    val executionDate: String = TenantAgreementProfileStore.todayDateString(),
    val commencementDate: String = TenantAgreementProfileStore.todayDateString(),
    val durationMonths: Int = 11,
    val tenantAge: String = "",
    val tenantOccupation: String = "",
    val tenantFatherName: String = "",
    val businessName: String = "",
    val tenantPermanentAddress: String = "",
    val landlordDetails: String = TenantAgreementProfileStore.DEFAULT_LANDLORD_DETAILS,
    val propertyAddress: String = TenantAgreementProfileStore.DEFAULT_PROPERTY_ADDRESS
)

/**
 * Persists agreement-specific legal particulars (execution date, tenancy commencement date,
 * tenant age, occupation, father's name, commercial firm M/S name, permanent house address,
 * and landlord/property recitals) keyed by both flatId and unit identity so details entered
 * while creating a new tenant are immediately available right after saving.
 */
object TenantAgreementProfileStore {

    private const val PREFS_NAME = "rentledger_rental_agreement_profiles_v1"
    private const val KEY_BY_FLAT_PREFIX = "flat_"
    private const val KEY_BY_UNIT_PREFIX = "unit_"
    private const val KEY_PROP_LANDLORD_PREFIX = "prop_landlord_"
    private const val KEY_PROP_ADDRESS_PREFIX = "prop_address_"

    const val DEFAULT_EXECUTION_PLACE = "Malkajgiri, Medchal-Malkajgiri District"

    const val DEFAULT_LANDLORD_DETAILS =
        "SRI. M. ABINASH YADAV, S/O. M. NARSINGH RAO, aged about 47 years, Occupation :: " +
            "Pvt. Employee, R/o. Flat No.101, SPOORTHY onyx Apartments, Sainikpuri, Hyderabad – 47, " +
            "Telangana State."

    const val DEFAULT_PROPERTY_ADDRESS =
        "House No.7-60/11, Sri Krishan Sai Nagar Colony, Malkajgiri, Hyderabad – 47, Telangana State"

    fun todayDateString(): String =
        SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH).format(Date())

    private fun buildUnitKey(
        propertyId: String,
        unitCategory: UnitCategory,
        flatNumber: String
    ): String {
        val safeProp = propertyId.trim().lowercase(Locale.ENGLISH).ifBlank { "default" }
        val safeUnit = flatNumber.trim().lowercase(Locale.ENGLISH).replace(Regex("[^a-z0-9]+"), "_")
        return "${KEY_BY_UNIT_PREFIX}${safeProp}_${unitCategory.name.lowercase(Locale.ENGLISH)}_$safeUnit"
    }

    fun loadForUnit(
        context: Context,
        propertyId: String,
        flatId: String?,
        unitCategory: UnitCategory,
        flatNumber: String
    ): TenantAgreementDetails {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawJson = flatId?.takeIf { it.isNotBlank() }?.let { prefs.getString("$KEY_BY_FLAT_PREFIX$it", null) }
            ?: prefs.getString(buildUnitKey(propertyId, unitCategory, flatNumber), null)

        val defaultLandlord = prefs.getString("$KEY_PROP_LANDLORD_PREFIX$propertyId", null)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_LANDLORD_DETAILS
        val defaultPropAddress = prefs.getString("$KEY_PROP_ADDRESS_PREFIX$propertyId", null)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_PROPERTY_ADDRESS

        if (rawJson.isNullOrBlank()) {
            return TenantAgreementDetails(
                executionDate = todayDateString(),
                commencementDate = todayDateString(),
                durationMonths = 11,
                tenantOccupation = if (unitCategory == UnitCategory.COMMERCIAL) "Business" else "",
                landlordDetails = defaultLandlord,
                propertyAddress = defaultPropAddress
            )
        }

        return try {
            val obj = JSONObject(rawJson)
            TenantAgreementDetails(
                executionDate = obj.optString("executionDate").ifBlank { todayDateString() },
                commencementDate = obj.optString("commencementDate").ifBlank { todayDateString() },
                durationMonths = obj.optInt("durationMonths", 11).coerceIn(1, 120),
                tenantAge = obj.optString("tenantAge"),
                tenantOccupation = obj.optString("tenantOccupation").ifBlank {
                    if (unitCategory == UnitCategory.COMMERCIAL) "Business" else ""
                },
                tenantFatherName = obj.optString("tenantFatherName"),
                businessName = obj.optString("businessName"),
                tenantPermanentAddress = obj.optString("tenantPermanentAddress"),
                landlordDetails = obj.optString("landlordDetails").ifBlank { defaultLandlord },
                propertyAddress = obj.optString("propertyAddress").ifBlank { defaultPropAddress }
            )
        } catch (_: Exception) {
            TenantAgreementDetails(
                tenantOccupation = if (unitCategory == UnitCategory.COMMERCIAL) "Business" else "",
                landlordDetails = defaultLandlord,
                propertyAddress = defaultPropAddress
            )
        }
    }

    fun saveForUnit(
        context: Context,
        propertyId: String,
        flatId: String?,
        unitCategory: UnitCategory,
        flatNumber: String,
        details: TenantAgreementDetails
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val obj = JSONObject().apply {
            put("executionDate", details.executionDate.trim().ifBlank { todayDateString() })
            put("commencementDate", details.commencementDate.trim().ifBlank { todayDateString() })
            put("durationMonths", details.durationMonths.coerceIn(1, 120))
            put("tenantAge", details.tenantAge.trim())
            put("tenantOccupation", details.tenantOccupation.trim())
            put("tenantFatherName", details.tenantFatherName.trim())
            put("businessName", details.businessName.trim())
            put("tenantPermanentAddress", details.tenantPermanentAddress.trim())
            put("landlordDetails", details.landlordDetails.trim().ifBlank { DEFAULT_LANDLORD_DETAILS })
            put("propertyAddress", details.propertyAddress.trim().ifBlank { DEFAULT_PROPERTY_ADDRESS })
        }
        val encoded = obj.toString()
        prefs.edit {
            if (!flatId.isNullOrBlank()) {
                putString("$KEY_BY_FLAT_PREFIX$flatId", encoded)
            }
            if (flatNumber.isNotBlank()) {
                putString(buildUnitKey(propertyId, unitCategory, flatNumber), encoded)
            }
            if (propertyId.isNotBlank()) {
                if (details.landlordDetails.isNotBlank()) {
                    putString("$KEY_PROP_LANDLORD_PREFIX$propertyId", details.landlordDetails.trim())
                }
                if (details.propertyAddress.isNotBlank()) {
                    putString("$KEY_PROP_ADDRESS_PREFIX$propertyId", details.propertyAddress.trim())
                }
            }
        }
    }
}
