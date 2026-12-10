package com.patten.health

import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {

    private var secondaryPresentation: BottomScreenPresentation? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = AppDatabase.getDatabase(this)
        val dao = db.healthDao()

        // 首次启动自动预置几条演示数据，方便观察波形与双屏联动
        lifecycleScope.launch {
            if (dao.getCount() == 0) {
                val cal = Calendar.getInstance()
                val sdfDate = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
                val samples = listOf(
                    Triple(-6, "07:10", Pair("空腹", 5.4f to true)),
                    Triple(-5, "13:50", Pair("午餐后", 7.6f to true)),
                    Triple(-4, "20:30", Pair("晚餐后", 6.8f to true)),
                    Triple(-3, "14:00", Pair("午餐后", 9.8f to false)),
                    Triple(-2, "07:05", Pair("空腹", 5.2f to true)),
                    Triple(-1, "14:00", Pair("午餐后", 8.9f to true)),
                    Triple(0,  "07:00", Pair("空腹", 5.5f to true))
                )
                samples.forEach { (dayOffset, time, info) ->
                    val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
                    dao.insertRecord(
                        HealthRecord(
                            timestamp = c.timeInMillis,
                            dateStr = sdfDate.format(c.time),
                            timeStr = time,
                            mealPeriod = info.first,
                            glucose = info.second.first,
                            medicationTaken = info.second.second,
                            tags = "无异常"
                        )
                    )
                }
            }
        }

        // 检测 RP Duo 物理副屏（下屏 1280x960）
        val displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val secondaryDisplay = displayManager.displays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }

        if (secondaryDisplay != null) {
            secondaryPresentation = BottomScreenPresentation(this, secondaryDisplay) { newRecord ->
                lifecycleScope.launch { dao.insertRecord(newRecord) }
            }.also { it.show() }
        }

        // 上屏主界面渲染
        setContent {
            val records by dao.getRecent30Records().collectAsState(initial = emptyList())
            var singleScreenTab by remember { mutableIntStateOf(0) }

            if (secondaryDisplay != null) {
                // 检测到双屏：上屏全屏显示健康看板
                TopScreenDashboard(
                    records = records,
                    onDeleteRecord = { rec -> lifecycleScope.launch { dao.deleteRecord(rec) } },
                    onExportAll = { dao.getAllRecordsList() }
                )
            } else {
                // 单屏兼容模式（如在手机上测试时自动提供上下屏切换标签）
                Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(selectedTabIndex = singleScreenTab) {
                        Tab(selected = singleScreenTab == 0, onClick = { singleScreenTab = 0 }, text = { Text("上屏看板") })
                        Tab(selected = singleScreenTab == 1, onClick = { singleScreenTab = 1 }, text = { Text("下屏录入") })
                    }
                    if (singleScreenTab == 0) {
                        TopScreenDashboard(
                            records = records,
                            onDeleteRecord = { rec -> lifecycleScope.launch { dao.deleteRecord(rec) } },
                            onExportAll = { dao.getAllRecordsList() }
                        )
                    } else {
                        BottomScreenEntry(
                            onSaveRecord = { rec ->
                                lifecycleScope.launch { dao.insertRecord(rec) }
                                singleScreenTab = 0
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        secondaryPresentation?.dismiss()
        super.onDestroy()
    }
}

// 绑定至 RP Duo 下屏的独立 Presentation 窗口
class BottomScreenPresentation(
    private val hostActivity: ComponentActivity,
    display: Display,
    private val onSaveRecord: (HealthRecord) -> Unit
) : Presentation(hostActivity, display) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(hostActivity)
            setViewTreeSavedStateRegistryOwner(hostActivity)
            setContent {
                BottomScreenEntry(onSaveRecord = onSaveRecord)
            }
        }
        setContentView(composeView)
    }
}
