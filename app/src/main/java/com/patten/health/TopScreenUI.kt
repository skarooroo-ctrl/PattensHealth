package com.patten.health

import android.widget.Toast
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
    onDeleteRecord: (HealthRecord) -> Unit,
    onExportAll: suspend () -> List<HealthRecord>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedDayIndex by remember { mutableIntStateOf(6) }
    var searchQuery by remember { mutableStateOf("") }
    var filterAbnormalOnly by remember { mutableStateOf(false) }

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
    val inRangeCount = records.take(7).count { it.glucose in 3.9f..7.8f }
    val medTakenDays = last7DaysData.count { it.third.second.second }

    val filteredRecords = remember(records, searchQuery, filterAbnormalOnly) {
        records.filter { r ->
            val matchSearch = searchQuery.isBlank() ||
                    r.dateStr.contains(searchQuery, ignoreCase = true) ||
                    r.mealPeriod.contains(searchQuery, ignoreCase = true) ||
                    r.glucose.toString().contains(searchQuery) ||
                    r.tags.contains(searchQuery, ignoreCase = true)
            val isAbnormal = r.glucose > 7.8f || r.glucose < 3.9f
            val matchFilter = !filterAbnormalOnly || isAbnormal
            matchSearch && matchFilter
        }
    }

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
                    contentDescription = "Patten's Health Logo",
                    modifier = Modifier.height(52.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    color = NavyPrimary.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "RP DUO 双屏健康控制台",
                        color = NavyPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            val latestHigh = records.firstOrNull { it.glucose > 7.8f }
            Surface(
                color = CardWhite,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.TipsAndUpdates,
                        contentDescription = null,
                        tint = Color(0xFFF5A623),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (latestHigh != null)
                            "控糖洞察：近期 ${latestHigh.mealPeriod} 波动偏高 (${latestHigh.glucose} mmol/L)，建议餐后适量活动"
                        else
                            "控糖洞察：近期血糖波动平稳，请继续保持规律作息与按时用药",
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
                                val g = last7DaysData[idx].third.first!!.glucose
                                val dotColor = if (g > 7.8f) HighCoral else LineBlue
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
                            onClick = {
                                scope.launch {
                                    val all = onExportAll()
                                    val file = exportRecordsToCsv(context, all)
                                    Toast.makeText(
                                        context,
                                        "已导出 ${all.size} 条记录至:\n${file.absolutePath}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("搜索日期 / 时段 / 数值...", fontSize = 11.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        )

                        Box(
                            modifier = Modifier
                                .height(46.dp)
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
                            val isHigh = item.glucose > 7.8f
                            val isLow = item.glucose < 3.9f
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${item.dateStr} ${item.timeStr}",
                                        fontSize = 12.sp,
                                        color = Color(0xFF334155),
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = item.mealPeriod,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyPrimary
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", item.glucose)} mmol/L",
                                        fontSize = 14.sp,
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
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = valColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { onDeleteRecord(item) },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "删除",
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier.size(14.dp)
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
