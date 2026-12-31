package dev.sagor.chrono.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import dev.sagor.chrono.R

object ChronoIcons {
    val Home = R.drawable.ic_sax_home
    val Calendar = R.drawable.ic_sax_calendar
    val CalendarDate = R.drawable.ic_sax_calendar_date
    val CalendarAdd = R.drawable.ic_sax_calendar_add
    val Moon = R.drawable.ic_sax_moon
    val Sun = R.drawable.ic_sax_sun
    val Settings = R.drawable.ic_sax_settings
    val Search = R.drawable.ic_sax_search
    val Filter = R.drawable.ic_sax_filter
    val Clock = R.drawable.ic_sax_clock
    val MagicStar = R.drawable.ic_sax_magic_star
    val Add = R.drawable.ic_sax_add
    val Edit = R.drawable.ic_sax_edit
    val Trash = R.drawable.ic_sax_trash
    val Copy = R.drawable.ic_sax_copy
    val Share = R.drawable.ic_sax_share
    val Notification = R.drawable.ic_sax_notification
    val Location = R.drawable.ic_sax_location
    val Repeat = R.drawable.ic_sax_repeat
    val Pdf = R.drawable.ic_sax_pdf
    val Document = R.drawable.ic_sax_document
    val Export = R.drawable.ic_sax_export
    val Import = R.drawable.ic_sax_import
    val TaskSquare = R.drawable.ic_sax_task_square
    val TickCircle = R.drawable.ic_sax_tick_circle
    val Check = R.drawable.ic_sax_check
    val Close = R.drawable.ic_sax_close
    val ArrowLeft = R.drawable.ic_sax_arrow_left
    val ArrowRight = R.drawable.ic_sax_arrow_right
    val ArrowDown = R.drawable.ic_sax_arrow_down
    val ArrowBack = R.drawable.ic_sax_arrow_back
    val Palette = R.drawable.ic_sax_palette
    val Widget = R.drawable.ic_sax_widget
    val Music = R.drawable.ic_sax_music
    val Grid = R.drawable.ic_sax_grid
    val Countdown = R.drawable.ic_sax_countdown
    val Menu = R.drawable.ic_sax_menu
    val Global = R.drawable.ic_sax_global
    val Calculator = R.drawable.ic_sax_calculator
}

@Composable
fun SaxIcon(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    Icon(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint
    )
}
