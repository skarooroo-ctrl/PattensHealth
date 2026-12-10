package com.patten.health

import android.app.ActivityOptions
import android.app.Presentation
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
    private var editingRecordState = mutableStateOf<HealthRecord?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // 开启全屏沉浸（状态栏和底部操作条背景完全透明，图标自动深色，彻底消除上下灰黑边）
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )
        super.onCreate(savedInstanceState)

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

        lifecycleScope.launch {
            if (dao.getCount() == 0) {
                val now = Date()
                val sdfDate = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
                dao.insertRecord(
                    HealthRecord(
                        timestamp = now.time,
                        dateStr = sdfDate.format(now),
                        timeStr = "07:30",
                        mealPeriod = "空腹",
                        glucose = 5.8f,
                        medicationTaken = true,
                        tags = "无异常"
                    )
                )
            }
        }

        val hasSecondaryDisplay = getSecondaryDisplay() != null

        setContent {
            val records by dao.getRecent30Records().collectAsState(initial = emptyList())
            var singleScreenTab by remember { mutableIntStateOf(0) }

            if (hasSecondaryDisplay) {
                TopScreenDashboard(
                    records = records,
                    onEditRecord = { rec -> editingRecordState.value = rec },
                    onDeleteRecord = { rec ->
                        if (editingRecordState.value?.id == rec.id) {
                            editingRecordState.value = null
                        }
                        lifecycleScope.launch { dao.deleteRecord(rec) }
                    },
                    onExportAll = { dao.getAllRecordsList() }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(selectedTabIndex = singleScreenTab) {
                        Tab(selected = singleScreenTab == 0, onClick = { singleScreenTab = 0 }, text = { Text("上屏看板") })
                        Tab(selected = singleScreenTab == 1, onClick = { singleScreenTab = 1 }, text = { Text("下屏录入") })
                    }
                    if (singleScreenTab == 0) {
                        TopScreenDashboard(
                            records = records,
                            onEditRecord = { rec ->
                                editingRecordState.value = rec
                                singleScreenTab = 1
                            },
                            onDeleteRecord = { rec ->
                                if (editingRecordState.value?.id == rec.id) {
                                    editingRecordState.value = null
                                }
                                lifecycleScope.launch { dao.deleteRecord(rec) }
                            },
                            onExportAll = { dao.getAllRecordsList() }
                        )
                    } else {
                        BottomScreenEntry(
                            editingRecord = editingRecordState.value,
                            onCancelEdit = { editingRecordState.value = null },
                            onSaveRecord = { rec ->
                                lifecycleScope.launch { dao.insertRecord(rec) }
                                editingRecordState.value = null
                                singleScreenTab = 0
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val secondaryDisplay = getSecondaryDisplay()
        if (secondaryDisplay != null && secondaryPresentation == null) {
            secondaryPresentation = BottomScreenPresentation(
                hostActivity = this,
                display = secondaryDisplay,
                editingRecordState = editingRecordState,
                onCancelEdit = { editingRecordState.value = null },
                onSaveRecord = { rec ->
                    lifecycleScope.launch { dao.insertRecord(rec) }
                    editingRecordState.value = null
                }
            ).also { it.show() }
        }
    }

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
    private val editingRecordState: State<HealthRecord?>,
    private val onCancelEdit: () -> Unit,
    private val onSaveRecord: (HealthRecord) -> Unit
) : Presentation(hostActivity, display) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(hostActivity)
            setViewTreeSavedStateRegistryOwner(hostActivity)
            setContent {
                BottomScreenEntry(
                    editingRecord = editingRecordState.value,
                    onCancelEdit = onCancelEdit,
                    onSaveRecord = onSaveRecord
                )
            }
        }
        setContentView(composeView)
    }
}
