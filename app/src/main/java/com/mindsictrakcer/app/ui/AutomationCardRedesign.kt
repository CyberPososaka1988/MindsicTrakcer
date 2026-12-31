package com.mindsictrakcer.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.mindsictrakcer.app.ui.theme.LocalTones
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.mindsictrakcer.app.data.db.*
import com.mindsictrakcer.app.data.importer.*
import com.mindsictrakcer.app.data.yandex.YandexConnectionState
import com.mindsictrakcer.app.domain.rules.*
import com.mindsictrakcer.app.domain.notifications.LocalNotificationPolicy
import com.mindsictrakcer.app.domain.experiments.*
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
fun RedesignedRuleAutomationSettingsCard(
    automaticEnabled: Boolean,
    interval: String,
    quietHoursEnabled: Boolean,
    quietStart: String,
    quietEnd: String,
    systemNotificationsAllowed: Boolean,
    onSave: suspend (Boolean, Boolean, String, String, String) -> Unit,
    onRequestPermission: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var enabled by rememberSaveable(automaticEnabled) { mutableStateOf(automaticEnabled) }
    var intervalInput by rememberSaveable(interval) { mutableStateOf(interval) }
    var quietEnabled by rememberSaveable(quietHoursEnabled) { mutableStateOf(quietHoursEnabled) }
    var startInput by rememberSaveable(quietStart) { mutableStateOf(quietStart) }
    var endInput by rememberSaveable(quietEnd) { mutableStateOf(quietEnd) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Проверка правил", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Периодическая проверка работает локально, без сети. WorkManager запускается приблизительно и может быть отложен Android в энергосбережении.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Проверять правила по расписанию", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Text("Настройка вступит в силу после сохранения", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = enabled, onCheckedChange = { enabled = it; savedMessage = null })
            }
            OutlinedTextField(
                value = intervalInput,
                onValueChange = { intervalInput = it; errorMessage = null; savedMessage = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Интервал проверки · HH:MM:SS") }
            )
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Тихие часы", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Switch(
                    checked = quietEnabled,
                    onCheckedChange = { quietEnabled = it; savedMessage = null }
                )
            }
            if (quietEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startInput,
                        onValueChange = { startInput = it; errorMessage = null; savedMessage = null },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Начало · HH:mm") }
                    )
                    OutlinedTextField(
                        value = endInput,
                        onValueChange = { endInput = it; errorMessage = null; savedMessage = null },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Конец · HH:mm") }
                    )
                }
            }
            HorizontalDivider()
            Subhead("Системные уведомления")
            Text(
                if (systemNotificationsAllowed) {
                    "Разрешение Android на системные уведомления выдано."
                } else {
                    "Системные уведомления пока запрещены. Совпадения всё равно сохраняются в центре приложения."
                },
                fontSize = 14.sp,
                color = if (systemNotificationsAllowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!systemNotificationsAllowed) {
                OutlinedButton(
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Разрешить системные уведомления") }
            }
            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
            savedMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp) }
            Button(
                onClick = {
                    errorMessage = null
                    val parsedInterval = runCatching { SyncInterval.parse(intervalInput.trim()) }
                    val parsedStart = runCatching { LocalTime.parse(startInput.trim()) }
                    val parsedEnd = runCatching { LocalTime.parse(endInput.trim()) }
                    when {
                        parsedInterval.isFailure -> errorMessage = parsedInterval.exceptionOrNull()?.message ?: "Некорректный интервал."
                        parsedStart.isFailure -> errorMessage = "Начало тихих часов должно быть в формате HH:mm."
                        parsedEnd.isFailure -> errorMessage = "Конец тихих часов должно быть в формате HH:mm."
                        quietEnabled && parsedStart.getOrNull() == parsedEnd.getOrNull() ->
                            errorMessage = "Начало и конец тихих часов должны отличаться."
                        else -> scope.launch {
                            saving = true
                            errorMessage = null
                            savedMessage = null
                            try {
                                onSave(
                                    enabled,
                                    quietEnabled,
                                    startInput.trim(),
                                    endInput.trim(),
                                    intervalInput.trim()
                                )
                                savedMessage = if (enabled) {
                                    "Настройки сохранены. Следующий запуск назначен приблизительно по интервалу."
                                } else {
                                    "Настройки сохранены. Автоматическая проверка выключена."
                                }
                            } catch (error: Exception) {
                                errorMessage = error.message ?: "Не удалось сохранить настройки."
                            } finally {
                                saving = false
                            }
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (saving) "Сохранение…" else "Сохранить настройки автоматизации") }
            Text(
                "Тихие часы откладывают системную доставку до конца выбранного окна. Локальные сообщения остаются в истории. Максимум — 3 системных уведомления в сутки.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
