package com.zenkit.calculator.domain

/**
 * 历史记录：字段与校验规则来自 legacy 分支 spec/semantics.md §5。
 * mode / angle 以字符串存储，读取时校验（损坏数据过滤掉）。
 */
data class HistoryRecord(
    val expression: String,
    val value: String,
    val mode: Mode,
    val angle: Angle,
    val timestamp: Long,
    /** 数据库自增主键；内存构造（回放、测试等）时默认为 0。 */
    val id: Long = 0L,
)

object HistoryRules {
    const val LIMIT = 200

    /**
     * 插入首位并裁剪到上限 200；重复表达式不去重。返回新列表。
     */
    fun insertTrimmed(current: List<HistoryRecord>, item: HistoryRecord, limit: Int = LIMIT): List<HistoryRecord> {
        if (limit <= 0) return emptyList()
        val next = ArrayList<HistoryRecord>(minOf(current.size + 1, limit))
        next.add(item)
        for (r in current) {
            if (next.size >= limit) break
            next.add(r)
        }
        return next
    }

    /** 按关键字过滤历史：匹配表达式或结果（忽略大小写与首尾空白）；空关键字返回全部。 */
    fun filter(records: List<HistoryRecord>, query: String): List<HistoryRecord> {
        val q = query.trim()
        if (q.isEmpty()) return records
        return records.filter { r ->
            r.expression.contains(q, ignoreCase = true) || r.value.contains(q, ignoreCase = true)
        }
    }

    fun normalizeMode(raw: String?): Mode? = when (raw?.lowercase()) {
        "standard" -> Mode.STANDARD
        "scientific" -> Mode.SCIENTIFIC
        else -> null
    }

    fun normalizeAngle(raw: String?): Angle? = when (raw?.lowercase()) {
        "deg" -> Angle.DEG
        "rad" -> Angle.RAD
        "grad" -> Angle.GRAD
        else -> null
    }

    fun modeKey(mode: Mode): String = when (mode) {
        Mode.STANDARD -> "standard"
        Mode.SCIENTIFIC -> "scientific"
    }

    fun angleKey(angle: Angle): String = when (angle) {
        Angle.DEG -> "deg"
        Angle.RAD -> "rad"
        Angle.GRAD -> "grad"
    }

    /** 校验并过滤损坏 / 缺字段的原始记录。 */
    fun sanitize(raw: List<RawHistory>): List<HistoryRecord> = raw.mapNotNull { r ->
        val expr = r.expression?.trim().orEmpty()
        val value = r.value?.trim().orEmpty()
        if (expr.isEmpty() || value.isEmpty() || r.timestamp <= 0L) return@mapNotNull null
        val mode = normalizeMode(r.mode) ?: return@mapNotNull null
        val angle = normalizeAngle(r.angle) ?: return@mapNotNull null
        HistoryRecord(expr, value, mode, angle, r.timestamp)
    }

    data class RawHistory(
        val expression: String?,
        val value: String?,
        val mode: String?,
        val angle: String?,
        val timestamp: Long,
    )
}
