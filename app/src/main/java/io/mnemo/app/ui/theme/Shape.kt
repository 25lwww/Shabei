package io.mnemo.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** 比 M3 默认更圆一档：Expressive 的观感靠大圆角和紧凑内边距撑起来。 */
val MnemoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** 卡片与胶囊用的固定半径，避免各处硬编码。 */
object MnemoRadius {
    val card = 28.dp
    val hero = 36.dp
    val pill = 999.dp
}

/** 复用同一批 Shape 实例：每次重组 new 一个 RoundedCornerShape 会让 LazyColumn 反复失效。 */
object MnemoShape {
    val card = RoundedCornerShape(28.dp)
    val hero = RoundedCornerShape(36.dp)
    val pill = RoundedCornerShape(999.dp)
    val chip = RoundedCornerShape(10.dp)
    val tile = RoundedCornerShape(14.dp)
}
