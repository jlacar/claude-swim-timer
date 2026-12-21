package com.junilu.swimtimer

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.addCallback
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val Deep = Color(0xFF05111F)
private val Pool = Color(0xFF072B47)
private val Lane = Color(0xFF0A3D60)
private val Cyan = Color(0xFF00C8E0)
private val Amber = Color(0xFFE0A000)
private val Dim = Color(0xFF4A7A94)
private val Ink = Color(0xFFC8E8F0)
private val Stop = Color(0xFFB32800)
private val Go = Color(0xFF008FA8)

class MainActivity : ComponentActivity() {
    // Owned by the activity so hardware key events can reach it as well as the screen.
    private val timer = TimerState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the screen on while swimming and match system bars to the theme.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = AndroidColor.parseColor("#05111F")
        window.navigationBarColor = AndroidColor.parseColor("#05111F")
        // Back sends the app to the background so a running timer isn't lost.
        onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }

        setContent { SwimTimerScreen(timer) }
    }

    /**
     * Bluetooth buttons (an ESP32 acting as a BLE keyboard):
     * F1 = Start / Stop / Resume, F2 = Swim / Rest.
     * Handled here, ahead of the views, so a focused on-screen button never also reacts.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val isTimerKey = event.keyCode == KeyEvent.KEYCODE_F1 || event.keyCode == KeyEvent.KEYCODE_F2
        if (!isTimerKey) return super.dispatchKeyEvent(event)
        // Act once per press; ignore auto-repeat while a button is held.
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            if (event.keyCode == KeyEvent.KEYCODE_F1) timer.toggleRunning() else timer.toggleSwimRest()
        }
        return true
    }
}

@Composable
fun SwimTimerScreen(state: TimerState) {
    LaunchedEffect(state.running) {
        while (state.running) {
            state.tick()
            delay(50)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Deep)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TotalPanel(state)
        LogPanel(state, Modifier.weight(1f))
        SwimRestButton(state)
        Controls(state)
    }
}

@Composable
private fun TotalPanel(state: TimerState) {
    val (label, color) = when {
        !state.started -> "READY" to Dim
        !state.running -> "PAUSED" to Dim
        state.resting -> "RESTING" to Amber
        else -> "SWIMMING" to Cyan
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Pool)
            .border(1.dp, Lane, RoundedCornerShape(16.dp))
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("TOTAL ELAPSED", color = Dim, fontSize = 11.sp, letterSpacing = 2.5.sp)
        // Room for the clock: screen width minus 16dp padding on each side of the screen
        // and 8dp inside the panel. "00:00.0" is 7 monospace characters, each about 0.62em wide.
        val availableDp = LocalConfiguration.current.screenWidthDp - 32 - 16
        val fitSp = availableDp / (7 * 0.62f)
        Text(
            formatTime(state.totalMs),
            color = Cyan,
            fontSize = minOf(90f, fitSp).sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
        Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
    }
}

@Composable
private fun LogPanel(state: TimerState, modifier: Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.laps.size, state.resting) {
        val last = state.laps.size + (if (state.resting) 0 else 1) - 1
        if (last >= 0) listState.animateScrollToItem(last)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Pool)
            .border(1.dp, Lane, RoundedCornerShape(16.dp))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Lane.copy(alpha = 0.6f))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text("LAP", color = Dim, fontSize = 10.sp, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
            Text("SWIM", color = Dim, fontSize = 10.sp, letterSpacing = 2.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text("REST", color = Dim, fontSize = 10.sp, letterSpacing = 2.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }

        if (!state.started) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Press Start to begin your first lap", color = Dim, fontSize = 13.sp)
            }
        } else {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                itemsIndexed(state.laps) { index, lap ->
                    val isLast = index == state.laps.lastIndex
                    // The newest lap's rest is still counting while resting.
                    val liveRest = isLast && state.resting
                    LapRow(
                        number = lap.number,
                        swim = formatTime(lap.swimMs),
                        swimColor = Cyan,
                        rest = when {
                            lap.restMs != null -> formatTime(lap.restMs)
                            liveRest -> formatTime(state.segmentMs)
                            else -> "--"
                        },
                        restColor = if (lap.restMs != null || liveRest) Amber else Dim,
                        live = liveRest
                    )
                }
                if (!state.resting) {
                    item {
                        // Lap currently being swum.
                        LapRow(
                            number = state.laps.size + 1,
                            swim = formatTime(state.segmentMs),
                            swimColor = Cyan,
                            rest = "--",
                            restColor = Dim,
                            live = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LapRow(
    number: Int,
    swim: String,
    swimColor: Color,
    rest: String,
    restColor: Color,
    live: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (live) Cyan.copy(alpha = 0.06f) else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(swimColor))
            Text("  $number", color = Ink, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
        }
        Text(
            swim, color = swimColor, fontSize = 16.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f), textAlign = TextAlign.End
        )
        Text(
            rest, color = restColor, fontSize = 16.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f), textAlign = TextAlign.End
        )
    }
}

/** The button used mid-swim: big and set apart from the housekeeping buttons below it. */
@Composable
private fun SwimRestButton(state: TimerState) {
    Button(
        onClick = { state.toggleSwimRest() },
        enabled = state.running,
        modifier = Modifier.fillMaxWidth().height(120.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            // Swimming: the next press is REST (amber). Resting: the next press is SWIM (cyan).
            containerColor = if (state.resting) Cyan else Amber,
            contentColor = Deep,
            disabledContainerColor = Lane.copy(alpha = 0.35f),
            disabledContentColor = Dim
        )
    ) {
        Text(
            if (state.resting) "SWIM" else "REST",
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 4.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun Controls(state: TimerState) {
    val context = LocalContext.current
    // The CSV is captured when Save is pressed, then written once a location is chosen.
    val pendingCsv = remember { mutableStateOf("") }
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val message = try {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(pendingCsv.value.toByteArray())
                }
                state.markSaved(pendingCsv.value)
                "Session saved"
            } catch (e: IOException) {
                "Couldn't save the session"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    // Reset asks first when the session hasn't been saved.
    val confirmReset = remember { mutableStateOf(false) }
    if (confirmReset.value) {
        AlertDialog(
            onDismissRequest = { confirmReset.value = false },
            containerColor = Pool,
            titleContentColor = Ink,
            textContentColor = Ink,
            title = { Text("Discard this session?") },
            text = { Text("The laps and rest times haven't been saved. Reset will clear them.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset.value = false
                    state.reset()
                }) { Text("DISCARD", color = Stop, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset.value = false }) {
                    Text("CANCEL", color = Cyan, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    val small = 14.sp
    val tight = PaddingValues(horizontal = 4.dp)
    val shape = RoundedCornerShape(12.dp)

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = { state.toggleRunning() },
            modifier = Modifier.weight(1f).height(64.dp),
            shape = shape,
            contentPadding = tight,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.running) Stop else Go,
                contentColor = Color.White
            )
        ) {
            Text(
                when {
                    state.running -> "STOP"
                    state.started -> "RESUME"
                    else -> "START"
                },
                fontSize = small,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }

        Button(
            onClick = {
                pendingCsv.value = state.toCsv()
                val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
                saveLauncher.launch("swim-$stamp.csv")
            },
            enabled = state.canSave,
            modifier = Modifier.weight(1f).height(64.dp),
            shape = shape,
            contentPadding = tight,
            colors = ButtonDefaults.buttonColors(
                containerColor = Lane,
                contentColor = Ink,
                disabledContainerColor = Lane.copy(alpha = 0.35f),
                disabledContentColor = Dim
            )
        ) {
            Text("SAVE", fontSize = small, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }

        OutlinedButton(
            onClick = {
                if (state.hasUnsavedSession) confirmReset.value = true else state.reset()
            },
            modifier = Modifier.weight(1f).height(64.dp),
            shape = shape,
            contentPadding = tight,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Dim)
        ) {
            Text("RESET", fontSize = small, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}
