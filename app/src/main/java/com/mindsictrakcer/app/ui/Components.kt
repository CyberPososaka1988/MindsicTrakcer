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

internal val ru = Locale.forLanguageTag("ru")
internal fun LocalDate.fullDay(): String = format(DateTimeFormatter.ofPattern("d MMMM yyyy", ru))
internal fun timeLabel(s: String): String = runCatching {
    LocalDateTime.parse(s).format(DateTimeFormatter.ofPattern("HH:mm"))
}.getOrDefault(s)
internal fun humanDate(s: String) = runCatching { LocalDate.parse(s).fullDay() }.getOrDefault(s)

@Composable
internal fun Feed(modifier: Modifier = Modifier, state: LazyListState = rememberLazyListState(),
                  content: LazyListScope.() -> Unit) {
    val nav = LocalNav.current
    val event = nav.reselect
    var last by remember { mutableIntStateOf(event) }
    LaunchedEffect(event) {
        if (event != last) { last = event; state.animateScrollToItem(0) }
    }
    LazyColumn(modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
internal fun Panel(modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.surface,
                   action: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = tint,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .72f)),
        shadowElevation = 1.dp, contentColor = MaterialTheme.colorScheme.onSurface) {
        val tap = if (action == null) Modifier else Modifier.clickable(role = Role.Button, onClick = action)
        Column(Modifier.then(tap).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
internal fun Hint(value: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(value, color = color, style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun Subhead(value: String) {
    Text(value, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

@Composable
internal fun Label(value: String) {
    Text(value.uppercase(ru), style = MaterialTheme.typography.labelSmall, letterSpacing = 1.3.sp,
        color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
}

@Composable
internal fun Glyph(icon: ImageVector, blue: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(42.dp).background(if (blue) c.tertiaryContainer else c.secondaryContainer, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (blue) c.onTertiaryContainer else c.onSecondaryContainer, modifier = Modifier.size(22.dp))
    }
}

@Composable
internal fun Jump(page: Page, caption: String = "", title: String = page.title, blue: Boolean = false,
                  trailing: String = "", action: (() -> Unit)? = null) {
    val nav = LocalNav.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .clickable(role = Role.Button) { if (action == null) nav.open(page) else action() }
        .heightIn(min = 58.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Glyph(page.icon, blue)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (caption.isNotBlank()) Hint(caption)
        }
        if (trailing.isNotEmpty()) Text(trailing, color = MaterialTheme.colorScheme.secondary)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun Action(title: String, icon: ImageVector? = null, enabled: Boolean = true,
                    secondary: Boolean = false, onClick: () -> Unit) {
    val label: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(title, textAlign = TextAlign.Center)
    }
    val mod = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    if (secondary) OutlinedButton(onClick, modifier = mod, enabled = enabled, content = label)
    else Button(onClick, modifier = mod, enabled = enabled, content = label)
}

@Composable
internal fun Segments(labels: List<String>, active: Int, onChange: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(c.surfaceVariant, RoundedCornerShape(19.dp)).padding(4.dp)) {
        labels.forEachIndexed { i, label ->
            val selected = active == i
            val background by animateColorAsState(if (selected) c.surface else Color.Transparent, tween(140), label = "segment")
            Box(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(background)
                .selectable(selected, role = Role.Tab, onClick = { onChange(i) })
                .heightIn(min = 48.dp).padding(4.dp), contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                    color = if (selected) c.secondary else c.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun EmptyState(title: String, message: String, icon: ImageVector = Icons.Outlined.Inbox,
                        action: String? = null, onClick: (() -> Unit)? = null) {
    Panel {
        Glyph(icon)
        Subhead(title)
        Hint(message)
        if (onClick != null && action != null) Action(action, secondary = true, onClick = onClick)
    }
}

@Composable
internal fun Confirm(title: String, body: String, confirm: String, cancel: () -> Unit, accept: () -> Unit) {
    AlertDialog(onDismissRequest = cancel, title = { Text(title) }, text = { Text(body) },
        dismissButton = { TextButton(onClick = cancel) { Text("Отмена") } },
        confirmButton = { TextButton(onClick = accept) { Text(confirm, color = MaterialTheme.colorScheme.error) } })
}

@Composable
internal fun BusyLine(label: String) {
    Row(Modifier.fillMaxWidth().padding(12.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        Hint(label)
    }
}

@Composable
internal fun Stats(vararg data: Pair<String, String>) {
    val entry: @Composable (Pair<String,String>) -> Unit = { (label, number) ->
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(number, style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth.value / LocalDensity.current.fontScale < data.size * 88) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                data.forEach { (label, number) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(number, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            data.forEach { item -> Box(Modifier.weight(1f)) { entry(item) } }
        }
    }
}

private fun componentFormatNumber(value: Double): String = java.text.DecimalFormat("0.##", java.text.DecimalFormatSymbols(ru)).format(value)

@Composable
internal fun Metrics(mood: Double?, energy: Double?, stress: Double?) {
    Stats("Настроение" to (mood?.let(::componentFormatNumber) ?: "—"),
        "Энергия" to (energy?.let(::componentFormatNumber) ?: "—"), "Стресс" to (stress?.let(::componentFormatNumber) ?: "—"))
}

@Composable
internal fun DayHeader(date: String, music: Boolean, mood: Boolean, marked: Boolean = false, open: Boolean = true) {
    val nav = LocalNav.current
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).then(
        if (open) Modifier.clickable(role = Role.Button) { nav.open(Page.DAY, date) }.heightIn(min = 48.dp) else Modifier
    ).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (music) Icon(Icons.Outlined.MusicNote, "Музыка", Modifier.size(20.dp), tint = c.tertiary)
        if (mood) Box(Modifier.size(5.dp, 20.dp).background(c.secondary, CircleShape).semantics { contentDescription = "Оценки" })
        if (marked) Icon(Icons.Outlined.BookmarkBorder, "Метки", Modifier.size(19.dp), tint = LocalTones.current.rose)
        Text(humanDate(date), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        if (open) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Открыть день", tint = c.onSurfaceVariant)
    }
}

@Composable
internal fun DateField(label: String, value: String, onValue: (String) -> Unit) {
    val context = LocalContext.current
    OutlinedTextField(value, onValue, Modifier.fillMaxWidth(), label = { Text(label) },
        placeholder = { Text("ГГГГ-ММ-ДД") }, singleLine = true,
        trailingIcon = {
            IconButton(onClick = {
                val initial = runCatching { LocalDate.parse(value) }.getOrDefault(LocalDate.now())
                android.app.DatePickerDialog(context, { _, y, m, d ->
                    onValue(LocalDate.of(y, m + 1, d).toString())
                }, initial.year, initial.monthValue - 1, initial.dayOfMonth).show()
            }) { Icon(Icons.Outlined.CalendarToday, "Выбрать дату • $label") }
        })
}


@Composable
internal fun RecordArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val hub = Offset(size.width * .93f, size.height * .24f)
        val unit = size.minDimension / 100
        drawCircle(Color(0xFFB5F6D9).copy(alpha = .08f), 62 * unit, hub)
        repeat(9) { i ->
            drawCircle(Color(0xFFC7EDD9).copy(alpha = .26f), (22 + 5 * i) * unit, hub,
                style = Stroke(width = unit * .8f))
        }
        drawCircle(Color(0xFFF2B5AE), 17 * unit, hub)
        drawCircle(Color(0xFF244443), 4 * unit, hub)
    }
}
