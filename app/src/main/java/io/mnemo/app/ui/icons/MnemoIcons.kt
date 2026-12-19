package io.mnemo.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 自绘图标集：24dp 网格、实心、几何化。
 *
 * 只为不用 `material-icons-extended`——那个库光 dex 就十几 MB，debug 包被它拖到 60 MB+；
 * 这 14 个图标集中在这里，也顺带统一了线宽与圆角。
 */
object MnemoIcons {

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    val Layers: ImageVector = icon("Layers") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(12f, 2f); lineTo(2f, 8f); lineTo(12f, 14f); lineTo(22f, 8f); close()
            moveTo(4.6f, 12.2f); lineTo(2f, 13.8f); lineTo(12f, 19.8f); lineTo(22f, 13.8f)
            lineTo(19.4f, 12.2f); lineTo(12f, 16.6f); close()
        }
    }

    val DoneAll: ImageVector = icon("DoneAll") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(1.5f, 12.4f); lineTo(3.3f, 10.6f); lineTo(8f, 15.3f); lineTo(6.2f, 17.1f); close()
            moveTo(8.6f, 15.3f); lineTo(18.1f, 5.8f); lineTo(19.9f, 7.6f); lineTo(8.6f, 18.9f); close()
            moveTo(12.2f, 12.4f); lineTo(14f, 10.6f); lineTo(18.7f, 15.3f); lineTo(16.9f, 17.1f); close()
        }
    }

    val Visibility: ImageVector = icon("Visibility") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(12f, 5f)
            curveTo(6.5f, 5f, 2.2f, 8.4f, 0.8f, 12f)
            curveTo(2.2f, 15.6f, 6.5f, 19f, 12f, 19f)
            curveTo(17.5f, 19f, 21.8f, 15.6f, 23.2f, 12f)
            curveTo(21.8f, 8.4f, 17.5f, 5f, 12f, 5f); close()
            moveTo(12f, 8.2f)
            curveTo(14.1f, 8.2f, 15.8f, 9.9f, 15.8f, 12f)
            curveTo(15.8f, 14.1f, 14.1f, 15.8f, 12f, 15.8f)
            curveTo(9.9f, 15.8f, 8.2f, 14.1f, 8.2f, 12f)
            curveTo(8.2f, 9.9f, 9.9f, 8.2f, 12f, 8.2f); close()
        }
    }

    val Today: ImageVector = icon("Today") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(7f, 2f); lineTo(7f, 4f); lineTo(17f, 4f); lineTo(17f, 2f)
            lineTo(19f, 2f); lineTo(19f, 4f)
            lineTo(21f, 4f); lineTo(21f, 22f); lineTo(3f, 22f); lineTo(3f, 4f); lineTo(5f, 4f)
            lineTo(5f, 2f); close()
            moveTo(5f, 8f); lineTo(5f, 20f); lineTo(19f, 20f); lineTo(19f, 8f); close()
            moveTo(10.6f, 11.2f); lineTo(12.4f, 13f); lineTo(15.6f, 9.8f)
            lineTo(17f, 11.2f); lineTo(12.4f, 15.8f); lineTo(9.2f, 12.6f); close()
        }
    }

    val Schedule: ImageVector = icon("Schedule") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(12f, 2.5f)
            curveTo(6.8f, 2.5f, 2.5f, 6.8f, 2.5f, 12f)
            curveTo(2.5f, 17.2f, 6.8f, 21.5f, 12f, 21.5f)
            curveTo(17.2f, 21.5f, 21.5f, 17.2f, 21.5f, 12f)
            curveTo(21.5f, 6.8f, 17.2f, 2.5f, 12f, 2.5f); close()
            moveTo(12f, 4.5f)
            curveTo(16.1f, 4.5f, 19.5f, 7.9f, 19.5f, 12f)
            curveTo(19.5f, 16.1f, 16.1f, 19.5f, 12f, 19.5f)
            curveTo(7.9f, 19.5f, 4.5f, 16.1f, 4.5f, 12f)
            curveTo(4.5f, 7.9f, 7.9f, 4.5f, 12f, 4.5f); close()
            moveTo(11f, 6.6f); lineTo(13f, 6.6f); lineTo(13f, 12.4f); lineTo(17.2f, 12.4f)
            lineTo(17.2f, 14.4f); lineTo(11f, 14.4f); close()
        }
    }

    val PhotoCamera: ImageVector = icon("PhotoCamera") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(9f, 3f); lineTo(15f, 3f); lineTo(16.6f, 5.4f); lineTo(20f, 5.4f)
            lineTo(22f, 7.4f); lineTo(22f, 20f); lineTo(2f, 20f); lineTo(2f, 7.4f)
            lineTo(4f, 5.4f); lineTo(7.4f, 5.4f); close()
            moveTo(12f, 8.2f)
            curveTo(14.9f, 8.2f, 17.2f, 10.5f, 17.2f, 13.4f)
            curveTo(17.2f, 16.3f, 14.9f, 18.6f, 12f, 18.6f)
            curveTo(9.1f, 18.6f, 6.8f, 16.3f, 6.8f, 13.4f)
            curveTo(6.8f, 10.5f, 9.1f, 8.2f, 12f, 8.2f); close()
            moveTo(12f, 10.2f)
            curveTo(10.2f, 10.2f, 8.8f, 11.6f, 8.8f, 13.4f)
            curveTo(8.8f, 15.2f, 10.2f, 16.6f, 12f, 16.6f)
            curveTo(13.8f, 16.6f, 15.2f, 15.2f, 15.2f, 13.4f)
            curveTo(15.2f, 11.6f, 13.8f, 10.2f, 12f, 10.2f); close()
        }
    }

    val Paid: ImageVector = icon("Paid") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(12f, 2f)
            curveTo(6.5f, 2f, 2f, 6.5f, 2f, 12f)
            curveTo(2f, 17.5f, 6.5f, 22f, 12f, 22f)
            curveTo(17.5f, 22f, 22f, 17.5f, 22f, 12f)
            curveTo(22f, 6.5f, 17.5f, 2f, 12f, 2f); close()
            moveTo(12f, 4f)
            curveTo(16.4f, 4f, 20f, 7.6f, 20f, 12f)
            curveTo(20f, 16.4f, 16.4f, 20f, 12f, 20f)
            curveTo(7.6f, 20f, 4f, 16.4f, 4f, 12f)
            curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f); close()
            moveTo(13.1f, 6.4f); lineTo(13.1f, 7.6f)
            curveTo(15f, 7.6f, 16.3f, 8.7f, 16.4f, 10.5f)
            lineTo(14.4f, 10.5f)
            curveTo(14.3f, 9.8f, 13.7f, 9.3f, 12.6f, 9.3f)
            curveTo(11.4f, 9.3f, 10.9f, 9.8f, 10.9f, 10.4f)
            curveTo(10.9f, 11.1f, 11.5f, 11.4f, 13.1f, 11.8f)
            curveTo(15.2f, 12.4f, 16.5f, 13.1f, 16.5f, 14.8f)
            curveTo(16.5f, 16.5f, 15.2f, 17.5f, 13.2f, 17.6f)
            lineTo(13.2f, 18.8f); lineTo(11.2f, 18.8f); lineTo(11.2f, 17.6f)
            curveTo(9.1f, 17.5f, 7.8f, 16.4f, 7.7f, 14.5f)
            lineTo(9.7f, 14.5f)
            curveTo(9.9f, 15.4f, 10.6f, 15.9f, 12f, 15.9f)
            curveTo(13.4f, 15.9f, 14f, 15.4f, 14f, 14.7f)
            curveTo(14f, 14f, 13.3f, 13.6f, 11.7f, 13.2f)
            curveTo(9.6f, 12.7f, 8.4f, 11.9f, 8.4f, 10.3f)
            curveTo(8.4f, 8.7f, 9.6f, 7.7f, 11.2f, 7.6f)
            lineTo(11.2f, 6.4f); close()
        }
    }

    val LocalFireDepartment: ImageVector = icon("Fire") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(13.4f, 1.8f)
            curveTo(13.4f, 5.6f, 17.9f, 7.4f, 17.9f, 12f)
            curveTo(17.9f, 15.3f, 15.2f, 18f, 12f, 18f)
            curveTo(8.8f, 18f, 6.1f, 15.3f, 6.1f, 12f)
            curveTo(6.1f, 8.6f, 8.4f, 7.6f, 9.4f, 4.6f)
            curveTo(10.6f, 6.2f, 11.4f, 7.9f, 11.4f, 9.6f)
            curveTo(12.6f, 8.2f, 13.2f, 5.4f, 13.4f, 1.8f); close()
            moveTo(12f, 20f)
            curveTo(8.1f, 20f, 5f, 22.2f, 5f, 22.2f)
            lineTo(19f, 22.2f)
            curveTo(19f, 22.2f, 15.9f, 20f, 12f, 20f); close()
        }
    }

    val Insights: ImageVector = icon("Insights") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(3f, 20f); lineTo(5f, 20f); lineTo(5f, 13f); lineTo(3f, 13f); close()
            moveTo(8.5f, 20f); lineTo(10.5f, 20f); lineTo(10.5f, 9f); lineTo(8.5f, 9f); close()
            moveTo(14f, 20f); lineTo(16f, 20f); lineTo(16f, 15f); lineTo(14f, 15f); close()
            moveTo(19.5f, 20f); lineTo(21.5f, 20f); lineTo(21.5f, 4f); lineTo(19.5f, 4f); close()
        }
    }

    val FileUpload: ImageVector = icon("FileUpload") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(6f, 2f); lineTo(14f, 2f); lineTo(19f, 7f); lineTo(19f, 20f); lineTo(5f, 20f)
            close()
            moveTo(7f, 4f); lineTo(7f, 18f); lineTo(17f, 18f); lineTo(17f, 8f); lineTo(13f, 8f)
            lineTo(13f, 4f); close()
            moveTo(12f, 9.2f); lineTo(15.4f, 12.6f); lineTo(14f, 14f); lineTo(12.9f, 12.9f)
            lineTo(12.9f, 16f); lineTo(11.1f, 16f); lineTo(11.1f, 12.9f)
            lineTo(10f, 14f); lineTo(8.6f, 12.6f); close()
        }
    }

    val FileDownload: ImageVector = icon("FileDownload") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(6f, 2f); lineTo(14f, 2f); lineTo(19f, 7f); lineTo(19f, 20f); lineTo(5f, 20f)
            close()
            moveTo(7f, 4f); lineTo(7f, 18f); lineTo(17f, 18f); lineTo(17f, 8f); lineTo(13f, 8f)
            lineTo(13f, 4f); close()
            moveTo(12f, 8.8f); lineTo(12.9f, 11.9f); lineTo(11.1f, 11.9f)
            lineTo(12f, 8.8f); close()
            moveTo(11.1f, 11.9f); lineTo(12.9f, 11.9f); lineTo(12.9f, 14.8f)
            lineTo(15.2f, 12.5f); lineTo(16.4f, 13.7f); lineTo(12f, 18.1f)
            lineTo(7.6f, 13.7f); lineTo(8.8f, 12.5f); lineTo(11.1f, 14.8f); close()
        }
    }

    val Construction: ImageVector = icon("Construction") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(2.6f, 17.6f); lineTo(8.2f, 12f); lineTo(9.6f, 13.4f); lineTo(4f, 19f); close()
            moveTo(15.4f, 4.4f); lineTo(20.4f, 9.4f); lineTo(19f, 10.8f); lineTo(14f, 5.8f); close()
            moveTo(8.6f, 6.6f); lineTo(12f, 3.2f); lineTo(15.4f, 6.6f); lineTo(12f, 10f); close()
            moveTo(13.4f, 11.4f); lineTo(18f, 16f); lineTo(16.6f, 17.4f); lineTo(12f, 12.8f); close()
        }
    }

    val AutoAwesome: ImageVector = icon("AutoAwesome") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(12f, 2f); lineTo(13.7f, 7.4f); lineTo(19.1f, 9.1f); lineTo(13.7f, 10.8f)
            lineTo(12f, 16.2f); lineTo(10.3f, 10.8f); lineTo(4.9f, 9.1f); lineTo(10.3f, 7.4f); close()
            moveTo(18.6f, 14.4f); lineTo(19.6f, 17.6f); lineTo(22.8f, 18.6f); lineTo(19.6f, 19.6f)
            lineTo(18.6f, 22.8f); lineTo(17.6f, 19.6f); lineTo(14.4f, 18.6f); lineTo(17.6f, 17.6f)
            close()
        }
    }

    val Image: ImageVector = icon("Image") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(3f, 4f); lineTo(21f, 4f); lineTo(21f, 20f); lineTo(3f, 20f); close()
            moveTo(5f, 6f); lineTo(5f, 18f); lineTo(19f, 18f); lineTo(19f, 6f); close()
            moveTo(8.5f, 7.4f)
            curveTo(9.7f, 7.4f, 10.6f, 8.3f, 10.6f, 9.5f)
            curveTo(10.6f, 10.7f, 9.7f, 11.6f, 8.5f, 11.6f)
            curveTo(7.3f, 11.6f, 6.4f, 10.7f, 6.4f, 9.5f)
            curveTo(6.4f, 8.3f, 7.3f, 7.4f, 8.5f, 7.4f); close()
            moveTo(5f, 16.6f); lineTo(9.4f, 12.2f); lineTo(12.2f, 15f); lineTo(15.2f, 12f)
            lineTo(19f, 15.8f); lineTo(19f, 18f); lineTo(5f, 18f); close()
        }
    }

    val Add: ImageVector = icon("Add") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(11f, 3f); lineTo(13f, 3f); lineTo(13f, 11f); lineTo(21f, 11f); lineTo(21f, 13f)
            lineTo(13f, 13f); lineTo(13f, 21f); lineTo(11f, 21f); lineTo(11f, 13f); lineTo(3f, 13f)
            lineTo(3f, 11f); lineTo(11f, 11f); close()
        }
    }

    val ArrowBack: ImageVector = icon("ArrowBack") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(11.4f, 4.4f); lineTo(12.8f, 5.8f); lineTo(7.6f, 11f); lineTo(21f, 11f)
            lineTo(21f, 13f); lineTo(7.6f, 13f); lineTo(12.8f, 18.2f); lineTo(11.4f, 19.6f)
            lineTo(3.8f, 12f); close()
        }
    }

    val Close: ImageVector = icon("Close") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(6.4f, 5f); lineTo(12f, 10.6f); lineTo(17.6f, 5f); lineTo(19f, 6.4f)
            lineTo(13.4f, 12f); lineTo(19f, 17.6f); lineTo(17.6f, 19f); lineTo(12f, 13.4f)
            lineTo(6.4f, 19f); lineTo(5f, 17.6f); lineTo(10.6f, 12f); lineTo(5f, 6.4f); close()
        }
    }

    val Delete: ImageVector = icon("Delete") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(9f, 2f); lineTo(15f, 2f); lineTo(15f, 4f); lineTo(20.5f, 4f); lineTo(20.5f, 6f)
            lineTo(19.2f, 6f); lineTo(18.1f, 22f); lineTo(5.9f, 22f); lineTo(4.8f, 6f)
            lineTo(3.5f, 6f); lineTo(3.5f, 4f); lineTo(9f, 4f); close()
            moveTo(6.9f, 6f); lineTo(7.8f, 20f); lineTo(16.2f, 20f); lineTo(17.1f, 6f); close()
            moveTo(9.6f, 8.4f); lineTo(11.4f, 8.4f); lineTo(11.4f, 17.6f); lineTo(9.6f, 17.6f); close()
            moveTo(12.6f, 8.4f); lineTo(14.4f, 8.4f); lineTo(14.4f, 17.6f); lineTo(12.6f, 17.6f); close()
        }
    }

    val Done: ImageVector = icon("Done") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(9.2f, 18.4f); lineTo(3.2f, 12.4f); lineTo(4.6f, 11f); lineTo(9.2f, 15.6f)
            lineTo(19.4f, 5.4f); lineTo(20.8f, 6.8f); close()
        }
    }

    val Edit: ImageVector = icon("Edit") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(16.4f, 2.6f); lineTo(18.6f, 4.8f); lineTo(20.4f, 6.6f); lineTo(8.2f, 18.8f)
            lineTo(3f, 20.4f); lineTo(4.6f, 15.2f); close()
            moveTo(16.4f, 6.2f); lineTo(6.2f, 16.4f); lineTo(6.4f, 17.6f); lineTo(7.6f, 17.8f)
            lineTo(17.8f, 7.6f); close()
        }
    }

    val KeyboardArrowRight: ImageVector = icon("KeyboardArrowRight") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(9.3f, 5.4f); lineTo(10.7f, 4f); lineTo(18.7f, 12f); lineTo(10.7f, 20f)
            lineTo(9.3f, 18.6f); lineTo(15.9f, 12f); close()
        }
    }

    val PlayArrow: ImageVector = icon("PlayArrow") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(7f, 4f); lineTo(20f, 12f); lineTo(7f, 20f); close()
        }
    }

    val Search: ImageVector = icon("Search") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(10.4f, 2.6f)
            curveTo(6.1f, 2.6f, 2.6f, 6.1f, 2.6f, 10.4f)
            curveTo(2.6f, 14.7f, 6.1f, 18.2f, 10.4f, 18.2f)
            curveTo(12.1f, 18.2f, 13.6f, 17.7f, 14.9f, 16.8f)
            lineTo(19.6f, 21.5f); lineTo(21f, 20.1f); lineTo(16.3f, 15.4f)
            curveTo(17.2f, 14.1f, 17.7f, 12.6f, 17.7f, 11f)
            curveTo(17.7f, 6.7f, 14.2f, 2.6f, 10.4f, 2.6f); close()
            moveTo(10.4f, 4.6f)
            curveTo(13.5f, 4.6f, 15.7f, 7.4f, 15.7f, 10.4f)
            curveTo(15.7f, 13.4f, 13.5f, 16.2f, 10.4f, 16.2f)
            curveTo(7.4f, 16.2f, 4.6f, 13.4f, 4.6f, 10.4f)
            curveTo(4.6f, 7.4f, 7.4f, 4.6f, 10.4f, 4.6f); close()
        }
    }

    val Settings: ImageVector = icon("Settings") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(10.6f, 2f); lineTo(13.4f, 2f); lineTo(13.9f, 4.6f)
            curveTo(14.6f, 4.9f, 15.2f, 5.3f, 15.8f, 5.8f)
            lineTo(18.4f, 5.1f); lineTo(19.8f, 7.5f); lineTo(17.9f, 9.4f)
            curveTo(18f, 9.8f, 18f, 10.2f, 18f, 10.5f)
            curveTo(18f, 10.9f, 18f, 11.3f, 17.9f, 11.6f)
            lineTo(19.8f, 13.5f); lineTo(18.4f, 15.9f); lineTo(15.8f, 15.2f)
            curveTo(15.2f, 15.7f, 14.6f, 16.1f, 13.9f, 16.4f)
            lineTo(13.4f, 19f); lineTo(10.6f, 19f); lineTo(10.1f, 16.4f)
            curveTo(9.4f, 16.1f, 8.8f, 15.7f, 8.2f, 15.2f)
            lineTo(5.6f, 15.9f); lineTo(4.2f, 13.5f); lineTo(6.1f, 11.6f)
            curveTo(6f, 11.3f, 6f, 10.9f, 6f, 10.5f)
            curveTo(6f, 10.2f, 6f, 9.8f, 6.1f, 9.4f)
            lineTo(4.2f, 7.5f); lineTo(5.6f, 5.1f); lineTo(8.2f, 5.8f)
            curveTo(8.8f, 5.3f, 9.4f, 4.9f, 10.1f, 4.6f); close()
            moveTo(12f, 7.4f)
            curveTo(10.3f, 7.4f, 8.9f, 8.8f, 8.9f, 10.5f)
            curveTo(8.9f, 12.2f, 10.3f, 13.6f, 12f, 13.6f)
            curveTo(13.7f, 13.6f, 15.1f, 12.2f, 15.1f, 10.5f)
            curveTo(15.1f, 8.8f, 13.7f, 7.4f, 12f, 7.4f); close()
            moveTo(12f, 9.1f)
            curveTo(12.8f, 9.1f, 13.4f, 9.7f, 13.4f, 10.5f)
            curveTo(13.4f, 11.3f, 12.8f, 11.9f, 12f, 11.9f)
            curveTo(11.2f, 11.9f, 10.6f, 11.3f, 10.6f, 10.5f)
            curveTo(10.6f, 9.7f, 11.2f, 9.1f, 12f, 9.1f); close()
        }
    }

    val SettingsOutline: ImageVector = icon("SettingsOutline") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
            moveTo(10.6f, 2f); lineTo(13.4f, 2f); lineTo(13.9f, 4.6f)
            curveTo(14.6f, 4.9f, 15.2f, 5.3f, 15.8f, 5.8f)
            lineTo(18.4f, 5.1f); lineTo(19.8f, 7.5f); lineTo(17.9f, 9.4f)
            curveTo(18f, 9.8f, 18f, 10.2f, 18f, 10.5f)
            curveTo(18f, 10.9f, 18f, 11.3f, 17.9f, 11.6f)
            lineTo(19.8f, 13.5f); lineTo(18.4f, 15.9f); lineTo(15.8f, 15.2f)
            curveTo(15.2f, 15.7f, 14.6f, 16.1f, 13.9f, 16.4f)
            lineTo(13.4f, 19f); lineTo(10.6f, 19f); lineTo(10.1f, 16.4f)
            curveTo(9.4f, 16.1f, 8.8f, 15.7f, 8.2f, 15.2f)
            lineTo(5.6f, 15.9f); lineTo(4.2f, 13.5f); lineTo(6.1f, 11.6f)
            curveTo(6f, 11.3f, 6f, 10.9f, 6f, 10.5f)
            curveTo(6f, 10.2f, 6f, 9.8f, 6.1f, 9.4f)
            lineTo(4.2f, 7.5f); lineTo(5.6f, 5.1f); lineTo(8.2f, 5.8f)
            curveTo(8.8f, 5.3f, 9.4f, 4.9f, 10.1f, 4.6f); close()
            moveTo(10.3f, 4.2f); lineTo(9.2f, 7.1f)
            curveTo(8.4f, 7.5f, 7.7f, 8f, 7.1f, 8.7f)
            lineTo(4.2f, 7.9f); lineTo(4.9f, 9.3f); lineTo(7f, 11.1f)
            curveTo(6.9f, 11.5f, 6.9f, 12f, 7f, 12.5f)
            lineTo(4.9f, 14.3f); lineTo(4.2f, 15.7f); lineTo(7.1f, 14.9f)
            curveTo(7.7f, 15.6f, 8.4f, 16.1f, 9.2f, 16.5f)
            lineTo(10.3f, 19.4f); lineTo(11.7f, 19.4f); lineTo(12.8f, 16.5f)
            curveTo(13.6f, 16.1f, 14.3f, 15.6f, 14.9f, 14.9f)
            lineTo(17.8f, 15.7f); lineTo(17.1f, 14.3f); lineTo(15f, 12.5f)
            curveTo(15.1f, 12f, 15.1f, 11.5f, 15f, 11.1f)
            lineTo(17.1f, 9.3f); lineTo(17.8f, 7.9f); lineTo(14.9f, 8.7f)
            curveTo(14.3f, 8f, 13.6f, 7.5f, 12.8f, 7.1f)
            lineTo(11.7f, 4.2f); close()
            moveTo(12f, 7.9f)
            curveTo(10.6f, 7.9f, 9.4f, 9.1f, 9.4f, 10.5f)
            curveTo(9.4f, 11.9f, 10.6f, 13.1f, 12f, 13.1f)
            curveTo(13.4f, 13.1f, 14.6f, 11.9f, 14.6f, 10.5f)
            curveTo(14.6f, 9.1f, 13.4f, 7.9f, 12f, 7.9f); close()
        }
    }

    val Star: ImageVector = icon("Star") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(12f, 2.4f); lineTo(14.9f, 9.3f); lineTo(22.3f, 10f); lineTo(16.7f, 14.9f)
            lineTo(18.3f, 22.1f); lineTo(12f, 18.4f); lineTo(5.7f, 22.1f); lineTo(7.3f, 14.9f)
            lineTo(1.7f, 10f); lineTo(9.1f, 9.3f); close()
        }
    }

    val ArrowUp: ImageVector = icon("ArrowUp") {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
            moveTo(12f, 4.4f); lineTo(19.6f, 12f); lineTo(18.2f, 13.4f); lineTo(13f, 8.2f)
            lineTo(13f, 20f); lineTo(11f, 20f); lineTo(11f, 8.2f); lineTo(5.8f, 13.4f)
            lineTo(4.4f, 12f); close()
        }
    }
}
