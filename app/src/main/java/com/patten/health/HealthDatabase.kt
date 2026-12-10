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

fun exportRecordsToCsv(context: Context, records: List<HealthRecord>): File {
    val sdf = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault())
    val fileName = "PattensHealth_Records_${sdf.format(Date())}.csv"
    val exportDir = context.getExternalFilesDir(null) ?: context.filesDir
    val file = File(exportDir, fileName)

    val sb = StringBuilder()
    sb.append("\uFEFF")
    sb.append("日期,时间,测糖场景,血糖值(mmol/L),状态评估,是否按时服药,备注标签\n")
    for (r in records) {
        val status = when {
            r.glucose < 3.9f -> "偏低"
            (r.mealPeriod == "空腹" && r.glucose > 6.1f) || (r.mealPeriod != "空腹" && r.glucose > 7.8f) -> "偏高"
            else -> "正常"
        }
        val med = if (r.medicationTaken) "已按时服药" else "未按时/漏服"
        sb.append("${r.dateStr},${r.timeStr},${r.mealPeriod},${String.format(Locale.US, "%.1f", r.glucose)},$status,$med,\"${r.tags}\"\n")
    }
    file.writeText(sb.toString(), Charsets.UTF_8)
    return file
}
