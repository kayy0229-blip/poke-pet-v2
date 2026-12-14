package com.example.pokepet

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PokePetControlScreen() }
    }
}

@Composable
fun PokePetControlScreen() {
    val context = LocalContext.current
    val prefs = remember { PetPrefs(context) }

    var selectedId by remember { mutableStateOf(prefs.selectedPokemonId) }
    var petSize by remember { mutableIntStateOf(prefs.petSizeDp) }
    var rangePercent by remember { mutableIntStateOf(prefs.horizontalRangePercent) }
    var sleepMinutes by remember { mutableIntStateOf(prefs.idleSleepMinutes) }
    var freeRoam by remember { mutableStateOf(prefs.freeRoamEnabled) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val currentLine = remember(selectedId, refreshTrigger) {
        PokemonRepository.allLines.find { it.id == selectedId } ?: PokemonRepository.allLines.first()
    }
    val companionDays = remember(selectedId, refreshTrigger) { prefs.getCompanionDays(selectedId) }
    val currentStageIdx = remember(selectedId, refreshTrigger) { prefs.getCurrentStageIndex(currentLine) }
    val currentStage = currentLine.stages[currentStageIdx]
    val customImgPath = remember(selectedId, currentStageIdx, refreshTrigger) {
        prefs.getCustomImagePath(selectedId, currentStageIdx)
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val destFile = File(context.filesDir, "custom_${selectedId}_$currentStageIdx.img")
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            }
            prefs.setCustomImagePath(selectedId, currentStageIdx, destFile.absolutePath)
            refreshTrigger++
            sendServiceAction(context, PetOverlayService.ACTION_UPDATE_CONFIG)
        }
    }

    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory())
                else add(GifDecoder.Factory())
            }.build()
    }

    val bgDarkPurple = Color(0xFF211A30)
    val cardPurple = Color(0xFF3A2F52)
    val warmGold = Color(0xFFF6D594)
    val textCream = Color(0xFFFDF6E7)
    val textSub = Color(0xFFC7BED9)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgDarkPurple)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            PokemonRepository.allLines.forEach { line ->
                val isSelected = line.id == selectedId
                val displayName = line.stages[prefs.getCurrentStageIndex(line)].stageName
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) warmGold else cardPurple)
                        .clickable {
                            selectedId = line.id
                            prefs.selectedPokemonId = line.id
                            sendServiceAction(context, PetOverlayService.ACTION_UPDATE_CONFIG)
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = displayName,
                        color = if (isSelected) Color(0xFF2B213A) else textCream,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text("✦  ${currentLine.lineTitle} · ${currentStage.stageName}  ✦", color = warmGold, fontSize = 14.sp)
        Text(
            text = currentStage.englishTitle,
            color = textCream,
            fontSize = 38.sp,
            fontFamily = FontFamily.Serif,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))

        AsyncImage(
            model = if (customImgPath != null && File(customImgPath).exists()) File(customImgPath) else currentStage.spriteUrl,
            contentDescription = currentStage.stageName,
            imageLoader = imageLoader,
            modifier = Modifier.size(150.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))
        val nextStage = currentLine.stages.getOrNull(currentStageIdx + 1)
        val evoText = if (nextStage != null) {
            "已陪伴 $companionDays 天（滿 ${nextStage.requiredDays} 天進化為 ${nextStage.stageName}）"
        } else {
            "已陪伴 $companionDays 天 · 已達成最終形態 ✨"
        }
        Text(text = evoText, color = warmGold, fontSize = 13.sp)

        Row(modifier = Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (nextStage != null) {
                OutlinedButton(
                    onClick = {
                        prefs.addBonusDay(selectedId, 1)
                        refreshTrigger++
                        sendServiceAction(context, PetOverlayService.ACTION_UPDATE_CONFIG)
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("+1 陪伴天數", color = textCream, fontSize = 12.sp) }
            }
            if (companionDays > 0) {
                OutlinedButton(
                    onClick = {
                        prefs.resetDays(selectedId)
                        refreshTrigger++
                        sendServiceAction(context, PetOverlayService.ACTION_UPDATE_CONFIG)
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("重回初始形態", color = textSub, fontSize = 12.sp) }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(text = currentLine.description, color = textSub, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                if (!Settings.canDrawOverlays(context)) {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    )
                } else if (!PetOverlayService.isRunning) {
                    context.startForegroundService(Intent(context, PetOverlayService::class.java))
                } else {
                    sendServiceAction(context, PetOverlayService.ACTION_RESET_POSITION)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = warmGold),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text(
                text = if (!Settings.canDrawOverlays(context)) "授權懸浮視窗權限"
                else if (!PetOverlayService.isRunning) "召喚 ${currentStage.stageName} 到桌面"
                else "讓牠回到右下角",
                color = Color(0xFF2B213A),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = { context.stopService(Intent(context, PetOverlayService::class.java)) },
            colors = ButtonDefaults.buttonColors(containerColor = cardPurple),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("收起桌寵", color = textCream, fontSize = 16.sp) }

        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { imagePicker.launch("image/*") },
                colors = ButtonDefaults.buttonColors(containerColor = cardPurple),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(46.dp)
            ) { Text("上傳透明背景圖", color = warmGold, fontSize = 14.sp) }

            if (customImgPath != null) {
                Button(
                    onClick = {
                        prefs.setCustomImagePath(selectedId, currentStageIdx, null)
                        refreshTrigger++
                        sendServiceAction(context, PetOverlayService.ACTION_UPDATE_CONFIG)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cardPurple),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(46.dp)
                ) { Text("恢復預設圖", color = textSub, fontSize = 13.sp) }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        SettingSlider("桌寵大小   $petSize dp", petSize.toFloat(), 80f..240f, warmGold, textCream) {
            petSize = it.toInt()
            prefs.petSizeDp = petSize
            sendServiceAction(context, PetOverlayService.ACTION_UPDATE_CONFIG)
        }
        SettingSlider("水平活動範圍   $rangePercent %", rangePercent.toFloat(), 20f..100f, warmGold, textCream) {
            rangePercent = it.toInt()
            prefs.horizontalRangePercent = rangePercent
        }
        SettingSlider("閒置後入睡   $sleepMinutes 分鐘", sleepMinutes.toFloat(), 1f..15f, warmGold, textCream) {
            sleepMinutes = it.toInt()
            prefs.idleSleepMinutes = sleepMinutes
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("自由散步與行動", color = textCream, fontSize = 16.sp)
            Switch(
                checked = freeRoam,
                onCheckedChange = {
                    freeRoam = it
                    prefs.freeRoamEnabled = it
                }
            )
        }

        Text(
            text = "點額頭看絕招，按住臉頰撒嬌。拖動身體可換位置，睡著後輕點牠就會伸懶腰。",
            color = textSub,
            fontSize = 13.sp,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        val actions = listOf(
            currentStage.signatureSkill to "skill",
            "撒嬌蹭蹭" to "cuddle",
            "歪頭看看" to "tilt",
            "打哈欠" to "yawn",
            "去散步" to "walk",
            "輕盈飛翔" to "fly",
            "趴下睡覺" to "sleep",
            "睡醒伸懶腰" to "stretch"
        )
        actions.forEach { (title, animType) ->
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { sendAnimAction(context, animType) },
                colors = ButtonDefaults.buttonColors(containerColor = cardPurple),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text(title, color = textCream, fontSize = 16.sp) }
        }
        Spacer(modifier = Modifier.height(30.dp))
    }
}

@Composable
private fun SettingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    warmGold: Color,
    textColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(text = label, color = textColor, fontSize = 16.sp)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = warmGold, activeTrackColor = warmGold)
        )
    }
}

private fun sendServiceAction(context: Context, action: String) {
    if (PetOverlayService.isRunning) {
        context.startService(Intent(context, PetOverlayService::class.java).apply { this.action = action })
    }
}

private fun sendAnimAction(context: Context, animType: String) {
    if (PetOverlayService.isRunning) {
        context.startService(Intent(context, PetOverlayService::class.java).apply {
            action = PetOverlayService.ACTION_PLAY_ANIM
            putExtra(PetOverlayService.EXTRA_ANIM_TYPE, animType)
        })
    }
}
