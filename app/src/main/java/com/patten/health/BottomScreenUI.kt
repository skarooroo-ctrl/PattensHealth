package com.patten.health

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

@Composable
fun BottomScreenEntry(
    editingRecord: HealthRecord? = null,
    onCancelEdit: () -> Unit = {},
    onSaveRecord: (HealthRecord) -> Unit
) {
    val context = LocalContext.current

    val mealOptions = listOf("空腹", "早餐后", "午餐前", "午餐后", "晚餐前", "晚餐后", "睡前", "随机")
    val tagOptions = listOf("无异常", "饮食多糖", "运动后", "身体不适", "测前饮水", "补充记录")

    // 为备注标签匹配参考图里的柔和马卡龙色调
    fun pastelColorForTag(tag: String): Color = when (tag) {
        "无异常" -> Color(0xFFE4F4EE)     // 柔和薄荷绿
        "饮食多糖" -> Color(0xFFFEF0DF)   // 暖杏蜜桃色
        "运动后" -> Color(0xFFE4F1FE)     // 晴空浅蓝
        "身体不适" -> Color(0xFFFDECE8)   // 柔和珊瑚粉
        "测前饮水" -> Color(0xFFEDE8F9)   // 薰衣草浅紫
        else -> Color(0xFFF3EFE6)         // 暖米色
    }

    var selectedMeal by remember { mutableStateOf("午餐后") }
    var glucoseValue by remember { mutableFloatStateOf(6.5f) }
    var medicationTaken by remember { mutableStateOf(true) }
    var selectedTags by remember { mutableStateOf(setOf("无异常")) }
    var showKeypad by remember { mutableStateOf(false) }
    var keypadBuffer by remember { mutableStateOf("") }

    var currentDateStr by remember {
        mutableStateOf(SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(Date()))
    }
    var currentTimeStr by remember {
        mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
    }

    LaunchedEffect(editingRecord) {
        if (editingRecord != null) {
            selectedMeal = editingRecord.mealPeriod
            glucoseValue = editingRecord.glucose
            medicationTaken = editingRecord.medicationTaken
            currentDateStr = editingRecord.dateStr
            currentTimeStr = editingRecord.timeStr
            val parsedTags = editingRecord.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            selectedTags = if (parsedTags.isEmpty()) setOf("无异常") else parsedTags
        } else {
            val now = Date()
            currentDateStr = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(now)
            currentTimeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
            selectedMeal = "午餐后"
            glucoseValue = 6.5f
            medicationTaken = true
            selectedTags = setOf("无异常")
        }
    }

    val statusStr = evaluateGlucoseStatus(selectedMeal, glucoseValue)
    val isHigh = statusStr == "偏高"
    val isLow = statusStr == "偏低"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
            .systemBarsPadding()
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(18.dp))
                .background(CardWhite)
                .border(
                    width = if (editingRecord != null) 2.dp else 0.dp,
                    color = if (editingRecord != null) LineOrange else Color.Transparent,
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (editingRecord != null) "修改已登记记录 / Edit Entry" else "新建记录 / New Log Entry",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (editingRecord != null) LineOrange else NavyPrimary
                    )
                    if (editingRecord != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = Color(0xFFFEF0DF),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "编辑模式",
                                color = LineOrange,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Surface(
                    color = BgLight,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.clickable {
                        val now = Date()
                        currentDateStr = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(now)
                        currentTimeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
                        Toast.makeText(context, "已同步当前系统时间", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$currentDateStr  $currentTimeStr",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                    }
                }
            }

            Column {
                Text("1. 测糖场景 / Meal Period", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    mealOptions.forEach { meal ->
                        val active = meal == selectedMeal
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (active) NavyPrimary else BgLight)
                                .clickable { selectedMeal = meal },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (active) "✓ $meal" else meal,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else Color(0xFF3E4C49)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(0.52f)) {
                    Text("2. 血糖数值 / Blood Glucose", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = BgLight,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEDE8DF))
                                        .clickable {
                                            glucoseValue = ((glucoseValue - 0.1f).coerceAtLeast(1.0f) * 10).roundToInt() / 10f
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("-0.1", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                }

                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    modifier = Modifier.clickable {
                                        keypadBuffer = ""
                                        showKeypad = true
                                    }
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.1f", glucoseValue),
                                        fontSize = 36.sp,
                                        fontWeight = FontWeight.Black,
                                        color = NavyPrimary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "mmol/L",
                                        fontSize = 12.sp,
                                        color = Color(0xFF6B7B78),
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEDE8DF))
                                        .clickable {
                                            glucoseValue = ((glucoseValue + 0.1f).coerceAtMost(33.3f) * 10).roundToInt() / 10f
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+0.1", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                }
                            }

                            val statusBg = when {
                                isHigh -> HighBg
                                isLow -> Color(0xFFFEF0DF)
                                else -> MintBg
                            }
                            val statusColor = when {
                                isHigh -> HighCoral
                                isLow -> LineOrange
                                else -> MintGreen
                            }
                            val statusLabel = when {
                                isHigh -> "偏高 / High ▲ (点击数字可直接输入)"
                                isLow -> "偏低 / Low ▼ (点击数字可直接输入)"
                                else -> "正常范围 / Normal ✓ (点击数字可直接输入)"
                            }

                            Surface(color = statusBg, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = statusLabel,
                                    color = statusColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(0.48f)) {
                    Text("3. 用药情况 / Medication", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .border(
                                    width = if (medicationTaken) 2.dp else 1.dp,
                                    color = if (medicationTaken) MintGreen else Color(0xFFE2DDD4),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { medicationTaken = true },
                            color = if (medicationTaken) MintBg else BgLight,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Medication,
                                    contentDescription = null,
                                    tint = if (medicationTaken) MintGreen else Color(0xFF949E9B),
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "已按时服药",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (medicationTaken) NavyPrimary else Color(0xFF6B7B78)
                                )
                                Text(
                                    text = "On Time",
                                    fontSize = 10.sp,
                                    color = if (medicationTaken) MintGreen else Color(0xFF949E9B)
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .border(
                                    width = if (!medicationTaken) 2.dp else 1.dp,
                                    color = if (!medicationTaken) Color(0xFF6B7B78) else Color(0xFFE2DDD4),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { medicationTaken = false },
                            color = if (!medicationTaken) Color(0xFFEDE8DF) else BgLight,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Medication,
                                    contentDescription = null,
                                    tint = Color(0xFF949E9B),
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "未按时服药",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!medicationTaken) NavyPrimary else Color(0xFF6B7B78)
                                )
                                Text(
                                    text = "Missed / 漏服",
                                    fontSize = 10.sp,
                                    color = Color(0xFF6B7B78)
                                )
                            }
                        }
                    }
                }
            }

            Column {
                Text("4. 快速备注 / Quick Tags", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tagOptions.forEach { tag ->
                        val active = selectedTags.contains(tag)
                        val chipBg = if (active) pastelColorForTag(tag) else BgLight
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(chipBg)
                                .border(
                                    1.2.dp,
                                    if (active) NavyPrimary else Color.Transparent,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    selectedTags = if (tag == "无异常") {
                                        setOf("无异常")
                                    } else {
                                        val next = (selectedTags - "无异常").toMutableSet()
                                        if (next.contains(tag)) next.remove(tag) else next.add(tag)
                                        if (next.isEmpty()) setOf("无异常") else next
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = tag,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) NavyPrimary else Color(0xFF4A5956)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (editingRecord != null) {
                            onCancelEdit()
                        } else {
                            selectedMeal = "午餐后"
                            glucoseValue = 6.5f
                            medicationTaken = true
                            selectedTags = setOf("无异常")
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.32f)
                        .height(44.dp)
                ) {
                    Text(
                        text = if (editingRecord != null) "取消修改 / Cancel" else "清空重置 / Reset",
                        fontSize = 12.sp,
                        color = NavyPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = {
                        val now = Date()
                        val record = if (editingRecord != null) {
                            editingRecord.copy(
                                dateStr = currentDateStr,
                                timeStr = currentTimeStr,
                                mealPeriod = selectedMeal,
                                glucose = glucoseValue,
                                medicationTaken = medicationTaken,
                                tags = selectedTags.joinToString(",")
                            )
                        } else {
                            HealthRecord(
                                timestamp = now.time,
                                dateStr = currentDateStr,
                                timeStr = currentTimeStr,
                                mealPeriod = selectedMeal,
                                glucose = glucoseValue,
                                medicationTaken = medicationTaken,
                                tags = selectedTags.joinToString(",")
                            )
                        }
                        onSaveRecord(record)
                        Toast.makeText(
                            context,
                            if (editingRecord != null) "修改已保存并同步至上屏！" else "已保存并同步至上屏！",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (editingRecord != null) LineOrange else NavyPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.68f)
                        .height(44.dp)
                ) {
                    Text(
                        text = if (editingRecord != null)
                            "保存修改并同步至上屏 / Update ➔"
                        else
                            "确认保存并同步至上屏 / Save & Sync ➔",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        if (showKeypad) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable { showKeypad = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardWhite,
                    modifier = Modifier
                        .width(280.dp)
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("直接输入血糖值 (mmol/L)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = BgLight,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (keypadBuffer.isEmpty()) "0.0" else keypadBuffer,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                color = NavyPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val keys = listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9"),
                            listOf(".", "0", "⌫")
                        )
                        keys.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { k ->
                                    Button(
                                        onClick = {
                                            when (k) {
                                                "⌫" -> if (keypadBuffer.isNotEmpty()) keypadBuffer = keypadBuffer.dropLast(1)
                                                "." -> if (!keypadBuffer.contains(".") && keypadBuffer.length < 4) keypadBuffer += "."
                                                else -> if (keypadBuffer.length < 4) keypadBuffer += k
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = BgLight),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                    ) {
                                        Text(k, color = NavyPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val parsed = keypadBuffer.toFloatOrNull()
                                if (parsed != null && parsed in 1.0f..35.0f) {
                                    glucoseValue = (parsed * 10).roundToInt() / 10f
                                }
                                showKeypad = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("确定", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
