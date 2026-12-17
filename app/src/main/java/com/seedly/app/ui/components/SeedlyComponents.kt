package com.seedly.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.seedly.app.settings.LocalSeedlyDark
import com.seedly.app.settings.LocalSeedlyScrim

private val CardShape = RoundedCornerShape(18.dp)
private val ControlShape = RoundedCornerShape(12.dp)

enum class ButtonVariant { PRIMARY, SECONDARY, DANGER }

@Composable
fun SeedlyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: ButtonVariant = ButtonVariant.PRIMARY,
    leadingIcon: ImageVector? = null
) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (variant) {
        ButtonVariant.PRIMARY -> colors.primary to colors.onPrimary
        ButtonVariant.SECONDARY -> colors.surface to colors.onSurface
        ButtonVariant.DANGER -> colors.error.copy(alpha = 0.14f) to colors.error
    }
    val border = when (variant) {
        ButtonVariant.PRIMARY -> null
        ButtonVariant.SECONDARY -> BorderStroke(1.dp, colors.outline)
        ButtonVariant.DANGER -> BorderStroke(1.dp, colors.error.copy(alpha = 0.42f))
    }
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = border,
        contentPadding = PaddingValues(horizontal = when (variant) {
            ButtonVariant.PRIMARY -> 18.dp
            ButtonVariant.SECONDARY -> 14.dp
            ButtonVariant.DANGER -> 16.dp
        }),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, null, Modifier.size(if (variant == ButtonVariant.DANGER) 17.dp else 22.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
    }
}

@Composable
fun SeedlySegmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().selectableGroup()
            .background(colors.background, RoundedCornerShape(14.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            Surface(
                selected = active,
                onClick = { onSelect(index) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = if (active) colors.surface else Color.Transparent,
                shadowElevation = if (active) 2.dp else 0.dp,
                contentColor = if (active) colors.primary else colors.onSurfaceVariant
            ) {
                Box(
                    Modifier.heightIn(min = 38.dp).drawBehind {
                        if (active) drawRect(colors.primary, Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx()))
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
                }
            }
        }
    }
}

@Composable
fun SeedlyCheck(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalSeedlyDark.current
    val success = if (dark) Color(0xFFA8D5A2) else Color(0xFF4D9B68)
    Box(
        modifier.size(48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(27.dp),
            shape = CircleShape,
            color = if (checked) success else colors.surface,
            border = BorderStroke(1.5.dp, if (checked) {
                if (dark) success else Color(0xFF2F7148)
            } else colors.onSurfaceVariant)
        ) {
            if (checked) Icon(Icons.Outlined.Check, null, Modifier.padding(4.dp),
                tint = if (dark) Color(0xFF19291D) else Color.White)
        }
    }
}

@Composable
fun SeedlyCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        content = content
    )
}

@Composable
fun ActivityCard(
    title: String,
    meta: String,
    done: Boolean,
    onDoneChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconColor: Color = Color(0xFFC9DDC4),
    trailing: @Composable (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalSeedlyDark.current
    val completedText = if (dark) Color(0xFFA1B0A4) else Color(0xFF6C786F)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = if (done) lerp(colors.background, colors.surface, 0.8f) else colors.surface,
        border = if (done) null else BorderStroke(1.dp, colors.outline)
    ) {
        Row(
            Modifier.drawBehind {
                if (done) drawRoundRect(
                    color = colors.outline,
                    topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
                    size = Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
                    cornerRadius = CornerRadius(18.dp.toPx()),
                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(4.dp.toPx(), 3.dp.toPx())
                    ))
                )
            }.heightIn(min = 82.dp).padding(start = 11.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SeedlyCheck(done, onDoneChange)
            if (icon != null) {
                Box(Modifier.size(38.dp).background(iconColor, ControlShape), contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(22.dp), tint = if (dark) colors.onSurface else Color(0xFF385D43))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (done) completedText else colors.onSurface,
                    textDecoration = if (done) TextDecoration.LineThrough else null
                )
                Text(
                    meta, Modifier.padding(top = 6.dp), fontSize = 9.sp, lineHeight = 13.sp,
                    letterSpacing = 0.sp, color = if (done) completedText else colors.onSurfaceVariant
                )
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun EmptyState(title: String, message: String, modifier: Modifier = Modifier, action: @Composable (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(82.dp).background(colors.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Eco, null, Modifier.size(46.dp), tint = colors.primary)
        }
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(message, fontSize = 12.sp, lineHeight = 19.sp, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

@Composable
fun SeedlyListItem(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    leadingIcon: ImageVector? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leadingIcon != null) {
            Box(Modifier.size(38.dp).background(colors.secondaryContainer, ControlShape), contentAlignment = Alignment.Center) {
                Icon(leadingIcon, null, Modifier.size(22.dp), tint = colors.primary)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
            if (supporting != null) {
                Text(supporting, fontSize = 10.sp, lineHeight = 14.sp, color = colors.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SeedlySwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.size(48.dp, 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(48.dp, 28.dp)
                .background(if (checked) colors.primary else colors.surfaceVariant, CircleShape)
                .padding(3.dp)
        ) {
            if (checked) Icon(
                Icons.Outlined.Check, null, Modifier.align(Alignment.CenterStart).padding(start = 3.dp).size(12.dp),
                tint = colors.onPrimary
            )
            Surface(
                modifier = Modifier.align(if (checked) Alignment.CenterEnd else Alignment.CenterStart).size(22.dp),
                color = colors.surface, shape = CircleShape, shadowElevation = 2.dp,
                border = BorderStroke(1.dp, colors.outline)
            ) {}
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeedlyBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    closeLabel: String,
    subtitle: String? = null,
    controls: @Composable (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val maxContentHeight = LocalConfiguration.current.screenHeightDp.dp * 0.9f - 17.dp
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        ),
        containerColor = colors.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        scrimColor = LocalSeedlyScrim.current,
        dragHandle = {
            Box(Modifier.padding(top = 9.dp, bottom = 4.dp).size(38.dp, 4.dp).background(colors.outline, CircleShape))
        }
    ) {
        Column(Modifier.heightIn(max = maxContentHeight)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (subtitle != null) Text(subtitle, fontSize = 10.sp, lineHeight = 14.sp, color = colors.primary)
                    Text(title, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, closeLabel, Modifier.size(22.dp), tint = colors.onSurfaceVariant)
                }
            }
            if (controls != null) {
                Box(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 12.dp)) { controls() }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 18.dp, top = 15.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp),
                content = content
            )
            HorizontalDivider(color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 11.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = actions
            )
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 382.dp).fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainer,
                shadowElevation = 12.dp
            ) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(52.dp).background(colors.error.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.DeleteForever, null, Modifier.size(22.dp), tint = colors.error)
                    }
                    Text(
                        title, Modifier.padding(top = 14.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        message, Modifier.padding(top = 8.dp, bottom = 20.dp),
                        color = colors.onSurfaceVariant, fontSize = 11.sp, lineHeight = 18.sp,
                        textAlign = TextAlign.Center
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SeedlyButton(cancelText, onDismiss, Modifier.weight(1f), variant = ButtonVariant.SECONDARY)
                        SeedlyButton(confirmText, onConfirm, Modifier.weight(1f), variant = ButtonVariant.DANGER)
                    }
                }
            }
        }
    }
}
