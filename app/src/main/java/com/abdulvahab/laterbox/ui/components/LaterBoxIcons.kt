package com.abdulvahab.laterbox.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Tiny handcrafted vector icons (zero material-icons-extended bloat).
 */
object LaterBoxIcons {
    val Play: ImageVector by lazy {
        icon("Play") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(8f, 5.14f)
                lineTo(19.14f, 12f)
                lineTo(8f, 18.86f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6.5f, 5f); lineTo(10.2f, 5f); lineTo(10.2f, 19f); lineTo(6.5f, 19f); close()
                moveTo(13.8f, 5f); lineTo(17.5f, 5f); lineTo(17.5f, 19f); lineTo(13.8f, 19f); close()
            }
        }
    }

    val Replay10: ImageVector by lazy {
        icon("Replay10") {
            strokePath {
                moveTo(12f, 5f)
                curveTo(16.14f, 5f, 19.5f, 8.36f, 19.5f, 12.5f)
                curveTo(19.5f, 16.64f, 16.14f, 20f, 12f, 20f)
                curveTo(7.86f, 20f, 4.5f, 16.64f, 4.5f, 12.5f)
                moveTo(8.5f, 5f); lineTo(12f, 2.5f)
                moveTo(8.5f, 5f); lineTo(12f, 7.5f)
                moveTo(12f, 5f); lineTo(8.8f, 5f)
                moveTo(9.8f, 10.5f); lineTo(9.8f, 15f)
                moveTo(13f, 10.5f); lineTo(14.6f, 10.5f); lineTo(14.6f, 15f); lineTo(13f, 15f); close()
            }
        }
    }

    val Forward10: ImageVector by lazy {
        icon("Forward10") {
            strokePath {
                moveTo(12f, 5f)
                curveTo(7.86f, 5f, 4.5f, 8.36f, 4.5f, 12.5f)
                curveTo(4.5f, 16.64f, 7.86f, 20f, 12f, 20f)
                curveTo(16.14f, 20f, 19.5f, 16.64f, 19.5f, 12.5f)
                moveTo(15.5f, 5f); lineTo(12f, 2.5f)
                moveTo(15.5f, 5f); lineTo(12f, 7.5f)
                moveTo(12f, 5f); lineTo(15.2f, 5f)
                moveTo(9.8f, 10.5f); lineTo(9.8f, 15f)
                moveTo(13f, 10.5f); lineTo(14.6f, 10.5f); lineTo(14.6f, 15f); lineTo(13f, 15f); close()
            }
        }
    }

    val Volume: ImageVector by lazy {
        icon("Volume") {
            strokePath {
                moveTo(4.5f, 9.5f); lineTo(8f, 9.5f); lineTo(12.5f, 5.5f); lineTo(12.5f, 18.5f); lineTo(8f, 14.5f); lineTo(4.5f, 14.5f); close()
                moveTo(15.8f, 9f); curveTo(17f, 10.5f, 17f, 13.5f, 15.8f, 15f)
                moveTo(18.5f, 6.5f); curveTo(20.8f, 9.4f, 20.8f, 14.6f, 18.5f, 17.5f)
            }
        }
    }

    val Brightness: ImageVector by lazy {
        icon("Brightness") {
            strokePath {
                moveTo(12f, 8f)
                curveTo(14.2f, 8f, 16f, 9.8f, 16f, 12f)
                curveTo(16f, 14.2f, 14.2f, 16f, 12f, 16f)
                curveTo(9.8f, 16f, 8f, 14.2f, 8f, 12f)
                curveTo(8f, 9.8f, 9.8f, 8f, 12f, 8f)
                close()
                moveTo(12f, 3.2f); lineTo(12f, 5.2f)
                moveTo(12f, 18.8f); lineTo(12f, 20.8f)
                moveTo(3.2f, 12f); lineTo(5.2f, 12f)
                moveTo(18.8f, 12f); lineTo(20.8f, 12f)
                moveTo(5.8f, 5.8f); lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f); lineTo(18.2f, 18.2f)
                moveTo(18.2f, 5.8f); lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f); lineTo(5.8f, 18.2f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            strokePath {
                moveTo(6.5f, 11f); lineTo(17.5f, 11f); lineTo(17.5f, 19.5f); lineTo(6.5f, 19.5f); close()
                moveTo(8.5f, 11f); lineTo(8.5f, 8f)
                curveTo(8.5f, 5.8f, 10.1f, 4.2f, 12f, 4.2f)
                curveTo(13.9f, 4.2f, 15.5f, 5.8f, 15.5f, 8f)
                lineTo(15.5f, 11f)
            }
        }
    }

    val Unlock: ImageVector by lazy {
        icon("Unlock") {
            strokePath {
                moveTo(6.5f, 11f); lineTo(17.5f, 11f); lineTo(17.5f, 19.5f); lineTo(6.5f, 19.5f); close()
                moveTo(8.5f, 11f); lineTo(8.5f, 8f)
                curveTo(8.5f, 5.8f, 10.1f, 4.2f, 12f, 4.2f)
                curveTo(13.7f, 4.2f, 15.1f, 5.4f, 15.4f, 7f)
            }
        }
    }

    val Tune: ImageVector by lazy {
        icon("Tune") {
            strokePath {
                moveTo(4f, 7f); lineTo(9f, 7f)
                moveTo(13f, 7f); lineTo(20f, 7f)
                moveTo(11f, 5f); lineTo(11f, 9f)
                moveTo(4f, 12f); lineTo(14f, 12f)
                moveTo(18f, 12f); lineTo(20f, 12f)
                moveTo(16f, 10f); lineTo(16f, 14f)
                moveTo(4f, 17f); lineTo(7f, 17f)
                moveTo(11f, 17f); lineTo(20f, 17f)
                moveTo(9f, 15f); lineTo(9f, 19f)
            }
        }
    }

    val Download: ImageVector by lazy {
        icon("Download") {
            strokePath {
                moveTo(12f, 4f); lineTo(12f, 15f)
                moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
                moveTo(5f, 19f); lineTo(19f, 19f)
            }
        }
    }

    val Clock: ImageVector by lazy {
        icon("Clock") {
            strokePath {
                moveTo(12f, 3.5f)
                curveTo(16.69f, 3.5f, 20.5f, 7.31f, 20.5f, 12f)
                curveTo(20.5f, 16.69f, 16.69f, 20.5f, 12f, 20.5f)
                curveTo(7.31f, 20.5f, 3.5f, 16.69f, 3.5f, 12f)
                curveTo(3.5f, 7.31f, 7.31f, 3.5f, 12f, 3.5f)
                close()
                moveTo(12f, 7.5f); lineTo(12f, 12f); lineTo(15.2f, 14f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            strokePath {
                moveTo(19.5f, 12f)
                curveTo(19.5f, 16.14f, 16.14f, 19.5f, 12f, 19.5f)
                curveTo(7.86f, 19.5f, 4.5f, 16.14f, 4.5f, 12f)
                curveTo(4.5f, 7.86f, 7.86f, 4.5f, 12f, 4.5f)
                curveTo(14.5f, 4.5f, 16.7f, 5.72f, 18.08f, 7.6f)
                moveTo(18.5f, 4f); lineTo(18.5f, 8f); lineTo(14.5f, 8f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        icon("Plus") {
            strokePath {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            strokePath {
                moveTo(11f, 4.5f)
                curveTo(14.59f, 4.5f, 17.5f, 7.41f, 17.5f, 11f)
                curveTo(17.5f, 14.59f, 14.59f, 17.5f, 11f, 17.5f)
                curveTo(7.41f, 17.5f, 4.5f, 14.59f, 4.5f, 11f)
                curveTo(4.5f, 7.41f, 7.41f, 4.5f, 11f, 4.5f)
                close()
                moveTo(15.7f, 15.7f); lineTo(19.5f, 19.5f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            strokePath {
                moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f)
                moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f)
            }
        }
    }

    val Back: ImageVector by lazy {
        icon("Back") {
            strokePath {
                moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        icon("Settings") {
            strokePath {
                moveTo(12f, 8.8f)
                curveTo(13.77f, 8.8f, 15.2f, 10.23f, 15.2f, 12f)
                curveTo(15.2f, 13.77f, 13.77f, 15.2f, 12f, 15.2f)
                curveTo(10.23f, 15.2f, 8.8f, 13.77f, 8.8f, 12f)
                curveTo(8.8f, 10.23f, 10.23f, 8.8f, 12f, 8.8f)
                close()
                moveTo(12f, 3.5f); lineTo(12f, 5.5f)
                moveTo(12f, 18.5f); lineTo(12f, 20.5f)
                moveTo(3.5f, 12f); lineTo(5.5f, 12f)
                moveTo(18.5f, 12f); lineTo(20.5f, 12f)
                moveTo(5.9f, 5.9f); lineTo(7.4f, 7.4f)
                moveTo(16.6f, 16.6f); lineTo(18.1f, 18.1f)
                moveTo(18.1f, 5.9f); lineTo(16.6f, 7.4f)
                moveTo(7.4f, 16.6f); lineTo(5.9f, 18.1f)
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        icon("Bookmark") {
            strokePath {
                moveTo(6.5f, 4.5f)
                lineTo(17.5f, 4.5f)
                lineTo(17.5f, 19.5f)
                lineTo(12f, 15.5f)
                lineTo(6.5f, 19.5f)
                close()
            }
        }
    }

    val Trash: ImageVector by lazy {
        icon("Trash") {
            strokePath {
                moveTo(5f, 7f); lineTo(19f, 7f)
                moveTo(9.5f, 4.2f); lineTo(14.5f, 4.2f)
                moveTo(7f, 7f); lineTo(8f, 19.5f); lineTo(16f, 19.5f); lineTo(17f, 7f)
                moveTo(10.5f, 10.5f); lineTo(10.5f, 16f)
                moveTo(13.5f, 10.5f); lineTo(13.5f, 16f)
            }
        }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            strokePath {
                moveTo(16.5f, 5.5f); lineTo(7.5f, 11.2f)
                moveTo(7.5f, 12.8f); lineTo(16.5f, 18.5f)
                moveTo(18f, 4.5f)
                curveTo(19.1f, 4.5f, 20f, 5.4f, 20f, 6.5f)
                curveTo(20f, 7.6f, 19.1f, 8.5f, 18f, 8.5f)
                curveTo(16.9f, 8.5f, 16f, 7.6f, 16f, 6.5f)
                curveTo(16f, 5.4f, 16.9f, 4.5f, 18f, 4.5f)
                close()
                moveTo(6f, 10f)
                curveTo(7.1f, 10f, 8f, 10.9f, 8f, 12f)
                curveTo(8f, 13.1f, 7.1f, 14f, 6f, 14f)
                curveTo(4.9f, 14f, 4f, 13.1f, 4f, 12f)
                curveTo(4f, 10.9f, 4.9f, 10f, 6f, 10f)
                close()
                moveTo(18f, 15.5f)
                curveTo(19.1f, 15.5f, 20f, 16.4f, 20f, 17.5f)
                curveTo(20f, 18.6f, 19.1f, 19.5f, 18f, 19.5f)
                curveTo(16.9f, 19.5f, 16f, 18.6f, 16f, 17.5f)
                curveTo(16f, 16.4f, 16.9f, 15.5f, 18f, 15.5f)
                close()
            }
        }
    }

    val Music: ImageVector by lazy {
        icon("Music") {
            strokePath {
                moveTo(9.5f, 17f); lineTo(9.5f, 6.5f); lineTo(18.5f, 4.5f); lineTo(18.5f, 15f)
                moveTo(7.2f, 15f)
                curveTo(8.5f, 15f, 9.5f, 15.9f, 9.5f, 17f)
                curveTo(9.5f, 18.1f, 8.5f, 19f, 7.2f, 19f)
                curveTo(5.9f, 19f, 4.9f, 18.1f, 4.9f, 17f)
                curveTo(4.9f, 15.9f, 5.9f, 15f, 7.2f, 15f)
                close()
                moveTo(16.2f, 13f)
                curveTo(17.5f, 13f, 18.5f, 13.9f, 18.5f, 15f)
                curveTo(18.5f, 16.1f, 17.5f, 17f, 16.2f, 17f)
                curveTo(14.9f, 17f, 13.9f, 16.1f, 13.9f, 15f)
                curveTo(13.9f, 13.9f, 14.9f, 13f, 16.2f, 13f)
                close()
            }
        }
    }

    val User: ImageVector by lazy {
        icon("User") {
            strokePath {
                moveTo(12f, 4.5f)
                curveTo(14.07f, 4.5f, 15.75f, 6.18f, 15.75f, 8.25f)
                curveTo(15.75f, 10.32f, 14.07f, 12f, 12f, 12f)
                curveTo(9.93f, 12f, 8.25f, 10.32f, 8.25f, 8.25f)
                curveTo(8.25f, 6.18f, 9.93f, 4.5f, 12f, 4.5f)
                close()
                moveTo(5f, 19.5f)
                curveTo(5f, 16.2f, 8.1f, 14.5f, 12f, 14.5f)
                curveTo(15.9f, 14.5f, 19f, 16.2f, 19f, 19.5f)
            }
        }
    }

    val ListIcon: ImageVector by lazy {
        icon("List") {
            strokePath {
                moveTo(4.5f, 7f); lineTo(19.5f, 7f)
                moveTo(4.5f, 12f); lineTo(19.5f, 12f)
                moveTo(4.5f, 17f); lineTo(13.5f, 17f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            strokePath {
                moveTo(5f, 12.5f); lineTo(9.8f, 17.2f); lineTo(19f, 7f)
            }
        }
    }

    val SelectAll: ImageVector by lazy {
        icon("SelectAll") {
            strokePath {
                moveTo(4.5f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 19.5f); lineTo(4.5f, 19.5f); close()
                moveTo(8f, 12.2f); lineTo(10.8f, 15f); lineTo(16f, 9f)
            }
        }
    }

    val Fullscreen: ImageVector by lazy {
        icon("Fullscreen") {
            strokePath {
                moveTo(4.5f, 9f); lineTo(4.5f, 4.5f); lineTo(9f, 4.5f)
                moveTo(15f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 9f)
                moveTo(19.5f, 15f); lineTo(19.5f, 19.5f); lineTo(15f, 19.5f)
                moveTo(9f, 19.5f); lineTo(4.5f, 19.5f); lineTo(4.5f, 15f)
            }
        }
    }

    val FitScreen: ImageVector by lazy {
        icon("FitScreen") {
            strokePath {
                moveTo(4.5f, 10f); lineTo(9.5f, 10f); lineTo(9.5f, 5f)
                moveTo(19.5f, 14f); lineTo(14.5f, 14f); lineTo(14.5f, 19f)
                moveTo(4f, 14.5f); lineTo(9f, 19.5f)
                moveTo(15f, 4.5f); lineTo(20f, 9.5f)
            }
        }
    }

    val More: ImageVector by lazy {
        icon("More") {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
                moveTo(12f, 4.8f); lineTo(13.2f, 6f); lineTo(12f, 7.2f); lineTo(10.8f, 6f); close()
                moveTo(12f, 10.8f); lineTo(13.2f, 12f); lineTo(12f, 13.2f); lineTo(10.8f, 12f); close()
                moveTo(12f, 16.8f); lineTo(13.2f, 18f); lineTo(12f, 19.2f); lineTo(10.8f, 18f); close()
            }
        }
    }

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()

    private fun ImageVector.Builder.strokePath(block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
        path(
            fill = SolidColor(Color.Transparent),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }
}
