package com.ecosort.app

enum class BinRoute(val label: String) {
    Blue("Blue bin"),
    Orange("Orange bin"),
    ConditionalOrange("Orange bin if accepted"),
    Brown("Brown bin"),
    Local("Follow the bin label"),
    Cartons("Beverage carton collection"),
    Film("Plastic film collection"),
    RigidPlastic("Rigid plastic collection"),
    ScrapMetal("Metal recycling centre"),
    GlassService("Specialist glass collection"),
    Ewaste("E-waste collection point"),
    Textiles("Textile collection point"),
    Special("Special drop-off"),
    Reuse("Reuse or donate")
}

enum class GuideRegion(val label: String) {
    Malaysia("Malaysia — general"),
    Kuching("Kuching"),
    Singapore("Singapore")
}

data class GuideItem(
    val name: String,
    val category: String,
    val image: Int,
    val instructions: String,
    val malaysia: BinRoute,
    val singapore: BinRoute,
    val keywords: String
)

class WasteGuideRepository {
    private val whitespace = Regex("\\s+")
    private val items = listOf(
        GuideItem("Newspaper", "Paper", R.drawable.guide_item_newspaper, "Keep it clean and dry. Remove any plastic wrapping.", BinRoute.Blue, BinRoute.Blue, ""),
        GuideItem("Cardboard box", "Paper", R.drawable.guide_item_cardboard, "Flatten the box and remove loose packaging.", BinRoute.Blue, BinRoute.Blue, "shipping box cardboard carton"),
        GuideItem("Book", "Paper", R.drawable.guide_item_book, "Consider donating books in good condition. Check local requirements for covers.", BinRoute.Blue, BinRoute.Local, ""),
        GuideItem("Magazine", "Paper", R.drawable.guide_item_magazine, "Keep it clean and dry. Remove any plastic wrapping.", BinRoute.Blue, BinRoute.Blue, ""),
        GuideItem("Office paper", "Paper", R.drawable.guide_item_office_paper, "Keep it clean and dry and separate it from plastic folders.", BinRoute.Blue, BinRoute.Blue, ""),
        GuideItem("Paper bag", "Paper", R.drawable.guide_item_paper_bag, "Use the paper bin for a clean, uncoated bag. Follow the bin label for coated bags.", BinRoute.Blue, BinRoute.Local, ""),
        GuideItem("Milk carton", "Paper", R.drawable.guide_item_milk_carton, "Empty and rinse the carton. Check acceptance for beverage cartons.", BinRoute.Cartons, BinRoute.Local, "milk box beverage carton"),
        GuideItem("Juice carton", "Paper", R.drawable.guide_item_juice_carton, "Empty and rinse the carton and remove the straw.", BinRoute.Cartons, BinRoute.Local, ""),
        GuideItem("Billing envelope", "Paper", R.drawable.guide_item_billing_envelope, "Check local guidance for envelopes with plastic windows.", BinRoute.Blue, BinRoute.Local, ""),
        GuideItem("Plastic drink bottle", "Plastic", R.drawable.guide_item_plastic_bottle, "Empty and rinse the bottle. Check how to handle the cap.", BinRoute.Orange, BinRoute.Blue, "plastic bottle water bottle mineral bottle"),
        GuideItem("Shampoo bottle", "Plastic", R.drawable.guide_item_shampoo_bottle, "Use up the contents and rinse the container before drop-off.", BinRoute.Orange, BinRoute.Local, ""),
        GuideItem("Laundry detergent bottle", "Plastic", R.drawable.guide_item_detergent_bottle, "Empty the container and check whether your centre accepts this plastic type.", BinRoute.Orange, BinRoute.Local, ""),
        GuideItem("Plastic takeaway container", "Plastic", R.drawable.guide_item_food_container, "Remove leftover food and check whether your centre accepts this container.", BinRoute.Orange, BinRoute.Local, "food box clamshell"),
        GuideItem("Yogurt cup", "Plastic", R.drawable.guide_item_yogurt_cup, "Remove food residue and check the cup and lid separately.", BinRoute.Orange, BinRoute.Local, ""),
        GuideItem("Plastic bag", "Plastic", R.drawable.guide_item_plastic_bag, "Take clean bags to a collection point that explicitly accepts plastic film.", BinRoute.Film, BinRoute.Local, ""),
        GuideItem("Plastic packaging film", "Plastic", R.drawable.guide_item_plastic_film, "Look for a collection service that explicitly accepts film.", BinRoute.Film, BinRoute.Local, ""),
        GuideItem("Plastic bottle cap", "Plastic", R.drawable.guide_item_plastic_cap, "Check whether your centre collects caps separately or attached to bottles.", BinRoute.Orange, BinRoute.Local, ""),
        GuideItem("Plastic wash basin", "Plastic", R.drawable.guide_item_plastic_basin, "Ask whether the centre accepts this type of rigid plastic.", BinRoute.RigidPlastic, BinRoute.Local, ""),
        GuideItem("Aluminium drink can", "Metal", R.drawable.guide_item_aluminium_can, "Empty and rinse the can before drop-off.", BinRoute.Orange, BinRoute.Blue, "soda can aluminum can drink can"),
        GuideItem("Steel food tin", "Metal", R.drawable.guide_item_steel_tin, "Empty and rinse the tin before drop-off.", BinRoute.Orange, BinRoute.Blue, ""),
        GuideItem("Metal bottle caps", "Metal", R.drawable.guide_item_metal_caps, "Keep caps separate and check whether the bin accepts small metal lids.", BinRoute.ConditionalOrange, BinRoute.Local, ""),
        GuideItem("Aluminium foil", "Metal", R.drawable.guide_item_aluminium_foil, "Remove food residue. Use the orange bin only if it explicitly accepts clean foil.", BinRoute.ConditionalOrange, BinRoute.Local, ""),
        GuideItem("Aluminium food tray", "Metal", R.drawable.guide_item_aluminium_tray, "Empty and clean the tray. Use the orange bin only if it explicitly accepts aluminium trays.", BinRoute.ConditionalOrange, BinRoute.Local, ""),
        GuideItem("Metal cutlery", "Metal", R.drawable.guide_item_metal_cutlery, "Check whether a scrap metal collector accepts it.", BinRoute.ScrapMetal, BinRoute.Local, ""),
        GuideItem("Metal cooking pot", "Metal", R.drawable.guide_item_metal_pot, "Consider reuse or ask a scrap metal collector about acceptance.", BinRoute.ScrapMetal, BinRoute.Local, ""),
        GuideItem("Metal saucepan", "Metal", R.drawable.guide_item_metal_saucepan, "Check acceptance for cookware, including mixed-material handles.", BinRoute.ScrapMetal, BinRoute.Local, ""),
        GuideItem("Aluminium bottle", "Metal", R.drawable.guide_item_aluminium_bottle, "Check local acceptance for reusable metal bottles.", BinRoute.ScrapMetal, BinRoute.Local, ""),
        GuideItem("Glass beverage bottle", "Glass", R.drawable.guide_item_glass_bottle, "Empty and rinse the bottle. Check local instructions for caps.", BinRoute.Brown, BinRoute.Blue, ""),
        GuideItem("Jam jar", "Glass", R.drawable.guide_item_jam_jar, "Empty and rinse the jar. Check the lid separately.", BinRoute.Brown, BinRoute.Blue, ""),
        GuideItem("Coffee jar", "Glass", R.drawable.guide_item_coffee_jar, "Empty and rinse the jar. Check the lid separately.", BinRoute.Brown, BinRoute.Blue, ""),
        GuideItem("Glass sauce bottle", "Glass", R.drawable.guide_item_sauce_bottle, "Empty and rinse the bottle before drop-off.", BinRoute.Brown, BinRoute.Blue, ""),
        GuideItem("Broken glass", "Glass", R.drawable.guide_item_broken_glass, "Contact the local waste service for instructions on handling and collecting broken glass.", BinRoute.GlassService, BinRoute.Special, ""),
        GuideItem("Flat glass pane", "Glass", R.drawable.guide_item_flat_glass, "Check whether a specialist facility accepts flat glass.", BinRoute.GlassService, BinRoute.Special, ""),
        GuideItem("Mirror", "Glass", R.drawable.guide_item_mirror, "Ask your local waste service about mirror disposal.", BinRoute.GlassService, BinRoute.Special, ""),
        GuideItem("Glass condiment jar", "Glass", R.drawable.guide_item_condiment_jar, "Empty and rinse the jar. Check the lid separately.", BinRoute.Brown, BinRoute.Blue, ""),
        GuideItem("Green glass bottle", "Glass", R.drawable.guide_item_green_glass_bottle, "Empty the bottle and confirm colour acceptance with the centre.", BinRoute.Brown, BinRoute.Blue, ""),
        GuideItem("Mobile phone", "E-waste", R.drawable.guide_item_phone, "Use an authorised e-waste collection service.", BinRoute.Ewaste, BinRoute.Ewaste, "old smartphone handphone"),
        GuideItem("Laptop", "E-waste", R.drawable.guide_item_laptop, "Use a collection service that accepts computers.", BinRoute.Ewaste, BinRoute.Ewaste, ""),
        GuideItem("Television", "E-waste", R.drawable.guide_item_television, "Confirm that the collection point accepts televisions.", BinRoute.Ewaste, BinRoute.Ewaste, ""),
        GuideItem("Electric kettle", "E-waste", R.drawable.guide_item_kettle, "Check for an e-waste collection point accepting small appliances.", BinRoute.Ewaste, BinRoute.Ewaste, ""),
        GuideItem("Wall charger", "E-waste", R.drawable.guide_item_charger, "Check whether the e-waste point accepts chargers.", BinRoute.Ewaste, BinRoute.Ewaste, ""),
        GuideItem("USB charging cable", "E-waste", R.drawable.guide_item_usb_cable, "Check whether the e-waste point accepts cables.", BinRoute.Ewaste, BinRoute.Ewaste, "wire charging cable"),
        GuideItem("Power bank", "E-waste", R.drawable.guide_item_power_bank, "Check for a collection point that accepts power banks.", BinRoute.Ewaste, BinRoute.Ewaste, ""),
        GuideItem("Household batteries", "E-waste", R.drawable.guide_item_batteries, "Check for a collection channel that accepts your battery type.", BinRoute.Ewaste, BinRoute.Ewaste, ""),
        GuideItem("Electric desk fan", "E-waste", R.drawable.guide_item_electric_fan, "Check for a collection point accepting small appliances.", BinRoute.Ewaste, BinRoute.Ewaste, ""),
        GuideItem("Shirt", "Textiles", R.drawable.guide_item_shirt, "Keep usable clothing clean and dry for donation.", BinRoute.Reuse, BinRoute.Reuse, "clothing clothes tshirt t-shirt"),
        GuideItem("Canvas tote bag", "Textiles", R.drawable.guide_item_tote_bag, "Consider reuse or donation if it is in good condition.", BinRoute.Reuse, BinRoute.Reuse, ""),
        GuideItem("Fabric offcuts", "Textiles", R.drawable.guide_item_fabric_offcuts, "Check whether a textile collector accepts fabric scraps.", BinRoute.Textiles, BinRoute.Textiles, ""),
        GuideItem("Tablecloth", "Textiles", R.drawable.guide_item_tablecloth, "Consider reuse or donation if it is clean and usable.", BinRoute.Reuse, BinRoute.Reuse, ""),
        GuideItem("School backpack", "Textiles", R.drawable.guide_item_backpack, "Donate it if clean and usable. Check acceptance otherwise.", BinRoute.Reuse, BinRoute.Reuse, ""),
        GuideItem("Jeans", "Textiles", R.drawable.guide_item_jeans, "Keep wearable jeans clean and dry for donation.", BinRoute.Reuse, BinRoute.Reuse, ""),
        GuideItem("Towel", "Textiles", R.drawable.guide_item_towel, "Consider reuse and check local textile collection acceptance.", BinRoute.Reuse, BinRoute.Reuse, ""),
        GuideItem("Sweater", "Textiles", R.drawable.guide_item_sweater, "Keep wearable clothing clean and dry for donation.", BinRoute.Reuse, BinRoute.Reuse, ""),
        GuideItem("Fabric pencil pouch", "Textiles", R.drawable.guide_item_pencil_pouch, "Consider reuse or donation if still usable.", BinRoute.Reuse, BinRoute.Reuse, "")
    )

    fun search(query: String, group: String): List<GuideItem> {
        val words = query.trim().split(whitespace)
        return items.filter { item ->
            val matchesGroup = group.isEmpty() || item.category == group
            val searchable = "${item.name} ${item.category} ${item.keywords}"
            matchesGroup && words.all { searchable.contains(it, ignoreCase = true) }
        }
    }

    fun route(item: GuideItem, region: GuideRegion): BinRoute = when {
        item.category == "Textiles" -> BinRoute.Textiles
        else -> regionalRoute(item, region)
    }

    private fun regionalRoute(item: GuideItem, region: GuideRegion): BinRoute = when (region) {
        GuideRegion.Malaysia -> item.malaysia
        GuideRegion.Singapore -> item.singapore
        GuideRegion.Kuching -> when (item.malaysia) {
            BinRoute.Blue, BinRoute.Orange, BinRoute.ConditionalOrange, BinRoute.Brown -> BinRoute.Local
            else -> item.malaysia
        }
    }
}
