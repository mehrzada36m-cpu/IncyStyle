package com.v2ray.ang.ui.mobile.main.component

import android.net.TrafficStats
import android.os.Process
import android.os.SystemClock
import android.text.format.Formatter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.compose.colorStatusOn
import com.v2ray.ang.ui.mobile.compose.colorTrackDark
import com.v2ray.ang.ui.mobile.main.MainStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

private const val KEY_LAST_CODE = "pref_last_conn_country_code"
private const val KEY_LAST_NAME = "pref_last_conn_name"
private const val KEY_LAST_IP = "pref_last_conn_ip"
private const val KEY_LAST_SECONDS = "pref_last_conn_seconds"

private data class LastConnection(
    val countryCode: String?,
    val name: String,
    val ip: String?,
    val seconds: Long
)

private fun formatElapsed(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return "%02d : %02d : %02d".format(h, m, s)
}

private fun isCountryCode(code: String?): Boolean =
    code != null && code.length == 2 && code.all { it in 'A'..'Z' || it in 'a'..'z' }

/** Regional-indicator flag emoji for an ISO 3166 country code. */
internal fun flagEmoji(code: String): String {
    val sb = StringBuilder()
    code.uppercase(Locale.ROOT).forEach { sb.appendCodePoint(0x1F1E6 + (it - 'A')) }
    return sb.toString()
}

/** First flag emoji (two regional-indicator symbols) found in [text], as a country code. */
internal fun countryCodeFromText(text: String?): String? {
    if (text.isNullOrEmpty()) return null
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        val next = i + Character.charCount(cp)
        if (cp in 0x1F1E6..0x1F1FF && next < text.length) {
            val cp2 = text.codePointAt(next)
            if (cp2 in 0x1F1E6..0x1F1FF) {
                return "${'A' + (cp - 0x1F1E6)}${'A' + (cp2 - 0x1F1E6)}"
            }
        }
        i = next
    }
    return null
}

private val FLAG_PAIR = Regex("[\\x{1F1E6}-\\x{1F1FF}]{2}")

/** [text] without flag emojis, so the flag can be drawn on its own. */
internal fun stripFlags(text: String): String =
    text.replace(FLAG_PAIR, "").replace(Regex("\\s{2,}"), " ").trim()

private fun countryDisplayName(code: String): String = try {
    Locale.Builder().setRegion(code).build().displayCountry.ifBlank { code.uppercase(Locale.ROOT) }
} catch (_: Exception) {
    // Malformed region from the test service: fall back to the raw code.
    code.uppercase(Locale.ROOT)
}

private fun loadLastConnection(): LastConnection? {
    val seconds = MmkvManager.decodeSettingsLong(KEY_LAST_SECONDS, -1L)
    if (seconds < 0) return null
    return LastConnection(
        countryCode = MmkvManager.decodeSettingsString(KEY_LAST_CODE)?.takeIf { it.isNotBlank() },
        name = MmkvManager.decodeSettingsString(KEY_LAST_NAME).orEmpty(),
        ip = MmkvManager.decodeSettingsString(KEY_LAST_IP)?.takeIf { it.isNotBlank() },
        seconds = seconds
    )
}

private fun saveLastConnection(last: LastConnection) {
    MmkvManager.encodeSettings(KEY_LAST_CODE, last.countryCode.orEmpty())
    MmkvManager.encodeSettings(KEY_LAST_NAME, last.name)
    MmkvManager.encodeSettings(KEY_LAST_IP, last.ip.orEmpty())
    MmkvManager.encodeSettings(KEY_LAST_SECONDS, last.seconds)
}

/**
 * Home screen content drawn over the dotted-map background: location, state, IP, the
 * START/STOP capsule, session timer, traffic, and the server-selection capsules.
 *
 * The timer starts when this screen sees the service running, so it restarts if the app process
 * is recreated while connected. Traffic comes from [TrafficStats] for this app's uid, which is an
 * approximation of tunnelled traffic, not the core's own counters.
 */
@Composable
fun MainHomeContent(
    isRunning: Boolean,
    status: MainStatus,
    selectedGuid: String?,
    onToggle: () -> Unit,
    onOpenServerList: () -> Unit,
    onFastestServer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var uploadBytes by remember { mutableLongStateOf(0L) }
    var downloadBytes by remember { mutableLongStateOf(0L) }
    var connection by remember { mutableStateOf<ConnectionTestResult?>(null) }
    var lastConnection by remember { mutableStateOf<LastConnection?>(null) }

    val selectedRemarks by produceState<String?>(null, selectedGuid) {
        value = withContext(Dispatchers.IO) {
            selectedGuid?.let { MmkvManager.decodeServerConfig(it)?.remarks }
        }
    }

    LaunchedEffect(Unit) {
        lastConnection = withContext(Dispatchers.IO) { loadLastConnection() }
    }

    // Keyed on isRunning too, so a result that arrived just before the running flag flipped
    // is still picked up once the screen knows the service is running.
    LaunchedEffect(status, isRunning) {
        if (!isRunning) return@LaunchedEffect
        (status as? MainStatus.ConnectionTest)?.result
            ?.takeIf { it.delayMillis >= 0 }
            ?.let { connection = it }
    }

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
        try {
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
        } finally {
            // The service stopped (or the screen left): remember this session for the
            // "Last Connection" block. Values are captured before the first suspension.
            val seconds = elapsedSeconds
            val code = connection?.country?.takeIf { isCountryCode(it) }
                ?: countryCodeFromText(selectedRemarks)
            val name = code?.let { countryDisplayName(it) }
                ?: connection?.country
                ?: stripFlags(selectedRemarks.orEmpty())
            val last = LastConnection(code, name, connection?.ipAddress, seconds)
            connection = null
            if (seconds > 0) {
                withContext(NonCancellable + Dispatchers.IO) { saveLastConnection(last) }
                lastConnection = last
            }
        }
    }

    // Flag and country name only: from the connection test when available, otherwise from the
    // flag emoji in the selected server's name.
    val countryCode = connection?.country?.takeIf { isCountryCode(it) }
        ?: countryCodeFromText(selectedRemarks)
    val locationLabel = when {
        countryCode != null -> "${flagEmoji(countryCode)}  ${countryDisplayName(countryCode)}"
        !connection?.country.isNullOrBlank() -> connection?.country.orEmpty()
        else -> ""
    }

    Box(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = if (isRunning) 150.dp else 150.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(2.dp))
            // Fixed-height slots keep the toggle in the same place before the location and IP
            // are known.
            Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
                if (isRunning && locationLabel.isNotBlank()) {
                    Text(
                        text = locationLabel,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(
                    if (isRunning) R.string.connection_connected_tv else R.string.connection_not_connected
                ),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            val ip = connection?.ipAddress
            Box(
                Modifier
                    .padding(top = 6.dp)
                    .height(20.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isRunning && !ip.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.connection_ip_label, ip),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
                    )
                }
            }
            Spacer(Modifier.height(36.dp))
            ConnectionToggle(isRunning = isRunning, onToggle = onToggle)
            Spacer(Modifier.height(44.dp))

            if (isRunning) {
                Text(
                    text = formatElapsed(elapsedSeconds),
                    color = Color.White,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.headlineMedium.copy(textDirection = TextDirection.Ltr)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrafficStat(
                        arrow = "↑",
                        label = stringResource(R.string.home_upload),
                        bytes = uploadBytes
                    )
                    TrafficStat(
                        arrow = "↓",
                        label = stringResource(R.string.home_download),
                        bytes = downloadBytes
                    )
                }
            } else {
                lastConnection?.let { LastConnectionBlock(it) }
            }
        }

        if (isRunning) {
            // Compact capsule, raised well above the bottom edge.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 78.dp),
                contentAlignment = Alignment.Center
            ) {
                CapsuleButton(
                    leading = "🌐",
                    text = stringResource(R.string.home_change_location),
                    container = Color.Black.copy(alpha = 0.28f),
                    onClick = onOpenServerList,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(0.5f)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CapsuleButton(
                    leading = "⚡",
                    text = stringResource(R.string.home_fastest_server),
                    container = Color(0xFF55565E),
                    showChevron = false,
                    onClick = onFastestServer
                )
                CapsuleButton(
                    leading = "🌐",
                    text = stringResource(R.string.home_select_location),
                    container = Color(0xFF222328),
                    onClick = onOpenServerList
                )
            }
        }
    }
}

@Composable
private fun CapsuleButton(
    leading: String,
    text: String,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    showChevron: Boolean = true,
    compact: Boolean = false
) {
    val chevron = if (LocalLayoutDirection.current == LayoutDirection.Rtl) "‹" else "›"
    Row(
        modifier = modifier
            .height(if (compact) 40.dp else 52.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 14.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(leading, fontSize = if (compact) 14.sp else 18.sp)
        Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
        Text(
            text = text,
            color = Color.White,
            fontSize = if (compact) 12.sp else 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (showChevron) {
            Text(chevron, color = Color.White, fontSize = if (compact) 20.sp else 26.sp)
        }
    }
}

@Composable
private fun LastConnectionBlock(last: LastConnection) {
    Column(
        modifier = Modifier.fillMaxWidth(0.8f),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.home_last_connection),
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 16.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            textAlign = TextAlign.Center
        )
        val place = last.countryCode?.let { "${flagEmoji(it)}  ${last.name}" } ?: last.name
        if (place.isNotBlank()) {
            LastConnectionRow(stringResource(R.string.home_location), place)
        }
        if (!last.ip.isNullOrBlank()) {
            LastConnectionRow("IP", last.ip)
        }
        LastConnectionRow(stringResource(R.string.home_duration), formatElapsed(last.seconds))
    }
}

@Composable
private fun LastConnectionRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 14.sp,
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

private val TOGGLE_WIDTH = 250.dp
private val TOGGLE_HEIGHT = 72.dp
private val PILL_WIDTH = 140.dp
private val PILL_HEIGHT = 58.dp

/**
 * Dark capsule with a grey START/STOP pill and a VPN shield. The pill sits on the left while
 * disconnected and slides to the right while connected, where the shield gets a slash.
 * The geometry is always left-to-right so it matches the design in an RTL locale too.
 */
@Composable
private fun ConnectionToggle(
    isRunning: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inset = (TOGGLE_HEIGHT - PILL_HEIGHT) / 2
    val pillOffset by animateDpAsState(
        targetValue = if (isRunning) TOGGLE_WIDTH - PILL_WIDTH - inset else inset,
        animationSpec = tween(300),
        label = "pillOffset"
    )
    val label = stringResource(if (isRunning) R.string.connect_button_stop else R.string.connect_button_start)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .size(TOGGLE_WIDTH, TOGGLE_HEIGHT)
                .shadow(14.dp, CircleShape)
                .clip(CircleShape)
                .background(colorTrackDark)
                .clickable(onClick = onToggle)
                .semantics { contentDescription = label }
        ) {
            Box(
                Modifier
                    .align(if (isRunning) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 26.dp)
            ) {
                VpnShield(crossed = isRunning)
            }
            Row(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = pillOffset)
                    .size(PILL_WIDTH, PILL_HEIGHT)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF8A8A96), Color(0xFF5F5F6B)))),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isRunning) {
                    PillDivider()
                    PillLabel(label)
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(colorStatusOn)
                    )
                } else {
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF2A2B2E))
                    )
                    PillLabel(label)
                    PillDivider()
                }
            }
        }
    }
}

@Composable
private fun PillDivider() {
    Box(
        Modifier
            .padding(horizontal = 8.dp)
            .width(2.dp)
            .height(20.dp)
            .clip(RoundedCornerShape(1.dp))
            .background(Color.White.copy(alpha = 0.55f))
    )
}

@Composable
private fun PillLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier.padding(horizontal = 6.dp)
    )
}

/** Shield outline with "VPN" inside; a diagonal slash is drawn while connected. */
@Composable
private fun VpnShield(crossed: Boolean) {
    val color = Color.White.copy(alpha = if (crossed) 0.45f else 1f)
    Box(Modifier.size(34.dp, 40.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(34.dp, 40.dp)) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(w / 2f, 1f)
                lineTo(w - 1f, h * 0.17f)
                lineTo(w - 1f, h * 0.52f)
                cubicTo(w - 1f, h * 0.78f, w * 0.72f, h * 0.93f, w / 2f, h - 1f)
                cubicTo(w * 0.28f, h * 0.93f, 1f, h * 0.78f, 1f, h * 0.52f)
                lineTo(1f, h * 0.17f)
                close()
            }
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(path, color, style = stroke)
            if (crossed) {
                drawLine(
                    color = color,
                    start = Offset(w * 1.05f, -h * 0.02f),
                    end = Offset(-w * 0.05f, h * 1.02f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Text("VPN", color = color, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TrafficStat(arrow: String, label: String, bytes: Long) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Text(arrow, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.padding(start = 10.dp)) {
            Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
            Text(
                text = Formatter.formatFileSize(context, bytes),
                color = Color.White,
                fontSize = 15.sp,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
            )
        }
    }
}
