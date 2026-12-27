package np.kharcha

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun Symbol(
    @DrawableRes icon: Int,
    size: Dp = 21.dp,
    color: Color = LocalContentColor.current,
    description: String? = null
) {
    Icon(painterResource(icon), description, Modifier.size(size), tint = color)
}

@Composable
internal fun Brand(inverted: Boolean = false) {
    val ink = if (inverted) Color.White else MaterialTheme.colorScheme.onSurface
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Image(painterResource(R.drawable.kharcha), null, Modifier.size(38.dp))
        Text("Kharcha", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = ink)
    }
}

@Composable
internal fun SurfaceGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(panelShape).background(MaterialTheme.colorScheme.surfaceContainerLowest),
        content = content)
}

@Composable
internal fun Shortcut(
    @DrawableRes icon: Int, title: String, detail: String? = null, action: () -> Unit
) {
    Row(Modifier.fillMaxWidth().clickable(onClick = action).heightIn(min = 64.dp)
        .padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Symbol(icon, 22.dp, MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (detail != null) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
        }
        Symbol(R.drawable.ic_chevron_right, 18.dp, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun AddButton(click: () -> Unit) {
    Button(
        onClick = click, shape = controlShape, modifier = Modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Symbol(R.drawable.ic_plus, 18.dp)
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.add_entry))
    }
}

@Composable
internal fun SourceMark(source: Source, size: Dp = 32.dp) {
    if (source == Source.CASH) {
        Emblem(R.drawable.ic_banknote to Accent.MINT, size)
    } else {
        val asset = when (source) {
            Source.WALLET -> R.drawable.esewa
            Source.BANK -> R.drawable.mobank
            Source.CASH -> return
        }
        // The adjacent source label supplies the spoken name. Preserve official app colors.
        Image(painterResource(asset), null, Modifier.size(size).clip(RoundedCornerShape(size * .24f)))
    }
}

internal enum class Accent(val light: Long, val dark: Long) {
    MINT(0xFF006448, 0xFF80E5B6),
    BLUE(0xFF2D5B9A, 0xFF99C8FF),
    AMBER(0xFF975417, 0xFFF6BD72),
    ROSE(0xFF9D3B57, 0xFFFFA6B9),
    VIOLET(0xFF6949A6, 0xFFC5AFFC),
    GREY(0xFF455961, 0xFFBBCBCB);

    @Composable fun ink() = Color(if (isNight) dark else light)
}

internal fun Category.mark() = when (this) {
    Category.FOOD -> R.drawable.ic_coffee to Accent.AMBER
    Category.GROCERIES -> R.drawable.ic_shopping_basket to Accent.MINT
    Category.TRANSPORT -> R.drawable.ic_car_front to Accent.BLUE
    Category.SHOPPING -> R.drawable.ic_shopping_bag to Accent.VIOLET
    Category.HEALTH -> R.drawable.ic_heart_pulse to Accent.ROSE
    Category.EDUCATION -> R.drawable.ic_graduation_cap to Accent.BLUE
    Category.ENTERTAINMENT -> R.drawable.ic_clapperboard to Accent.ROSE
    Category.INTERNET -> R.drawable.ic_wifi to Accent.VIOLET
    Category.TRAVEL -> R.drawable.ic_plane to Accent.BLUE
    Category.FAMILY -> R.drawable.ic_users_round to Accent.AMBER
    Category.CHARGES -> R.drawable.ic_receipt_text to Accent.ROSE
    Category.OTHER -> R.drawable.ic_shapes to Accent.GREY
    Category.UNKNOWN -> R.drawable.ic_tag to Accent.GREY
}

internal fun Entry.mark() = when {
    kind.transfer -> R.drawable.ic_arrow_left_right to Accent.BLUE
    kind == Kind.INCOME -> R.drawable.ic_arrow_down_left to Accent.MINT
    kind == Kind.REFUND -> R.drawable.ic_refresh_ccw to Accent.MINT
    kind == Kind.CASH -> R.drawable.ic_banknote to Accent.AMBER
    else -> category.mark()
}

@Composable
internal fun Emblem(mark: Pair<Int, Accent>, size: Dp = 40.dp) {
    val ink = mark.second.ink()
    Box(Modifier.size(size).clip(CircleShape).background(ink.copy(alpha = if (isNight) .15f else .105f)),
        contentAlignment = Alignment.Center) {
        Symbol(mark.first, size * .50f, ink)
    }
}

// A layered Himalayan landscape appears only in brand and empty states, never as a data plot.
@Composable
internal fun Peaks(modifier: Modifier) {
    val night = isNight
    Canvas(modifier) {
        val w = size.width / 360f
        val h = size.height / 150f
        fun point(x: Float, y: Float) = Offset(x * w, y * h)
        fun plane(ink: Color, vararg xy: Int) {
            val shape = Path()
            shape.moveTo(xy[0] * w, xy[1] * h)
            for (i in 2 until xy.size step 2) shape.lineTo(xy[i] * w, xy[i + 1] * h)
            shape.close()
            drawPath(shape, ink)
        }
        val sun = if (night) Color(0xFFDDF9D8) else Color(0xFFFFD58B)
        val position = point(273f, 43f)
        val radius = minOf(24 * w, 24 * h)
        drawCircle(sun.copy(alpha = .09f), radius * 1.48f, position)
        drawCircle(sun.copy(alpha = .18f), radius * 1.87f, position, style = Stroke(.75.dp.toPx()))
        drawCircle(sun, radius, position)
        if (night) {
            for ((x, y) in listOf(171f to 33f, 308f to 12f, 70f to 57f, 221f to 15f, 338f to 44f, 129f to 48f)) {
                drawCircle(Color.White.copy(alpha = .65f), 1.dp.toPx(), point(x, y))
            }
        }
        val far = if (night) Color(0xFF367569) else Color(0xFF5AAB93)
        val rock = if (night) Color(0xFF1A5348) else Color(0xFF26846D)
        val ridge = if (night) Color(0xFF113D35) else Color(0xFF116552)
        val snow = if (night) Color(0xFFADE3CE) else Color(0xFFDEF5E1)
        plane(far, 0,95, 40,69, 76,86, 97,78, 144,92, 195,59, 236,70, 267,48, 309,73, 339,48, 360,62, 360,150, 0,150)
        plane(rock, 0,122, 48,97, 81,63, 98,76, 109,68, 127,83, 156,64, 168,50, 184,46, 205,19,
            217,36, 225,39, 234,53, 246,58, 287,95, 324,66, 360,91, 360,150, 0,150)
        plane(snow, 144,72, 168,50, 184,46, 205,19, 217,36, 225,39, 234,53, 246,58, 257,69, 229,56,
            235,70, 213,49, 204,35, 199,59, 191,53, 181,66, 183,54, 155,76, 166,60)
        plane(snow.copy(alpha = .8f), 61,84, 81,63, 98,76, 109,68, 126,82, 107,76, 95,85, 82,70, 84,80, 76,78)
        plane(ridge, 110,103, 176,75, 199,59, 205,38, 212,70, 248,100, 297,109, 360,79, 360,150, 0,150, 0,91, 49,99, 82,92)
        val front = if (night) Color(0xFF092E2B) else Color(0xFF06483C)
        plane(front, 0,109, 32,103, 68,109, 90,106, 142,121, 180,116, 225,99, 265,90, 291,84, 328,92, 360,78, 360,150, 0,150)
        for (i in 0..7) {
            val line = Path()
            line.moveTo(0f, (114 + i * 5) * h)
            line.cubicTo(81 * w, (90 + i * 8) * h, 104 * w, (154 + i * 4) * h, 213 * w, (114 + i * 5) * h)
            line.cubicTo(283 * w, (82 + i * 6) * h, 319 * w, (107 + i * 6) * h, 360 * w, (85 + i * 6) * h)
            drawPath(line, ice.copy(alpha = .19f), style = Stroke(.6.dp.toPx()))
        }
    }
}

@Composable
internal fun EmeraldSurface(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val colors = if (isNight) listOf(Color(0xFF103C34), Color(0xFF092D28))
        else listOf(Color(0xFF00684F), Color(0xFF034436))
    Box(modifier.fillMaxWidth().clip(panelShape).background(Brush.linearGradient(colors))) {
        CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
    }
}
