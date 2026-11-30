package com.tolmol.app.core.common

/** Customer-facing names never fall back to fixture labels or database identifiers. */
fun scrapDisplayName(title:String?,category:String):String {
    val name=title.orEmpty().trim()
    val raw="$name $category".lowercase()
    val technical=Regex("^(?:pixel\\s+smoke\\b|smoke\\s+(?:paper|metal|plastic|scrap|lot)\\b|pixelpaper\\d+\\b)|[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f-]{22,}|[0-9a-f]{24,}",RegexOption.IGNORE_CASE)
    if("newspaper" in raw) return "Newspaper"
    if(name.isNotBlank() && !technical.containsMatchIn(name)) return name
    return when {
        "cardboard" in raw || "carton" in raw -> "Cardboard"
        "paper" in raw -> "Newspaper"
        "copper" in raw -> "Copper wire"
        "aluminium" in raw || "aluminum" in raw -> "Aluminium sheets"
        "iron" in raw -> "Iron scrap"
        "metal" in raw -> "Metal scrap"
        "plastic" in raw -> "Plastic scrap"
        "paint" in raw -> "Paint containers"
        "electr" in raw || "appliance" in raw -> "Used electronics"
        "furniture" in raw || "chair" in raw || "wood" in raw -> "Used furniture"
        else -> "Scrap material"
    }
}
