package com.patten.health

import android.widget.Toast
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

// 下屏专属高明度色板（抵消副屏硬件偏暗，与上屏记录明细白卡一样通透）
private val BottomCanvasBright = Color(0xFFFDFBF7)   // 极浅暖白画布
private val BottomControlBright = Color(0xFFF8F6F2)  // 极浅奶白控件底色（替代原先发暗的 #FAF7F2 / #EDE8DF）
private val BottomBorderLight = Color(0xFFEAE5DC)    // 极细浅暖灰边框

@Composable
fun BottomScreenEntry(
    editingRecord: HealthRecord? = null,
    onCancelEdit: () -> Unit = {},
    onSaveRecord: (HealthRecord) -> Unit
) {
    val context = LocalContext.current

    val mealOptions = listOf("空腹", "早餐后", "午餐前", "午餐后", "晚餐前", "晚餐后", "睡前", "随机")
    val tagOptions = listOf("无异常", "饮食多糖", "运动后", "身体不适", "测前饮水", "补充记录")

    fun pastelColorForTag(tag: String): Color = when (tag) {
        "无异常" -> Color(0xFFE4F4EE)
        "饮食多糖" -> Color(0xFFFEF0DF)
        "运动后" -> Color(0xFFE4F1FE)
        "身体不适" -> Color(0xFFFDECE8)
        "测前饮水" -> Color(0xFFEDE8F9)
        else -> Color(0xFFF5F2EB)
    }

    var selectedMeal by remember { mutableStateOf("午餐后") }
    var glucoseValue by remember { mutableFloatStateOf(6.5f) }
    var medicationTaken by remember { mutableStateOf(true) }
    var selectedTags by remember { mutableStateOf(setOf("无异常")) }
    var showKeypad by remember { mutableStateOf(false) }
    var keypadBuffer by remember { mutableStateOf("") }

    var showDateTimeDialog by remember { mutableStateOf(false) }
    var currentDateStr by remember {
        mutableStateOf(SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(Date()))
    }
    var currentTimeStr by remember {
        mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
    }
    var tempCalendar by remember { mutableStateOf(Calendar.getInstance()) }

    fun openDateTimePicker() {
        val cal = Calendar.getInstance()
        try {
            val sdf = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault())
            val parsed = sdf.parse("$currentDateStr $currentTimeStr")
            if (parsed != null) {
                cal.time = parsed
            }
        } catch (_: Exception) {
        }
        tempCalendar = cal
        showDateTimeDialog = true
    }

    fun computeTimestampFromStrings(dStr: String, tStr: String): Long {
        return try {
            val sdf = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault())
            sdf.parse("$dStr $tStr")?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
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
            .background(BottomCanvasBright)
    ) {
        // 柔和马卡龙几何色块与波浪
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x55FCE4A6), Color.Transparent),
                    center = Offset(w * 0.06f, h * 0.12f),
                    radius = w * 0.32f
                ),
                radius = w * 0.32f,
                center = Offset(w * 0.06f, h * 0.12f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x55BCE6D4), Color.Transparent),
                    center = Offset(w * 0.94f, h * 0.14f),
                    radius = w * 0.34f
                ),
                radius = w * 0.34f,
                center = Offset(w * 0.94f, h * 0.14f)
            )
            val wavePath = Path().apply {
                moveTo(0f, h * 0.80f)
                cubicTo(
                    w * 0.35f, h * 0.70f,
                    w * 0.70f, h * 0.92f,
                    w, h * 0.78f
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = wavePath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x38E5DFF7), Color(0x5CE5DFF7)),
                    startY = h * 0.70f,
                    endY = h
                )
            )
        }

        // 100% 纯白主卡片（与上屏血糖记录明细白卡完全同亮度）
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(CardWhite)
                .border(
                    width = if (editingRecord != null) 2.dp else 1.dp,
                    color = if (editingRecord != null) LineOrange else BottomBorderLight,
                    shape = RoundedCornerShape(16.dp)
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
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (editingRecord != null) LineOrange else TextDark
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
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Surface(
                    color = BottomControlBright,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .border(1.dp, BottomBorderLight, RoundedCornerShape(12.dp))
                        .clickable { openDateTimePicker() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditCalendar,
                            contentDescription = "修改日期和时间",
                            tint = NavyPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$currentDateStr  $currentTimeStr",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "修改",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                    }
                }
            }

            // 1. 测糖场景
            Column {
                Text("1. 测糖场景 / Meal Period", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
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
                                .height(42.dp)
                                .clip(RoundedCornerShape(21.dp))
                                .background(if (active) NavyPrimary else BottomControlBright)
                                .border(
                                    width = if (active) 0.dp else 1.dp,
                                    color = if (active) Color.Transparent else BottomBorderLight,
                                    shape = RoundedCornerShape(21.dp)
                                )
                                .clickable { selectedMeal = meal },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = meal,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else TextDark,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }

            // 2. 血糖数值 & 3. 用药情况
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(0.52f)) {
                    Text("2. 血糖数值 / Blood Glucose", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(1.dp, BottomBorderLight, RoundedCornerShape(14.dp)),
                        color = BottomControlBright,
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
                                // 步进按钮改为纯白底 + 浅边框，不再用发暗的灰米色
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(CardWhite)
                                        .border(1.dp, BottomBorderLight, CircleShape)
                                        .clickable {
                                            glucoseValue = ((glucoseValue - 0.1f).coerceAtLeast(1.0f) * 10).roundToInt() / 10f
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("-0.1", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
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
                                        fontSize = 42.sp,
                                        fontWeight = FontWeight.Black,
                                        color = TextDark
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "mmol/L",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(bottom = 7.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(CardWhite)
                                        .border(1.dp, BottomBorderLight, CircleShape)
                                        .clickable {
                                            glucoseValue = ((glucoseValue + 0.1f).coerceAtMost(33.3f) * 10).roundToInt() / 10f
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+0.1", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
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
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(0.48f)) {
                    Text("3. 用药情况 / Medication", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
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
                                    color = if (medicationTaken) MintGreen else BottomBorderLight,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { medicationTaken = true },
                            color = if (medicationTaken) MintBg else BottomControlBright,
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
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "已按时服药",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (medicationTaken) TextDark else TextSecondary
                                )
                                Text(
                                    text = "On Time",
                                    fontSize = 12.sp,
                                    color = if (medicationTaken) MintGreen else TextSecondary
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .border(
                                    width = if (!medicationTaken) 2.dp else 1.dp,
                                    color = if (!medicationTaken) HighCoral else BottomBorderLight,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { medicationTaken = false },
                            color = if (!medicationTaken) HighBg else BottomControlBright,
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
                                    tint = if (!medicationTaken) HighCoral else Color(0xFF949E9B),
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "未按时服药",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!medicationTaken) HighCoral else TextSecondary
                                )
                                Text(
                                    text = "Missed / 漏服",
                                    fontSize = 12.sp,
                                    color = if (!medicationTaken) HighCoral else TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 4. 快速备注
            Column {
                Text("4. 快速备注 / Quick Tags", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tagOptions.forEach { tag ->
                        val active = selectedTags.contains(tag)
                        val chipBg = if (active) pastelColorForTag(tag) else BottomControlBright
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(chipBg)
                                .border(
                                    width = if (active) 1.2.dp else 1.dp,
                                    color = if (active) TextDark else BottomBorderLight,
                                    shape = RoundedCornerShape(18.dp)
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
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = tag,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = TextDark
                            )
                        }
                    }
                }
            }

            // 底部保存与重置按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (editingRecord != null) {
                            onCancelEdit()
                        } else {
                            val now = Date()
                            currentDateStr = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(now)
                            currentTimeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
                            selectedMeal = "午餐后"
                            glucoseValue = 6.5f
                            medicationTaken = true
                            selectedTags = setOf("无异常")
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = CardWhite),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.32f)
                        .height(48.dp)
                ) {
                    Text(
                        text = if (editingRecord != null) "取消修改 / Cancel" else "清空重置 / Reset",
                        fontSize = 14.sp,
                        color = TextDark,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = {
                        val finalTimestamp = computeTimestampFromStrings(currentDateStr, currentTimeStr)
                        val record = if (editingRecord != null) {
                            editingRecord.copy(
                                timestamp = finalTimestamp,
                                dateStr = currentDateStr,
                                timeStr = currentTimeStr,
                                mealPeriod = selectedMeal,
                                glucose = glucoseValue,
                                medicationTaken = medicationTaken,
                                tags = selectedTags.joinToString(",")
                            )
                        } else {
                            HealthRecord(
                                timestamp = finalTimestamp,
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
                        .height(48.dp)
                ) {
                    Text(
                        text = if (editingRecord != null)
                            "保存修改并同步至上屏 / Update ➔"
                        else
                            "确认保存并同步至上屏 / Save & Sync ➔",
                        fontSize = 15.sp,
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
                        .width(300.dp)
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("直接输入血糖值 (mmol/L)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = BottomControlBright,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (keypadBuffer.isEmpty()) "0.0" else keypadBuffer,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black,
                                color = TextDark,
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
                                        colors = ButtonDefaults.buttonColors(containerColor = BottomControlBright),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                    ) {
                                        Text(k, color = TextDark, fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Text("确定", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (showDateTimeDialog) {
            val previewDate = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(tempCalendar.time)
            val previewHour = String.format(Locale.US, "%02d", tempCalendar.get(Calendar.HOUR_OF_DAY))
            val previewMin = String.format(Locale.US, "%02d", tempCalendar.get(Calendar.MINUTE))

            fun shiftCalendar(field: Int, amount: Int) {
                val next = (tempCalendar.clone() as Calendar).apply { add(field, amount) }
                tempCalendar = next
            }

            fun setRelativeDay(daysAgo: Int) {
                val now = Calendar.getInstance()
                val next = (tempCalendar.clone() as Calendar).apply {
                    set(Calendar.YEAR, now.get(Calendar.YEAR))
                    set(Calendar.DAY_OF_YEAR, now.get(Calendar.DAY_OF_YEAR))
                    add(Calendar.DAY_OF_YEAR, -daysAgo)
                }
                tempCalendar = next
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { showDateTimeDialog = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CardWhite,
                    modifier = Modifier
                        .width(420.dp)
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("调整测糖日期与时间", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            Surface(
                                color = MintBg,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable {
                                    tempCalendar = Calendar.getInstance()
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.MyLocation, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("同步此刻", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                }
                            }
                        }

                        Surface(
                            color = BottomControlBright,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(CardWhite)
                                            .border(1.dp, BottomBorderLight, RoundedCornerShape(8.dp))
                                            .clickable { shiftCalendar(Calendar.DAY_OF_YEAR, -1) }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("-1 天", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                    }

                                    Text(
                                        text = previewDate,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = TextDark
                                    )

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(CardWhite)
                                            .border(1.dp, BottomBorderLight, RoundedCornerShape(8.dp))
                                            .clickable { shiftCalendar(Calendar.DAY_OF_YEAR, 1) }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("+1 天", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(2 to "前天", 1 to "昨天", 0 to "今天").forEach { (ago, label) ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(CardWhite)
                                                .border(1.dp, BottomBorderLight, RoundedCornerShape(8.dp))
                                                .clickable { setRelativeDay(ago) }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = BottomControlBright,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("小时 (Hour)", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(CardWhite)
                                                .border(1.dp, BottomBorderLight, CircleShape)
                                                .clickable { shiftCalendar(Calendar.HOUR_OF_DAY, -1) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("-1", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                        }
                                        Text(previewHour, fontSize = 24.sp, fontWeight = FontWeight.Black, color = TextDark)
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(CardWhite)
                                                .border(1.dp, BottomBorderLight, CircleShape)
                                                .clickable { shiftCalendar(Calendar.HOUR_OF_DAY, 1) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("+1", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                        }
                                    }
                                }
                            }

                            Surface(
                                color = BottomControlBright,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("分钟 (Minute)", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(CardWhite)
                                                    .border(1.dp, BottomBorderLight, CircleShape)
                                                    .clickable { shiftCalendar(Calendar.MINUTE, -5) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("-5", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(CardWhite)
                                                    .border(1.dp, BottomBorderLight, CircleShape)
                                                    .clickable { shiftCalendar(Calendar.MINUTE, -1) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("-1", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                            }
                                        }

                                        Text(previewMin, fontSize = 24.sp, fontWeight = FontWeight.Black, color = TextDark)

                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(CardWhite)
                                                    .border(1.dp, BottomBorderLight, CircleShape)
                                                    .clickable { shiftCalendar(Calendar.MINUTE, 1) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("+1", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(CardWhite)
                                                    .border(1.dp, BottomBorderLight, CircleShape)
                                                    .clickable { shiftCalendar(Calendar.MINUTE, 5) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("+5", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showDateTimeDialog = false },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(0.35f)
                                    .height(42.dp)
                            ) {
                                Text("取消", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            }
                            Button(
                                onClick = {
                                    currentDateStr = previewDate
                                    currentTimeStr = "$previewHour:$previewMin"
                                    showDateTimeDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(0.65f)
                                    .height(42.dp)
                            ) {
                                Text("确认使用该时间", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
