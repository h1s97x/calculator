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

    suspend fun clear()
}

/** 字段校验：缺字段 / 非法枚举值的数据过滤掉（§5.2）。 */
internal fun HistoryEntity.toDomainOrNull(): HistoryRecord? {
    val expr = expression.trim()
    val text = value.trim()
    if (expr.isEmpty() || text.isEmpty() || timestamp <= 0L) return null
    val m = HistoryRules.normalizeMode(mode) ?: return null
    val a = HistoryRules.normalizeAngle(angle) ?: return null
    return HistoryRecord(expr, text, m, a, timestamp)
}

internal fun HistoryRecord.toEntity(): HistoryEntity = HistoryEntity(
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

    override suspend fun clear() {
        dao.clear()
    }
}

/** 测试用内存实现。 */
class InMemoryHistoryStore : HistoryStore {
    private val state = MutableStateFlow<List<HistoryRecord>>(emptyList())
    override val history: Flow<List<HistoryRecord>> = state

    val snapshot: List<HistoryRecord> get() = state.value

    override suspend fun add(record: HistoryRecord) {
        state.value = HistoryRules.insertTrimmed(state.value, record)
    }

    override suspend fun clear() {
        state.value = emptyList()
    }
}
