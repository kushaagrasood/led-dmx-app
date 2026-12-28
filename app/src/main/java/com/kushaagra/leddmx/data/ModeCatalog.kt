package com.kushaagra.leddmx.data

import androidx.compose.runtime.Immutable
import java.util.Locale

enum class ModeCategory(val label: String) {
    CHASE("Chase"),
    BREATHING("Breathing"),
    RAINBOW("Rainbow"),
    STROBE("Strobe"),
}

@Immutable
data class DmxMode(
    val code: Int,
    val rawLabel: String,
    val displayTitle: String,
    val badgeLabel: String,
    val categories: Set<ModeCategory>,
    val previewColors: List<RgbColor>,
)

/**
 * Pure Kotlin catalog of all 211 built-in LEDDMX-03 modes from `docs/reference/arrays.xml`
 * (`<array name="dmx03_model">`), with the 3 stock Backward Swab label typos fixed (198, 200, 202)
 * while preserving exact wire mode codes (`255`, `1..210`).
 */
object ModeCatalog {
    const val AUTO_MODE_CODE = 255

    private val COLOR_RD = RgbColor(0xFF, 0x52, 0x52) // #FF5252
    private val COLOR_GN = RgbColor(0x69, 0xF0, 0xAE) // #69F0AE
    private val COLOR_BU = RgbColor(0x44, 0x8A, 0xFF) // #448AFF
    private val COLOR_YE = RgbColor(0xFF, 0xD7, 0x40) // #FFD740
    private val COLOR_CN = RgbColor(0x80, 0xDE, 0xEA) // #80DEEA
    private val COLOR_VT = RgbColor(0xD0, 0xBC, 0xFF) // #D0BCFF
    private val COLOR_WH = RgbColor(0xFF, 0xF3, 0xE0) // #FFF3E0
    private val COLOR_BK = RgbColor(0x26, 0x26, 0x26) // #262626

    private val TOKEN_REGEX = Regex("\\b(RD|GN|BU|YE|CN|VT|WH|BK)\\b")
    private val RAINBOW_BASE = listOf(COLOR_RD, COLOR_YE, COLOR_GN, COLOR_BU, COLOR_CN, COLOR_VT)
    private val RAINBOW_QUAD = listOf(COLOR_RD, COLOR_YE, COLOR_GN, COLOR_BU)
    private val DREAMING_QUAD = listOf(COLOR_RD, COLOR_YE, COLOR_CN, COLOR_VT)

    private val rawEntries: List<Pair<String, Int>> = listOf(
        "AUTO" to 255,
        "1:Forward Dreaming" to 1,
        "2:Backward Dreaming" to 2,
        "3:Forward 7 Colors" to 3,
        "4:Backward 7 Colors" to 4,
        "5:Forward RD/GN/BU" to 5,
        "6:Backward RD/GN/BU" to 6,
        "7:Forward YE/CN/VT" to 7,
        "8:Backward YE/CN/VT" to 8,
        "9:Forward 6 Colors RD" to 9,
        "10:Backward 6 Colors RD" to 10,
        "11:Forward 6 Colors GN" to 11,
        "12:Backward 6 Colors GN" to 12,
        "13:Forward 6 Colors BU" to 13,
        "14:Backward 6 Colors BU" to 14,
        "15:Forward 6 Colors CN" to 15,
        "16:Backward 6 Colors CN" to 16,
        "17:Forward 6 Colors YE" to 17,
        "18:Backward 6 Colors YE" to 18,
        "19:Forward 6 Colors VT" to 19,
        "20:Backward 6 Colors VT" to 20,
        "21:Forward 6 Colors WH" to 21,
        "22:Backward 6 Colors WH" to 22,
        "23:Forward Trailing 7 Colors" to 23,
        "24:Backward Trailing 7 Colors" to 24,
        "25:Forward Trailing RD" to 25,
        "26:Backward Trailing RD" to 26,
        "27:Forward Trailing GN" to 27,
        "28:Backward Trailing GN" to 28,
        "29:Forward Trailing BU" to 29,
        "30:Backward Trailing BU" to 30,
        "31:Forward Trailing YE" to 31,
        "32:Backward Trailing YE" to 32,
        "33:Forward Trailing CN" to 33,
        "34:Backward Trailing CN" to 34,
        "35:Forward Trailing VT" to 35,
        "36:Backward Trailing VT" to 36,
        "37:Forward Trailing WH" to 37,
        "38:Backward Trailing WH" to 38,
        "39:Forward Streaming 7 Colors" to 39,
        "40:Backward Streaming 7 Colors" to 40,
        "41:Forward Streaming RD/GN/BU" to 41,
        "42:Backward Streaming RD/GN/BU" to 42,
        "43:Forward Streaming YE/CN/VT" to 43,
        "44:Backward Streaming YE/CN/VT" to 44,
        "45:Forward Streaming RD/GN" to 45,
        "46:Backward Streaming RD/GN" to 46,
        "47:Forward Streaming GN/BU" to 47,
        "48:Backward Streaming GN/BU" to 48,
        "49:Forward Streaming YE/BU" to 49,
        "50:Backward Streaming YE/BU" to 50,
        "51:Forward Streaming YE/CN" to 51,
        "52:Backward Streaming YE/CN" to 52,
        "53:Forward Streaming CN/VT" to 53,
        "54:Backward Streaming CN/VT" to 54,
        "55:Forward Streaming BK/WH" to 55,
        "56:Backward Streaming BK/WH" to 56,
        "57:Open Curtain 7 Colors" to 57,
        "58:Close Curtain 7 Colors" to 58,
        "59:Open Curtain RD/GN/BU" to 59,
        "60:Close Curtain RD/GN/BU" to 60,
        "61:Open Curtain YE/CN/VT" to 61,
        "62:Close Curtain YE/CN/VT" to 62,
        "63:Forward Follow Spot 7 Colors" to 63,
        "64:Backward Follow Spot 7 Colors" to 64,
        "65:Forward Follow Spot RD/GN/BU" to 65,
        "66:Backward Follow Spot RD/GN/BU" to 66,
        "67:Forward Follow Spot YE/CN/VT" to 67,
        "68:Backward Follow Spot YE/CN/VT" to 68,
        "69:Forward Flutter 7 Colors" to 69,
        "70:Backward Flutter 7 Colors" to 70,
        "71:Forward Flutter RD/GN/BU" to 71,
        "72:Backward Flutter RD/GN/BU" to 72,
        "73:Forward Flutter BU/YE/CN" to 73,
        "74:Backward Flutter BU/YE/CN" to 74,
        "75:Forward Flutter CN/VT/WH" to 75,
        "76:Backward Flutter CN/VT/WH" to 76,
        "77:Hop 7 Colors" to 77,
        "78:Hop RD/GN/BU" to 78,
        "79:Hop YE/CN/VT" to 79,
        "80:Strobe White" to 80,
        "81:Forward Horse Race 7 Colors" to 81,
        "82:Backward Horse Race 7 Colors" to 82,
        "83:Forward Horse Race RD/GN/BU" to 83,
        "84:Backward Horse Race RD/GN/BU" to 84,
        "85:Forward Horse Race YE/CN/VT" to 85,
        "86:Backward Horse Race YE/CN/VT" to 86,
        "87:Forward Horse Race YE" to 87,
        "88:Backward Horse Race YE" to 88,
        "89:Forward Horse Race CN" to 89,
        "90:Backward Horse Race CN" to 90,
        "91:Forward Horse Race VT" to 91,
        "92:Backward Horse Race VT" to 92,
        "93:Forward Horse Race WH" to 93,
        "94:Backward Horse Race WH" to 94,
        "95:Forward Run 7 Colors" to 95,
        "96:Backward Run 7 Colors" to 96,
        "97:Forward Run RD" to 97,
        "98:Backward Run RD" to 98,
        "99:Forward Run GN" to 99,
        "100:Backward Run GN" to 100,
        "101:Forward Run BU" to 101,
        "102:Backward Run BU" to 102,
        "103:Forward Run YE" to 103,
        "104:Backward Run YE" to 104,
        "105:Forward Run CN" to 105,
        "106:Backward Run CN" to 106,
        "107:Forward Run VT" to 107,
        "108:Backward Run VT" to 108,
        "109:Forward Run WH" to 109,
        "110:Backward Run WH" to 110,
        "111:Forward Run RD/GN" to 111,
        "112:Backward Run RD/GN" to 112,
        "113:Forward Run GN/BU" to 113,
        "114:Backward Run GN/BU" to 114,
        "115:Forward Run BU/YE" to 115,
        "116:Backward Run BU/YE" to 116,
        "117:Forward Run YE/CN" to 117,
        "118:Backward Run YE/CN" to 118,
        "119:Forward Run CN/VT" to 119,
        "120:Backward Run CN/VT" to 120,
        "121:Forward Run VT/WH" to 121,
        "122:Backward Run VT/WH" to 122,
        "123:Forward Flow 7 Colors" to 123,
        "124:Backward Flow 7 Colors" to 124,
        "125:Forward Flow RD/GN/RD" to 125,
        "126:Backward Flow RD/GN/RD" to 126,
        "127:Forward Flow BU/GN/BU" to 127,
        "128:Backward Flow BU/GN/BU" to 128,
        "129:Forward Flow YE/GN/YE" to 129,
        "130:Backward Flow YE/GN/YE" to 130,
        "131:Forward Flow YE/CN/YE" to 131,
        "132:Backward Flow YE/CN/YE" to 132,
        "133:Forward Flow VT/CN/VT" to 133,
        "134:Backward Flow VT/CN/VT" to 134,
        "135:Forward Flow WH/VT/WH" to 135,
        "136:Backward Flow WH/VT/WH" to 136,
        "137:Forward Run 7 Colors ON WH" to 137,
        "138:Backward Run 7 Colors ON WH" to 138,
        "139:Forward Run RD ON WH" to 139,
        "140:Backward Run RD ON WH" to 140,
        "141:Forward Run GN ON WH" to 141,
        "142:Backward Run GN ON WH" to 142,
        "143:Forward Run BU ON WH" to 143,
        "144:Backward Run BU ON WH" to 144,
        "145:Forward Run YE ON GN" to 145,
        "146:Backward Run YE ON GN" to 146,
        "147:Forward Run CN ON RD" to 147,
        "148:Backward Run CN ON RD" to 148,
        "149:Forward Run VT ON BU" to 149,
        "150:Backward Run VT ON BU" to 150,
        "151:Forward Run YE ON WH" to 151,
        "152:Backward Run YE ON WH" to 152,
        "153:Close Curtain 7 COLOR" to 153,
        "154:Open Curtain 7 COLOR" to 154,
        "155:Close Curtain RD" to 155,
        "156:Open Curtain RD" to 156,
        "157:Close Curtain GN" to 157,
        "158:Open Curtain GN" to 158,
        "159:Close Curtain BU" to 159,
        "160:Open Curtain BU" to 160,
        "161:Close Curtain YE" to 161,
        "162:Open Curtain YE" to 162,
        "163:Close Curtain CN" to 163,
        "164:Open Curtain CN" to 164,
        "165:Close Curtain VT" to 165,
        "166:Open Curtain VT" to 166,
        "167:Close Curtain WH" to 167,
        "168:Open Curtain WH" to 168,
        "169:Close Curtain 7 Colors ON YE" to 169,
        "170:Open Curtain 7 Colors ON YE" to 170,
        "171:Close Curtain RD/GN/BU ON CN" to 171,
        "172:Open Curtain RD/GN/BU ON CN" to 172,
        "173:Close Curtain YE/CN/VT ON VT" to 173,
        "174:Open Curtain YE/CN/VT ON VT" to 174,
        "175:Forward Flow RD/GN/BU/YE" to 175,
        "176:Backward Flow RD/GN/BU/YE" to 176,
        "177:Forward Flow GN/BU/YE/CN" to 177,
        "178:Backward Flow GN/BU/YE/CN" to 178,
        "179:Forward Flow BU/YE/CN/VT" to 179,
        "180:Backward Flow BU/YE/CN/VT" to 180,
        "181:Forward Flow YE/CN/VT/WH" to 181,
        "182:Backward Flow YE/CN/VT/WH" to 182,
        "183:Forward Swab 7 COLORS" to 183,
        "184:Backward Swab 7 COLORS" to 184,
        "185:Forward Swab RD/GN/BU" to 185,
        "186:Backward Swab RD/GN/BU" to 186,
        "187:Forward Swab YE/CN/VT" to 187,
        "188:Backward Swab YE/CN/VT" to 188,
        "189:Forward Swab RD" to 189,
        "190:Backward Swab RD" to 190,
        "191:Forward Swab GN" to 191,
        "192:Backward Swab GN" to 192,
        "193:Forward Swab BU" to 193,
        "194:Backward Swab BU" to 194,
        "195:Forward Swab YE" to 195,
        "196:Backward Swab YE" to 196,
        "197:Forward Swab CN" to 197,
        "198:Backward Swab CN" to 198,
        "199:Forward Swab VT" to 199,
        "200:Backward Swab VT" to 200,
        "201:Forward Swab WH" to 201,
        "202:Backward Swab WH" to 202,
        "203:Open Curtain Swab 7 COLORS" to 203,
        "204:Close Curtain Swab 7 COLORS" to 204,
        "205:Open Curtain Swab RD/GN/BU" to 205,
        "206:Close Curtain Swab RD/GN/BU" to 206,
        "207:Open Curtain Swab BU/YE" to 207,
        "208:Close Curtain Swab BU/YE" to 208,
        "209:Open Curtain Swab CN/VT" to 209,
        "210:Close Curtain Swab CN/VT" to 210,
    )

    val allModes: List<DmxMode> = rawEntries.map { (rawLabel, code) ->
        val displayTitle = if (code == AUTO_MODE_CODE) {
            "AUTO"
        } else {
            rawLabel.substringAfter(':', rawLabel)
        }
        val badgeLabel = if (code == AUTO_MODE_CODE) {
            "AUTO"
        } else {
            "#%03d".format(Locale.US, code)
        }
        DmxMode(
            code = code,
            rawLabel = rawLabel,
            displayTitle = displayTitle,
            badgeLabel = badgeLabel,
            categories = classify(code, displayTitle),
            previewColors = derivePreviewColors(code, displayTitle),
        )
    }

    private val byCode: Map<Int, DmxMode> = allModes.associateBy { it.code }

    fun findByCode(code: Int): DmxMode? = byCode[code]

    fun actionLabel(actionCode: Int): String = when (actionCode) {
        0 -> "Turn Off"
        254 -> "Turn On"
        AUTO_MODE_CODE -> "AUTO Cycle"
        else -> findByCode(actionCode)?.let { "${it.badgeLabel} · ${it.displayTitle}" }
            ?: "Mode $actionCode"
    }

    fun filterModes(
        query: String = "",
        category: ModeCategory? = null,
        favoritesOnly: Boolean = false,
        favoriteCodes: Set<Int> = emptySet(),
    ): List<DmxMode> {
        val trimmedQuery = query.trim().lowercase(Locale.US)
        return allModes.filter { mode ->
            if (favoritesOnly && mode.code !in favoriteCodes) return@filter false
            if (category != null && category !in mode.categories) return@filter false
            if (trimmedQuery.isEmpty()) return@filter true
            mode.displayTitle.lowercase(Locale.US).contains(trimmedQuery) ||
                mode.rawLabel.lowercase(Locale.US).contains(trimmedQuery) ||
                mode.badgeLabel.lowercase(Locale.US).contains(trimmedQuery) ||
                mode.code.toString().contains(trimmedQuery)
        }
    }

    private fun classify(code: Int, displayTitle: String): Set<ModeCategory> {
        val upper = displayTitle.uppercase(Locale.US)
        val categories = linkedSetOf<ModeCategory>()

        val isDreaming = upper.contains("DREAMING")
        val isFlow = upper.contains("FLOW")
        val isFlutter = upper.contains("FLUTTER")
        val isCurtain = upper.contains("OPEN CURTAIN") || upper.contains("CLOSE CURTAIN")

        if (code == AUTO_MODE_CODE ||
            isDreaming ||
            upper.contains("7 COLORS") ||
            upper.contains("7 COLOR") ||
            upper.contains("6 COLORS") ||
            upper.contains("RD/GN/BU/YE") ||
            upper.contains("GN/BU/YE/CN") ||
            upper.contains("BU/YE/CN/VT") ||
            upper.contains("YE/CN/VT/WH")
        ) {
            categories += ModeCategory.RAINBOW
        }

        if (upper.contains("STROBE") || upper.contains("HOP") || isFlutter) {
            categories += ModeCategory.STROBE
        }

        if (isFlow || isCurtain || isDreaming) {
            categories += ModeCategory.BREATHING
        }

        val isChaseKeyword = upper.contains("TRAILING") ||
            upper.contains("STREAMING") ||
            upper.contains("FOLLOW SPOT") ||
            upper.contains("HORSE RACE") ||
            upper.contains("RUN") ||
            upper.contains("SWAB")
        val isDirectionalScroll = (upper.contains("FORWARD") || upper.contains("BACKWARD")) &&
            !isFlow && !isFlutter && !isDreaming

        if (isChaseKeyword || isDirectionalScroll) {
            categories += ModeCategory.CHASE
        }

        return categories
    }

    private fun derivePreviewColors(code: Int, displayTitle: String): List<RgbColor> {
        val upper = displayTitle.uppercase(Locale.US)
        if (code == AUTO_MODE_CODE || upper.contains("DREAMING")) {
            return DREAMING_QUAD
        }

        val extracted = TOKEN_REGEX.findAll(upper)
            .mapNotNull { tokenToColor(it.value) }
            .distinct()
            .toList()

        if (upper.contains("7 COLORS") || upper.contains("7 COLOR")) {
            val accent = extracted.lastOrNull()
            return if (accent != null && upper.contains(" ON ")) {
                (listOf(COLOR_RD, COLOR_GN, COLOR_BU) + accent).distinct().let { colors ->
                    if (colors.size >= 2) colors else RAINBOW_QUAD
                }
            } else {
                RAINBOW_QUAD
            }
        }

        if (upper.contains("6 COLORS")) {
            val excluded = extracted.firstOrNull()
            return RAINBOW_BASE.filterNot { it == excluded }.take(4)
        }

        if (extracted.size >= 2) {
            return extracted.take(4)
        }

        val single = extracted.firstOrNull() ?: if (upper.contains("WHITE")) COLOR_WH else null
        if (single != null) {
            return listOf(single, dimmedCompanion(single))
        }

        return RAINBOW_QUAD
    }

    private fun tokenToColor(token: String): RgbColor? = when (token) {
        "RD" -> COLOR_RD
        "GN" -> COLOR_GN
        "BU" -> COLOR_BU
        "YE" -> COLOR_YE
        "CN" -> COLOR_CN
        "VT" -> COLOR_VT
        "WH" -> COLOR_WH
        "BK" -> COLOR_BK
        else -> null
    }

    private fun dimmedCompanion(color: RgbColor): RgbColor = RgbColor(
        r = (color.r * 0.35f).toInt().coerceIn(0, 255),
        g = (color.g * 0.35f).toInt().coerceIn(0, 255),
        b = (color.b * 0.35f).toInt().coerceIn(0, 255),
    )
}
