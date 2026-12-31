package com.measurepulse.ar.ui.screens.reading

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.measurepulse.ar.data.local.ScanCategory
import com.measurepulse.ar.ui.components.DialogButtons
import com.measurepulse.ar.ui.components.FloatingGlassCtaBar
import com.measurepulse.ar.ui.components.GlassCircleButton
import com.measurepulse.ar.ui.components.GlassDialog
import com.measurepulse.ar.ui.components.RenameDialog
import com.measurepulse.ar.ui.components.SmokedFrostedGlassCard
import com.measurepulse.ar.ui.components.TwilightGradientBackground
import com.measurepulse.ar.ui.screens.ScanImages
import com.measurepulse.ar.ui.screens.readingValue
import com.measurepulse.ar.ui.theme.MpColors
import com.measurepulse.ar.ui.theme.MpType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One saved reading: value, photo, name, share and delete. */
@Composable
fun ReadingDetailScreen(onBack: () -> Unit, viewModel: ReadingDetailViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val s = state.scan
    LaunchedEffect(state.loading, s == null) { if (!state.loading && s == null) onBack() }

    TwilightGradientBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassCircleButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Spacer(Modifier.weight(1f))
                if (s != null) {
                    GlassCircleButton(Icons.Rounded.Edit, "Rename", { renaming = true })
                    GlassCircleButton(Icons.Rounded.DeleteOutline, "Delete", { deleting = true }, iconTint = MpColors.Alert)
                }
            }
            if (s == null) return@Column
            Spacer(Modifier.height(12.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(28.dp)).background(Color.Black)) {
                    AsyncImage(ScanImages.model(s.imageKey), s.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                SmokedFrostedGlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (s.isSample) "SAMPLE" else s.category.title.uppercase(), style = MpType.LabelSpatial, color = MpColors.ElectricLime)
                        Text(s.title, style = MpType.CardTitle.copy(fontSize = 20.sp))
                        val value = s.readingValue(state.unitSystem, state.precision)
                        Text(value, style = MpType.MetricDisplay, color = MpColors.ElectricLime)
                        s.detail?.takeIf { it != value }?.let { Text(it, style = MpType.MetricValue, color = MpColors.TextPrimary) }
                        Text(
                            s.qualityLabel + " · " + SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(s.createdAt)),
                            style = MpType.MetricSmall.copy(fontSize = 12.sp), color = MpColors.IceWhite,
                        )
                        Text("Phone readings are estimates. Check critical sizes with a tape before cutting.", style = MpType.Body.copy(fontSize = 13.sp), color = MpColors.TextMuted)
                    }
                }
            }
            FloatingGlassCtaBar(
                label = "Share measurement", supportingText = null, icon = Icons.Rounded.Share,
                onClick = { viewModel.shareIntent()?.let { runCatching { context.startActivity(it) } } },
                modifier = Modifier.navigationBarsPadding().padding(vertical = 12.dp),
            )
        }
    }
    if (s != null && renaming) RenameDialog(s.title, onDismiss = { renaming = false }) { viewModel.rename(it); renaming = false }
    if (s != null && deleting) GlassDialog("Delete this reading?", onDismiss = { deleting = false }) {
        Text("“${s.title}” will be removed from this device.", style = MpType.Body)
        DialogButtons("Delete", { deleting = false }, { deleting = false; viewModel.delete() })
    }
}

private val ScanCategory.title: String
    get() = when (this) {
        ScanCategory.MEASUREMENT -> "AR measurement"
        ScanCategory.LEVEL -> "Level reading"
        ScanCategory.CALIPER -> "Caliper reading"
        ScanCategory.RANGEFINDER -> "Rangefinder reading"
        ScanCategory.FLOORPLAN, ScanCategory.AR_TAPE -> "Room"
    }
