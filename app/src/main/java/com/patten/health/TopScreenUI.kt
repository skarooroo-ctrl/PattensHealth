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

val NavyPrimary = Color(0xFF0A145A)
val BgLight = Color(0xFFF6F8FC)
val CardWhite = Color(0xFFFFFFFF)
val MintGreen = Color(0xFF28B485)
val MintBg = Color(0xFFE6F7F1)
val HighCoral = Color(0xFFD94E67)
val HighBg = Color(0xFFFDECEF)
val LineBlue = Color(0xFF5B8FF9)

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

    // 记录当前展开三点菜单的条目 ID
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
            val avg = if (dayRecords.isNotEmpty()) dayRecords.map { it.glucose }.average().toFloat() else null
            val latest = dayRecords.firstOrNull()
            val medOk = dayRecords.any { it.medicationTaken }
            Triple(label, dStr, Pair(latest, avg to medOk))
        }
    }

    val validValues = last7DaysData.mapNotNull { it.third.second.first }
    val weeklyAvg = if (validValues.isNotEmpty()) validValues.average().toFloat() else 0f
    val inRangeCount = records.take(7).count { evaluateGlucoseStatus(it.mealPeriod, it.glucose) == "正常" }
    val medTakenDays = last7DaysData.count { it.third.second.second }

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

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BgLight)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.pattens_logo),
                        contentDescription = "Patten Go Logo",
                        modifier = Modifier.height(52.dp),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        color = NavyPrimary.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "RP DUO 双屏健康控制台",
                            color = NavyPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                val latestHigh = records.firstOrNull { evaluateGlucoseStatus(it.mealPeriod, it.glucose) == "偏高" }
                Surface(
                    color = CardWhite,
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.TipsAndUpdates,
                            contentDescription = null,
                            tint = Color(0xFFF5A623),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (latestHigh != null)
                                "控糖洞察：近期 ${latestHigh.mealPeriod} 波动偏高 (${latestHigh.glucose} mmol/L)，建议餐后适量活动"
                            else
                                "控糖洞察：近期血糖波动平稳（8年糖友标准），请继续保持规律作息与用药",
                            fontSize = 11.sp,
                            color = Color(0xFF334155),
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
                        color = CardWhite,
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = 2.dp
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "近7天血糖趋势 (mmol/L)",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = "均值: ${String.format(Locale.US, "%.1f", weeklyAvg)} | 达标: $inRangeCount/7",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            val activeDay = last7DaysData[selectedDayIndex]
                            val activeRec = activeDay.third.first
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = NavyPrimary,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (activeRec != null)
                                            "${activeDay.second} ${activeRec.timeStr} · ${activeRec.glucose} mmol/L (${activeRec.mealPeriod})"
                                        else
                                            "${activeDay.second} · 暂无血糖登记",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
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
                                    color = MintBg.copy(alpha = 0.85f),
                                    topLeft = Offset(0f, topNormal),
                                    size = Size(w, bottomNormal - topNormal)
                                )

                                val stepX = w / 6f
                                val points = last7DaysData.mapIndexedNotNull { idx, item ->
                                    val g = item.third.first?.glucose
                                    if (g != null) Pair(idx, Offset(idx * stepX, yFor(g))) else null
                                }

                                if (points.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(points.first().second.x, points.first().second.y)
                                        for (i in 1 until points.size) {
                                            lineTo(points[i].second.x, points[i].second.y)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = LineBlue,
                                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }

                                points.forEach { (idx, pt) ->
                                    val isSel = idx == selectedDayIndex
                                    val rec = last7DaysData[idx].third.first!!
                                    val isHigh = evaluateGlucoseStatus(rec.mealPeriod, rec.glucose) == "偏高"
                                    val dotColor = if (isHigh) HighCoral else LineBlue
                                    drawCircle(
                                        color = Color.White,
                                        radius = if (isSel) 7.dp.toPx() else 5.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = dotColor,
                                        radius = if (isSel) 5.dp.toPx() else 3.5.dp.toPx(),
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
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) NavyPrimary else Color(0xFFE2E8F0))
                                            .clickable { selectedDayIndex = idx },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = item.first,
                                            color = if (isSelected) Color.White else Color(0xFF475569),
                                            fontSize = 11.sp,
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
                        color = CardWhite,
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = 2.dp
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
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = "$medTakenDays/7 天已按时服药",
                                    fontSize = 11.sp,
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
                                    val taken = item.third.second.second
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable { selectedDayIndex = idx }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Medication,
                                            contentDescription = null,
                                            tint = if (taken) MintGreen else Color(0xFFCBD5E1),
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.first,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (taken) NavyPrimary else Color(0xFF94A3B8)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 右侧栏：每日登记记录
                Surface(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight(),
                    color = CardWhite,
                    shape = RoundedCornerShape(14.dp),
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "血糖记录明细 (${filteredRecords.size}/30)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )

                            Button(
                                onClick = { showExportRangeDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MintBg),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.IosShare,
                                    contentDescription = null,
                                    tint = MintGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "导出数据 (供就医)",
                                    color = MintGreen,
                                    fontSize = 11.sp,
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
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BgLight)
                                    .border(
                                        1.dp,
                                        if (selectedFilterDate != null) NavyPrimary else Color(0xFFCBD5E1),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { showDatePickerDialog = true }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        tint = NavyPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = selectedFilterDate ?: "点击选择日期查看记录 (全部)",
                                        fontSize = 12.sp,
                                        color = if (selectedFilterDate != null) NavyPrimary else Color(0xFF64748B),
                                        fontWeight = if (selectedFilterDate != null) FontWeight.Bold else FontWeight.Normal
                                    )
                                }

                                if (selectedFilterDate != null) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "清除日期筛选",
                                        tint = Color(0xFF64748B),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { selectedFilterDate = null }
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (filterAbnormalOnly) HighBg else BgLight)
                                    .border(
                                        1.dp,
                                        if (filterAbnormalOnly) HighCoral else Color(0xFFCBD5E1),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { filterAbnormalOnly = !filterAbnormalOnly }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "仅看异常",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (filterAbnormalOnly) HighCoral else Color(0xFF475569)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filteredRecords, key = { it.id }) { item ->
                                val status = evaluateGlucoseStatus(item.mealPeriod, item.glucose)
                                val isHigh = status == "偏高"
                                val isLow = status == "偏低"
                                val rowBg = when {
                                    isHigh -> HighBg
                                    isLow -> Color(0xFFFEF3C7)
                                    else -> Color(0xFFF1F5F9)
                                }
                                val valColor = when {
                                    isHigh -> HighCoral
                                    isLow -> Color(0xFFD97706)
                                    else -> NavyPrimary
                                }
                                val badgeText = when {
                                    isHigh -> "偏高 ▲"
                                    isLow -> "偏低 ▼"
                                    else -> "正常"
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(rowBg)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${item.dateStr} ${item.timeStr}",
                                                fontSize = 12.sp,
                                                color = Color(0xFF334155),
                                                fontWeight = FontWeight.Medium
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = item.mealPeriod,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = NavyPrimary
                                            )
                                        }
                                        if (item.tags.isNotBlank() && item.tags != "无异常") {
                                            Text(
                                                text = "备注: ${item.tags}",
                                                fontSize = 10.sp,
                                                color = Color(0xFF64748B)
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${String.format(Locale.US, "%.1f", item.glucose)} mmol/L",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = valColor
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = Color.White.copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = badgeText,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = valColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))

                                        // 竖排三点更多操作按钮（修改 / 删除）
                                        Box {
                                            IconButton(
                                                onClick = { expandedMenuRecordId = item.id },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreVert,
                                                    contentDescription = "更多操作",
                                                    tint = Color(0xFF64748B),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }

                                            DropdownMenu(
                                                expanded = expandedMenuRecordId == item.id,
                                                onDismissRequest = { expandedMenuRecordId = null }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("修改", fontSize = 13.sp, color = NavyPrimary, fontWeight = FontWeight.Bold) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Edit, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(16.dp))
                                                    },
                                                    onClick = {
                                                        expandedMenuRecordId = null
                                                        onEditRecord(item)
                                                        Toast.makeText(context, "已在下屏加载该记录，请直接修改", Toast.LENGTH_SHORT).show()
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("删除", fontSize = 13.sp, color = HighCoral, fontWeight = FontWeight.Bold) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Delete, contentDescription = null, tint = HighCoral, modifier = Modifier.size(16.dp))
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
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { showDatePickerDialog = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardWhite,
                    modifier = Modifier
                        .width(320.dp)
                        .heightIn(max = 360.dp)
                        .clickable(enabled = false) {}
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("选择要查看的日期", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                            IconButton(onClick = { showDatePickerDialog = false }, modifier = Modifier.size(24.dp)) {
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
                                .padding(vertical = 10.dp, horizontal = 12.dp)
                        ) {
                            Text(
                                text = "查看全部日期 (${records.size} 条记录)",
                                color = if (selectedFilterDate == null) Color.White else NavyPrimary,
                                fontSize = 13.sp,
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
                                        .padding(vertical = 10.dp, horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dateOption,
                                        color = if (isSelected) Color.White else Color(0xFF1E293B),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "$count 条记录",
                                        color = if (isSelected) Color.White.copy(alpha = 0.85f) else Color(0xFF64748B),
                                        fontSize = 12.sp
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
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { showExportRangeDialog = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardWhite,
                    modifier = Modifier
                        .width(360.dp)
                        .clickable(enabled = false) {}
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("导出血糖记录 (CSV表格)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                            IconButton(onClick = { showExportRangeDialog = false }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = null)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text("请选择需要导出给医生查看的时间段：", fontSize = 12.sp, color = Color(0xFF64748B))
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
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                    Text(desc, fontSize = 11.sp, color = Color(0xFF64748B))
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
                                .height(42.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("生成并选择保存路径", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
