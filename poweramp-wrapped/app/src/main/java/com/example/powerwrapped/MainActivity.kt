package com.example.powerwrapped

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                0
            )
        }

        ListenService.start(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme()
            ) {
                App()
            }
        }
    }
}

private val grads = listOf(
    listOf(Color(0xFF1DB954), Color(0xFF191414)),
    listOf(Color(0xFFE91E63), Color(0xFF311B92)),
    listOf(Color(0xFFFF9800), Color(0xFF4A148C)),
    listOf(Color(0xFF2196F3), Color(0xFF0D47A1)),
    listOf(Color(0xFF9C27B0), Color(0xFF1A237E)),
    listOf(Color(0xFFFFC107), Color(0xFFB71C1C)),
    listOf(Color(0xFF00BCD4), Color(0xFF004D40)),
    listOf(Color(0xFFF44336), Color(0xFF212121))
)

@Composable
fun App() {
    val ctx = LocalContext.current
    val year = remember { LocalDate.now().year }

    var w by remember { mutableStateOf<Wrapped?>(null) }

    LaunchedEffect(Unit) {
        w = withContext(Dispatchers.IO) {
            val z = ZoneId.systemDefault()

            val from = LocalDate.of(year, 1, 1)
                .atStartOfDay(z)
                .toInstant()
                .toEpochMilli()

            val to = LocalDate.of(year + 1, 1, 1)
                .atStartOfDay(z)
                .toInstant()
                .toEpochMilli() - 1

            Db(ctx).wrapped(from, to)
        }
    }

    val data = w ?: return

    val days = listOf(
        "Sunday",
        "Monday",
        "Tuesday",
        "Wednesday",
        "Thursday",
        "Friday",
        "Saturday"
    )

    val mins = data.totalMs / 60000

    val pages = buildList<@Composable () -> Unit> {

        add {
            Card(
                "Your $year in Poweramp",
                "Swipe →",
                "Logging starts when this app is installed"
            )
        }

        add {
            Card(
                "You listened for",
                "$mins min",
                "${data.plays} plays · ${data.uniqueArtists} artists"
            )
        }

        data.artists.firstOrNull()?.let {
            add {
                Card(
                    "Top artist",
                    it.name,
                    "${it.value / 60000} minutes"
                )
            }
        }

        add {
            ListCard(
                "Top artists",
                data.artists.mapIndexed { i, s ->
                    "${i + 1}. ${s.name}"
                }
            )
        }

        add {
            ListCard(
                "Top songs",
                data.tracks.mapIndexed { i, s ->
                    "${i + 1}. ${s.name} — ${s.sub}"
                }
            )
        }

        data.album?.let {
            add {
                Card(
                    "Top album",
                    it.name,
                    it.sub
                )
            }
        }

        if (data.peakHour != null && data.topWeekday != null) {
            add {
                Card(
                    "You peak at",
                    "%d:00".format(data.peakHour),
                    "and ${days[data.topWeekday]}s are your day"
                )
            }
        }

        add {
            Card(
                "Longest streak",
                "${data.streakDays} days",
                "of listening in a row"
            )
        }

        add {
            ShareCard(
                "$year Poweramp Wrapped: $mins min, " +
                        "top artist ${data.artists.firstOrNull()?.name ?: "-"}, " +
                        "top song ${data.tracks.firstOrNull()?.name ?: "-"}"
            )
        }
    }

    val pager = rememberPagerState { pages.size }

    HorizontalPager(
        state = pager,
        modifier = Modifier.fillMaxSize()
    ) { i ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        grads[i % grads.size]
                    )
                )
        ) {
            pages[i]()
        }
    }
}

@Composable
private fun Card(
    label: String,
    big: String,
    small: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 20.sp
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = big,
            fontSize = 44.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = small,
            fontSize = 16.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ListCard(
    title: String,
    lines: List<String>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Spacer(Modifier.height(24.dp))

        if (lines.isEmpty()) {
            Text("Nothing logged yet — play something in Poweramp!")
        }

        lines.forEach {
            Text(
                text = it,
                fontSize = 20.sp,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun ShareCard(text: String) {
    val ctx = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "That's a wrap",
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = {
                ctx.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        },
                        "Share"
                    )
                )
            }
        ) {
            Text("Share")
        }
    }
}
