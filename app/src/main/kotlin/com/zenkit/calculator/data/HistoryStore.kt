package com.zenkit.calculator.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.zenkit.calculator.domain.HistoryRecord
import com.zenkit.calculator.domain.HistoryRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expression: String,
    val value: String,
    val mode: String,
    val angle: String,
    val timestamp: Long,
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY timestamp DESC, id DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: HistoryEntity)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY timestamp DESC, id DESC LIMIT ${HistoryRules.LIMIT})")
    suspend fun trimToLimit()

    @Query("DELETE FROM history")
    suspend fun clear()
}

@Database(entities = [HistoryEntity::class], version = 1, exportSchema = false)
abstract class CalculatorDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    companion object {
        private const val NAME = "zenkit-calculator.db"

        @Volatile
        private var instance: CalculatorDatabase? = null

        fun getInstance(context: Context): CalculatorDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CalculatorDatabase::class.java,
                    NAME,
                ).build().also { instance = it }
            }
    }
}

/** 历史存储抽象：Room 实现与测试用内存实现共用。 */
interface HistoryStore {
    val history: Flow<List<HistoryRecord>>

    suspend fun add(record: HistoryRecord)

    /** 删除单条记录：按 [HistoryRecord.id] 匹配，id 为 0 时忽略。 */
    suspend fun remove(record: HistoryRecord)

    /** 恢复被删除的记录（用于撤销删除）：保留原 id 与时间戳，按原排序位置放回。 */
    suspend fun restore(record: HistoryRecord)

    suspend fun clear()
}

/** 字段校验：缺字段 / 非法枚举值的数据过滤掉（§5.2）。 */
internal fun HistoryEntity.toDomainOrNull(): HistoryRecord? {
    val expr = expression.trim()
    val text = value.trim()
    if (expr.isEmpty() || text.isEmpty() || timestamp <= 0L) return null
    val m = HistoryRules.normalizeMode(mode) ?: return null
    val a = HistoryRules.normalizeAngle(angle) ?: return null
    return HistoryRecord(expr, text, m, a, timestamp, id)
}

internal fun HistoryRecord.toEntity(): HistoryEntity = HistoryEntity(
    id = id,
    expression = expression,
    value = value,
    mode = HistoryRules.modeKey(mode),
    angle = HistoryRules.angleKey(angle),
    timestamp = timestamp,
)

class RoomHistoryStore(private val dao: HistoryDao) : HistoryStore {

    override val history: Flow<List<HistoryRecord>> = dao.observeAll().map { rows ->
        rows.mapNotNull { it.toDomainOrNull() }
    }

    override suspend fun add(record: HistoryRecord) {
        dao.insert(record.toEntity())
        dao.trimToLimit()
    }

    override suspend fun remove(record: HistoryRecord) {
        if (record.id != 0L) dao.deleteById(record.id)
    }

    override suspend fun restore(record: HistoryRecord) {
        // 记录已从表中删除，按原 id 重新插入即可回到原排序位置（查询按 timestamp DESC, id DESC）。
        add(record)
    }

    override suspend fun clear() {
        dao.clear()
    }
}

/** 测试用内存实现。 */
class InMemoryHistoryStore : HistoryStore {
    private val state = MutableStateFlow<List<HistoryRecord>>(emptyList())
    private var nextId = 0L
    override val history: Flow<List<HistoryRecord>> = state

    val snapshot: List<HistoryRecord> get() = state.value

    override suspend fun add(record: HistoryRecord) {
        val id = if (record.id != 0L) record.id else ++nextId
        if (id > nextId) nextId = id
        state.value = HistoryRules.insertTrimmed(state.value, record.copy(id = id))
    }

    override suspend fun remove(record: HistoryRecord) {
        if (record.id == 0L) return
        state.value = state.value.filterNot { it.id == record.id }
    }

    override suspend fun restore(record: HistoryRecord) {
        val id = if (record.id != 0L) record.id else ++nextId
        if (id > nextId) nextId = id
        val restored = record.copy(id = id)
        state.value = (state.value.filterNot { it.id == id } + restored)
            .sortedWith(compareByDescending<HistoryRecord> { it.timestamp }.thenByDescending { it.id })
            .take(HistoryRules.LIMIT)
    }

    override suspend fun clear() {
        state.value = emptyList()
    }
}
