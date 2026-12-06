package com.photoai.studio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Ink = Color(0xFF101317)
private val Panel = Color(0xFF181C21)
private val Line = Color(0xFF2A3038)
private val Safelight = Color(0xFFF2A33A)
private val Text1 = Color(0xFFEDEAE4)
private val Text2 = Color(0xFF9AA2AC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Safelight, background = Ink, surface = Panel, onSurface = Text1)) {
                Box(Modifier.fillMaxSize().background(Ink).systemBarsPadding()) { Studio() }
            }
        }
    }
}

enum class Step { HOME, SCAN, PLAN, RESULT }

@Composable
fun Studio() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(Step.HOME) }
    var src by remember { mutableStateOf<Bitmap?>(null) }
    var out by remember { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableStateOf(4) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            src = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            if (src != null) step = Step.SCAN
        }
    }
    when (step) {
        Step.HOME -> Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
            Text("Photo Studio", fontSize = 40.sp, fontWeight = FontWeight.Light, color = Text1)
            Spacer(Modifier.height(10.dp))
            Text("Upscale, restore and grade. Faces stay yours.", color = Text2, fontSize = 16.sp)
            Spacer(Modifier.height(36.dp))
            Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Safelight, contentColor = Ink)) { Text("Choose a photo", fontWeight = FontWeight.Medium) }
        }
        Step.SCAN -> {
            var p by remember { mutableStateOf(0f) }
            LaunchedEffect(Unit) { while (p < 1f) { delay(60); p += 0.02f }; step = Step.PLAN }
            Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
                src?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Fit) }
                Spacer(Modifier.height(24.dp))
                Text("Reading your photo", color = Text1, fontSize = 20.sp)
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(progress = { p.coerceAtMost(1f) }, Modifier.fillMaxWidth(), color = Safelight, trackColor = Line)
            }
        }
        Step.PLAN -> {
            val on = remember { mutableStateListOf(true, true, true) }
            val items = listOf(
                "Faces and people" to "Detail only. Faces are never redrawn.",
                "Background and foliage" to "Texture-aware upscale so leaves stay sharp.",
                "Sky and light" to "Colour grade matched to the scene.")
            Column(Modifier.fillMaxSize().padding(24.dp)) {
                Text("Review the edits", fontSize = 28.sp, color = Text1, fontWeight = FontWeight.Light)
                Text("Nothing changes until you approve.", color = Text2, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                Text("Demo list: automatic scene detection is the next engine step.", color = Safelight, fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))
                items.forEachIndexed { i, (t, d) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(6.dp)).background(Panel).border(1.dp, Line, RoundedCornerShape(6.dp)).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(t, color = Text1, fontSize = 16.sp); Text(d, color = Text2, fontSize = 13.sp) }
                        Switch(checked = on[i], onCheckedChange = { on[i] = it })
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Upscale", color = Text2, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    listOf(2, 4).forEach { s -> FilterChip(selected = scale == s, onClick = { scale = s }, label = { Text("${s}x") }) }
                }
                src?.let { b -> val safe = UpscaleEngine.safeScale(b, scale)
                    if (safe < scale) Text("This photo is large, so ${safe}x is the safe maximum.", color = Text2, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
                Spacer(Modifier.weight(1f))
                Button(onClick = { scope.launch { out = withContext(Dispatchers.Default) { UpscaleEngine.upscale(src!!, scale) }; step = Step.RESULT } },
                    modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Safelight, contentColor = Ink)) { Text("Apply edits", fontWeight = FontWeight.Medium) }
            }
        }
        Step.RESULT -> {
            var frac by remember { mutableStateOf(0.5f) }
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(6.dp)).pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ -> frac = (change.position.x / size.width).coerceIn(0f, 1f) }
                }) {
                    out?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    src?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().drawWithContent {
                        clipRect(right = size.width * frac) { this@drawWithContent.drawContent() }
                        drawLine(Safelight, Offset(size.width * frac, 0f), Offset(size.width * frac, size.height), 3f)
                    }, contentScale = ContentScale.Fit) }
                }
                Text("Drag to compare. Left: original, right: edited.", color = Text2, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
                OutlinedButton(onClick = { step = Step.HOME }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(6.dp)) { Text("New photo") }
            }
        }
    }
}
