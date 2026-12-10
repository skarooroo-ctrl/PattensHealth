package com.patten.health

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@Entity(tableName = "health_records")
data class HealthRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val dateStr: String,       // 例如 2026.12.10
    val timeStr: String,       // 例如 14:00
    val mealPeriod: String,    // 空腹, 早餐后, 午餐前, 午餐后, 晚餐前, 晚餐后, 睡前, 随机
    val glucose: Float,        // 血糖值 mmol/L
    val medicationTaken: Boolean, // true=已按时服药, false=未按时服药
    val tags: String           // 逗号分隔备注标签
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

// 导出 CSV 文件供定期就医使用
fun exportRecordsToCsv(context: Context, records: List<HealthRecord>): File {
    val sdf = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault())
    val fileName = "PattensHealth_Records_${sdf.format(Date())}.csv"
    val exportDir = context.getExternalFilesDir(null) ?: context.filesDir
    val file = File(exportDir, fileName)

    val sb = StringBuilder()
    // 写入 UTF-8 BOM 防止 Excel 打开中文乱码
    sb.append("\uFEFF")
    sb.append("日期,时间,测糖场景,血糖值(mmol/L),状态评估,是否按时服药,备注标签\n")
    for (r in records) {
        val status = when {
            r.glucose < 3.9f -> "偏低"
            (r.mealPeriod == "空腹" && r.glucose > 6.1f) || (r.mealPeriod != "空腹" && r.glucose > 7.8f) -> "偏高"
            else -> "正常"
        }
        val med = if (r.medicationTaken) "已按时服药" else "未按时/漏服"
        sb.append("${r.dateStr},${r.timeStr},${r.mealPeriod},${String.format(Locale.US, "\%.1f", r.glucose)},$status,$med,\"${r.tags}\"\n")
    }
    file.writeText(sb.toString(), Charsets.UTF_8)
    return file
}
