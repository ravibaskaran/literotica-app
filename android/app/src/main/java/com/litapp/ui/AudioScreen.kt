package com.litapp.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.R
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val AUDIO_PREFS = "litapp_audio_fixture"
private const val AUDIO_POSITION = "night_crossing_position_ms"
private val AUDIO_SPEEDS = listOf(1f, 1.25f, 1.5f, 2f)
private val SLEEP_CHOICES = listOf("Off", "30 seconds (fixture)", "15 minutes", "30 minutes", "End of recording")

/** Route 24, backed only by a generated local fixture. No source URL or site playback is implied. */
@Composable
fun AudioScreen(
    context: Context,
    palette: Palette,
    onBack: () -> Unit,
    supported: Boolean = true,
) {
    if (!supported) {
        UnsupportedAudioScreen(palette, onBack)
        return
    }
    val player = remember(context) { FixtureAudioPlayer.create(context) }
    if (player == null) {
        UnsupportedAudioScreen(palette, onBack, "The bundled recording could not be opened.")
        return
    }
    var position by remember(player) { mutableIntStateOf(player.positionMs) }
    var playing by remember(player) { mutableStateOf(player.playing) }
    var speed by remember(player) { mutableStateOf(player.speed) }
    var timer by remember(player) { mutableStateOf(player.sleepLabel) }
    var sleepRemaining by remember(player) { mutableStateOf<String?>(null) }
    var showTimer by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var scrubbing by remember(player) { mutableStateOf(false) }

    DisposableEffect(player) { onDispose { player.close() } }
    LaunchedEffect(player) {
        while (true) {
            delay(500)
            player.tick()
            if (!scrubbing) position = player.positionMs
            playing = player.playing
            timer = player.sleepLabel
            sleepRemaining = player.sleepRemainingLabel
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(palette.bg).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = palette.ink) }
            Spacer(Modifier.weight(1f))
            Text("LOCAL FIXTURE", color = palette.mut, fontSize = 12.sp, letterSpacing = 1.sp)
        }
        Text("Now playing", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 40.sp, lineHeight = 46.sp, modifier = Modifier.padding(top = 24.dp, bottom = 16.dp))
        Row(
            modifier = Modifier.fillMaxWidth().background(palette.panel, RoundedCornerShape(16.dp)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Jacket("work:73", "Night Crossing", "NON-EROTIC", palette.panel, Modifier.size(width = 87.dp, height = 123.dp))
            Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Text("DEMO RECORDING", color = palette.acc, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                Text("Night Crossing", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 24.sp, lineHeight = 28.sp, modifier = Modifier.padding(top = 12.dp))
                Text("Ivo Hart", color = palette.mut, fontSize = 17.sp, modifier = Modifier.padding(top = 12.dp))
            }
        }

        Spacer(Modifier.height(18.dp))
        Slider(
            value = position.coerceIn(0, player.durationMs).toFloat(),
            onValueChange = { scrubbing = true; position = it.roundToInt() },
            onValueChangeFinished = { player.seek(position); scrubbing = false },
            valueRange = 0f..player.durationMs.coerceAtLeast(1).toFloat(),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Audio position" },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${formatAudioTime(position)} elapsed", color = palette.mut, fontSize = 15.sp)
            Text("${formatAudioTime(player.durationMs)} total", color = palette.mut, fontSize = 15.sp)
        }

        Spacer(Modifier.height(22.dp))
        Button(
            onClick = { if (playing) player.pause() else player.play(); playing = player.playing },
            modifier = Modifier.fillMaxWidth().height(62.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(if (playing) "Pause recording" else "Play recording", fontSize = 18.sp, fontWeight = FontWeight.Medium)
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { player.seek((position - 15_000).coerceAtLeast(0)); position = player.positionMs }, contentPadding = ButtonDefaults.TextButtonContentPadding) { Text("Back 15 s", color = palette.act) }
            OutlinedButton(onClick = { player.seek((position + 15_000).coerceAtMost(player.durationMs)); position = player.positionMs }, contentPadding = ButtonDefaults.TextButtonContentPadding) { Text("Forward 15 s", color = palette.act) }
            OutlinedButton(onClick = { speed = player.nextSpeed() }, contentPadding = ButtonDefaults.TextButtonContentPadding) { Text("${speed}× speed", color = palette.act) }
        }

        AudioOptionRow("Sleep timer", sleepRemaining ?: timer, palette, Modifier.padding(top = 12.dp), onClick = { showTimer = true })
        AudioOptionRow("Recording details", "Synthetic tone fixture, ${formatAudioTime(player.durationMs)}", palette, onClick = { showDetails = !showDetails })
        if (showDetails) {
            Text("A short, computer-generated audio sample bundled with the app. It is not a Literotica recording.", color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(vertical = 10.dp))
        }
        Spacer(Modifier.height(28.dp))
    }
    if (showTimer) {
        AlertDialog(
            onDismissRequest = { showTimer = false },
            title = { Text("Sleep timer") },
            text = {
                Column {
                    SLEEP_CHOICES.forEach { choice ->
                        TextButton(onClick = { player.setSleepTimer(choice); timer = player.sleepLabel; sleepRemaining = player.sleepRemainingLabel; showTimer = false }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (choice == timer) "✓  $choice" else choice, color = palette.ink)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTimer = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun UnsupportedAudioScreen(
    palette: Palette,
    onBack: () -> Unit,
    reason: String = "This audio source is not supported. No recording was downloaded or opened.",
) {
    Column(Modifier.fillMaxSize().background(palette.bg).padding(22.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = palette.ink) }
        Text("Audio unavailable", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 34.sp, modifier = Modifier.padding(top = 28.dp))
        Text(reason, color = palette.mut, fontSize = 17.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun AudioOptionRow(title: String, detail: String, palette: Palette, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxWidth()) {
        androidx.compose.material3.TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp)) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                Text(title, color = palette.ink, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(detail, color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = palette.act)
        }
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

private class FixtureAudioPlayer(context: Context, private val mediaPlayer: MediaPlayer) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(AUDIO_PREFS, Context.MODE_PRIVATE)
    private val mediaSession = MediaSession(appContext, "litapp-audio-fixture")
    var positionMs = preferences.getInt(AUDIO_POSITION, 0).coerceIn(0, mediaPlayer.duration)
        private set
    val durationMs = mediaPlayer.duration
    var playing = false
        private set
    var speed = 1f
        private set
    private var sleepChoice = "Off"
    private var sleepDeadline = 0L
    private var lastSavedAt = 0L
    val sleepLabel: String get() = sleepChoice
    val sleepRemainingLabel: String?
        get() = if (sleepDeadline == 0L || sleepChoice == "End of recording") null else {
            val seconds = ((sleepDeadline - SystemClock.elapsedRealtime()).coerceAtLeast(0) / 1000).toInt()
            "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')} remaining"
        }

    init {
        mediaPlayer.setOnCompletionListener { playing = false; positionMs = 0; setSleepTimer("Off"); persist(); publishState() }
        mediaPlayer.setOnSeekCompleteListener { positionMs = mediaPlayer.currentPosition; persist(); publishState() }
        mediaPlayer.seekTo(positionMs)
        mediaSession.setCallback(object : MediaSession.Callback() {
            override fun onPlay() = play()
            override fun onPause() = pause()
            override fun onSeekTo(pos: Long) = seek(pos.toInt())
            override fun onSkipToPrevious() = seek((positionMs - 15_000).coerceAtLeast(0))
            override fun onSkipToNext() = seek((positionMs + 15_000).coerceAtMost(durationMs))
        })
        mediaSession.setMetadata(android.media.MediaMetadata.Builder()
            .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, "Night Crossing")
            .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, "Ivo Hart")
            .putLong(android.media.MediaMetadata.METADATA_KEY_DURATION, durationMs.toLong()).build())
        mediaSession.isActive = true
        publishState()
    }

    fun play() {
        if (positionMs >= durationMs) seek(0)
        // A nonzero playback speed starts a prepared MediaPlayer.
        applySpeed(speed)
        mediaPlayer.start()
        playing = true
        publishState()
    }

    fun pause() {
        if (mediaPlayer.isPlaying) mediaPlayer.pause()
        playing = false; positionMs = mediaPlayer.currentPosition; persist(); publishState()
    }

    fun seek(position: Int) {
        positionMs = position.coerceIn(0, durationMs)
        mediaPlayer.seekTo(positionMs); persist(); publishState()
    }

    fun nextSpeed(): Float {
        val next = AUDIO_SPEEDS[(AUDIO_SPEEDS.indexOf(speed).coerceAtLeast(0) + 1) % AUDIO_SPEEDS.size]
        if (playing) applySpeed(next) else speed = next
        publishState()
        return speed
    }

    private fun applySpeed(value: Float) {
        speed = if (runCatching { mediaPlayer.playbackParams = mediaPlayer.playbackParams.setSpeed(value) }.isSuccess) value else speed
    }

    fun setSleepTimer(choice: String) {
        sleepChoice = choice
        sleepDeadline = when (choice) {
            "30 seconds (fixture)" -> SystemClock.elapsedRealtime() + 30_000L
            "15 minutes" -> SystemClock.elapsedRealtime() + 15 * 60_000L
            "30 minutes" -> SystemClock.elapsedRealtime() + 30 * 60_000L
            else -> 0L
        }
    }

    fun tick() {
        positionMs = mediaPlayer.currentPosition
        val now = SystemClock.elapsedRealtime()
        if (playing && now - lastSavedAt >= 5_000L) persist()
        if (fixtureSleepExpired(sleepDeadline, now, sleepChoice == "End of recording", positionMs, durationMs)) {
            pause(); setSleepTimer("Off")
        }
        publishState()
    }

    private fun persist() {
        lastSavedAt = SystemClock.elapsedRealtime()
        preferences.edit().putInt(AUDIO_POSITION, positionMs).apply()
    }

    private fun publishState() {
        mediaSession.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS)
            .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, positionMs.toLong(), if (playing) speed else 0f)
            .build())
    }

    fun close() {
        if (mediaPlayer.isPlaying) mediaPlayer.pause()
        positionMs = mediaPlayer.currentPosition; persist()
        mediaSession.isActive = false; mediaSession.release(); mediaPlayer.release()
    }

    companion object {
        fun create(context: Context): FixtureAudioPlayer? {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val media = MediaPlayer.create(context, R.raw.audio_night_crossing, attributes, AudioManager.AUDIO_SESSION_ID_GENERATE)
                ?: return null
            return runCatching { FixtureAudioPlayer(context, media) }.getOrElse {
                media.release()
                null
            }
        }
    }
}

internal fun fixtureSleepExpired(deadline: Long, now: Long, endOfRecording: Boolean, position: Int, duration: Int): Boolean =
    (deadline != 0L && now >= deadline) || (endOfRecording && duration > 0 && position >= duration)

internal fun formatAudioTime(milliseconds: Int): String {
    val totalSeconds = milliseconds.coerceAtLeast(0) / 1_000
    return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
}
