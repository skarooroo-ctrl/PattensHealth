package com.patten.health

import android.app.ActivityOptions
import android.app.Presentation
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
    private lateinit var dao: HealthDao

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 如果用户是从下屏桌面的快捷方式点击进来的，自动将主界面重定向回上屏 (DEFAULT_DISPLAY)
        val currentDisplayId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.displayId ?: Display.DEFAULT_DISPLAY
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.displayId
        }

        if (currentDisplayId != Display.DEFAULT_DISPLAY) {
            val relaunchIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val options = ActivityOptions.makeBasic().apply {
                launchDisplayId = Display.DEFAULT_DISPLAY
            }
            startActivity(relaunchIntent, options.toBundle())
            finish()
            return
        }

        val db = AppDatabase.getDatabase(this)
        dao = db.healthDao()

        // 首次启动自动预置几条演示数据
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

        val hasSecondaryDisplay = getSecondaryDisplay() != null

        setContent {
            val records by dao.getRecent30Records().collectAsState(initial = emptyList())
            var singleScreenTab by remember { mutableIntStateOf(0) }

            if (hasSecondaryDisplay) {
                // 双屏模式：上屏固定全屏显示健康看板
                TopScreenDashboard(
                    records = records,
                    onDeleteRecord = { rec -> lifecycleScope.launch { dao.deleteRecord(rec) } },
                    onExportAll = { dao.getAllRecordsList() }
                )
            } else {
                // 仅当物理副屏被系统完全关闭时，才启用单屏兼容模式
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

    // 每次 App 进入前台时同步拉起下屏录入台
    override fun onStart() {
        super.onStart()
        val secondaryDisplay = getSecondaryDisplay()
        if (secondaryDisplay != null && secondaryPresentation == null) {
            secondaryPresentation = BottomScreenPresentation(this, secondaryDisplay) { newRecord ->
                lifecycleScope.launch { dao.insertRecord(newRecord) }
            }.also { it.show() }
        }
    }

    // 上滑回桌面、切后台或退出 App 时，立刻同步销毁下屏窗口，绝不残留
    override fun onStop() {
        secondaryPresentation?.dismiss()
        secondaryPresentation = null
        super.onStop()
    }

    private fun getSecondaryDisplay(): Display? {
        val displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        return displayManager.displays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
    }
}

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
