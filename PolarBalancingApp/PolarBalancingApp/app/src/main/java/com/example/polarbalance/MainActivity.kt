package com.example.polarbalance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@Composable
fun App() {
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            val scroll = rememberScrollState()
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("极坐标动平衡助手", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

                // v1: 现场实测矢量
                var v1Len by remember { mutableStateOf(28f) }
                var v1Deg by remember { mutableStateOf(56f) }

                // v2: 现场实测矢量
                var v2Len by remember { mutableStateOf(30f) }
                var v2Deg by remember { mutableStateOf(38f) }

                // v3: v1 -> v2 的连接矢量，并可调
                var v3Len by remember { mutableStateOf(20f) }
                var v3Deg by remember { mutableStateOf(0f) } // 可沿 v1 端旋转

                CardBlock(title = "输入：v1（长度 μm / 角度 °）") {
                    NumberSlider("v1 长度", v1Len, 0f, 200f) { v1Len = it }
                    AngleSlider("v1 角度", v1Deg) { v1Deg = it }
                }

                CardBlock(title = "输入：v2（长度 μm / 角度 °）") {
                    NumberSlider("v2 长度", v2Len, 0f, 200f) { v2Len = it }
                    AngleSlider("v2 角度", v2Deg) { v2Deg = it }
                }

                // 计算矢量端点
                val v1 = polarToCartesian(v1Len, v1Deg)
                val v2 = polarToCartesian(v2Len, v2Deg)

                // v3 的几何意义：从 v1 终点指向 v2 终点（可作为“调节向量”的参考）
                // 基础 v3（自动）
                val v3Auto = Offset(v2.first - v1.first, v2.second - v1.second)
                val v3AutoLen = hypot(v3Auto.x, v3Auto.y)
                val v3AutoDeg = (atan2(v3Auto.y, v3Auto.x) * 180f / PI).toFloat().normalizeDeg()

                // 用户可调 v3：长度与角度，绕 v1 端点转动
                CardBlock(title = "调节：v3（长度 μm / 角度 °，绕 v1 端点）") {
                    Text("建议起点（自动计算）→ 长度 %.2f，角度 %.2f°".format(v3AutoLen, v3AutoDeg))
                    NumberSlider("v3 长度", v3Len, 0f, 300f) { v3Len = it }
                    AngleSlider("v3 角度", v3Deg) { v3Deg = it }
                }

                // 由 v1 端点 + v3（可调）得到“预测 v2' ”
                val v3Adj = polarToCartesian(v3Len, v3Deg)
                val v2Pred = Offset(v1.first + v3Adj.first, v1.second + v3Adj.second)
                val v2PredVec = cartesianToPolar(v2Pred.x, v2Pred.y)

                Results(
                    v1 = cartesianToPolar(v1.first, v1.second),
                    v2 = cartesianToPolar(v2.first, v2.second),
                    v3AutoLen = v3AutoLen,
                    v3AutoDeg = v3AutoDeg,
                    v2Pred = v2PredVec
                )

                PolarPlot(
                    v1 = v1,
                    v2 = v2,
                    v3Auto = v3Auto,
                    v3Adj = v3Adj,
                    scalePerDiv = 10f // 每格代表 10 μm
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun CardBlock(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
fun NumberSlider(label: String, value: Float, min: Float, max: Float, onChange: (Float) -> Unit) {
    Column {
        Text("$label：${"%.2f".format(value)}")
        Slider(value = value, onValueChange = onChange, valueRange = min..max)
    }
}

@Composable
fun AngleSlider(label: String, deg: Float, onChange: (Float) -> Unit) {
    Column {
        Text("$label：${"%.2f".format(deg.normalizeDeg())}°")
        Slider(value = deg.normalizeDeg(), onValueChange = { onChange(it) }, valueRange = 0f..360f)
    }
}

@Composable
fun Results(
    v1: Pair<Float, Float>,
    v2: Pair<Float, Float>,
    v3AutoLen: Float,
    v3AutoDeg: Float,
    v2Pred: Pair<Float, Float>
) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("计算结果", fontWeight = FontWeight.SemiBold)
            Text("v1：长度 %.2f μm，角度 %.2f°".format(v1.first, v1.second))
            Text("v2：长度 %.2f μm，角度 %.2f°".format(v2.first, v2.second))
            Text("v3（自动）：长度 %.2f μm，角度 %.2f°".format(v3AutoLen, v3AutoDeg))
            Text("根据当前可调 v3 推算的 v2'：长度 %.2f μm，角度 %.2f°".format(v2Pred.first, v2Pred.second))
        }
    }
}

@Composable
fun PolarPlot(
    v1: Pair<Float, Float>,
    v2: Pair<Float, Float>,
    v3Auto: Offset,
    v3Adj: Pair<Float, Float>,
    scalePerDiv: Float = 10f // 每格多少 μm
) {
    val sizePx = with(LocalDensity.current) { 300.dp.toPx() }
    val center = Offset(sizePx / 2f, sizePx / 2f)

    // 将“工程坐标(右为+X，上为+Y)”映射到 Canvas（右为+X，下为+Y），需要 y 取反
    fun toCanvas(p: Pair<Float, Float>): Offset = Offset(center.x + p.first * (sizePx / 2f) / (5 * scalePerDiv),
        center.y - p.second * (sizePx / 2f) / (5 * scalePerDiv))

    // 画布
    Card {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .padding(8.dp)
        ) {
            // 网格与同心圆
            val maxR = sizePx / 2f - 12f
            val divisions = 5
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

            // 同心圆
            for (i in 1..divisions) {
                drawCircle(
                    color = MaterialTheme.colorScheme.outline,
                    radius = maxR * i / divisions,
                    center = center,
                    style = Stroke(width = 1f, pathEffect = dash)
                )
            }
            // 十字轴
            drawLine(MaterialTheme.colorScheme.outline, Offset(center.x - maxR, center.y), Offset(center.x + maxR, center.y), 1.5f)
            drawLine(MaterialTheme.colorScheme.outline, Offset(center.x, center.y - maxR), Offset(center.x, center.y + maxR), 1.5f)

            // 计算端点（Canvas 坐标）
            val p1 = toCanvas(v1)
            val p2 = toCanvas(v2)
            val p3AutoEnd = Offset(p1.x + (v3Auto.x * (sizePx / 2f) / (5 * scalePerDiv)),
                                   p1.y - (v3Auto.y * (sizePx / 2f) / (5 * scalePerDiv)))
            val p3AdjEnd = toCanvas(Pair(v1.first + v3Adj.first, v1.second + v3Adj.second))

            // v1
            drawLine(
                color = MaterialTheme.colorScheme.primary,
                start = center, end = p1,
                strokeWidth = 6f, cap = StrokeCap.Round
            )
            // v2（原始）
            drawLine(
                color = MaterialTheme.colorScheme.secondary,
                start = center, end = p2,
                strokeWidth = 6f, cap = StrokeCap.Round
            )
            // v3 自动（从 v1 端点到 v2 端点）
            drawLine(
                color = MaterialTheme.colorScheme.tertiary,
                start = p1, end = p3AutoEnd,
                strokeWidth = 4f, cap = StrokeCap.Round
            )
            // v3 可调（从 v1 端点出发）
            drawLine(
                color = MaterialTheme.colorScheme.error,
                start = p1, end = p3AdjEnd,
                strokeWidth = 4f, cap = StrokeCap.Round
            )
        }
    }
    Text("刻度：每格约 $scalePerDiv μm", modifier = Modifier.align(Alignment.CenterHorizontally))
}

/** 工具函数 */
fun polarToCartesian(r: Float, deg: Float): Pair<Float, Float> {
    val rad = Math.toRadians(deg.toDouble())
    val x = (r * cos(rad)).toFloat()
    val y = (r * sin(rad)).toFloat()
    return Pair(x, y)
}

fun cartesianToPolar(x: Float, y: Float): Pair<Float, Float> {
    val r = hypot(x, y)
    val deg = (atan2(y, x) * 180.0 / Math.PI).toFloat().normalizeDeg()
    return Pair(r, deg)
}

fun Float.normalizeDeg(): Float {
    var d = this % 360f
    if (d < 0) d += 360f
    return d
}