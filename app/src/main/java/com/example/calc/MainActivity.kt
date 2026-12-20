package com.example.calc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel

/* ───────────── состояние ───────────── */

class CalcState : ViewModel() {
    var expr by mutableStateOf("")
        private set
    var history by mutableStateOf("")
        private set
    var error by mutableStateOf(false)
        private set
    private var done = false

    val hasOp get() = Engine.hasOperator(expr)

    private fun fresh(newNumber: Boolean) {
        if (error) { error = false; expr = ""; history = "" }
        if (done) {
            if (newNumber) expr = ""
            history = ""
            done = false
        }
    }

    fun digit(d: Char) { fresh(true); expr = Engine.digit(expr, d) }
    fun dot() { fresh(true); expr = Engine.dot(expr) }
    fun op(o: Char) { fresh(false); expr = Engine.op(expr, o) }
    fun negate() { fresh(false); expr = Engine.negate(expr) }
    fun percent() { fresh(false); expr = Engine.percent(expr) }

    fun backspace() {
        if (error || done) { clear(); return }
        expr = expr.dropLast(1)
    }

    fun clear() { expr = ""; history = ""; error = false; done = false }

    fun calculate() {
        if (error || !hasOp) return
        val r = Engine.evaluate(expr) ?: return
        history = pretty(expr) + " ="
        val f = Engine.format(r)
        if (f == ERR) { error = true; expr = "" } else { expr = f; done = true }
    }
}

/* ───────────── палитра ───────────── */

private data class KeyColors(val face: Color, val ledge: Color, val ink: Color)

private data class Palette(
    val bg: Color, val panel: Color, val border: Color,
    val ink: Color, val dim: Color,
    val num: KeyColors, val fn: KeyColors, val op: KeyColors, val accent: KeyColors,
)

private val Light = Palette(
    bg = Color(0xFFE8E2D4), panel = Color(0xFFDDD6C5), border = Color(0xFFC6BEA9),
    ink = Color(0xFF1E1D1A), dim = Color(0xFF7A7567),
    num = KeyColors(Color(0xFFF8F4EA), Color(0xFFBDB5A1), Color(0xFF1E1D1A)),
    fn = KeyColors(Color(0xFFCFC8B5), Color(0xFFA59D88), Color(0xFF1E1D1A)),
    op = KeyColors(Color(0xFF2B2A27), Color(0xFF0F0F0D), Color(0xFFF4EFE3)),
    accent = KeyColors(Color(0xFFFF5A1F), Color(0xFFB83A0A), Color.White),
)

private val Dark = Palette(
    bg = Color(0xFF151513), panel = Color(0xFF0E0E0D), border = Color(0xFF2A2926),
    ink = Color(0xFFEDE8DB), dim = Color(0xFF8A8577),
    num = KeyColors(Color(0xFF2E2C28), Color(0xFF1A1917), Color(0xFFEDE8DB)),
    fn = KeyColors(Color(0xFF4A473F), Color(0xFF26241F), Color(0xFFEDE8DB)),
    op = KeyColors(Color(0xFFE8E2D4), Color(0xFF9C9686), Color(0xFF1E1D1A)),
    accent = KeyColors(Color(0xFFFF5A1F), Color(0xFFA33208), Color.White),
)

/* ───────────── activity ───────────── */

class MainActivity : ComponentActivity() {
    private val vm: CalcState by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { CalcApp(vm) }
    }
}

@Composable
private fun CalcApp(vm: CalcState) {
    val p = if (isSystemInDarkTheme()) Dark else Light
    Column(
        Modifier
            .fillMaxSize()
            .background(p.bg)
            .systemBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Display(p, vm, Modifier.weight(0.34f).fillMaxWidth())
        Keypad(p, vm, Modifier.weight(0.66f).fillMaxWidth())
    }
}

/* ───────────── дисплей ───────────── */

@Composable
private fun Display(p: Palette, vm: CalcState, modifier: Modifier) {
    val shape = RoundedCornerShape(28.dp)

    val big = when {
        vm.error -> ERR
        vm.expr.isEmpty() -> "0"
        vm.hasOp -> Engine.evaluate(vm.expr)?.let { pretty(Engine.format(it)) } ?: pretty(vm.expr)
        else -> pretty(vm.expr)
    }
    val top = when {
        vm.history.isNotEmpty() -> vm.history
        vm.hasOp -> pretty(vm.expr)
        else -> ""
    }
    val bigSize = when {
        big.length <= 8 -> 68.sp
        big.length <= 11 -> 52.sp
        big.length <= 14 -> 40.sp
        big.length <= 18 -> 30.sp
        else -> 24.sp
    }

    Column(
        modifier
            .clip(shape)
            .background(p.panel)
            .border(1.dp, p.border, shape)
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(p.accent.face))
            Spacer(Modifier.width(8.dp))
            Text(
                "CALC 01",
                color = p.dim,
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            top,
            modifier = Modifier.fillMaxWidth(),
            color = p.dim,
            fontSize = if (top.length > 24) 17.sp else 22.sp,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.End,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            big,
            modifier = Modifier.fillMaxWidth(),
            color = p.ink,
            fontSize = bigSize,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/* ───────────── клавиатура ───────────── */

@Composable
private fun Keypad(p: Palette, vm: CalcState, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        KeyRow {
            TextKey("AC", p.fn, vm::clear, 20.sp)
            IconKey(R.drawable.ic_plusminus, "Сменить знак", p.fn, vm::negate)
            IconKey(R.drawable.ic_percent, "Процент", p.fn, vm::percent)
            IconKey(R.drawable.ic_divide, "Разделить", p.op, onClick = { vm.op('÷') })
        }
        KeyRow {
            Digit('7', p, vm); Digit('8', p, vm); Digit('9', p, vm)
            IconKey(R.drawable.ic_multiply, "Умножить", p.op, onClick = { vm.op('×') })
        }
        KeyRow {
            Digit('4', p, vm); Digit('5', p, vm); Digit('6', p, vm)
            IconKey(R.drawable.ic_minus, "Вычесть", p.op, onClick = { vm.op('−') })
        }
        KeyRow {
            Digit('1', p, vm); Digit('2', p, vm); Digit('3', p, vm)
            IconKey(R.drawable.ic_plus, "Сложить", p.op, onClick = { vm.op('+') })
        }
        KeyRow {
            Digit('0', p, vm)
            TextKey(",", p.num, vm::dot)
            IconKey(R.drawable.ic_backspace, "Стереть", p.num, vm::backspace, onLong = vm::clear)
            IconKey(R.drawable.ic_equals, "Равно", p.accent, vm::calculate)
        }
    }
}

@Composable
private fun ColumnScope.KeyRow(content: @Composable RowScope.() -> Unit) =
    Row(
        Modifier.weight(1f).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )

@Composable
private fun RowScope.Digit(c: Char, p: Palette, vm: CalcState) =
    TextKey(c.toString(), p.num, { vm.digit(c) })

@Composable
private fun RowScope.TextKey(
    label: String,
    c: KeyColors,
    onClick: () -> Unit,
    size: TextUnit = 30.sp,
) = CalcKey(Modifier.weight(1f).fillMaxHeight(), c, onClick) {
    Text(
        label,
        color = c.ink,
        fontSize = size,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun RowScope.IconKey(
    @DrawableRes res: Int,
    description: String,
    c: KeyColors,
    onClick: () -> Unit,
    onLong: (() -> Unit)? = null,
) = CalcKey(Modifier.weight(1f).fillMaxHeight(), c, onClick, onLong) {
    Image(
        painter = painterResource(res),
        contentDescription = description,
        modifier = Modifier.size(28.dp),
        colorFilter = ColorFilter.tint(c.ink),
    )
}

private val Ledge = 5.dp

/** Объёмная клавиша: лицевая часть «продавливается» на высоту борта. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalcKey(
    modifier: Modifier,
    c: KeyColors,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val drop by animateDpAsState(if (pressed) Ledge else 0.dp, tween(70), label = "drop")
    val haptic = LocalHapticFeedback.current

    Box(modifier) {
        Box(Modifier.fillMaxSize().padding(top = Ledge).clip(shape).background(c.ledge))
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = Ledge)
                .offset(y = drop)
                .clip(shape)
                .background(c.face)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onLongClick = onLongClick,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                ),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}
