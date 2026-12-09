package com.v2ray.ang.ui.mobile.main.component

import android.net.TrafficStats
import android.os.Process
import android.os.SystemClock
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val CrimsonTop = Color(0xFFB02424)
private val CrimsonBottom = Color(0xFF7A1515)

private fun formatElapsed(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return "%02d : %02d : %02d".format(h, m, s)
}

/**
 * Status panel shown above the server list: connection state, session timer and the data
 * moved by this app while connected.
 *
 * The timer starts when this screen sees the service running, so it restarts if the app process
 * is recreated while connected. Traffic comes from [TrafficStats] for this app's uid, which is an
 * approximation of tunnelled traffic, not the core's own counters.
 */
@Composable
fun MainConnectionHeader(
    isRunning: Boolean,
    statusText: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var uploadBytes by remember { mutableLongStateOf(0L) }
    var downloadBytes by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isRunning) {
        elapsedSeconds = 0L
        uploadBytes = 0L
        downloadBytes = 0L
        if (!isRunning) return@LaunchedEffect
        val uid = Process.myUid()
        val startTime = SystemClock.elapsedRealtime()
        val (tx0, rx0) = withContext(Dispatchers.IO) {
            TrafficStats.getUidTxBytes(uid) to TrafficStats.getUidRxBytes(uid)
        }
        while (true) {
            elapsedSeconds = (SystemClock.elapsedRealtime() - startTime) / 1000
            val (tx, rx) = withContext(Dispatchers.IO) {
                TrafficStats.getUidTxBytes(uid) to TrafficStats.getUidRxBytes(uid)
            }
            // UNSUPPORTED (-1) on devices without per-uid counters: keep showing zero.
            uploadBytes = if (tx >= 0 && tx0 >= 0) (tx - tx0).coerceAtLeast(0L) else 0L
            downloadBytes = if (rx >= 0 && rx0 >= 0) (rx - rx0).coerceAtLeast(0L) else 0L
            delay(1000)
        }
    }

    val background = if (isRunning) {
        Brush.verticalGradient(listOf(CrimsonTop, CrimsonBottom))
    } else {
        Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.colorScheme.surfaceContainer
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(background)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(
                if (isRunning) R.string.connection_connected_tv else R.string.connection_not_connected
            ),
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )
        if (statusText.isNotBlank() && isRunning) {
            Text(
                text = statusText,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Text(
            text = formatElapsed(elapsedSeconds),
            color = Color.White.copy(alpha = if (isRunning) 1f else 0.45f),
            fontSize = 34.sp,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.headlineMedium.copy(textDirection = TextDirection.Ltr),
            modifier = Modifier.padding(top = 14.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrafficStat(arrow = "↑", bytes = uploadBytes, active = isRunning)
            TrafficStat(arrow = "↓", bytes = downloadBytes, active = isRunning)
        }
    }
}

@Composable
private fun TrafficStat(arrow: String, bytes: Long, active: Boolean) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = arrow,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.3f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
        Text(
            text = Formatter.formatFileSize(context, bytes),
            color = Color.White.copy(alpha = if (active) 1f else 0.5f),
            fontSize = 14.sp,
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}
