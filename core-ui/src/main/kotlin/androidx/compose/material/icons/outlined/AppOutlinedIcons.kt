package androidx.compose.material.icons.outlined

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private fun outlinedIcon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(
        name = "Outlined.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        paths.forEach { d ->
            addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }
    }.build()

val Icons.Outlined.AutoAwesome: ImageVector
    get() = _autoAwesome ?: outlinedIcon(
        "AutoAwesome",
        "M19,9l1.25,-2.75L23,5l-2.75,-1.25L19,1l-1.25,2.75L15,5l2.75,1.25L19,9zM19,15l-1.25,2.75L15,19l2.75,1.25L19,23l1.25,-2.75L23,19l-2.75,-1.25L19,15zM11.5,9.5L9,4L6.5,9.5L1,12l5.5,2.5L9,20l2.5,-5.5L17,12L11.5,9.5zM9.99,12.99L9,15.17l-0.99,-2.18L5.83,12l2.18,-0.99L9,8.83l0.99,2.18L12.17,12L9.99,12.99z"
    ).also { _autoAwesome = it }
private var _autoAwesome: ImageVector? = null

val Icons.Outlined.CalendarMonth: ImageVector
    get() = _calendarMonth ?: outlinedIcon(
        "CalendarMonth",
        "M19,4h-1V2h-2v2H8V2H6v2H5C3.89,4 3.01,4.9 3.01,6L3,20c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6C21,4.9 20.1,4 19,4zM19,20H5V10h14V20zM19,8H5V6h14V8zM9,14H7v-2h2V14zM13,14h-2v-2h2V14zM17,14h-2v-2h2V14zM9,18H7v-2h2V18zM13,18h-2v-2h2V18zM17,18h-2v-2h2V18z"
    ).also { _calendarMonth = it }
private var _calendarMonth: ImageVector? = null

val Icons.Outlined.EventAvailable: ImageVector
    get() = _eventAvailable ?: outlinedIcon(
        "EventAvailable",
        "M19,3h-1V1h-2v2H8V1H6v2H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM19,19H5V9h14V19zM5,7V5h14v2H5zM10.56,17.46l5.93,-5.93l-1.06,-1.06l-4.87,4.87l-2.11,-2.11l-1.06,1.06L10.56,17.46z"
    ).also { _eventAvailable = it }
private var _eventAvailable: ImageVector? = null

val Icons.Outlined.GridView: ImageVector
    get() = _gridView ?: outlinedIcon(
        "GridView",
        "M3,3v8h8V3H3zM9,9H5V5h4V9zM3,13v8h8v-8H3zM9,19H5v-4h4V19zM13,3v8h8V3H13zM19,9h-4V5h4V9zM13,13v8h8v-8H13zM19,19h-4v-4h4V19z"
    ).also { _gridView = it }
private var _gridView: ImageVector? = null

val Icons.Outlined.Schedule: ImageVector
    get() = _schedule ?: outlinedIcon(
        "Schedule",
        "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8s8,3.58 8,8S16.42,20 12,20zM12.5,7H11v6l5.25,3.15l0.75,-1.23l-4.5,-2.67V7z"
    ).also { _schedule = it }
private var _schedule: ImageVector? = null

val Icons.Outlined.Tune: ImageVector
    get() = _tune ?: outlinedIcon(
        "Tune",
        "M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6H13zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2H21zM15,9h2V7h4V5h-4V3h-2V9z"
    ).also { _tune = it }
private var _tune: ImageVector? = null

val Icons.Outlined.PushPin: ImageVector
    get() = _pushPin ?: outlinedIcon(
        "PushPin",
        "M14,4v5c0,1.12 0.37,2.16 1,3H9c0.65,-0.86 1,-1.9 1,-3V4H14M17,2H7C6.45,2 6,2.45 6,3c0,0.55 0.45,1 1,1h1v5c0,1.66 -1.34,3 -3,3v2h5.97v7l1,1l1,-1v-7H19v-2c-1.66,0 -3,-1.34 -3,-3V4h1c0.55,0 1,-0.45 1,-1C18,2.45 17.55,2 17,2L17,2z"
    ).also { _pushPin = it }
private var _pushPin: ImageVector? = null
