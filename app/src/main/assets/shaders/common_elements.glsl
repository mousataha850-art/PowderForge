// Shared cell packing, element constants, RNG, and physical properties
// Included by ShaderLoader.kt right after "#version 310 es" and precision qualifiers.
// Element physics constants & transitions derived from open-source The-Powder-Toy.

// --- Element IDs (0 = Empty, 1..21 = Phase 1, 22..255 reserved for Phase 2) ---
const uint ELEM_EMPTY           = 0u;

// Solids
const uint ELEM_WALL            = 1u;
const uint ELEM_STONE           = 2u;
const uint ELEM_WOOD            = 3u;
const uint ELEM_METAL           = 4u;
const uint ELEM_ICE             = 5u;
const uint ELEM_GLASS           = 6u;

// Powders
const uint ELEM_SAND            = 7u;
const uint ELEM_GUNPOWDER       = 8u;
const uint ELEM_SALT            = 9u;
const uint ELEM_SNOW            = 10u;

// Liquids
const uint ELEM_WATER           = 11u;
const uint ELEM_OIL             = 12u;
const uint ELEM_LAVA            = 13u;
const uint ELEM_ACID            = 14u;
const uint ELEM_LIQUID_NITROGEN = 15u;

// Gases
const uint ELEM_FIRE            = 16u;
const uint ELEM_STEAM           = 17u;
const uint ELEM_SMOKE           = 18u;
const uint ELEM_METHANE         = 19u;

// Special / Tools
const uint ELEM_CLONE           = 20u;
const uint ELEM_VOID            = 21u;

// --- Flags in cell.w ---
const uint FLAG_BRINE           = (1u << 20);
const uint FLAG_BURNING         = (1u << 21);
// Bits 22..31 reserved for Phase 2 (velocity/electricity/pressure coupling)

// --- Brush constants ---
const int SHAPE_CIRCLE          = 0;
const int SHAPE_SQUARE          = 1;
const int SHAPE_SPRAY           = 2;

const int TOOL_DRAW             = 0;
const int TOOL_ERASE            = 1;
const int TOOL_HEAT             = 2;
const int TOOL_COOL             = 3;

// --- Temperature bounds (Celsius) ---
const float AMBIENT_TEMP        = 22.0;
const float MIN_TEMP            = -273.15;
const float MAX_TEMP            = 5000.0;

// --- Fast deterministic PCG hash ---
uint pcgHash(uint v) {
    uint state = v * 747796405u + 2891336453u;
    uint word = ((state >> ((state >> 28u) + 4u)) ^ state) * 277803737u;
    return (word >> 22u) ^ word;
}

uint seedFromCoord(ivec2 p, uint frame) {
    uint h = uint(p.x) * 374761393u + uint(p.y) * 668265263u + frame * 1442695041u;
    return pcgHash(h);
}

float randFloat(inout uint state) {
    state = pcgHash(state);
    return float(state & 0x00FFFFFFu) * (1.0 / 16777216.0);
}

// --- Cell packing & unpacking (std430 uvec4 = 16 bytes/cell) ---
// x: [0..7] elemId | [8..15] ctype | [16..31] Phase-2 reserved
// y: IEEE-754 float temperature in Celsius
// z: life (fuel / burn timer / decay / acid charge / Phase-2 charge)
// w: [0..7] tintSeed | [8..15] charLevel | [16..19] momentumDir | [20] FLAG_BRINE | [21] FLAG_BURNING

uint getElemId(uvec4 c) {
    return c.x & 0xFFu;
}

uint getCtype(uvec4 c) {
    return (c.x >> 8u) & 0xFFu;
}

float getTemp(uvec4 c) {
    return uintBitsToFloat(c.y);
}

uint getLife(uvec4 c) {
    return c.z;
}

uint getTint(uvec4 c) {
    return c.w & 0xFFu;
}

uint getChar(uvec4 c) {
    return (c.w >> 8u) & 0xFFu;
}

uint getMomentum(uvec4 c) {
    return (c.w >> 16u) & 0xFu;
}

bool hasFlag(uvec4 c, uint flagMask) {
    return (c.w & flagMask) != 0u;
}

void setElemId(inout uvec4 c, uint id) {
    c.x = (c.x & 0xFFFFFF00u) | (id & 0xFFu);
}

void setCtype(inout uvec4 c, uint ctype) {
    c.x = (c.x & 0xFFFF00FFu) | ((ctype & 0xFFu) << 8u);
}

void setTemp(inout uvec4 c, float t) {
    c.y = floatBitsToUint(clamp(t, MIN_TEMP, MAX_TEMP));
}

void setTint(inout uvec4 c, uint tint) {
    c.w = (c.w & 0xFFFFFF00u) | (tint & 0xFFu);
}

void setChar(inout uvec4 c, uint charLvl) {
    c.w = (c.w & 0xFFFF00FFu) | ((charLvl & 0xFFu) << 8u);
}

void setMomentum(inout uvec4 c, uint dir) {
    c.w = (c.w & 0xFFF0FFFFu) | ((dir & 0xFu) << 16u);
}

void setFlag(inout uvec4 c, uint flagMask, bool enabled) {
    if (enabled) {
        c.w |= flagMask;
    } else {
        c.w &= ~flagMask;
    }
}

uvec4 makeCell(uint elemId, uint ctype, float temp, uint life, uint tint, uint charLvl, uint mom, uint flags) {
    uint x = (elemId & 0xFFu) | ((ctype & 0xFFu) << 8u);
    uint y = floatBitsToUint(clamp(temp, MIN_TEMP, MAX_TEMP));
    uint w = (tint & 0xFFu) | ((charLvl & 0xFFu) << 8u) | ((mom & 0xFu) << 16u) | flags;
    return uvec4(x, y, life, w);
}

uvec4 makeEmptyCell(float temp) {
    return uvec4(0u, floatBitsToUint(clamp(temp, MIN_TEMP, MAX_TEMP)), 0u, 0u);
}

uvec4 makeWallCell() {
    return makeCell(ELEM_WALL, 0u, AMBIENT_TEMP, 0u, 128u, 0u, 0u, 0u);
}

// --- Material classification ---
bool isEmpty(uvec4 c) {
    return getElemId(c) == ELEM_EMPTY;
}

bool isIndestructible(uint id) {
    return id == ELEM_WALL || id == ELEM_CLONE || id == ELEM_VOID;
}

bool isSolid(uint id) {
    return id == ELEM_WALL || id == ELEM_STONE || id == ELEM_WOOD ||
           id == ELEM_METAL || id == ELEM_ICE || id == ELEM_GLASS ||
           id == ELEM_CLONE || id == ELEM_VOID;
}

bool isPowder(uint id) {
    return id == ELEM_SAND || id == ELEM_GUNPOWDER ||
           id == ELEM_SALT || id == ELEM_SNOW;
}

bool isLiquid(uint id) {
    return id == ELEM_WATER || id == ELEM_OIL || id == ELEM_LAVA ||
           id == ELEM_ACID || id == ELEM_LIQUID_NITROGEN;
}

bool isGas(uint id) {
    return id == ELEM_FIRE || id == ELEM_STEAM ||
           id == ELEM_SMOKE || id == ELEM_METHANE;
}

bool isAcidImmune(uint id) {
    return id == ELEM_EMPTY || id == ELEM_WALL || id == ELEM_GLASS ||
           id == ELEM_ACID || id == ELEM_CLONE || id == ELEM_VOID ||
           id == ELEM_LAVA || id == ELEM_FIRE || id == ELEM_STEAM ||
           id == ELEM_SMOKE || id == ELEM_METHANE;
}

// Probability multiplier (0..1) that acid dissolves target in a contact event
float getAcidDissolveChance(uint id) {
    if (id == ELEM_SALT || id == ELEM_SNOW || id == ELEM_ICE) return 0.24;
    if (id == ELEM_OIL) return 0.16;
    if (id == ELEM_WOOD) return 0.11;
    if (id == ELEM_SAND) return 0.085;
    if (id == ELEM_STONE) return 0.055;
    if (id == ELEM_METAL) return 0.04;
    return 0.0;
}

// Density weight inspired by TPT (higher sinks through lower)
int getDensity(uvec4 c) {
    uint id = getElemId(c);
    if (id == ELEM_EMPTY)           return 0;
    if (id == ELEM_METHANE)         return -12;
    if (id == ELEM_FIRE)            return -10;
    if (id == ELEM_STEAM)           return -6;
    if (id == ELEM_SMOKE)           return -4;
    if (id == ELEM_OIL)             return 20;
    if (id == ELEM_ACID)            return 25;
    if (id == ELEM_WATER)           return hasFlag(c, FLAG_BRINE) ? 38 : 30;
    if (id == ELEM_LIQUID_NITROGEN) return 32;
    if (id == ELEM_LAVA)            return 48;
    if (id == ELEM_SNOW)            return 55;
    if (id == ELEM_SALT)            return 75;
    if (id == ELEM_GUNPOWDER)       return 85;
    if (id == ELEM_SAND)            return 90;
    return 100; // Solids
}

// Thermal conductivity (0..1) derived from TPT HeatConduct / 255
float getConductivity(uint id) {
    if (id == ELEM_EMPTY)           return 0.26;
    if (id == ELEM_WALL)            return 0.02;
    if (id == ELEM_STONE)           return 0.56;
    if (id == ELEM_WOOD)            return 0.34;
    if (id == ELEM_METAL)           return 0.96;
    if (id == ELEM_ICE)             return 0.36;
    if (id == ELEM_GLASS)           return 0.52;
    if (id == ELEM_SAND)            return 0.48;
    if (id == ELEM_GUNPOWDER)       return 0.38;
    if (id == ELEM_SALT)            return 0.44;
    if (id == ELEM_SNOW)            return 0.26;
    if (id == ELEM_WATER)           return 0.45;
    if (id == ELEM_OIL)             return 0.28;
    if (id == ELEM_LAVA)            return 0.65;
    if (id == ELEM_ACID)            return 0.34;
    if (id == ELEM_LIQUID_NITROGEN) return 0.72;
    if (id == ELEM_FIRE)            return 0.70;
    if (id == ELEM_STEAM)           return 0.42;
    if (id == ELEM_SMOKE)           return 0.34;
    if (id == ELEM_METHANE)         return 0.36;
    if (id == ELEM_CLONE)           return 0.05;
    if (id == ELEM_VOID)            return 0.05;
    return 0.2;
}

// Default spawned cell properties for each element
uvec4 defaultCellForElement(uint id, inout uint rng) {
    uint tint = pcgHash(rng) & 0xFFu;
    rng = pcgHash(rng);
    float temp = AMBIENT_TEMP;
    uint life = 0u;
    uint ctype = 0u;

    if (id == ELEM_ICE) {
        temp = -25.0;
    } else if (id == ELEM_SNOW) {
        temp = -15.0;
    } else if (id == ELEM_WATER) {
        temp = 20.0;
    } else if (id == ELEM_LAVA) {
        temp = 1500.0;
        ctype = ELEM_STONE;
    } else if (id == ELEM_ACID) {
        life = 75u;
    } else if (id == ELEM_LIQUID_NITROGEN) {
        temp = -196.0;
    } else if (id == ELEM_FIRE) {
        temp = 720.0;
        life = 90u + uint(randFloat(rng) * 60.0);
    } else if (id == ELEM_STEAM) {
        temp = 120.0;
    } else if (id == ELEM_SMOKE) {
        temp = 180.0;
        life = 90u + uint(randFloat(rng) * 70.0);
    } else if (id == ELEM_METHANE) {
        temp = 22.0;
    } else if (id == ELEM_EMPTY) {
        return makeEmptyCell(AMBIENT_TEMP);
    }

    return makeCell(id, ctype, temp, life, tint, 0u, 0u, 0u);
}
