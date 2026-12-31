package com.austinauyeung.nyuma.c9.grid.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.austinauyeung.nyuma.c9.core.constants.GridConstants
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil
import com.austinauyeung.nyuma.c9.cursor.domain.CursorState
import com.austinauyeung.nyuma.c9.cursor.ui.CursorOverlay
import com.austinauyeung.nyuma.c9.grid.domain.Grid
import com.austinauyeung.nyuma.c9.grid.domain.GridLineVisibility
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings

internal fun GridLineVisibility.showInternalLines(level: Int, levels: Int): Boolean = when (this) {
    GridLineVisibility.SHOW_ALL -> true
    GridLineVisibility.FINAL_LEVEL_ONLY -> level == levels - 1
    GridLineVisibility.HIDE_ALL -> false
}

/**
 * Renders the grid cursor overlay.
 */
@Composable
fun GridOverlay(
    grid: Grid,
    dimensions: ScreenDimensions,
    settings: OverlaySettings,
    orientation: OrientationUtil.Orientation = OrientationUtil.Orientation.PORTRAIT,
    useRotatedNumbers: Boolean = false
) {
    val textMeasurer = rememberTextMeasurer()
    val (cellWidth, cellHeight) = grid.getCellSize()

    val density = LocalDensity.current
    val fontSize = (minOf(
        cellWidth,
        cellHeight
    ) * (settings.gridCursorFontSize / 10f) / density.density).sp

    val textStyle = remember(settings.gridCursorNumbersHex, fontSize) {
        TextStyle(
            color = Color("#${settings.gridCursorNumbersHex}".toColorInt()),
            fontWeight = FontWeight.W300,
            fontSize = fontSize,
        )
    }
    val backgroundColor = remember(settings.gridCursorBackgroundHex) {
        Color("#${settings.gridCursorBackgroundHex}".toColorInt())
    }
    val lineColor = remember(settings.gridCursorLinesHex) {
        Color("#${settings.gridCursorLinesHex}".toColorInt())
    }
    val perimeter = remember(settings.gridCursorLineWidth) {
        Stroke(width = settings.gridCursorLineWidth.toFloat())
    }
    val clearPaint = if (settings.keepCurrentGridTransparent) {
        remember { Paint().apply { blendMode = BlendMode.Clear } }
    } else null

    val shouldShowGridLines = settings.gridLineVisibility.showInternalLines(grid.level, settings.gridLevels)

    val gridNumbers = remember(orientation, useRotatedNumbers) {
        if (useRotatedNumbers) {
            OrientationUtil.getRotatedGridNumbers(orientation)
        } else {
            GridConstants.INITIAL_NUMBERS
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize(),
    ) {
        drawRect(
            color = backgroundColor,
            size = size,
        )

        // Keep current grid transparent
        if (clearPaint != null) {
            drawIntoCanvas { canvas ->
                canvas.drawRect(
                    grid.x,
                    grid.y,
                    grid.x + grid.width,
                    grid.y + grid.height,
                    clearPaint
                )
            }
        }

        if (!settings.hideNumbers && !settings.showGridPointer) {
            for (row in 0 until GridConstants.DIMENSION) {
                for (col in 0 until GridConstants.DIMENSION) {
                    drawCell(
                        grid = grid,
                        cellWidth = cellWidth,
                        cellHeight = cellHeight,
                        row = row,
                        col = col,
                        textMeasurer = textMeasurer,
                        textStyle = textStyle,
                        gridNumbers = gridNumbers,
                    )
                }
            }
        }

        drawRect(
            color = lineColor,
            topLeft = Offset(grid.x, grid.y),
            size = Size(grid.width, grid.height),
            style = perimeter,
        )

        if (shouldShowGridLines) {
            drawGridLines(
                grid = grid,
                gridBorderColor = lineColor,
                gridStrokeWidth = perimeter.width * 6,
            )
        }
    }
    if (settings.showGridPointer) {
        // A rotation or viewport change starts a new coordinate space.
        key(dimensions, orientation) { GridPointer(grid, dimensions, settings) }
    }
}

@Composable
private fun GridPointer(grid: Grid, dimensions: ScreenDimensions, settings: OverlaySettings) {
    val target = grid.getBounds().center
    val position = remember { Animatable(target, Offset.VectorConverter) }
    // The last digit selects a tap point, not another grid. Show it on the first frame,
    // even if the slide into this level is still in progress.
    if (grid.finalPointer == null) {
        LaunchedEffect(grid) {
            if (grid.level == 0) position.snapTo(target)
            else position.animateTo(target, tween(durationMillis = 120))
        }
    }
    CursorOverlay(
        cursorState = CursorState(position = grid.finalPointer ?: position.value),
        dimensions = dimensions,
        settings = settings,
    )
}

private fun DrawScope.drawCell(
    grid: Grid,
    cellWidth: Float,
    cellHeight: Float,
    row: Int,
    col: Int,
    textMeasurer: TextMeasurer,
    textStyle: TextStyle,
    gridNumbers: Array<Array<Int>>,
) {
    val left = grid.x + (col * cellWidth)
    val top = grid.y + (row * cellHeight)

    val cellNumber = gridNumbers[row][col]

    val textLayoutResult =
        textMeasurer.measure(
            text = cellNumber.toString(),
            style = textStyle,
        )

    val textOffset =
        Offset(
            x = left + (cellWidth - textLayoutResult.size.width) / 2,
            y = top + (cellHeight - textLayoutResult.size.height) / 2,
        )

    drawText(
        textLayoutResult = textLayoutResult,
        topLeft = textOffset,
    )
}

private fun DrawScope.drawGridLines(
    grid: Grid,
    gridBorderColor: Color,
    gridStrokeWidth: Float
) {
    for (i in 1 until GridConstants.DIMENSION) {
        drawLine(
            color = gridBorderColor,
            start = Offset(
                x = grid.x + (i * grid.width / GridConstants.DIMENSION),
                y = grid.y
            ),
            end = Offset(
                x = grid.x + (i * grid.width / GridConstants.DIMENSION),
                y = grid.y + grid.height
            ),
            strokeWidth = gridStrokeWidth,
        )

        drawLine(
            color = gridBorderColor,
            start = Offset(
                x = grid.x,
                y = grid.y + (i * grid.height / GridConstants.DIMENSION)
            ),
            end = Offset(
                x = grid.x + grid.width,
                y = grid.y + (i * grid.height / GridConstants.DIMENSION)
            ),
            strokeWidth = gridStrokeWidth,
        )
    }
}
