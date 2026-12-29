package com.zenkit.calculator.domain

/**
 * 换算单位定义。线性单位用 factor 表示「1 单位 = factor × 基准单位」；
 * 温度使用仿射 toBase / fromBase。
 */
data class ConversionUnit(
    val id: String,
    val name: String,
    val symbol: String,
    val toBase: (Double) -> Double,
    val fromBase: (Double) -> Double,
    /** 线性单位的换算系数（1 单位 = factor × 基准单位）；温度等仿射单位为 null。 */
    val linearFactor: Double? = null,
)

data class ConversionCategory(
    val id: String,
    val name: String,
    val description: String,
    val units: List<ConversionUnit>,
    val defaultFromId: String,
    val defaultToId: String,
) {
    fun unit(id: String): ConversionUnit? = units.firstOrNull { it.id == id }

    fun convert(fromId: String, toId: String, value: Double): Double? {
        if (!value.isFinite()) return null
        val from = unit(fromId) ?: return null
        val to = unit(toId) ?: return null
        val fromFactor = from.linearFactor
        val toFactor = to.linearFactor
        val result = if (fromFactor != null && toFactor != null) {
            // 线性单位直接用系数比换算，避免极大输入在中间换算时先溢出。
            value * (fromFactor / toFactor)
        } else {
            to.fromBase(from.toBase(value))
        }
        return if (result.isFinite()) result else null
    }
}

object ConversionTables {

    private fun linear(id: String, name: String, symbol: String, factor: Double) = ConversionUnit(
        id = id,
        name = name,
        symbol = symbol,
        toBase = { it * factor },
        fromBase = { it / factor },
        linearFactor = factor,
    )

    val LENGTH = ConversionCategory(
        id = "length",
        name = "长度",
        description = "毫米、厘米、米、千米、英寸、英尺、码、英里",
        units = listOf(
            linear("mm", "毫米", "mm", 0.001),
            linear("cm", "厘米", "cm", 0.01),
            linear("m", "米", "m", 1.0),
            linear("km", "千米", "km", 1000.0),
            linear("in", "英寸", "in", 0.0254),
            linear("ft", "英尺", "ft", 0.3048),
            linear("yd", "码", "yd", 0.9144),
            linear("mi", "英里", "mi", 1609.344),
        ),
        defaultFromId = "m",
        defaultToId = "cm",
    )

    val AREA = ConversionCategory(
        id = "area",
        name = "面积",
        description = "平方毫米、平方厘米、平方米、平方千米、公顷、亩、平方英尺",
        units = listOf(
            linear("mm2", "平方毫米", "mm²", 1e-6),
            linear("cm2", "平方厘米", "cm²", 1e-4),
            linear("m2", "平方米", "m²", 1.0),
            linear("km2", "平方千米", "km²", 1e6),
            linear("ha", "公顷", "ha", 10000.0),
            linear("mu", "亩", "亩", 2000.0 / 3.0),
            linear("ft2", "平方英尺", "ft²", 0.09290304),
        ),
        defaultFromId = "m2",
        defaultToId = "ft2",
    )

    val VOLUME = ConversionCategory(
        id = "volume",
        name = "体积",
        description = "毫升、立方厘米、升、立方米、美制加仑、立方英尺",
        units = listOf(
            linear("ml", "毫升", "mL", 1e-6),
            linear("cm3", "立方厘米", "cm³", 1e-6),
            linear("l", "升", "L", 0.001),
            linear("m3", "立方米", "m³", 1.0),
            linear("gal", "美制加仑", "gal", 0.003785411784),
            linear("ft3", "立方英尺", "ft³", 0.028316846592),
        ),
        defaultFromId = "l",
        defaultToId = "ml",
    )

    val WEIGHT = ConversionCategory(
        id = "weight",
        name = "重量",
        description = "毫克、克、千克、吨、斤、盎司、磅",
        units = listOf(
            linear("mg", "毫克", "mg", 1e-6),
            linear("g", "克", "g", 0.001),
            linear("kg", "千克", "kg", 1.0),
            linear("t", "吨", "t", 1000.0),
            linear("jin", "斤", "斤", 0.5),
            linear("oz", "盎司", "oz", 0.028349523125),
            linear("lb", "磅", "lb", 0.45359237),
        ),
        defaultFromId = "kg",
        defaultToId = "g",
    )

    val TEMPERATURE = ConversionCategory(
        id = "temperature",
        name = "温度",
        description = "摄氏度、华氏度、开尔文",
        units = listOf(
            ConversionUnit("c", "摄氏度", "°C", toBase = { it }, fromBase = { it }),
            ConversionUnit(
                "f", "华氏度", "°F",
                toBase = { (it - 32.0) * 5.0 / 9.0 },
                fromBase = { it * 9.0 / 5.0 + 32.0 },
            ),
            ConversionUnit(
                "k", "开尔文", "K",
                toBase = { it - 273.15 },
                fromBase = { it + 273.15 },
            ),
        ),
        defaultFromId = "c",
        defaultToId = "f",
    )

    val SPEED = ConversionCategory(
        id = "speed",
        name = "速度",
        description = "米/秒、千米/时、英里/时、节、英尺/秒",
        units = listOf(
            linear("ms", "米/秒", "m/s", 1.0),
            linear("kmh", "千米/时", "km/h", 1.0 / 3.6),
            linear("mph", "英里/时", "mph", 0.44704),
            linear("kn", "节", "kn", 1852.0 / 3600.0),
            linear("fts", "英尺/秒", "ft/s", 0.3048),
        ),
        defaultFromId = "ms",
        defaultToId = "kmh",
    )

    val PRESSURE = ConversionCategory(
        id = "pressure",
        name = "压强",
        description = "帕斯卡、百帕、千帕、兆帕、巴、标准大气压、毫米汞柱、psi",
        units = listOf(
            linear("pa", "帕斯卡", "Pa", 1.0),
            linear("hpa", "百帕", "hPa", 100.0),
            linear("kpa", "千帕", "kPa", 1000.0),
            linear("mpa", "兆帕", "MPa", 1e6),
            linear("bar", "巴", "bar", 1e5),
            linear("atm", "标准大气压", "atm", 101325.0),
            linear("mmhg", "毫米汞柱", "mmHg", 133.322387415),
            linear("psi", "磅力/平方英寸", "psi", 6894.757293168),
        ),
        defaultFromId = "kpa",
        defaultToId = "pa",
    )

    val POWER = ConversionCategory(
        id = "power",
        name = "功率",
        description = "瓦、千瓦、兆瓦、公制马力、英制马力",
        units = listOf(
            linear("w", "瓦", "W", 1.0),
            linear("kw", "千瓦", "kW", 1000.0),
            linear("mw", "兆瓦", "MW", 1e6),
            linear("hp", "公制马力", "PS", 735.49875),
            linear("ihp", "英制马力", "hp", 745.699871582),
        ),
        defaultFromId = "kw",
        defaultToId = "w",
    )

    val all: List<ConversionCategory> = listOf(
        LENGTH, AREA, VOLUME, WEIGHT, TEMPERATURE, SPEED, PRESSURE, POWER,
    )

    fun byId(id: String): ConversionCategory? = all.firstOrNull { it.id == id }
}
