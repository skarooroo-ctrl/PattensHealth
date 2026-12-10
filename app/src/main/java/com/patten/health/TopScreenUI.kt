package com.patten.health

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

val TextDark = Color(0xFF18181B)
val TextSecondary = Color(0xFF52525B)
val NavyPrimary = Color(0xFF146159)
val BgLight = Color(0xFFFAF7F2)
val CardWhite = Color(0xFFFFFFFF)
val MintGreen = Color(0xFF2A9D8F)
val MintBg = Color(0xFFE4F4EE)
val HighCoral = Color(0xFFE06D53)
val HighBg = Color(0xFFFDECE8)
val LineOrange = Color(0xFFF2994A)
val LineOrangeLight = Color(0xFFF7B977)
val LineGreen = Color(0xFF2E8B6E)
val LineGreenLight = Color(0xFF7EC4AC)

@Composable
fun TopScreenDashboard(
    records: List<HealthRecord>,
    onEditRecord: (HealthRecord) -> Unit,
    onDeleteRecord: (HealthRecord) -> Unit,
    onExportAll: suspend () -> List<HealthRecord>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedDayIndex by remember { mutableIntStateOf(6) }
    var selectedFilterDate by remember { mutableStateOf<String?>(null) }
    var filterAbnormalOnly by remember { mutableStateOf(false) }

    var showDatePickerDialog by remember { mutableStateOf(false) }
    var showExportRangeDialog by remember { mutableStateOf(false) }
    var exportRangeOption by remember { mutableStateOf("30D") }
    var pendingExportRecords by remember { mutableStateOf<List<HealthRecord>>(emptyList()) }

    var expandedMenuRecordId by remember { mutableStateOf<Int?>(null) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                writeRecordsCsvToUri(context, uri, pendingExportRecords)
                Toast.makeText(
                    context,
                    "导出成功！共保存 ${pendingExportRecords.size} 条记录",
                    Toast.LENGTH_LONG
                ).show()
            } catch (e: Exception) {
                Toast.makeText(context, "保存失败: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val last7DaysData = remember(records) {
        val cal = Calendar.getInstance()
        val sdfDate = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
        val sdfDayLabel = SimpleDateFormat("EE", Locale.ENGLISH)
        (6 downTo 0).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val dStr = sdfDate.format(c.time)
            val label = sdfDayLabel.format(c.time).take(1).uppercase()
            val dayRecords = records.filter { it.dateStr == dStr }
            val count = dayRecords.size
            val maxVal = if (dayRecords.isNotEmpty()) dayRecords.maxOf { it.glucose } else null
            val minVal = if (dayRecords.isNotEmpty()) dayRecords.minOf { it.glucose } else null
            val avg = if (dayRecords.isNotEmpty()) dayRecords.map { it.glucose }.average().toFloat() else null
            val medOk = dayRecords.any { it.medicationTaken }
            Triple(label, dStr, quintuple(maxVal, minVal, avg, count, medOk))
        }
    }

    val validValues = last7DaysData.mapNotNull { it.third.third }
    val weeklyAvg = if (validValues.isNotEmpty()) validValues.average().toFloat() else 0f
    val inRangeCount = records.take(7).count { evaluateGlucoseStatus(it.mealPeriod, it.glucose) == "正常" }
    val medTakenDays = last7DaysData.count { it.third.fifth }

    val availableDates = remember(records) {
        records.map { it.dateStr }.distinct()
    }

    val filteredRecords = remember(records, selectedFilterDate, filterAbnormalOnly) {
        records.filter { r ->
            val matchDate = selectedFilterDate == null || r.dateStr == selectedFilterDate
            val status = evaluateGlucoseStatus(r.mealPeriod, r.glucose)
            val matchFilter = !filterAbnormalOnly || status != "正常"
            matchDate && matchFilter
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
    ) {
        // 参照 MindfulMe 参考图的纯净马卡龙几何色块与柔和波浪（零图案、零图片依赖、耐看治愈）
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. 左上角柔和暖杏黄几何圆弧
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66FCE4A6), Color(0x1AFCE4A6), Color.Transparent),
                    center = Offset(w * 0.04f, h * 0.06f),
                    radius = w * 0.28f
                ),
                radius = w * 0.28f,
                center = Offset(w * 0.04f, h * 0.06f)
            )

            // 2. 右上角柔和鼠尾草薄荷绿几何圆弧
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66BCE6D4), Color(0x1ABCE6D4), Color.Transparent),
                    center = Offset(w * 0.96f, h * 0.10f),
                    radius = w * 0.30f
                ),
                radius = w * 0.30f,
                center = Offset(w * 0.96f, h * 0.10f)
            )

            // 3. 底部柔和薰衣草浅紫几何波浪带（与参考图底部呼应）
            val wavePath = Path().apply {
                moveTo(0f, h * 0.82f)
                cubicTo(
                    w * 0.30f, h * 0.72f,
                    w * 0.65f, h * 0.92f,
                    w, h * 0.80f
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = wavePath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x45E5DFF7), Color(0x70E5DFF7)),
                    startY = h * 0.72f,
                    endY = h
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Image(
                    painter = painterResource(id = R.drawable.pattens_logo),
                    contentDescription = "Patten Go Logo",
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(min = 140.dp, max = 260.dp),
                    contentScale = ContentScale.FillHeight
                )

                val latestHigh = records.firstOrNull { evaluateGlucoseStatus(it.mealPeriod, it.glucose) == "偏高" }
                Surface(
                    color = CardWhite.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.TipsAndUpdates,
                            contentDescription = null,
                            tint = LineOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (latestHigh != null)
                                "控糖洞察：近期 ${latestHigh.mealPeriod} 波动偏高 (${latestHigh.glucose} mmol/L)，建议餐后适量活动"
                            else
                                "控糖洞察：近期血糖波动平稳（8年糖友标准），请继续保持规律作息与用药",
                            fontSize = 13.sp,
                            color = TextDark,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.62f),
                        color = CardWhite.copy(alpha = 0.95f),
                        shape = RoundedCornerShape(16.dp),
                        shadowElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "近7天血糖波动趋势 (mmol/L)",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDark
                                )
                                Text(
                                    text = "均值: ${String.format(Locale.US, "%.1f", weeklyAvg)} | 达标: $inRangeCount/7",
                                    fontSize = 13.sp,
                                    color = TextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            val activeDay = last7DaysData[selectedDayIndex]
                            val (dMax, dMin, _, dCount, _) = activeDay.third
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = NavyPrimary,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = if (dCount > 0)
                                            "${activeDay.second} · 测 ${dCount} 次 (最低 ${String.format(Locale.US, "%.1f", dMin ?: 0f)} ~ 最高 ${String.format(Locale.US, "%.1f", dMax ?: 0f)})"
                                        else
                                            "${activeDay.second} · 暂无血糖登记",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                val w = size.width
                                val h = size.height
                                val maxVal = 15f
                                val minVal = 2f

                                fun yFor(v: Float): Float {
                                    val clamped = v.coerceIn(minVal, maxVal)
                                    return h - ((clamped - minVal) / (maxVal - minVal)) * h
                                }

                                val topNormal = yFor(10.0f)
                                val bottomNormal = yFor(4.4f)
                                drawRect(
                                    color = MintBg.copy(alpha = 0.65f),
                                    topLeft = Offset(0f, topNormal),
                                    size = Size(w, bottomNormal - topNormal)
                                )

                                val stepX = w / 6f

                                val maxPoints = mutableListOf<Pair<Int, Offset>>()
                                val minPoints = mutableListOf<Pair<Int, Offset>>()

                                last7DaysData.forEachIndexed { idx, item ->
                                    val mx = item.third.first
                                    val mn = item.third.second
                                    val x = idx * stepX
                                    if (mx != null && mn != null) {
                                        maxPoints.add(Pair(idx, Offset(x, yFor(mx))))
                                        minPoints.add(Pair(idx, Offset(x, yFor(mn))))
                                    }
                                }

                                last7DaysData.forEachIndexed { idx, item ->
                                    val mx = item.third.first
                                    val mn = item.third.second
                                    if (mx != null && mn != null) {
                                        val x = idx * stepX
                                        drawLine(
                                            color = Color(0xFFE8E2D9),
                                            start = Offset(x, yFor(mx)),
                                            end = Offset(x, yFor(mn)),
                                            strokeWidth = 3.dp.toPx()
                                        )
                                    }
                                }

                                if (maxPoints.size >= 2) {
                                    val pathMax = Path().apply {
                                        moveTo(maxPoints.first().second.x, maxPoints.first().second.y)
                                        for (i in 1 until maxPoints.size) {
                                            lineTo(maxPoints[i].second.x, maxPoints[i].second.y)
                                        }
                                    }
                                    drawPath(
                                        path = pathMax,
                                        color = LineOrangeLight,
                                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }

                                if (minPoints.size >= 2) {
                                    val pathMin = Path().apply {
                                        moveTo(minPoints.first().second.x, minPoints.first().second.y)
                                        for (i in 1 until minPoints.size) {
                                            lineTo(minPoints[i].second.x, minPoints[i].second.y)
                                        }
                                    }
                                    drawPath(
                                        path = pathMin,
                                        color = LineGreenLight,
                                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }

                                maxPoints.forEach { (idx, pt) ->
                                    val isSel = idx == selectedDayIndex
                                    drawCircle(
                                        color = Color.White,
                                        radius = if (isSel) 6.dp.toPx() else 4.5.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = LineOrange,
                                        radius = if (isSel) 4.dp.toPx() else 3.dp.toPx(),
                                        center = pt
                                    )
                                }

                                minPoints.forEach { (idx, pt) ->
                                    val isSel = idx == selectedDayIndex
                                    drawCircle(
                                        color = Color.White,
                                        radius = if (isSel) 6.dp.toPx() else 4.5.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = LineGreen,
                                        radius = if (isSel) 4.dp.toPx() else 3.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                last7DaysData.forEachIndexed { idx, item ->
                                    val isSelected = idx == selectedDayIndex
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) NavyPrimary else Color(0xFFEDE8DF))
                                            .clickable { selectedDayIndex = idx },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = item.first,
                                            color = if (isSelected) Color.White else TextDark,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.38f),
                        color = CardWhite.copy(alpha = 0.95f),
                        shape = RoundedCornerShape(16.dp),
                        shadowElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "每周用药跟踪 / Medication",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDark
                                )
                                Text(
                                    text = "$medTakenDays/7 天已按时服药",
                                    fontSize = 13.sp,
                                    color = MintGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                last7DaysData.forEachIndexed { idx, item ->
                                    val taken = item.third.fifth
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable { selectedDayIndex = idx }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Medication,
                                            contentDescription = null,
                                            tint = if (taken) MintGreen else Color(0xFFD5CFC6),
                                            modifier = Modifier.size(30.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.first,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (taken) TextDark else TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight(),
                    color = CardWhite.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 1.dp
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "血糖记录明细 (${filteredRecords.size}/30)",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )

                            Button(
                                onClick = { showExportRangeDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MintBg),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.IosShare,
                                    contentDescription = null,
                                    tint = TextDark,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "导出数据 (供就医)",
                                    color = TextDark,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BgLight)
                                    .border(
                                        1.dp,
                                        if (selectedFilterDate != null) NavyPrimary else Color(0xFFE2DDD4),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { showDatePickerDialog = true }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        tint = TextDark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = selectedFilterDate ?: "选择日期查看记录 (全部)",
                                        fontSize = 14.sp,
                                        color = if (selectedFilterDate != null) TextDark else TextSecondary,
                                        fontWeight = if (selectedFilterDate != null) FontWeight.Bold else FontWeight.Normal
                                    )
                                }

                                if (selectedFilterDate != null) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "清除日期筛选",
                                        tint = TextSecondary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { selectedFilterDate = null }
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (filterAbnormalOnly) HighBg else BgLight)
                                    .border(
                                        1.dp,
                                        if (filterAbnormalOnly) HighCoral else Color(0xFFE2DDD4),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { filterAbnormalOnly = !filterAbnormalOnly }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "仅看异常",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (filterAbnormalOnly) HighCoral else TextDark
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredRecords, key = { it.id }) { item ->
                                val status = evaluateGlucoseStatus(item.mealPeriod, item.glucose)
                                val isHigh = status == "偏高"
                                val isLow = status == "偏低"
                                val rowBg = when {
                                    isHigh -> HighBg
                                    isLow -> Color(0xFFFEF5E4)
                                    else -> Color(0xFFF6F3EC)
                                }
                                val valColor = when {
                                    isHigh -> HighCoral
                                    isLow -> LineOrange
                                    else -> TextDark
                                }
                                val badgeText = when {
                                    isHigh -> "偏高 ▲"
                                    isLow -> "偏低 ▼"
                                    else -> "正常"
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(rowBg)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${item.dateStr} ${item.timeStr}",
                                                fontSize = 14.sp,
                                                color = TextSecondary,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = item.mealPeriod,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TextDark
                                            )
                                        }
                                        if (item.tags.isNotBlank() && item.tags != "无异常") {
                                            Text(
                                                text = "备注: ${item.tags}",
                                                fontSize = 12.sp,
                                                color = TextSecondary
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${String.format(Locale.US, "%.1f", item.glucose)} mmol/L",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = valColor
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = Color.White.copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = badgeText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = valColor,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))

                                        Box {
                                            IconButton(
                                                onClick = { expandedMenuRecordId = item.id },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreVert,
                                                    contentDescription = "更多操作",
                                                    tint = TextSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            DropdownMenu(
                                                expanded = expandedMenuRecordId == item.id,
                                                onDismissRequest = { expandedMenuRecordId = null }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("修改", fontSize = 14.sp, color = TextDark, fontWeight = FontWeight.Bold) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Edit, contentDescription = null, tint = TextDark, modifier = Modifier.size(18.dp))
                                                    },
                                                    onClick = {
                                                        expandedMenuRecordId = null
                                                        onEditRecord(item)
                                                        Toast.makeText(context, "已在下屏加载该记录，请直接修改", Toast.LENGTH_SHORT).show()
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("删除", fontSize = 14.sp, color = HighCoral, fontWeight = FontWeight.Bold) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Delete, contentDescription = null, tint = HighCoral, modifier = Modifier.size(18.dp))
                                                    },
                                                    onClick = {
                                                        expandedMenuRecordId = null
                                                        onDeleteRecord(item)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showDatePickerDialog) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable { showDatePickerDialog = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardWhite,
                    modifier = Modifier
                        .width(340.dp)
                        .heightIn(max = 380.dp)
                        .clickable(enabled = false) {}
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("选择要查看的日期", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            IconButton(onClick = { showDatePickerDialog = false }, modifier = Modifier.size(26.dp)) {
                                Icon(Icons.Default.Close, contentDescription = null)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selectedFilterDate == null) NavyPrimary else BgLight)
                                .clickable {
                                    selectedFilterDate = null
                                    showDatePickerDialog = false
                                }
                                .padding(vertical = 12.dp, horizontal = 14.dp)
                        ) {
                            Text(
                                text = "查看全部日期 (${records.size} 条记录)",
                                color = if (selectedFilterDate == null) Color.White else TextDark,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(availableDates) { dateOption ->
                                val count = records.count { it.dateStr == dateOption }
                                val isSelected = selectedFilterDate == dateOption
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) NavyPrimary else BgLight)
                                        .clickable {
                                            selectedFilterDate = dateOption
                                            showDatePickerDialog = false
                                        }
                                        .padding(vertical = 12.dp, horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dateOption,
                                        color = if (isSelected) Color.White else TextDark,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "$count 条记录",
                                        color = if (isSelected) Color.White.copy(alpha = 0.85f) else TextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showExportRangeDialog) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable { showExportRangeDialog = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardWhite,
                    modifier = Modifier
                        .width(380.dp)
                        .clickable(enabled = false) {}
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("导出血糖记录 (CSV表格)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            IconButton(onClick = { showExportRangeDialog = false }, modifier = Modifier.size(26.dp)) {
                                Icon(Icons.Default.Close, contentDescription = null)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text("请选择需要导出给医生查看的时间段：", fontSize = 14.sp, color = TextSecondary)
                        Spacer(modifier = Modifier.height(12.dp))

                        val ranges = listOf(
                            Triple("7D", "近 7 天记录", "适合每周复诊快速评估"),
                            Triple("30D", "近 30 天记录", "适合月度控糖与用药调整"),
                            Triple("ALL", "全部历史记录", "导出本地保存的所有记录")
                        )

                        ranges.forEach { (code, title, desc) ->
                            val active = exportRangeOption == code
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) MintBg else BgLight)
                                    .border(
                                        1.5.dp,
                                        if (active) MintGreen else Color.Transparent,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { exportRangeOption = code }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                    Text(desc, fontSize = 12.sp, color = TextSecondary)
                                }
                                if (active) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MintGreen)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                scope.launch {
                                    val all = onExportAll()
                                    val nowMs = System.currentTimeMillis()
                                    val cutoffMs = when (exportRangeOption) {
                                        "7D" -> nowMs - 7L * 24 * 3600 * 1000
                                        "30D" -> nowMs - 30L * 24 * 3600 * 1000
                                        else -> 0L
                                    }
                                    pendingExportRecords = all.filter { it.timestamp >= cutoffMs }
                                    showExportRangeDialog = false

                                    val sdf = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault())
                                    val defaultFileName = "PattensHealth_${exportRangeOption}_${sdf.format(Date())}.csv"
                                    createDocumentLauncher.launch(defaultFileName)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("生成并选择保存路径", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

data class Quintuple<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
fun <A, B, C, D, E> quintuple(a: A, b: B, c: C, d: D, e: E): Quintuple<A, B, C, D, E> = Quintuple(a, b, c, d, e)
