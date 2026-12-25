package com.powderforge.sim.model

import androidx.compose.ui.graphics.Color

enum class ElementCategory(val label: String) {
    SOLIDS("Solids"),
    POWDERS("Powders"),
    LIQUIDS("Liquids"),
    GASES("Gases"),
    TOOLS("Tools")
}

object ElementIds {
    const val EMPTY = 0

    // Solids
    const val WALL = 1
    const val STONE = 2
    const val WOOD = 3
    const val METAL = 4
    const val ICE = 5
    const val GLASS = 6

    // Powders
    const val SAND = 7
    const val GUNPOWDER = 8
    const val SALT = 9
    const val SNOW = 10

    // Liquids
    const val WATER = 11
    const val OIL = 12
    const val LAVA = 13
    const val ACID = 14
    const val LIQUID_NITROGEN = 15

    // Gases
    const val FIRE = 16
    const val STEAM = 17
    const val SMOKE = 18
    const val METHANE = 19

    // Special physical elements
    const val CLONE = 20
    const val VOID = 21

    // Bit flags in cell.w (must match common_elements.glsl)
    const val FLAG_BRINE = 1 shl 20
    const val FLAG_BURNING = 1 shl 21
}

object ToolModes {
    const val DRAW = 0
    const val ERASE = 1
    const val HEAT = 2
    const val COOL = 3
}

/**
 * Complete palette of 21 reactive elements + 3 non-matter tools across 5 categories.
 * Densities, temperatures, and phase thresholds mirror TPT-derived shader constants.
 */
enum class ElementItem(
    val id: Int,
    val toolMode: Int,
    val displayName: String,
    val shortLabel: String,
    val category: ElementCategory,
    val swatchColor: Color,
    val defaultTempC: Float,
    val description: String
) {
    // Solids (6)
    WALL(
        ElementIds.WALL, ToolModes.DRAW, "Wall", "WALL", ElementCategory.SOLIDS,
        Color(0xFF566073), 22f, "Indestructible thermal barrier"
    ),
    STONE(
        ElementIds.STONE, ToolModes.DRAW, "Stone", "STNE", ElementCategory.SOLIDS,
        Color(0xFF83868D), 22f, "Melts into Lava at 750°C"
    ),
    WOOD(
        ElementIds.WOOD, ToolModes.DRAW, "Wood", "WOOD", ElementCategory.SOLIDS,
        Color(0xFF9C6638), 22f, "Chars and burns when heated"
    ),
    METAL(
        ElementIds.METAL, ToolModes.DRAW, "Metal", "METL", ElementCategory.SOLIDS,
        Color(0xFF6E7992), 22f, "High conductivity, glows & melts"
    ),
    ICE(
        ElementIds.ICE, ToolModes.DRAW, "Ice", "ICE", ElementCategory.SOLIDS,
        Color(0xFF9AD0FA), -25f, "Melts to Water above 0°C or with Salt"
    ),
    GLASS(
        ElementIds.GLASS, ToolModes.DRAW, "Glass", "GLAS", ElementCategory.SOLIDS,
        Color(0xFF7EA2B4), 22f, "Acid-resistant, melts at 1650°C"
    ),

    // Powders (4)
    SAND(
        ElementIds.SAND, ToolModes.DRAW, "Sand", "SAND", ElementCategory.POWDERS,
        Color(0xFFEBC878), 22f, "Piles smoothly, melts into Glass"
    ),
    GUNPOWDER(
        ElementIds.GUNPOWDER, ToolModes.DRAW, "Gunpowder", "GUNP", ElementCategory.POWDERS,
        Color(0xFF585862), 22f, "Explosive ignition with heat burst"
    ),
    SALT(
        ElementIds.SALT, ToolModes.DRAW, "Salt", "SALT", ElementCategory.POWDERS,
        Color(0xFFF0F3F8), 22f, "Dissolves in Water & melts Ice"
    ),
    SNOW(
        ElementIds.SNOW, ToolModes.DRAW, "Snow", "SNOW", ElementCategory.POWDERS,
        Color(0xFFD6EAFF), -15f, "Light powder, melts to Water"
    ),

    // Liquids (5)
    WATER(
        ElementIds.WATER, ToolModes.DRAW, "Water", "WATR", ElementCategory.LIQUIDS,
        Color(0xFF2B67F0), 20f, "Freezes at 0°C, boils to Steam"
    ),
    OIL(
        ElementIds.OIL, ToolModes.DRAW, "Oil", "OIL", ElementCategory.LIQUIDS,
        Color(0xFF6A5E26), 22f, "Floats on Water, flammable"
    ),
    LAVA(
        ElementIds.LAVA, ToolModes.DRAW, "Lava", "LAVA", ElementCategory.LIQUIDS,
        Color(0xFFF54E14), 1500f, "Molten rock, glows & ignites"
    ),
    ACID(
        ElementIds.ACID, ToolModes.DRAW, "Acid", "ACID", ElementCategory.LIQUIDS,
        Color(0xFFA3F538), 22f, "Dissolves Stone, Wood, Metal & Sand"
    ),
    LIQUID_NITROGEN(
        ElementIds.LIQUID_NITROGEN, ToolModes.DRAW, "Liquid Nitrogen", "LN2", ElementCategory.LIQUIDS,
        Color(0xFF75C7FF), -196f, "Extreme cold, freezes & evaporates"
    ),

    // Gases (4)
    FIRE(
        ElementIds.FIRE, ToolModes.DRAW, "Fire", "FIRE", ElementCategory.GASES,
        Color(0xFFFF7A18), 720f, "Rises, heats neighbors, ignites fuel"
    ),
    STEAM(
        ElementIds.STEAM, ToolModes.DRAW, "Steam", "STRM", ElementCategory.GASES,
        Color(0xFFADBDE0), 120f, "Condenses back to Water when cooled"
    ),
    SMOKE(
        ElementIds.SMOKE, ToolModes.DRAW, "Smoke", "SMKE", ElementCategory.GASES,
        Color(0xFF686B74), 180f, "Rises and gradually dissipates"
    ),
    METHANE(
        ElementIds.METHANE, ToolModes.DRAW, "Methane", "GAS", ElementCategory.GASES,
        Color(0xFFA8D133), 22f, "Light flammable gas, ignites fast"
    ),

    // Tools / Special (5)
    ERASER(
        ElementIds.EMPTY, ToolModes.ERASE, "Eraser", "ERAS", ElementCategory.TOOLS,
        Color(0xFFCBD5E1), 22f, "Removes particles back to empty"
    ),
    CLONE(
        ElementIds.CLONE, ToolModes.DRAW, "Clone", "CLNE", ElementCategory.TOOLS,
        Color(0xFFFAC724), 22f, "Copies first touching element"
    ),
    VOID(
        ElementIds.VOID, ToolModes.DRAW, "Void", "VOID", ElementCategory.TOOLS,
        Color(0xFF9E1B2B), 22f, "Destroys all touching particles"
    ),
    HEAT_TOOL(
        ElementIds.EMPTY, ToolModes.HEAT, "Heat Tool", "HEAT", ElementCategory.TOOLS,
        Color(0xFFFF5E2B), 22f, "Raises temperature without matter"
    ),
    COOL_TOOL(
        ElementIds.EMPTY, ToolModes.COOL, "Cool Tool", "COOL", ElementCategory.TOOLS,
        Color(0xFF38BDF8), 22f, "Lowers temperature without matter"
    );

    companion object {
        private val byIdMap: Map<Int, ElementItem> =
            entries.filter { it.toolMode == ToolModes.DRAW }.associateBy { it.id }

        fun itemsInCategory(category: ElementCategory): List<ElementItem> =
            entries.filter { it.category == category }

        fun displayNameForCell(elementId: Int, flags: Int): String {
            if (elementId == ElementIds.EMPTY) return "Empty"
            if (elementId == ElementIds.WATER && (flags and ElementIds.FLAG_BRINE) != 0) {
                return "Saltwater (Brine)"
            }
            return byIdMap[elementId]?.displayName ?: "Unknown ($elementId)"
        }

        fun swatchColorForCell(elementId: Int, flags: Int): Color {
            if (elementId == ElementIds.EMPTY) return Color(0xFF475569)
            if (elementId == ElementIds.WATER && (flags and ElementIds.FLAG_BRINE) != 0) {
                return Color(0xFF3394E6)
            }
            return byIdMap[elementId]?.swatchColor ?: Color(0xFF94A3B8)
        }
    }
}
