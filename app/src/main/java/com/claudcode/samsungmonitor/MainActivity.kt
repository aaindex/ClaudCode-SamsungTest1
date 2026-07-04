package com.claudcode.samsungmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

private val OneUiBackground = Color(0xFF0D0D12)
private val OneUiCard = Color(0xFF1C1C24)
private val OneUiAccent = Color(0xFF3D7DFF)
private val OneUiGreen = Color(0xFF34C759)
private val OneUiOrange = Color(0xFFFF9F0A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = SystemStatsRepository(applicationContext)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = OneUiAccent)) {
                MonitorScreen(repository)
            }
        }
    }
}

@Composable
private fun MonitorScreen(repository: SystemStatsRepository) {
    var stats by remember { mutableStateOf<SystemStats?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            stats = repository.sample()
            delay(2000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OneUiBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Text(
            "System Monitor",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )
        Text("Live device usage · refreshes every 2 s", color = Color.Gray, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))

        val s = stats
        if (s == null) {
            Text("Sampling…", color = Color.Gray)
        } else {
            CpuCard(s)
            UsageCard(
                title = "Memory (RAM)",
                used = s.ramUsedBytes,
                total = s.ramTotalBytes,
                color = OneUiAccent
            )
            UsageCard(
                title = "Storage",
                used = s.storageUsedBytes,
                total = s.storageTotalBytes,
                color = OneUiGreen
            )
            BatteryCard(s)
            NetworkCard(s)
            InfoCard("Uptime", formatUptime(s.uptimeMillis))
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StatCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = OneUiCard),
        shape = MaterialTheme.shapes.large
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
private fun CardTitle(text: String) {
    Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun CpuCard(s: SystemStats) {
    StatCard {
        CardTitle("CPU")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Overall (frequency-based)", color = Color.Gray, fontSize = 13.sp)
            Text(
                String.format(Locale.US, "%.0f%%", s.cpuOverall * 100),
                color = OneUiAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        LinearProgressIndicator(
            progress = { s.cpuOverall },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = OneUiAccent,
            trackColor = Color(0xFF2A2A33)
        )
        s.cores.forEach { core ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Core ${core.index}", color = Color.Gray, fontSize = 12.sp)
                Text(
                    String.format(
                        Locale.US, "%.0f%%  ·  %.2f GHz",
                        core.loadFraction * 100, core.curFreqKhz / 1_000_000f
                    ),
                    color = Color.LightGray, fontSize = 12.sp
                )
            }
            LinearProgressIndicator(
                progress = { core.loadFraction },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = OneUiAccent,
                trackColor = Color(0xFF2A2A33)
            )
        }
    }
}

@Composable
private fun UsageCard(title: String, used: Long, total: Long, color: Color) {
    val fraction = if (total > 0) (used.toFloat() / total).coerceIn(0f, 1f) else 0f
    StatCard {
        CardTitle(title)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${formatBytes(used)} of ${formatBytes(total)}", color = Color.Gray, fontSize = 13.sp)
            Text(
                String.format(Locale.US, "%.0f%%", fraction * 100),
                color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = color,
            trackColor = Color(0xFF2A2A33)
        )
    }
}

@Composable
private fun BatteryCard(s: SystemStats) {
    StatCard {
        CardTitle("Battery")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                if (s.isCharging) "Charging" else "Discharging",
                color = Color.Gray, fontSize = 13.sp
            )
            Text(
                String.format(Locale.US, "%d%%  ·  %.1f °C", s.batteryPercent, s.batteryTempC),
                color = OneUiOrange, fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
        }
        LinearProgressIndicator(
            progress = { s.batteryPercent / 100f },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = OneUiOrange,
            trackColor = Color(0xFF2A2A33)
        )
    }
}

@Composable
private fun NetworkCard(s: SystemStats) {
    StatCard {
        CardTitle("Network")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("↓ ${formatBytes(s.rxBytesPerSec)}/s", color = OneUiGreen, fontSize = 14.sp)
            Text("↑ ${formatBytes(s.txBytesPerSec)}/s", color = OneUiAccent, fontSize = 14.sp)
        }
    }
}

@Composable
private fun InfoCard(title: String, value: String) {
    StatCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            CardTitle(title)
            Text(value, color = Color.LightGray, fontSize = 14.sp)
        }
    }
}

private fun formatBytes(bytes: Long): String {
    val kb = 1024.0
    return when {
        bytes >= kb * kb * kb -> String.format(Locale.US, "%.1f GB", bytes / (kb * kb * kb))
        bytes >= kb * kb -> String.format(Locale.US, "%.1f MB", bytes / (kb * kb))
        bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
        else -> "$bytes B"
    }
}

private fun formatUptime(ms: Long): String {
    val totalSec = ms / 1000
    val days = totalSec / 86400
    val hours = (totalSec % 86400) / 3600
    val minutes = (totalSec % 3600) / 60
    return if (days > 0) "${days}d ${hours}h ${minutes}m" else "${hours}h ${minutes}m"
}
