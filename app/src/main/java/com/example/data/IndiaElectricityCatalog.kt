package com.example.data

import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import kotlin.math.roundToLong

data class TariffSlab(
    val upToUnits: Long?, // null means unlimited upper bound
    val ratePerUnit: Double
)

data class ElectricityDiscom(
    val id: String,
    val shortName: String,
    val fullName: String,
    val stateName: String,
    val placesCovered: List<String>,
    val consumerIdLabel: String,
    val portalUrl: String,
    val domesticSlabs: List<TariffSlab>,
    val domesticFixedCharge: Double,
    val dutyPerUnit: Double,
    val commercialRatePerUnit: Double,
    val commercialFixedCharge: Double
)

data class ElectricityBillBreakdown(
    val discom: ElectricityDiscom,
    val units: Long,
    val energyCharges: Long,
    val fixedAndDuty: Long,
    val totalBill: Long,
    val tariffCategoryLabel: String
)

object IndiaElectricityCatalog {

    val ALL_INDIA_STANDARD = ElectricityDiscom(
        id = "ALL_INDIA_STANDARD",
        shortName = "All-India BBPS",
        fullName = "All-India Common Electricity Board (BBPS Standard)",
        stateName = "All India",
        placesCovered = listOf("All States", "All Cities", "Pan India", "Universal", "BBPS"),
        consumerIdLabel = "Consumer / CA / USC No",
        portalUrl = "https://paytm.com/electricity-bill-payment",
        domesticSlabs = listOf(
            TariffSlab(100L, 4.00),
            TariffSlab(200L, 5.50),
            TariffSlab(300L, 7.25),
            TariffSlab(null, 8.75)
        ),
        domesticFixedCharge = 100.0,
        dutyPerUnit = 0.10,
        commercialRatePerUnit = 9.50,
        commercialFixedCharge = 220.0
    )

    val allDiscoms: List<ElectricityDiscom> = listOf(
        ALL_INDIA_STANDARD,

        // Andhra Pradesh
        ElectricityDiscom(
            id = "APSPDCL",
            shortName = "APSPDCL",
            fullName = "Southern Power Distribution Company of AP",
            stateName = "Andhra Pradesh",
            placesCovered = listOf("Tirupati", "Nellore", "Chittoor", "Kadapa", "Kurnool", "Anantapur", "Ongole"),
            consumerIdLabel = "Service / USC No",
            portalUrl = "https://www.apspdcl.in/",
            domesticSlabs = listOf(TariffSlab(75L, 2.65), TariffSlab(150L, 4.50), TariffSlab(225L, 6.95), TariffSlab(null, 9.25)),
            domesticFixedCharge = 85.0,
            dutyPerUnit = 0.06,
            commercialRatePerUnit = 9.80,
            commercialFixedCharge = 200.0
        ),
        ElectricityDiscom(
            id = "APEPDCL",
            shortName = "APEPDCL",
            fullName = "Eastern Power Distribution Company of AP",
            stateName = "Andhra Pradesh",
            placesCovered = listOf("Visakhapatnam", "Vizag", "Rajahmundry", "Kakinada", "Srikakulam", "Vizianagaram", "Eluru"),
            consumerIdLabel = "Service / USC No",
            portalUrl = "https://www.apeasternpower.com/",
            domesticSlabs = listOf(TariffSlab(75L, 2.65), TariffSlab(150L, 4.50), TariffSlab(225L, 6.95), TariffSlab(null, 9.25)),
            domesticFixedCharge = 85.0,
            dutyPerUnit = 0.06,
            commercialRatePerUnit = 9.80,
            commercialFixedCharge = 200.0
        ),
        ElectricityDiscom(
            id = "APCPDCL",
            shortName = "APCPDCL",
            fullName = "Central Power Distribution Corporation of AP",
            stateName = "Andhra Pradesh",
            placesCovered = listOf("Vijayawada", "Guntur", "Amaravati", "Tenali", "Machilipatnam", "Prakasam"),
            consumerIdLabel = "Service / USC No",
            portalUrl = "https://www.apcpdcl.in/",
            domesticSlabs = listOf(TariffSlab(75L, 2.65), TariffSlab(150L, 4.50), TariffSlab(225L, 6.95), TariffSlab(null, 9.25)),
            domesticFixedCharge = 85.0,
            dutyPerUnit = 0.06,
            commercialRatePerUnit = 9.80,
            commercialFixedCharge = 200.0
        ),

        // Arunachal Pradesh
        ElectricityDiscom(
            id = "DOP_ARUNACHAL",
            shortName = "Arunachal Power",
            fullName = "Department of Power, Arunachal Pradesh",
            stateName = "Arunachal Pradesh",
            placesCovered = listOf("Itanagar", "Naharlagun", "Tawang", "Pasighat", "Ziro"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.arpdop.gov.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.00), TariffSlab(200L, 4.75), TariffSlab(null, 5.50)),
            domesticFixedCharge = 50.0,
            dutyPerUnit = 0.05,
            commercialRatePerUnit = 6.80,
            commercialFixedCharge = 120.0
        ),

        // Assam
        ElectricityDiscom(
            id = "APDCL",
            shortName = "APDCL",
            fullName = "Assam Power Distribution Company Limited",
            stateName = "Assam",
            placesCovered = listOf("Guwahati", "Silchar", "Dibrugarh", "Jorhat", "Tezpur", "Tinsukia", "Nagaon"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.apdcl.org/",
            domesticSlabs = listOf(TariffSlab(120L, 5.90), TariffSlab(240L, 7.20), TariffSlab(null, 8.40)),
            domesticFixedCharge = 70.0,
            dutyPerUnit = 0.10,
            commercialRatePerUnit = 9.10,
            commercialFixedCharge = 190.0
        ),

        // Bihar
        ElectricityDiscom(
            id = "NBPDCL",
            shortName = "NBPDCL",
            fullName = "North Bihar Power Distribution Company",
            stateName = "Bihar",
            placesCovered = listOf("Muzaffarpur", "Darbhanga", "Purnia", "Begusarai", "Chapra", "Saharsa", "Motihari"),
            consumerIdLabel = "CA Number",
            portalUrl = "https://www.nbpdcl.co.in/",
            domesticSlabs = listOf(TariffSlab(100L, 6.10), TariffSlab(200L, 6.95), TariffSlab(null, 8.05)),
            domesticFixedCharge = 80.0,
            dutyPerUnit = 0.12,
            commercialRatePerUnit = 9.20,
            commercialFixedCharge = 220.0
        ),
        ElectricityDiscom(
            id = "SBPDCL",
            shortName = "SBPDCL",
            fullName = "South Bihar Power Distribution Company",
            stateName = "Bihar",
            placesCovered = listOf("Patna", "Gaya", "Bhagalpur", "Bihar Sharif", "Arrah", "Munger", "Sasaram"),
            consumerIdLabel = "CA Number",
            portalUrl = "https://www.sbpdcl.co.in/",
            domesticSlabs = listOf(TariffSlab(100L, 6.10), TariffSlab(200L, 6.95), TariffSlab(null, 8.05)),
            domesticFixedCharge = 80.0,
            dutyPerUnit = 0.12,
            commercialRatePerUnit = 9.20,
            commercialFixedCharge = 220.0
        ),

        // Chhattisgarh
        ElectricityDiscom(
            id = "CSPDCL",
            shortName = "CSPDCL",
            fullName = "Chhattisgarh State Power Distribution Company",
            stateName = "Chhattisgarh",
            placesCovered = listOf("Raipur", "Bilaspur", "Bhilai", "Durg", "Korba", "Rajnandgaon", "Jagdalpur"),
            consumerIdLabel = "BP Number",
            portalUrl = "https://cspdcl.co.in/",
            domesticSlabs = listOf(TariffSlab(100L, 3.90), TariffSlab(200L, 4.30), TariffSlab(400L, 5.70), TariffSlab(null, 7.60)),
            domesticFixedCharge = 70.0,
            dutyPerUnit = 0.10,
            commercialRatePerUnit = 8.40,
            commercialFixedCharge = 180.0
        ),

        // Delhi
        ElectricityDiscom(
            id = "BSES_RAJDHANI",
            shortName = "BSES Rajdhani",
            fullName = "BSES Rajdhani Power Limited (BRPL)",
            stateName = "Delhi",
            placesCovered = listOf("New Delhi", "South Delhi", "West Delhi", "Dwarka", "Saket", "Janakpuri", "Vasant Kunj", "Hauz Khas"),
            consumerIdLabel = "CA Number",
            portalUrl = "https://www.bsesdelhi.com/web/brpl",
            domesticSlabs = listOf(TariffSlab(200L, 3.00), TariffSlab(400L, 4.50), TariffSlab(800L, 6.50), TariffSlab(null, 8.00)),
            domesticFixedCharge = 125.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 8.50,
            commercialFixedCharge = 250.0
        ),
        ElectricityDiscom(
            id = "BSES_YAMUNA",
            shortName = "BSES Yamuna",
            fullName = "BSES Yamuna Power Limited (BYPL)",
            stateName = "Delhi",
            placesCovered = listOf("East Delhi", "Central Delhi", "Laxmi Nagar", "Mayur Vihar", "Shahdara", "Karol Bagh", "Chandni Chowk"),
            consumerIdLabel = "CA Number",
            portalUrl = "https://www.bsesdelhi.com/web/bypl",
            domesticSlabs = listOf(TariffSlab(200L, 3.00), TariffSlab(400L, 4.50), TariffSlab(800L, 6.50), TariffSlab(null, 8.00)),
            domesticFixedCharge = 125.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 8.50,
            commercialFixedCharge = 250.0
        ),
        ElectricityDiscom(
            id = "TPDDL",
            shortName = "Tata Power-DDL",
            fullName = "Tata Power Delhi Distribution Limited",
            stateName = "Delhi",
            placesCovered = listOf("North Delhi", "North West Delhi", "Rohini", "Pitampura", "Model Town", "Civil Lines", "Narela", "Delhi"),
            consumerIdLabel = "CA Number",
            portalUrl = "https://www.tatapower-ddl.com/",
            domesticSlabs = listOf(TariffSlab(200L, 3.00), TariffSlab(400L, 4.50), TariffSlab(800L, 6.50), TariffSlab(null, 8.00)),
            domesticFixedCharge = 125.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 8.50,
            commercialFixedCharge = 250.0
        ),
        ElectricityDiscom(
            id = "NDMC",
            shortName = "NDMC",
            fullName = "New Delhi Municipal Council Electricity",
            stateName = "Delhi",
            placesCovered = listOf("Connaught Place", "Lutyens Delhi", "Chanakyapuri", "Lodhi Road", "Khan Market"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.ndmc.gov.in/",
            domesticSlabs = listOf(TariffSlab(200L, 3.00), TariffSlab(400L, 4.50), TariffSlab(null, 7.00)),
            domesticFixedCharge = 125.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 8.50,
            commercialFixedCharge = 250.0
        ),

        // Goa
        ElectricityDiscom(
            id = "GOA_ED",
            shortName = "Goa Electricity",
            fullName = "Electricity Department, Government of Goa",
            stateName = "Goa",
            placesCovered = listOf("Panaji", "Margao", "Vasco da Gama", "Mapusa", "Ponda", "Calangute", "North Goa", "South Goa"),
            consumerIdLabel = "CA / Installation No",
            portalUrl = "https://www.goaelectricity.gov.in/",
            domesticSlabs = listOf(TariffSlab(100L, 1.90), TariffSlab(200L, 2.80), TariffSlab(300L, 3.70), TariffSlab(null, 5.10)),
            domesticFixedCharge = 60.0,
            dutyPerUnit = 0.08,
            commercialRatePerUnit = 6.20,
            commercialFixedCharge = 150.0
        ),

        // Gujarat
        ElectricityDiscom(
            id = "UGVCL",
            shortName = "UGVCL",
            fullName = "Uttar Gujarat Vij Company Limited",
            stateName = "Gujarat",
            placesCovered = listOf("Gandhinagar", "Mehsana", "Palanpur", "Himatnagar", "Patan", "Sabarkantha", "North Gujarat"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.ugvcl.com/",
            domesticSlabs = listOf(TariffSlab(50L, 3.05), TariffSlab(100L, 3.50), TariffSlab(250L, 4.15), TariffSlab(null, 5.20)),
            domesticFixedCharge = 70.0,
            dutyPerUnit = 0.20,
            commercialRatePerUnit = 6.80,
            commercialFixedCharge = 160.0
        ),
        ElectricityDiscom(
            id = "DGVCL",
            shortName = "DGVCL",
            fullName = "Dakshin Gujarat Vij Company Limited",
            stateName = "Gujarat",
            placesCovered = listOf("Surat Rural", "Valsad", "Vapi", "Navsari", "Bharuch", "Ankleshwar", "South Gujarat"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.dgvcl.com/",
            domesticSlabs = listOf(TariffSlab(50L, 3.05), TariffSlab(100L, 3.50), TariffSlab(250L, 4.15), TariffSlab(null, 5.20)),
            domesticFixedCharge = 70.0,
            dutyPerUnit = 0.20,
            commercialRatePerUnit = 6.80,
            commercialFixedCharge = 160.0
        ),
        ElectricityDiscom(
            id = "MGVCL",
            shortName = "MGVCL",
            fullName = "Madhya Gujarat Vij Company Limited",
            stateName = "Gujarat",
            placesCovered = listOf("Vadodara", "Baroda", "Anand", "Nadiad", "Godhra", "Dahod", "Central Gujarat"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.mgvcl.com/",
            domesticSlabs = listOf(TariffSlab(50L, 3.05), TariffSlab(100L, 3.50), TariffSlab(250L, 4.15), TariffSlab(null, 5.20)),
            domesticFixedCharge = 70.0,
            dutyPerUnit = 0.20,
            commercialRatePerUnit = 6.80,
            commercialFixedCharge = 160.0
        ),
        ElectricityDiscom(
            id = "PGVCL",
            shortName = "PGVCL",
            fullName = "Paschim Gujarat Vij Company Limited",
            stateName = "Gujarat",
            placesCovered = listOf("Rajkot", "Jamnagar", "Bhavnagar", "Junagadh", "Bhuj", "Kutch", "Morbi", "Porbandar"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.pgvcl.com/",
            domesticSlabs = listOf(TariffSlab(50L, 3.05), TariffSlab(100L, 3.50), TariffSlab(250L, 4.15), TariffSlab(null, 5.20)),
            domesticFixedCharge = 70.0,
            dutyPerUnit = 0.20,
            commercialRatePerUnit = 6.80,
            commercialFixedCharge = 160.0
        ),
        ElectricityDiscom(
            id = "TORRENT_GUJARAT",
            shortName = "Torrent Power",
            fullName = "Torrent Power (Ahmedabad / Gandhinagar / Surat)",
            stateName = "Gujarat",
            placesCovered = listOf("Ahmedabad", "Surat", "Gandhinagar City", "Bhiwandi", "Agra"),
            consumerIdLabel = "Service No",
            portalUrl = "https://connect.torrentpower.com/",
            domesticSlabs = listOf(TariffSlab(50L, 3.20), TariffSlab(200L, 3.95), TariffSlab(null, 5.00)),
            domesticFixedCharge = 85.0,
            dutyPerUnit = 0.25,
            commercialRatePerUnit = 7.40,
            commercialFixedCharge = 180.0
        ),

        // Haryana
        ElectricityDiscom(
            id = "DHBVN",
            shortName = "DHBVN",
            fullName = "Dakshin Haryana Bijli Vitran Nigam",
            stateName = "Haryana",
            placesCovered = listOf("Gurugram", "Gurgaon", "Faridabad", "Hisar", "Rewari", "Bhiwani", "Sirsa", "Palwal"),
            consumerIdLabel = "Account No",
            portalUrl = "https://epayment.dhbvn.org.in/",
            domesticSlabs = listOf(TariffSlab(100L, 2.75), TariffSlab(250L, 5.25), TariffSlab(500L, 6.30), TariffSlab(null, 7.10)),
            domesticFixedCharge = 100.0,
            dutyPerUnit = 0.12,
            commercialRatePerUnit = 8.10,
            commercialFixedCharge = 200.0
        ),
        ElectricityDiscom(
            id = "UHBVN",
            shortName = "UHBVN",
            fullName = "Uttar Haryana Bijli Vitran Nigam",
            stateName = "Haryana",
            placesCovered = listOf("Panchkula", "Ambala", "Karnal", "Panipat", "Sonipat", "Rohtak", "Kurukshetra", "Yamunanagar"),
            consumerIdLabel = "Account No",
            portalUrl = "https://epayment.uhbvn.org.in/",
            domesticSlabs = listOf(TariffSlab(100L, 2.75), TariffSlab(250L, 5.25), TariffSlab(500L, 6.30), TariffSlab(null, 7.10)),
            domesticFixedCharge = 100.0,
            dutyPerUnit = 0.12,
            commercialRatePerUnit = 8.10,
            commercialFixedCharge = 200.0
        ),

        // Himachal Pradesh
        ElectricityDiscom(
            id = "HPSEBL",
            shortName = "HPSEBL",
            fullName = "Himachal Pradesh State Electricity Board",
            stateName = "Himachal Pradesh",
            placesCovered = listOf("Shimla", "Manali", "Dharamshala", "Solan", "Mandi", "Kullu", "Kangra", "Baddi"),
            consumerIdLabel = "Consumer ID",
            portalUrl = "https://www.hpseb.in/",
            domesticSlabs = listOf(TariffSlab(125L, 2.50), TariffSlab(300L, 4.90), TariffSlab(null, 5.65)),
            domesticFixedCharge = 65.0,
            dutyPerUnit = 0.08,
            commercialRatePerUnit = 6.90,
            commercialFixedCharge = 140.0
        ),

        // Jharkhand
        ElectricityDiscom(
            id = "JBVNL",
            shortName = "JBVNL",
            fullName = "Jharkhand Bijli Vitran Nigam Limited",
            stateName = "Jharkhand",
            placesCovered = listOf("Ranchi", "Dhanbad", "Jamshedpur", "Bokaro", "Hazaribagh", "Deoghar", "Giridih"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://suvidha.jbvnl.co.in/",
            domesticSlabs = listOf(TariffSlab(100L, 3.00), TariffSlab(200L, 6.30), TariffSlab(null, 7.25)),
            domesticFixedCharge = 75.0,
            dutyPerUnit = 0.10,
            commercialRatePerUnit = 8.20,
            commercialFixedCharge = 180.0
        ),

        // Karnataka
        ElectricityDiscom(
            id = "BESCOM",
            shortName = "BESCOM",
            fullName = "Bangalore Electricity Supply Company",
            stateName = "Karnataka",
            placesCovered = listOf("Bengaluru", "Bangalore", "Tumakuru", "Kolar", "Davangere", "Chikkaballapur", "Ramanagara", "Whitefield", "Electronic City"),
            consumerIdLabel = "Account ID / RR No",
            portalUrl = "https://www.bescom.co.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.75), TariffSlab(200L, 6.75), TariffSlab(null, 7.60)),
            domesticFixedCharge = 120.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 9.40,
            commercialFixedCharge = 220.0
        ),
        ElectricityDiscom(
            id = "MESCOM",
            shortName = "MESCOM",
            fullName = "Mangalore Electricity Supply Company",
            stateName = "Karnataka",
            placesCovered = listOf("Mangaluru", "Mangalore", "Udupi", "Shivamogga", "Chikkamagaluru"),
            consumerIdLabel = "Account ID / RR No",
            portalUrl = "https://www.mescom.karnataka.gov.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.75), TariffSlab(200L, 6.75), TariffSlab(null, 7.60)),
            domesticFixedCharge = 120.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 9.40,
            commercialFixedCharge = 220.0
        ),
        ElectricityDiscom(
            id = "HESCOM",
            shortName = "HESCOM",
            fullName = "Hubli Electricity Supply Company",
            stateName = "Karnataka",
            placesCovered = listOf("Hubballi", "Hubli", "Dharwad", "Belagavi", "Belgaum", "Vijayapura", "Karwar", "Gadag"),
            consumerIdLabel = "Account ID / RR No",
            portalUrl = "https://www.hescom.karnataka.gov.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.75), TariffSlab(200L, 6.75), TariffSlab(null, 7.60)),
            domesticFixedCharge = 120.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 9.40,
            commercialFixedCharge = 220.0
        ),
        ElectricityDiscom(
            id = "GESCOM",
            shortName = "GESCOM",
            fullName = "Gulbarga Electricity Supply Company",
            stateName = "Karnataka",
            placesCovered = listOf("Kalaburagi", "Gulbarga", "Ballari", "Bellary", "Bidar", "Raichur", "Koppal", "Yadgir"),
            consumerIdLabel = "Account ID / RR No",
            portalUrl = "https://www.gescom.karnataka.gov.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.75), TariffSlab(200L, 6.75), TariffSlab(null, 7.60)),
            domesticFixedCharge = 120.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 9.40,
            commercialFixedCharge = 220.0
        ),
        ElectricityDiscom(
            id = "CESC_MYSURU",
            shortName = "CESC Mysuru",
            fullName = "Chamundeshwari Electricity Supply Corp",
            stateName = "Karnataka",
            placesCovered = listOf("Mysuru", "Mysore", "Mandya", "Hassan", "Madikeri", "Kodagu", "Chamarajanagar"),
            consumerIdLabel = "Account ID / RR No",
            portalUrl = "https://www.cescmysore.karnataka.gov.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.75), TariffSlab(200L, 6.75), TariffSlab(null, 7.60)),
            domesticFixedCharge = 120.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 9.40,
            commercialFixedCharge = 220.0
        ),

        // Kerala
        ElectricityDiscom(
            id = "KSEB",
            shortName = "KSEB",
            fullName = "Kerala State Electricity Board",
            stateName = "Kerala",
            placesCovered = listOf("Kochi", "Cochin", "Thiruvananthapuram", "Trivandrum", "Kozhikode", "Thrissur", "Kollam", "Kannur", "Kottayam"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://wss.kseb.in/",
            domesticSlabs = listOf(TariffSlab(100L, 3.70), TariffSlab(200L, 5.40), TariffSlab(300L, 7.10), TariffSlab(null, 8.50)),
            domesticFixedCharge = 90.0,
            dutyPerUnit = 0.12,
            commercialRatePerUnit = 9.30,
            commercialFixedCharge = 200.0
        ),

        // Madhya Pradesh
        ElectricityDiscom(
            id = "MPMKVVCL",
            shortName = "MPMKVVCL",
            fullName = "Madhya Pradesh Madhya Kshetra Vidyut Vitaran",
            stateName = "Madhya Pradesh",
            placesCovered = listOf("Bhopal", "Gwalior", "Morena", "Vidisha", "Itarsi", "Hoshangabad", "Betul"),
            consumerIdLabel = "IVRS / Consumer No",
            portalUrl = "https://portal.mpcz.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.25), TariffSlab(200L, 5.90), TariffSlab(300L, 6.60), TariffSlab(null, 7.40)),
            domesticFixedCharge = 95.0,
            dutyPerUnit = 0.12,
            commercialRatePerUnit = 8.90,
            commercialFixedCharge = 200.0
        ),
        ElectricityDiscom(
            id = "MPPKVVCL",
            shortName = "MPPKVVCL",
            fullName = "Madhya Pradesh Paschim Kshetra Vidyut Vitaran",
            stateName = "Madhya Pradesh",
            placesCovered = listOf("Indore", "Ujjain", "Dewas", "Ratlam", "Khandwa", "Mandsaur", "Neemuch"),
            consumerIdLabel = "IVRS / Consumer No",
            portalUrl = "https://www.mpwz.co.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.25), TariffSlab(200L, 5.90), TariffSlab(300L, 6.60), TariffSlab(null, 7.40)),
            domesticFixedCharge = 95.0,
            dutyPerUnit = 0.12,
            commercialRatePerUnit = 8.90,
            commercialFixedCharge = 200.0
        ),
        ElectricityDiscom(
            id = "MPPOKVVCL",
            shortName = "MPPoKVVCL",
            fullName = "Madhya Pradesh Poorv Kshetra Vidyut Vitaran",
            stateName = "Madhya Pradesh",
            placesCovered = listOf("Jabalpur", "Rewa", "Satna", "Sagar", "Katni", "Chhindwara", "Singrauli"),
            consumerIdLabel = "IVRS / Consumer No",
            portalUrl = "https://www.mpez.co.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.25), TariffSlab(200L, 5.90), TariffSlab(300L, 6.60), TariffSlab(null, 7.40)),
            domesticFixedCharge = 95.0,
            dutyPerUnit = 0.12,
            commercialRatePerUnit = 8.90,
            commercialFixedCharge = 200.0
        ),

        // Maharashtra
        ElectricityDiscom(
            id = "MSEDCL",
            shortName = "MSEDCL",
            fullName = "Maharashtra State Electricity Distribution (Mahavitaran)",
            stateName = "Maharashtra",
            placesCovered = listOf("Pune", "Nagpur", "Thane", "Navi Mumbai", "Nashik", "Aurangabad", "Solapur", "Kolhapur", "Pimpri-Chinchwad", "Kalyan"),
            consumerIdLabel = "Consumer No (12-digit)",
            portalUrl = "https://www.mahadiscom.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.41), TariffSlab(300L, 9.64), TariffSlab(500L, 12.83), TariffSlab(null, 14.33)),
            domesticFixedCharge = 128.0,
            dutyPerUnit = 0.25,
            commercialRatePerUnit = 12.20,
            commercialFixedCharge = 350.0
        ),
        ElectricityDiscom(
            id = "ADANI_MUMBAI",
            shortName = "Adani Mumbai",
            fullName = "Adani Electricity Mumbai Limited",
            stateName = "Maharashtra",
            placesCovered = listOf("Mumbai", "Mumbai Suburbs", "Andheri", "Bandra", "Borivali", "Malad", "Kandivali", "Powai", "Mira Road"),
            consumerIdLabel = "Account No",
            portalUrl = "https://www.adanielectricity.com/",
            domesticSlabs = listOf(TariffSlab(100L, 4.10), TariffSlab(300L, 7.80), TariffSlab(500L, 9.95), TariffSlab(null, 11.40)),
            domesticFixedCharge = 115.0,
            dutyPerUnit = 0.22,
            commercialRatePerUnit = 11.20,
            commercialFixedCharge = 320.0
        ),
        ElectricityDiscom(
            id = "TATA_POWER_MUMBAI",
            shortName = "Tata Power Mumbai",
            fullName = "Tata Power Company Limited (Mumbai)",
            stateName = "Maharashtra",
            placesCovered = listOf("Mumbai", "South Mumbai", "Bandra", "Chembur", "Ghatkopar", "Andheri", "Borivali"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://cp.tatapower.com/",
            domesticSlabs = listOf(TariffSlab(100L, 3.85), TariffSlab(300L, 7.10), TariffSlab(500L, 9.35), TariffSlab(null, 10.80)),
            domesticFixedCharge = 110.0,
            dutyPerUnit = 0.22,
            commercialRatePerUnit = 10.90,
            commercialFixedCharge = 310.0
        ),
        ElectricityDiscom(
            id = "BEST_MUMBAI",
            shortName = "BEST Mumbai",
            fullName = "Brihanmumbai Electric Supply & Transport",
            stateName = "Maharashtra",
            placesCovered = listOf("South Mumbai", "Colaba", "Dadar", "Worli", "Matunga", "Sion", "Mahim", "Lower Parel"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.bestundertaking.net/",
            domesticSlabs = listOf(TariffSlab(100L, 3.90), TariffSlab(300L, 7.40), TariffSlab(500L, 9.60), TariffSlab(null, 11.10)),
            domesticFixedCharge = 110.0,
            dutyPerUnit = 0.22,
            commercialRatePerUnit = 11.00,
            commercialFixedCharge = 300.0
        ),

        // Manipur
        ElectricityDiscom(
            id = "MSPDCL",
            shortName = "MSPDCL",
            fullName = "Manipur State Power Distribution Company",
            stateName = "Manipur",
            placesCovered = listOf("Imphal", "Thoubal", "Churachandpur", "Ukhrul"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.mspdcl.info/",
            domesticSlabs = listOf(TariffSlab(100L, 4.90), TariffSlab(200L, 5.90), TariffSlab(null, 6.80)),
            domesticFixedCharge = 60.0,
            dutyPerUnit = 0.06,
            commercialRatePerUnit = 7.80,
            commercialFixedCharge = 150.0
        ),

        // Meghalaya
        ElectricityDiscom(
            id = "MEPDCL",
            shortName = "MePDCL",
            fullName = "Meghalaya Power Distribution Corporation",
            stateName = "Meghalaya",
            placesCovered = listOf("Shillong", "Tura", "Jowai", "Nongpoh"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.meecl.nic.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.30), TariffSlab(200L, 5.50), TariffSlab(null, 6.75)),
            domesticFixedCharge = 65.0,
            dutyPerUnit = 0.08,
            commercialRatePerUnit = 8.10,
            commercialFixedCharge = 160.0
        ),

        // Mizoram
        ElectricityDiscom(
            id = "MIZORAM_PE",
            shortName = "Mizoram P&E",
            fullName = "Power & Electricity Department, Mizoram",
            stateName = "Mizoram",
            placesCovered = listOf("Aizawl", "Lunglei", "Champhai", "Kolasib"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://power.mizoram.gov.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.60), TariffSlab(200L, 5.80), TariffSlab(null, 6.90)),
            domesticFixedCharge = 60.0,
            dutyPerUnit = 0.06,
            commercialRatePerUnit = 7.90,
            commercialFixedCharge = 150.0
        ),

        // Nagaland
        ElectricityDiscom(
            id = "DOP_NAGALAND",
            shortName = "Nagaland Power",
            fullName = "Department of Power, Nagaland",
            stateName = "Nagaland",
            placesCovered = listOf("Kohima", "Dimapur", "Mokokchung", "Tuensang"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.dopn.gov.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.80), TariffSlab(200L, 6.00), TariffSlab(null, 7.10)),
            domesticFixedCharge = 60.0,
            dutyPerUnit = 0.06,
            commercialRatePerUnit = 8.00,
            commercialFixedCharge = 150.0
        ),

        // Odisha
        ElectricityDiscom(
            id = "TPCODL",
            shortName = "TPCODL",
            fullName = "TP Central Odisha Distribution Limited",
            stateName = "Odisha",
            placesCovered = listOf("Bhubaneswar", "Cuttack", "Puri", "Khordha", "Dhenkanal", "Angul", "Paradip"),
            consumerIdLabel = "CA Number",
            portalUrl = "https://www.tpcentralodisha.com/",
            domesticSlabs = listOf(TariffSlab(50L, 3.00), TariffSlab(200L, 4.80), TariffSlab(400L, 5.80), TariffSlab(null, 6.20)),
            domesticFixedCharge = 60.0,
            dutyPerUnit = 0.10,
            commercialRatePerUnit = 7.60,
            commercialFixedCharge = 160.0
        ),
        ElectricityDiscom(
            id = "TPNODL",
            shortName = "TPNODL",
            fullName = "TP Northern Odisha Distribution Limited",
            stateName = "Odisha",
            placesCovered = listOf("Balasore", "Bhadrak", "Baripada", "Keonjhar", "Jajpur"),
            consumerIdLabel = "CA Number",
            portalUrl = "https://www.tpnorthernodisha.com/",
            domesticSlabs = listOf(TariffSlab(50L, 3.00), TariffSlab(200L, 4.80), TariffSlab(400L, 5.80), TariffSlab(null, 6.20)),
            domesticFixedCharge = 60.0,
            dutyPerUnit = 0.10,
            commercialRatePerUnit = 7.60,
            commercialFixedCharge = 160.0
        ),
        ElectricityDiscom(
            id = "TPSODL",
            shortName = "TPSODL",
            fullName = "TP Southern Odisha Distribution Limited",
            stateName = "Odisha",
            placesCovered = listOf("Berhampur", "Brahmapur", "Koraput", "Rayagada", "Jeypore", "Ganjam"),
            consumerIdLabel = "CA Number",
            portalUrl = "https://www.tpsouthernodisha.com/",
            domesticSlabs = listOf(TariffSlab(50L, 3.00), TariffSlab(200L, 4.80), TariffSlab(400L, 5.80), TariffSlab(null, 6.20)),
            domesticFixedCharge = 60.0,
            dutyPerUnit = 0.10,
            commercialRatePerUnit = 7.60,
            commercialFixedCharge = 160.0
        ),
        ElectricityDiscom(
            id = "TPWODL",
            shortName = "TPWODL",
            fullName = "TP Western Odisha Distribution Limited",
            stateName = "Odisha",
            placesCovered = listOf("Rourkela", "Sambalpur", "Jharsuguda", "Bargarh", "Balangir", "Sundargarh"),
            consumerIdLabel = "CA Number",
            portalUrl = "https://www.tpwesternodisha.com/",
            domesticSlabs = listOf(TariffSlab(50L, 3.00), TariffSlab(200L, 4.80), TariffSlab(400L, 5.80), TariffSlab(null, 6.20)),
            domesticFixedCharge = 60.0,
            dutyPerUnit = 0.10,
            commercialRatePerUnit = 7.60,
            commercialFixedCharge = 160.0
        ),

        // Punjab
        ElectricityDiscom(
            id = "PSPCL",
            shortName = "PSPCL",
            fullName = "Punjab State Power Corporation Limited",
            stateName = "Punjab",
            placesCovered = listOf("Ludhiana", "Amritsar", "Jalandhar", "Patiala", "Mohali", "Bathinda", "Zirakpur", "Pathankot"),
            consumerIdLabel = "Account No",
            portalUrl = "https://billpayment.pspcl.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.19), TariffSlab(300L, 6.64), TariffSlab(null, 7.75)),
            domesticFixedCharge = 90.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 8.40,
            commercialFixedCharge = 210.0
        ),

        // Rajasthan
        ElectricityDiscom(
            id = "JVVNL",
            shortName = "JVVNL",
            fullName = "Jaipur Vidyut Vitran Nigam Limited",
            stateName = "Rajasthan",
            placesCovered = listOf("Jaipur", "Kota", "Alwar", "Bharatpur", "Bhiwadi", "Sawai Madhopur", "Tonk"),
            consumerIdLabel = "K Number",
            portalUrl = "https://energy.rajasthan.gov.in/jvvnl",
            domesticSlabs = listOf(TariffSlab(150L, 4.75), TariffSlab(300L, 6.50), TariffSlab(500L, 7.35), TariffSlab(null, 7.95)),
            domesticFixedCharge = 125.0,
            dutyPerUnit = 0.18,
            commercialRatePerUnit = 9.10,
            commercialFixedCharge = 230.0
        ),
        ElectricityDiscom(
            id = "AVVNL",
            shortName = "AVVNL",
            fullName = "Ajmer Vidyut Vitran Nigam Limited",
            stateName = "Rajasthan",
            placesCovered = listOf("Ajmer", "Udaipur", "Bhilwara", "Sikar", "Jhunjhunu", "Chittorgarh", "Kishangarh"),
            consumerIdLabel = "K Number",
            portalUrl = "https://energy.rajasthan.gov.in/avvnl",
            domesticSlabs = listOf(TariffSlab(150L, 4.75), TariffSlab(300L, 6.50), TariffSlab(500L, 7.35), TariffSlab(null, 7.95)),
            domesticFixedCharge = 125.0,
            dutyPerUnit = 0.18,
            commercialRatePerUnit = 9.10,
            commercialFixedCharge = 230.0
        ),
        ElectricityDiscom(
            id = "JDVVNL",
            shortName = "JdVVNL",
            fullName = "Jodhpur Vidyut Vitran Nigam Limited",
            stateName = "Rajasthan",
            placesCovered = listOf("Jodhpur", "Bikaner", "Sri Ganganagar", "Jaisalmer", "Barmer", "Pali"),
            consumerIdLabel = "K Number",
            portalUrl = "https://energy.rajasthan.gov.in/jdvvnl",
            domesticSlabs = listOf(TariffSlab(150L, 4.75), TariffSlab(300L, 6.50), TariffSlab(500L, 7.35), TariffSlab(null, 7.95)),
            domesticFixedCharge = 125.0,
            dutyPerUnit = 0.18,
            commercialRatePerUnit = 9.10,
            commercialFixedCharge = 230.0
        ),

        // Sikkim
        ElectricityDiscom(
            id = "SIKKIM_POWER",
            shortName = "Sikkim Power",
            fullName = "Power Department, Government of Sikkim",
            stateName = "Sikkim",
            placesCovered = listOf("Gangtok", "Namchi", "Gyalshing", "Mangan"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://sikkimpower.co.in/",
            domesticSlabs = listOf(TariffSlab(100L, 2.50), TariffSlab(200L, 3.80), TariffSlab(null, 4.90)),
            domesticFixedCharge = 50.0,
            dutyPerUnit = 0.05,
            commercialRatePerUnit = 6.40,
            commercialFixedCharge = 130.0
        ),

        // Tamil Nadu
        ElectricityDiscom(
            id = "TANGEDCO",
            shortName = "TANGEDCO",
            fullName = "Tamil Nadu Generation & Distribution (TNPDCL)",
            stateName = "Tamil Nadu",
            placesCovered = listOf("Chennai", "Coimbatore", "Madurai", "Trichy", "Tiruchirappalli", "Salem", "Tirunelveli", "Vellore", "Erode", "Hosur"),
            consumerIdLabel = "Service Connection No",
            portalUrl = "https://www.tangedco.org/",
            domesticSlabs = listOf(TariffSlab(100L, 0.00), TariffSlab(200L, 2.25), TariffSlab(400L, 4.50), TariffSlab(500L, 6.00), TariffSlab(null, 8.20)),
            domesticFixedCharge = 60.0,
            dutyPerUnit = 0.08,
            commercialRatePerUnit = 9.20,
            commercialFixedCharge = 210.0
        ),

        // Telangana
        ElectricityDiscom(
            id = "TGSPDCL",
            shortName = "TGSPDCL",
            fullName = "Telangana Southern Power Distribution Company",
            stateName = "Telangana",
            placesCovered = listOf("Hyderabad", "Secunderabad", "Madhapur", "Gachibowli", "Kukatpally", "LB Nagar", "Rangareddy", "Medchal", "Nalgonda", "Mahabubnagar"),
            consumerIdLabel = "USC Number",
            portalUrl = "https://tgsouthernpower.org/",
            domesticSlabs = listOf(TariffSlab(100L, 3.30), TariffSlab(200L, 4.30), TariffSlab(250L, 7.50), TariffSlab(null, 9.00)),
            domesticFixedCharge = 145.0,
            dutyPerUnit = 0.06,
            commercialRatePerUnit = 9.60,
            commercialFixedCharge = 220.0
        ),
        ElectricityDiscom(
            id = "TGNPDCL",
            shortName = "TGNPDCL",
            fullName = "Telangana Northern Power Distribution Company",
            stateName = "Telangana",
            placesCovered = listOf("Warangal", "Karimnagar", "Nizamabad", "Khammam", "Adilabad", "Ramagundam", "Hanamkonda"),
            consumerIdLabel = "USC Number",
            portalUrl = "https://tgnpdcl.com/",
            domesticSlabs = listOf(TariffSlab(100L, 3.30), TariffSlab(200L, 4.30), TariffSlab(250L, 7.50), TariffSlab(null, 9.00)),
            domesticFixedCharge = 145.0,
            dutyPerUnit = 0.06,
            commercialRatePerUnit = 9.60,
            commercialFixedCharge = 220.0
        ),

        // Tripura
        ElectricityDiscom(
            id = "TSECL",
            shortName = "TSECL",
            fullName = "Tripura State Electricity Corporation",
            stateName = "Tripura",
            placesCovered = listOf("Agartala", "Udaipur", "Dharmanagar", "Kailashahar"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.tsecl.in/",
            domesticSlabs = listOf(TariffSlab(100L, 4.60), TariffSlab(200L, 6.20), TariffSlab(null, 7.30)),
            domesticFixedCharge = 60.0,
            dutyPerUnit = 0.08,
            commercialRatePerUnit = 8.40,
            commercialFixedCharge = 160.0
        ),

        // Uttar Pradesh
        ElectricityDiscom(
            id = "UPPCL",
            shortName = "UPPCL",
            fullName = "Uttar Pradesh Power Corporation (PVVNL / MVVNL / DVVNL / PuVVNL)",
            stateName = "Uttar Pradesh",
            placesCovered = listOf("Lucknow", "Noida", "Ghaziabad", "Kanpur", "Varanasi", "Prayagraj", "Allahabad", "Agra", "Meerut", "Gorakhpur", "Bareilly", "Aligarh"),
            consumerIdLabel = "Account ID (10-digit)",
            portalUrl = "https://consumer.uppcl.org/",
            domesticSlabs = listOf(TariffSlab(100L, 5.50), TariffSlab(150L, 5.50), TariffSlab(300L, 6.00), TariffSlab(null, 6.50)),
            domesticFixedCharge = 110.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 8.75,
            commercialFixedCharge = 240.0
        ),
        ElectricityDiscom(
            id = "NPCL",
            shortName = "NPCL",
            fullName = "Noida Power Company Limited (Greater Noida)",
            stateName = "Uttar Pradesh",
            placesCovered = listOf("Greater Noida", "Greater Noida West", "Noida Extension", "Knowledge Park", "Surajpur"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://www.noidapower.com/",
            domesticSlabs = listOf(TariffSlab(100L, 5.50), TariffSlab(300L, 6.00), TariffSlab(null, 6.50)),
            domesticFixedCharge = 110.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 8.75,
            commercialFixedCharge = 240.0
        ),

        // Uttarakhand
        ElectricityDiscom(
            id = "UPCL",
            shortName = "UPCL",
            fullName = "Uttarakhand Power Corporation Limited",
            stateName = "Uttarakhand",
            placesCovered = listOf("Dehradun", "Haridwar", "Roorkee", "Haldwani", "Nainital", "Rishikesh", "Rudrapur", "Kashipur"),
            consumerIdLabel = "SC / Connection No",
            portalUrl = "https://wss.upcl.org/",
            domesticSlabs = listOf(TariffSlab(100L, 3.40), TariffSlab(200L, 4.90), TariffSlab(400L, 6.70), TariffSlab(null, 7.35)),
            domesticFixedCharge = 80.0,
            dutyPerUnit = 0.10,
            commercialRatePerUnit = 7.90,
            commercialFixedCharge = 180.0
        ),

        // West Bengal
        ElectricityDiscom(
            id = "WBSEDCL",
            shortName = "WBSEDCL",
            fullName = "West Bengal State Electricity Distribution",
            stateName = "West Bengal",
            placesCovered = listOf("Salt Lake", "New Town", "Siliguri", "Durgapur", "Asansol", "Howrah Rural", "Kharagpur", "Darjeeling", "Haldia"),
            consumerIdLabel = "Consumer ID",
            portalUrl = "https://www.wbsedcl.in/",
            domesticSlabs = listOf(TariffSlab(102L, 5.30), TariffSlab(180L, 6.00), TariffSlab(300L, 7.10), TariffSlab(null, 8.95)),
            domesticFixedCharge = 90.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 9.40,
            commercialFixedCharge = 220.0
        ),
        ElectricityDiscom(
            id = "CESC_KOLKATA",
            shortName = "CESC Kolkata",
            fullName = "Calcutta Electric Supply Corporation",
            stateName = "West Bengal",
            placesCovered = listOf("Kolkata", "Calcutta", "Howrah", "Ballygunge", "Park Street", "Behala", "Dum Dum", "Tollygunge"),
            consumerIdLabel = "Customer ID",
            portalUrl = "https://www.cesc.co.in/",
            domesticSlabs = listOf(TariffSlab(100L, 5.45), TariffSlab(200L, 6.85), TariffSlab(300L, 7.65), TariffSlab(null, 9.10)),
            domesticFixedCharge = 95.0,
            dutyPerUnit = 0.15,
            commercialRatePerUnit = 9.60,
            commercialFixedCharge = 230.0
        ),

        // Union Territories
        ElectricityDiscom(
            id = "CHANDIGARH_ED",
            shortName = "Chandigarh Power",
            fullName = "Electricity Department, UT Chandigarh",
            stateName = "Chandigarh",
            placesCovered = listOf("Chandigarh", "Sector 17", "Sector 22", "Manimajra"),
            consumerIdLabel = "Account No",
            portalUrl = "https://chdpower.gov.in/",
            domesticSlabs = listOf(TariffSlab(150L, 2.75), TariffSlab(400L, 4.25), TariffSlab(null, 4.65)),
            domesticFixedCharge = 55.0,
            dutyPerUnit = 0.08,
            commercialRatePerUnit = 6.20,
            commercialFixedCharge = 150.0
        ),
        ElectricityDiscom(
            id = "JKPDD",
            shortName = "JPDCL / KPDCL",
            fullName = "Jammu & Kashmir Power Distribution",
            stateName = "Jammu & Kashmir",
            placesCovered = listOf("Jammu", "Srinagar", "Udhampur", "Anantnag", "Baramulla", "Katra"),
            consumerIdLabel = "Consumer Code",
            portalUrl = "https://billsahuliyat.jkpdd.net/",
            domesticSlabs = listOf(TariffSlab(200L, 2.50), TariffSlab(400L, 3.90), TariffSlab(null, 4.40)),
            domesticFixedCharge = 50.0,
            dutyPerUnit = 0.08,
            commercialRatePerUnit = 6.50,
            commercialFixedCharge = 140.0
        ),
        ElectricityDiscom(
            id = "LADAKH_PDD",
            shortName = "Ladakh Power",
            fullName = "Power Development Department, UT Ladakh",
            stateName = "Ladakh",
            placesCovered = listOf("Leh", "Kargil"),
            consumerIdLabel = "Consumer Code",
            portalUrl = "https://ladakh.nic.in/",
            domesticSlabs = listOf(TariffSlab(200L, 2.40), TariffSlab(null, 3.80)),
            domesticFixedCharge = 45.0,
            dutyPerUnit = 0.05,
            commercialRatePerUnit = 5.90,
            commercialFixedCharge = 120.0
        ),
        ElectricityDiscom(
            id = "PUDUCHERRY_ED",
            shortName = "Puducherry PED",
            fullName = "Electricity Department, Puducherry",
            stateName = "Puducherry",
            placesCovered = listOf("Puducherry", "Pondicherry", "Karaikal", "Mahe", "Yanam"),
            consumerIdLabel = "Policy / Service No",
            portalUrl = "https://electricity.py.gov.in/",
            domesticSlabs = listOf(TariffSlab(100L, 2.25), TariffSlab(200L, 3.25), TariffSlab(300L, 5.40), TariffSlab(null, 6.80)),
            domesticFixedCharge = 55.0,
            dutyPerUnit = 0.06,
            commercialRatePerUnit = 7.80,
            commercialFixedCharge = 160.0
        ),
        ElectricityDiscom(
            id = "DNHPDCL",
            shortName = "DNHPDCL / DD",
            fullName = "DNH & Daman and Diu Power Distribution",
            stateName = "Dadra & Nagar Haveli and Daman & Diu",
            placesCovered = listOf("Silvassa", "Daman", "Diu"),
            consumerIdLabel = "Service No",
            portalUrl = "https://www.dnhpdcl.in/",
            domesticSlabs = listOf(TariffSlab(100L, 2.30), TariffSlab(200L, 3.10), TariffSlab(null, 4.10)),
            domesticFixedCharge = 50.0,
            dutyPerUnit = 0.06,
            commercialRatePerUnit = 5.80,
            commercialFixedCharge = 140.0
        ),
        ElectricityDiscom(
            id = "ANDAMAN_ED",
            shortName = "Andaman Power",
            fullName = "Electricity Department, Andaman & Nicobar",
            stateName = "Andaman & Nicobar Islands",
            placesCovered = listOf("Port Blair", "Sri Vijaya Puram", "Havelock", "Diglipur"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://vidyut.andaman.gov.in/",
            domesticSlabs = listOf(TariffSlab(100L, 2.60), TariffSlab(200L, 5.10), TariffSlab(null, 6.80)),
            domesticFixedCharge = 50.0,
            dutyPerUnit = 0.05,
            commercialRatePerUnit = 8.50,
            commercialFixedCharge = 150.0
        ),
        ElectricityDiscom(
            id = "LAKSHADWEEP_ED",
            shortName = "Lakshadweep Power",
            fullName = "Department of Electricity, Lakshadweep",
            stateName = "Lakshadweep",
            placesCovered = listOf("Kavaratti", "Agatti", "Minicoy", "Amini"),
            consumerIdLabel = "Consumer No",
            portalUrl = "https://lakshadweep.gov.in/",
            domesticSlabs = listOf(TariffSlab(100L, 2.40), TariffSlab(200L, 4.20), TariffSlab(null, 5.80)),
            domesticFixedCharge = 45.0,
            dutyPerUnit = 0.05,
            commercialRatePerUnit = 7.40,
            commercialFixedCharge = 140.0
        )
    )

    val allStates: List<String> by lazy {
        allDiscoms
            .map { it.stateName }
            .distinct()
            .sortedWith(compareBy<String> { if (it == "All India") 0 else 1 }.thenBy { it })
    }

    fun findById(boardId: String): ElectricityDiscom? {
        val clean = boardId.trim()
        if (clean.isEmpty()) return null
        return allDiscoms.firstOrNull { it.id.equals(clean, ignoreCase = true) }
    }

    fun discomsForState(stateName: String): List<ElectricityDiscom> {
        val clean = stateName.trim()
        if (clean.isEmpty() || clean.equals("All States", ignoreCase = true)) return allDiscoms
        return allDiscoms.filter { it.stateName.equals(clean, ignoreCase = true) }
    }

    val TGSPDCL: ElectricityDiscom by lazy {
        findById("TGSPDCL") ?: ALL_INDIA_STANDARD
    }

    /**
     * Common current bills are fetched directly from TGSPDCL (Telangana Southern Power
     * Distribution Company Limited) using the building's Common USC Number.
     */
    fun resolveForCommonCurrentBill(): ElectricityDiscom = TGSPDCL

    /**
     * Resolves the active electricity board for a property:
     * 1. Explicit saved `electricityBoardId`
     * 2. Explicit saved `electricityState`
     * 3. Auto-match from property `address` / `name` (city, town, or state name anywhere in India)
     * 4. Fallback to [ALL_INDIA_STANDARD] so every Indian user gets a pan-India default.
     */
    fun resolveForProperty(property: PropertyConfig): ElectricityDiscom {
        findById(property.electricityBoardId)?.let { return it }

        if (property.electricityState.isNotBlank()) {
            discomsForState(property.electricityState).firstOrNull()?.let { return it }
        }

        val combinedLocation = "${property.address} ${property.subTitle} ${property.name}".lowercase()
        if (combinedLocation.isNotBlank()) {
            fun containsWord(haystack: String, needle: String): Boolean {
                val pattern = Regex("(?<![a-z0-9])${Regex.escape(needle.lowercase())}(?![a-z0-9])")
                return pattern.containsMatchIn(haystack)
            }
            // Exact place/city word match first
            allDiscoms.filter { it.id != ALL_INDIA_STANDARD.id }.forEach { discom ->
                if (discom.placesCovered.any { place ->
                        place.length >= 3 && containsWord(combinedLocation, place)
                    }
                ) {
                    return discom
                }
            }
            // State name word match second
            allDiscoms.filter { it.id != ALL_INDIA_STANDARD.id }.forEach { discom ->
                if (containsWord(combinedLocation, discom.stateName)) {
                    return discom
                }
            }
        }

        return ALL_INDIA_STANDARD
    }

    /**
     * Searches electricity boards across all Indian states, cities, places, board short names, and full names.
     * Ranks exact city/state/board matches above prefix matches and partial substring matches.
     */
    fun searchDiscoms(query: String, stateFilter: String = ""): List<ElectricityDiscom> {
        val base = if (stateFilter.isBlank() || stateFilter.equals("All States", ignoreCase = true)) {
            allDiscoms
        } else {
            discomsForState(stateFilter)
        }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return base
        return base
            .filter { discom ->
                discom.shortName.lowercase().contains(q) ||
                    discom.fullName.lowercase().contains(q) ||
                    discom.stateName.lowercase().contains(q) ||
                    discom.consumerIdLabel.lowercase().contains(q) ||
                    discom.placesCovered.any { it.lowercase().contains(q) }
            }
            .sortedBy { discom ->
                val shortLower = discom.shortName.lowercase()
                val stateLower = discom.stateName.lowercase()
                val placesLower = discom.placesCovered.map { it.lowercase() }
                when {
                    shortLower == q || stateLower == q || placesLower.any { it == q } -> 0
                    shortLower.startsWith(q) || stateLower.startsWith(q) || placesLower.any { it.startsWith(q) } -> 1
                    else -> 2
                }
            }
    }

    /**
     * Calculates electricity bill using the selected Indian DISCOM's slab tariff.
     * Supports both Domestic (Residential flats) and Commercial (Shops) categories.
     */
    fun calculateBill(
        discom: ElectricityDiscom,
        units: Long,
        unitCategory: UnitCategory = UnitCategory.RESIDENTIAL
    ): ElectricityBillBreakdown {
        val safeUnits = units.coerceAtLeast(0L)
        if (safeUnits == 0L) {
            return ElectricityBillBreakdown(
                discom = discom,
                units = 0L,
                energyCharges = 0L,
                fixedAndDuty = 0L,
                totalBill = 0L,
                tariffCategoryLabel = if (unitCategory == UnitCategory.COMMERCIAL) "LT-2 Commercial" else "LT-1 Domestic"
            )
        }

        if (unitCategory == UnitCategory.COMMERCIAL) {
            val energy = (safeUnits * discom.commercialRatePerUnit).roundToLong()
            val fixedAndDuty = (discom.commercialFixedCharge + (safeUnits * discom.dutyPerUnit)).roundToLong()
            return ElectricityBillBreakdown(
                discom = discom,
                units = safeUnits,
                energyCharges = energy,
                fixedAndDuty = fixedAndDuty,
                totalBill = energy + fixedAndDuty,
                tariffCategoryLabel = "LT-2 Commercial"
            )
        }

        var remaining = safeUnits
        var previousLimit = 0L
        var energyDouble = 0.0
        for (slab in discom.domesticSlabs) {
            if (remaining <= 0L) break
            val slabCapacity = if (slab.upToUnits == null) {
                remaining
            } else {
                (slab.upToUnits - previousLimit).coerceAtLeast(0L)
            }
            val billedInSlab = minOf(remaining, slabCapacity)
            energyDouble += billedInSlab * slab.ratePerUnit
            remaining -= billedInSlab
            if (slab.upToUnits != null) {
                previousLimit = slab.upToUnits
            }
        }
        val energy = energyDouble.roundToLong()
        val fixedAndDuty = (discom.domesticFixedCharge + (safeUnits * discom.dutyPerUnit)).roundToLong()
        return ElectricityBillBreakdown(
            discom = discom,
            units = safeUnits,
            energyCharges = energy,
            fixedAndDuty = fixedAndDuty,
            totalBill = energy + fixedAndDuty,
            tariffCategoryLabel = "LT-1 Domestic"
        )
    }

    const val BBPS_PAYTM_URL = "https://paytm.com/electricity-bill-payment"
    const val BBPS_AMAZON_URL = "https://www.amazon.in/hfc/bill/electricity"

    /**
     * Builds a reliable, non-403 Google search link for the selected Indian electricity board
     * so users can always reach the live billing URL even if a direct DISCOM endpoint changes or blocks direct deep-links.
     */
    fun googlePortalSearchUrl(discom: ElectricityDiscom): String {
        val rawQuery = "${discom.shortName} ${discom.stateName} electricity bill online check"
        val encoded = java.net.URLEncoder.encode(rawQuery, "UTF-8")
        return "https://www.google.com/search?q=$encoded"
    }
}
