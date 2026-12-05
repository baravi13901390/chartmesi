package com.example.chartmesi
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

class ChartActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this.applicationContext); DollarArchive.init(applicationContext); AutoBubble.init(applicationContext); AlertWorker.askPermission(this); AlertWorker.schedule(applicationContext)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    ChartScreen(remember { ChartState(store) })
                }
            }
        }
    }
}

@Composable
fun ChartScreen(state: ChartState) {
    var showSettings by remember { mutableStateOf(false) }; val ch = remember { ChannelState() }; val (hub, lines) = remember { Pair(ChannelHub(), LineHub()) }
    LaunchedEffect(Unit) { state.runLoop() }
    LaunchedEffect(Unit) { state.screenAlertLoop(hub) }
    LaunchedEffect(state.tf) { state.loadHistory() }
    val lastCandle = state.shown.lastOrNull()
    val up = if (lastCandle != null) lastCandle.close >= lastCandle.open else true
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (state.mithqal) "مثقال طلای ۱۸ عیار (تومان)" else "گرم طلای ۱۸ عیار (تومان)",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Text(
                    if (state.price > 0) money(state.price) else "---",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (up) Color(0xFF089981) else Color(0xFFF23645)
                )
            }
            Pill("گرم", !state.mithqal) { state.setUnit(false) }
            Pill("مثقال", state.mithqal) { state.setUnit(true) }
            TextButton(
                onClick = { showSettings = true },
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text("⚙")
            }
        }
        Text(
            "انس: " + String.format(Locale.US, "%,.2f", state.ounce) +
                    " دلار   |   دلار: " + money(state.dollar) + " تومان",
            fontSize = 12.sp,
            color = Color.DarkGray
        )
        if (state.dollar <= 0.0) {
            Text(
                "قیمت دلار نیامده است. از دکمه ⚙ دلار دستی وارد کن.",
                fontSize = 12.sp,
                color = Color(0xFFF23645)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            for (t in Tf.values()) {
                if (t.name in state.shownTfs) {
                    Pill(t.label, t == state.tf) { state.selectTf(t) }
                }
            }
            TfMenu(state)
        }
        HubBar(state, hub, lines); LineBar(state, lines, hub); androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxWidth()) { CandleChart(state.shown, state.tf.seconds, Modifier.fillMaxSize(), hub = hub, lines = lines); AnalysisCard(); ChartResetButton(Modifier.align(androidx.compose.ui.Alignment.BottomCenter)) }
        Text(
            "وضعیت: " + state.status + "  |  " + state.dollarNote + "  |  " + state.lastUpdate,
            fontSize = 11.sp,
            color = Color.Gray
        )
    }
    if (showSettings) {
        SettingsDialog(state) { showSettings = false }
    }
}
