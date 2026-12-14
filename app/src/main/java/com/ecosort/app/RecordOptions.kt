package com.ecosort.app

internal val standardRoutes = setOf(BinRoute.Blue, BinRoute.Orange, BinRoute.Brown, BinRoute.Local)
internal val categories = listOf("Paper", "Plastic", "Metal", "Glass", "E-waste", "Textiles")

data class Centre(val name: String, val latitude: Double, val longitude: Double, val materials: Set<String>)

internal val sampleCentres = listOf(
    Centre("Demo Centre A", 1.553, 110.360, setOf("Plastic", "Paper")),
    Centre("Demo Centre B", 1.502, 110.348, setOf("Plastic", "Metal", "Glass")),
    Centre("Demo Centre C", 1.578, 110.341, setOf("Paper", "Metal"))
)

internal fun categoriesForCentre(name: String): List<String> {
    val centre = sampleCentres.firstOrNull { it.name == name } ?: return categories
    return categories.filter { it in centre.materials }
}

private val guide by lazy { WasteGuideRepository() }
private val guideItems by lazy { guide.search("", "") }

internal fun matchingNames(query: String) = guide.search(query, "").mapTo(mutableSetOf()) { it.name }

internal fun itemImage(name: String) = guideItems.firstOrNull { it.name == name }?.image

internal fun canFindCentres(item: GuideItem, region: GuideRegion, route: BinRoute) =
    region != GuideRegion.Singapore && route in standardRoutes && item.malaysia in standardRoutes

internal fun recordItems(category: String, centre: String) = guideItems
    .filter { it.category == category && (centre.isBlank() || it.malaysia in standardRoutes) }
    .map { it.name }

internal fun recordLabel(category: String, itemName: String, centre: String): String {
    require(category in categories) { "Choose a category." }
    require(category in categoriesForCentre(centre)) { "This centre does not accept $category." }
    val name = itemName.trim()
    if (name.isBlank() || name == category) return category
    require(name in recordItems(category, centre)) { "Choose an available item for $category." }
    return name
}
