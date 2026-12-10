package com.patten.health

import android.content.Context
import android.net.Uri
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.util.*

@Entity(tableName = "health_records")
data class HealthRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val dateStr: String,
    val timeStr: String,
    val mealPeriod: String,
    val glucose: Float,
    val medicationTaken: Boolean,
    val tags: String
)

@Dao
interface HealthDao {
    @Query("SELECT * FROM health_records ORDER BY timestamp DESC LIMIT 30")
    fun getRecent30Records(): Flow<List<HealthRecord>>

    @Query("SELECT * FROM health_records ORDER BY timestamp DESC")
    suspend fun getAllRecordsList(): List<HealthRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: HealthRecord)

    @Delete
    suspend fun deleteRecord(record: HealthRecord)

    @Query("SELECT COUNT(*) FROM health_records")
    suspend fun getCount(): Int
}

@Database(entities = [HealthRecord::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun healthDao(): HealthDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pattens_health_db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}

// 8年糖友专属控糖评估标准：空腹 <= 7.0，餐前 <= 7.5，餐后/睡前/随机 <= 10.0，低血糖 < 3.9
fun evaluateGlucoseStatus(mealPeriod: String, glucose: Float): String {
    if (glucose < 3.9f) return "偏低"
    val upperLimit = when (mealPeriod) {
        "空腹" -> 7.0f
        "午餐前", "晚餐前" -> 7.5f
        else -> 10.0f // 早餐后、午餐后、晚餐后、睡前、随机
    }
    return if (glucose > upperLimit) "偏高" else "正常"
}

fun writeRecordsCsvToUri(context: Context, uri: Uri, records: List<HealthRecord>) {
    val sb = StringBuilder()
    sb.append("\uFEFF")
    sb.append("日期,时间,测糖场景,血糖值(mmol/L),状态评估,是否按时服药,备注标签\n")
    for (r in records) {
        val status = evaluateGlucoseStatus(r.mealPeriod, r.glucose)
        val med = if (r.medicationTaken) "已按时服药" else "未按时/漏服"
        sb.append("${r.dateStr},${r.timeStr},${r.mealPeriod},${String.format(Locale.US, "%.1f", r.glucose)},$status,$med,\"${r.tags}\"\n")
    }
    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
    }
}
