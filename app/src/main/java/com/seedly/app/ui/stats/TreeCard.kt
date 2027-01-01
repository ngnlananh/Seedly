package com.seedly.app.ui.stats

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.Grass
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seedly.app.R
import com.seedly.app.domain.xp.TreeStage
import com.seedly.app.domain.xp.treeProgress

/** Thẻ "Cây của bạn": hình cây theo giai đoạn, thanh tiến độ và 4 cấp. */
@Composable
internal fun TreeCard(xp: Int, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val progress = treeProgress(xp)
    val fraction by animateFloatAsState(progress.fraction, tween(800), label = "treeProgress")
    val next = progress.nextAt

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.secondaryContainer,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                stringResource(R.string.stats_tree_title),
                fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold
            )
            TreeArt(
                progress.stage,
                Modifier.align(Alignment.CenterHorizontally).padding(vertical = 10.dp).size(200.dp, 150.dp)
            )
            Text(
                stringResource(R.string.stats_tree_level, progress.stage.level, stageName(progress.stage)),
                Modifier.align(Alignment.CenterHorizontally),
                fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold
            )
            if (next != null) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp)) {
                    Text(
                        stringResource(R.string.stats_tree_points, progress.xp, next),
                        Modifier.weight(1f),
                        fontSize = 13.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant
                    )
                    Text(
                        "${(progress.fraction * 100).toInt()}%",
                        fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = colors.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                    color = colors.primary,
                    trackColor = colors.surfaceVariant
                )
                Text(
                    stringResource(R.string.stats_tree_remaining, progress.remaining),
                    Modifier.padding(top = 8.dp),
                    fontSize = 13.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant
                )
            } else {
                Text(
                    stringResource(R.string.stats_tree_max, progress.xp),
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp),
                    fontSize = 13.sp, lineHeight = 18.sp, color = colors.primary, fontWeight = FontWeight.SemiBold
                )
            }
            StageRow(progress.stage)
        }
    }
}

@Composable
private fun StageRow(current: TreeStage) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        TreeStage.entries.forEach { stage ->
            val reached = stage.level <= current.level
            val selected = stage == current
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = if (selected) colors.surface else Color.Transparent,
                border = if (selected) BorderStroke(1.dp, colors.primary) else null
            ) {
                Column(
                    Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        if (reached) stageIcon(stage) else Icons.Outlined.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = if (reached) colors.primary else colors.onSurfaceVariant
                    )
                    Text(
                        stageName(stage),
                        fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (reached) colors.onSurface else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun stageName(stage: TreeStage): String = stringResource(
    when (stage) {
        TreeStage.SEED -> R.string.stats_stage_seed
        TreeStage.SPROUT -> R.string.stats_stage_sprout
        TreeStage.YOUNG -> R.string.stats_stage_young
        TreeStage.MATURE -> R.string.stats_stage_mature
    }
)

private fun stageIcon(stage: TreeStage): ImageVector = when (stage) {
    TreeStage.SEED -> Icons.Outlined.Grain
    TreeStage.SPROUT -> Icons.Outlined.Eco
    TreeStage.YOUNG -> Icons.Outlined.Grass
    TreeStage.MATURE -> Icons.Outlined.Park
}

/** Hình cây theo giai đoạn; đổi giai đoạn thì chuyển mờ dần, cây luôn đung đưa nhẹ. */
@Composable
private fun TreeArt(stage: TreeStage, modifier: Modifier = Modifier) {
    val sway by rememberInfiniteTransition(label = "sway").animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sway"
    )
    val leaf = MaterialTheme.colorScheme.primary
    val description = stringResource(R.string.stats_tree_description, stage.level, stageName(stage))
    Crossfade(
        targetState = stage,
        modifier = modifier.semantics { contentDescription = description },
        animationSpec = tween(700),
        label = "treeStage"
    ) { shown ->
        Canvas(Modifier.fillMaxSize()) { drawTree(shown, leaf, sway) }
    }
}

private fun DrawScope.drawTree(stage: TreeStage, leaf: Color, sway: Float) {
    val w = size.width
    val h = size.height
    val base = Offset(w * 0.46f, h * 0.86f)
    val dark = leaf
    val light = leaf.copy(alpha = 0.72f)
    val brown = Color(0xFF7A5A3A)

    drawCircle(Color(0xFFE8D3A1), h * 0.2f, Offset(w * 0.7f, h * 0.3f))
    drawOval(leaf.copy(alpha = 0.18f), Offset(w * 0.1f, h * 0.8f), Size(w * 0.72f, h * 0.14f))

    rotate(sway, pivot = base) {
        when (stage) {
            TreeStage.SEED -> {
                drawOval(brown.copy(alpha = 0.55f), Offset(base.x - w * 0.11f, base.y - h * 0.07f), Size(w * 0.22f, h * 0.1f))
                drawOval(brown, Offset(base.x - w * 0.03f, base.y - h * 0.1f), Size(w * 0.06f, h * 0.045f))
            }
            TreeStage.SPROUT -> {
                val top = Offset(base.x, base.y - h * 0.26f)
                drawLine(dark, base, top, strokeWidth = w * 0.02f, cap = StrokeCap.Round)
                leafShape(top, -48f, h * 0.2f, w * 0.045f, dark)
                leafShape(top, 48f, h * 0.2f, w * 0.045f, light)
            }
            TreeStage.YOUNG -> {
                val mid = Offset(base.x, base.y - h * 0.24f)
                val top = Offset(base.x, base.y - h * 0.46f)
                drawLine(dark, base, top, strokeWidth = w * 0.024f, cap = StrokeCap.Round)
                leafShape(mid, -62f, h * 0.2f, w * 0.045f, light)
                leafShape(mid, 62f, h * 0.2f, w * 0.045f, dark)
                leafShape(top, -38f, h * 0.26f, w * 0.06f, dark)
                leafShape(top, 38f, h * 0.26f, w * 0.06f, light)
                leafShape(top, 0f, h * 0.2f, w * 0.04f, dark)
            }
            TreeStage.MATURE -> {
                drawRoundRect(
                    brown, Offset(base.x - w * 0.03f, base.y - h * 0.4f),
                    Size(w * 0.06f, h * 0.4f), CornerRadius(w * 0.02f)
                )
                drawLine(brown, Offset(base.x, base.y - h * 0.25f), Offset(base.x - w * 0.1f, base.y - h * 0.36f), strokeWidth = w * 0.02f, cap = StrokeCap.Round)
                drawLine(brown, Offset(base.x, base.y - h * 0.3f), Offset(base.x + w * 0.1f, base.y - h * 0.4f), strokeWidth = w * 0.02f, cap = StrokeCap.Round)
                drawCircle(light, h * 0.16f, Offset(base.x - w * 0.14f, base.y - h * 0.46f))
                drawCircle(light, h * 0.16f, Offset(base.x + w * 0.14f, base.y - h * 0.46f))
                drawCircle(dark, h * 0.2f, Offset(base.x, base.y - h * 0.58f))
                drawCircle(Color.White.copy(alpha = 0.18f), h * 0.05f, Offset(base.x - w * 0.04f, base.y - h * 0.64f))
            }
        }
    }
}

/** Chiếc lá hướng lên, nghiêng [angle] độ, mọc từ [base]. */
private fun DrawScope.leafShape(base: Offset, angle: Float, length: Float, halfWidth: Float, color: Color) {
    rotate(angle, pivot = base) {
        val path = Path().apply {
            moveTo(base.x, base.y)
            quadraticBezierTo(base.x + halfWidth * 2f, base.y - length * 0.5f, base.x, base.y - length)
            quadraticBezierTo(base.x - halfWidth * 2f, base.y - length * 0.5f, base.x, base.y)
            close()
        }
        drawPath(path, color)
    }
}
