package com.zhousl.aether.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

// Shared Aether surfaces use the same vendored Lucide outlines on Android and iOS.
object LucideIcons {
    val Clock8: ImageVector by lazy {
        ImageVector.Builder("clock-8", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(22f, 12f); arcTo(10f,10f,0f,true,true,2f,12f); arcTo(10f,10f,0f,true,true,22f,12f)
                moveTo(12f,6f); verticalLineTo(12f); lineTo(8f,14f)
            }
        }.build()
    }
    val Blocks: ImageVector by lazy {
        ImageVector.Builder("blocks",24.dp,24.dp,24f,24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(10f,22f); verticalLineTo(7f); arcTo(1f,1f,0f,false,false,9f,6f)
                horizontalLineTo(4f); arcTo(2f,2f,0f,false,false,2f,8f); verticalLineTo(20f)
                arcTo(2f,2f,0f,false,false,4f,22f); horizontalLineTo(16f)
                arcTo(2f,2f,0f,false,false,18f,20f); verticalLineTo(15f)
                arcTo(1f,1f,0f,false,false,17f,14f); horizontalLineTo(2f)
                moveTo(15f,2f); horizontalLineTo(21f); arcTo(1f,1f,0f,false,true,22f,3f)
                verticalLineTo(9f); arcTo(1f,1f,0f,false,true,21f,10f); horizontalLineTo(15f)
                arcTo(1f,1f,0f,false,true,14f,9f); verticalLineTo(3f); arcTo(1f,1f,0f,false,true,15f,2f); close()
            }
        }.build()
    }

    val Search: ImageVector
        get() {
            if (_search != null) return _search!!

            _search = ImageVector.Builder(
                name = "search",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(21f, 21f)
                    lineToRelative(-4.34f, -4.34f)
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(19f, 11f)
                    arcTo(8f, 8f, 0f, false, true, 11f, 19f)
                    arcTo(8f, 8f, 0f, false, true, 3f, 11f)
                    arcTo(8f, 8f, 0f, false, true, 19f, 11f)
                    close()
                }
            }.build()

            return _search!!
        }

    val Settings: ImageVector
        get() {
            if (_settings != null) return _settings!!

            _settings = ImageVector.Builder(
                name = "settings",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(9.671f, 4.136f)
                    arcToRelative(2.34f, 2.34f, 0f, false, true, 4.659f, 0f)
                    arcToRelative(2.34f, 2.34f, 0f, false, false, 3.319f, 1.915f)
                    arcToRelative(2.34f, 2.34f, 0f, true, true, 2.33f, 4.033f)
                    arcToRelative(2.34f, 2.34f, 0f, false, false, 0f, 3.831f)
                    arcToRelative(2.34f, 2.34f, 0f, true, true, -2.33f, 4.033f)
                    arcToRelative(2.34f, 2.34f, 0f, false, false, -3.319f, 1.915f)
                    arcToRelative(2.34f, 2.34f, 0f, false, true, -4.659f, 0f)
                    arcToRelative(2.34f, 2.34f, 0f, false, false, -3.32f, -1.915f)
                    arcToRelative(2.34f, 2.34f, 0f, true, true, -2.33f, -4.033f)
                    arcToRelative(2.34f, 2.34f, 0f, false, false, 0f, -3.831f)
                    arcTo(2.34f, 2.34f, 0f, true, true, 6.35f, 6.051f)
                    arcToRelative(2.34f, 2.34f, 0f, false, false, 3.319f, -1.915f)
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(15f, 12f)
                    arcTo(3f, 3f, 0f, false, true, 12f, 15f)
                    arcTo(3f, 3f, 0f, false, true, 9f, 12f)
                    arcTo(3f, 3f, 0f, false, true, 15f, 12f)
                    close()
                }
            }.build()

            return _settings!!
        }

    val SquarePen: ImageVector
        get() {
            if (_squarePen != null) return _squarePen!!

            _squarePen = ImageVector.Builder(
                name = "square-pen",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(12f, 3f)
                    horizontalLineTo(5f)
                    arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
                    verticalLineToRelative(14f)
                    arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
                    horizontalLineToRelative(14f)
                    arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
                    verticalLineToRelative(-7f)
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(18.375f, 2.625f)
                    arcToRelative(1f, 1f, 0f, false, true, 3f, 3f)
                    lineToRelative(-9.013f, 9.014f)
                    arcToRelative(2f, 2f, 0f, false, true, -0.853f, 0.505f)
                    lineToRelative(-2.873f, 0.84f)
                    arcToRelative(0.5f, 0.5f, 0f, false, true, -0.62f, -0.62f)
                    lineToRelative(0.84f, -2.873f)
                    arcToRelative(2f, 2f, 0f, false, true, 0.506f, -0.852f)
                    close()
                }
            }.build()

            return _squarePen!!
        }

    val X: ImageVector
        get() {
            if (_x != null) return _x!!

            _x = ImageVector.Builder(
                name = "x",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(18f, 6f)
                    lineTo(6f, 18f)
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(6f, 6f)
                    lineToRelative(12f, 12f)
                }
            }.build()

            return _x!!
        }

    val Copy: ImageVector
        get() {
            if (_copy != null) return _copy!!

            _copy = ImageVector.Builder(
                name = "copy",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(9f, 9f)
                    horizontalLineToRelative(11f)
                    arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
                    verticalLineToRelative(9f)
                    arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
                    horizontalLineTo(9f)
                    arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
                    verticalLineToRelative(-9f)
                    arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
                    close()
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(5f, 15f)
                    horizontalLineTo(4f)
                    arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
                    verticalLineTo(4f)
                    arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
                    horizontalLineToRelative(9f)
                    arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
                    verticalLineToRelative(1f)
                }
            }.build()

            return _copy!!
        }

    val Cursor: ImageVector
        get() {
            if (_cursor != null) return _cursor!!

            _cursor = ImageVector.Builder(
                name = "cursor",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(3f, 3f)
                    lineToRelative(7.07f, 16.97f)
                    lineToRelative(2.51f, -7.39f)
                    lineToRelative(7.39f, -2.51f)
                    close()
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(13f, 13f)
                    lineToRelative(6f, 6f)
                }
            }.build()

            return _cursor!!
        }

    val MousePointer2: ImageVector
        get() {
            if (_mousePointer2 != null) return _mousePointer2!!

            _mousePointer2 = ImageVector.Builder(
                name = "mouse-pointer-2",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(4.037f, 4.688f)
                    arcToRelative(0.495f, 0.495f, 0f, false, true, 0.651f, -0.651f)
                    lineToRelative(16f, 6.5f)
                    arcToRelative(0.5f, 0.5f, 0f, false, true, -0.063f, 0.947f)
                    lineToRelative(-6.124f, 1.58f)
                    arcToRelative(2f, 2f, 0f, false, false, -1.438f, 1.435f)
                    lineToRelative(-1.579f, 6.126f)
                    arcToRelative(0.5f, 0.5f, 0f, false, true, -0.947f, 0.063f)
                    close()
                }
            }.build()

            return _mousePointer2!!
        }

    val MousePointer2WhiteFill: ImageVector
        get() {
            if (_mousePointer2WhiteFill != null) return _mousePointer2WhiteFill!!

            _mousePointer2WhiteFill = ImageVector.Builder(
                name = "mouse-pointer-2-white-fill",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.White),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(4.037f, 4.688f)
                    arcToRelative(0.495f, 0.495f, 0f, false, true, 0.651f, -0.651f)
                    lineToRelative(16f, 6.5f)
                    arcToRelative(0.5f, 0.5f, 0f, false, true, -0.063f, 0.947f)
                    lineToRelative(-6.124f, 1.58f)
                    arcToRelative(2f, 2f, 0f, false, false, -1.438f, 1.435f)
                    lineToRelative(-1.579f, 6.126f)
                    arcToRelative(0.5f, 0.5f, 0f, false, true, -0.947f, 0.063f)
                    close()
                }
            }.build()

            return _mousePointer2WhiteFill!!
        }

    val RotateCcw: ImageVector
        get() {
            if (_rotateCcw != null) return _rotateCcw!!

            _rotateCcw = ImageVector.Builder(
                name = "rotate-ccw",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(3f, 12f)
                    arcToRelative(9f, 9f, 0f, true, false, 9f, -9f)
                    arcToRelative(9.75f, 9.75f, 0f, false, false, -6.74f, 2.74f)
                    lineTo(3f, 8f)
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(3f, 3f)
                    verticalLineToRelative(5f)
                    horizontalLineToRelative(5f)
                }
            }.build()

            return _rotateCcw!!
        }

    val Trash2: ImageVector
        get() {
            if (_trash2 != null) return _trash2!!

            _trash2 = ImageVector.Builder(
                name = "trash-2",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(3f, 6f)
                    horizontalLineToRelative(18f)
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(8f, 6f)
                    verticalLineTo(4f)
                    arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
                    horizontalLineToRelative(4f)
                    arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
                    verticalLineToRelative(2f)
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(19f, 6f)
                    lineToRelative(-1f, 14f)
                    arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
                    horizontalLineTo(8f)
                    arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
                    lineTo(5f, 6f)
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(10f, 11f)
                    verticalLineToRelative(6f)
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(14f, 11f)
                    verticalLineToRelative(6f)
                }
            }.build()

            return _trash2!!
        }

    val ChartNoAxesColumn: ImageVector
        get() {
            if (_chartNoAxesColumn != null) return _chartNoAxesColumn!!

            _chartNoAxesColumn = ImageVector.Builder(
                name = "chart-no-axes-column",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(5f, 21f)
                    verticalLineToRelative(-6f)
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(12f, 21f)
                    verticalLineTo(9f)
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(19f, 21f)
                    verticalLineTo(3f)
                }
            }.build()

            return _chartNoAxesColumn!!
        }

    val Zap: ImageVector
        get() {
            if (_zap != null) return _zap!!

            _zap = ImageVector.Builder(
                name = "zap",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(4f, 14f)
                    arcToRelative(1f, 1f, 0f, false, true, -0.78f, -1.63f)
                    lineToRelative(9.9f, -10.2f)
                    arcToRelative(0.5f, 0.5f, 0f, false, true, 0.86f, 0.46f)
                    lineToRelative(-1.92f, 6.02f)
                    arcTo(1f, 1f, 0f, false, false, 13f, 10f)
                    horizontalLineToRelative(7f)
                    arcToRelative(1f, 1f, 0f, false, true, 0.78f, 1.63f)
                    lineToRelative(-9.9f, 10.2f)
                    arcToRelative(0.5f, 0.5f, 0f, false, true, -0.86f, -0.46f)
                    lineToRelative(1.92f, -6.02f)
                    arcTo(1f, 1f, 0f, false, false, 11f, 14f)
                    close()
                }
            }.build()

            return _zap!!
        }

    val Brain: ImageVector
        get() {
            if (_brain != null) return _brain!!

            _brain = ImageVector.Builder(
                name = "brain",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(12f, 5f)
                    arcToRelative(3f, 3f, 0f, true, false, -5.997f, 0.125f)
                    arcToRelative(4f, 4f, 0f, false, false, -2.526f, 5.77f)
                    arcToRelative(4f, 4f, 0f, false, false, 0.556f, 6.588f)
                    arcTo(4f, 4f, 0f, true, false, 12f, 18f)
                    close()
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(12f, 5f)
                    arcToRelative(3f, 3f, 0f, true, true, 5.997f, 0.125f)
                    arcToRelative(4f, 4f, 0f, false, true, 2.526f, 5.77f)
                    arcToRelative(4f, 4f, 0f, false, true, -0.556f, 6.588f)
                    arcTo(4f, 4f, 0f, true, true, 12f, 18f)
                    close()
                }
                path(
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(15f, 13f)
                    arcToRelative(4.5f, 4.5f, 0f, false, false, -3f, -4f)
                    arcToRelative(4.5f, 4.5f, 0f, false, false, -3f, 4f)
                }
            }.build()

            return _brain!!
        }

    private fun outlineIcon(
        name: String,
        autoMirror: Boolean = false,
        strokeWidth: Float = 2f,
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror,
    ).apply {
        path(
            fill = SolidColor(Color.Transparent),
            stroke = SolidColor(Color(0xFF000000)),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }.build()

    // ChatGPT signature asymmetric 2-line menu icon
    val MenuTwoLines: ImageVector by lazy {
        outlineIcon("menu-two-lines", autoMirror = true, strokeWidth = 2.1f) {
            moveTo(4f, 9f)
            horizontalLineTo(20f)
            moveTo(4f, 15.5f)
            horizontalLineTo(14f)
        }
    }

    // ChatGPT temporary chat dashed speech bubble
    val MessageCircleDashed: ImageVector by lazy {
        outlineIcon("message-circle-dashed") {
            moveTo(13.5f, 3.1f)
            arcToRelative(10f, 10f, 0f, false, false, -3f, 0f)
            moveTo(19.3f, 6.2f)
            arcToRelative(10f, 10f, 0f, false, false, -2.5f, -2.1f)
            moveTo(21.9f, 12.8f)
            arcToRelative(10f, 10f, 0f, false, false, -0.4f, -3.2f)
            moveTo(18.5f, 19.3f)
            arcToRelative(10f, 10f, 0f, false, false, 2.2f, -2.6f)
            moveTo(11.8f, 22f)
            arcToRelative(10f, 10f, 0f, false, false, 3.2f, -0.5f)
            moveTo(5.6f, 19.5f)
            lineTo(3f, 21f)
            lineToRelative(1.3f, -2.7f)
            moveTo(2.4f, 11.4f)
            arcToRelative(10f, 10f, 0f, false, false, 0.3f, 3.3f)
            moveTo(6.1f, 4.9f)
            arcToRelative(10f, 10f, 0f, false, false, -2.2f, 2.6f)
        }
    }

    val ChevronDown: ImageVector by lazy {
        outlineIcon("chevron-down") {
            moveTo(6f, 9f)
            lineToRelative(6f, 6f)
            lineToRelative(6f, -6f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        outlineIcon("chevron-right", autoMirror = true) {
            moveTo(9f, 18f)
            lineToRelative(6f, -6f)
            lineToRelative(-6f, -6f)
        }
    }

    val ArrowLeft: ImageVector by lazy {
        outlineIcon("arrow-left", autoMirror = true) {
            moveTo(19f, 12f)
            horizontalLineTo(5f)
            moveTo(12f, 19f)
            lineToRelative(-7f, -7f)
            lineToRelative(7f, -7f)
        }
    }

    val ArrowUp: ImageVector by lazy {
        outlineIcon("arrow-up", strokeWidth = 2.2f) {
            moveTo(12f, 19f)
            verticalLineTo(5f)
            moveTo(5f, 12f)
            lineToRelative(7f, -7f)
            lineToRelative(7f, 7f)
        }
    }

    val Plus: ImageVector by lazy {
        outlineIcon("plus") {
            moveTo(12f, 5f)
            verticalLineTo(19f)
            moveTo(5f, 12f)
            horizontalLineTo(19f)
        }
    }

    val Mic: ImageVector by lazy {
        outlineIcon("mic") {
            moveTo(12f, 2f)
            arcToRelative(3f, 3f, 0f, false, false, -3f, 3f)
            verticalLineTo(12f)
            arcToRelative(3f, 3f, 0f, false, false, 6f, 0f)
            verticalLineTo(5f)
            arcToRelative(3f, 3f, 0f, false, false, -3f, -3f)
            close()
            moveTo(19f, 10f)
            verticalLineTo(12f)
            arcToRelative(7f, 7f, 0f, false, true, -14f, 0f)
            verticalLineTo(10f)
            moveTo(12f, 19f)
            verticalLineTo(22f)
        }
    }

    // ChatGPT voice mode 5-bar waveform
    val AudioLines: ImageVector by lazy {
        outlineIcon("audio-lines", strokeWidth = 2.1f) {
            moveTo(4f, 10f)
            verticalLineTo(14f)
            moveTo(8f, 6.5f)
            verticalLineTo(17.5f)
            moveTo(12f, 3.5f)
            verticalLineTo(20.5f)
            moveTo(16f, 7.5f)
            verticalLineTo(16.5f)
            moveTo(20f, 10f)
            verticalLineTo(14f)
        }
    }

    val StopSquare: ImageVector by lazy {
        ImageVector.Builder("stop-square", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color(0xFF000000))) {
                moveTo(8.5f, 6f)
                horizontalLineTo(15.5f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, 2.5f, 2.5f)
                verticalLineTo(15.5f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, -2.5f, 2.5f)
                horizontalLineTo(8.5f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, -2.5f, -2.5f)
                verticalLineTo(8.5f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, 2.5f, -2.5f)
                close()
            }
        }.build()
    }

    val Globe: ImageVector by lazy {
        outlineIcon("globe") {
            moveTo(22f, 12f)
            arcTo(10f, 10f, 0f, true, true, 2f, 12f)
            arcTo(10f, 10f, 0f, true, true, 22f, 12f)
            moveTo(2f, 12f)
            horizontalLineTo(22f)
            moveTo(12f, 2f)
            arcToRelative(15.3f, 15.3f, 0f, false, true, 4f, 10f)
            arcToRelative(15.3f, 15.3f, 0f, false, true, -4f, 10f)
            arcToRelative(15.3f, 15.3f, 0f, false, true, -4f, -10f)
            arcToRelative(15.3f, 15.3f, 0f, false, true, 4f, -10f)
            close()
        }
    }

    val Lightbulb: ImageVector by lazy {
        outlineIcon("lightbulb") {
            moveTo(15f, 14f)
            curveToRelative(0.2f, -1f, 0.7f, -1.7f, 1.5f, -2.5f)
            curveToRelative(1f, -0.9f, 1.5f, -2.2f, 1.5f, -3.5f)
            arcTo(6f, 6f, 0f, false, false, 6f, 8f)
            curveToRelative(0f, 1f, 0.2f, 2.2f, 1.5f, 3.5f)
            curveToRelative(0.7f, 0.7f, 1.3f, 1.5f, 1.5f, 2.5f)
            moveTo(9f, 18f)
            horizontalLineTo(15f)
            moveTo(10f, 22f)
            horizontalLineTo(14f)
        }
    }

    val Camera: ImageVector by lazy {
        outlineIcon("camera") {
            moveTo(14.5f, 4f)
            horizontalLineTo(9.5f)
            lineTo(7.5f, 7f)
            horizontalLineTo(4f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            verticalLineTo(18f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            horizontalLineTo(20f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            verticalLineTo(9f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, -2f)
            horizontalLineTo(16.5f)
            close()
            moveTo(15f, 13f)
            arcTo(3f, 3f, 0f, true, true, 9f, 13f)
            arcTo(3f, 3f, 0f, true, true, 15f, 13f)
        }
    }

    val Image: ImageVector by lazy {
        outlineIcon("image") {
            moveTo(5f, 3f)
            horizontalLineTo(19f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineTo(19f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            close()
            moveTo(10.5f, 9f)
            arcTo(1.5f, 1.5f, 0f, true, true, 7.5f, 9f)
            arcTo(1.5f, 1.5f, 0f, true, true, 10.5f, 9f)
            moveTo(21f, 15f)
            lineToRelative(-3.086f, -3.086f)
            arcToRelative(2f, 2f, 0f, false, false, -2.828f, 0f)
            lineTo(6f, 21f)
        }
    }

    // Stacked photos icon matching ChatGPT sidebar "图像"
    val Images: ImageVector by lazy {
        outlineIcon("images") {
            moveTo(18f, 22f)
            horizontalLineTo(4f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(6f)
            moveTo(22f, 13f)
            lineToRelative(-1.296f, -1.296f)
            arcToRelative(2.41f, 2.41f, 0f, false, false, -3.408f, 0f)
            lineTo(11f, 18f)
            moveTo(13f, 8f)
            arcTo(1f, 1f, 0f, true, true, 11f, 8f)
            arcTo(1f, 1f, 0f, true, true, 13f, 8f)
            moveTo(8f, 2f)
            horizontalLineTo(20f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineTo(16f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(8f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(4f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            close()
        }
    }

    val ImagePlus: ImageVector by lazy {
        outlineIcon("image-plus") {
            moveTo(16f, 5f)
            horizontalLineTo(22f)
            moveTo(19f, 2f)
            verticalLineTo(8f)
            moveTo(21f, 11.5f)
            verticalLineTo(19f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineTo(12.5f)
            moveTo(21f, 15f)
            lineToRelative(-3.086f, -3.086f)
            arcToRelative(2f, 2f, 0f, false, false, -2.828f, 0f)
            lineTo(6f, 21f)
            moveTo(10.5f, 9f)
            arcTo(1.5f, 1.5f, 0f, true, true, 7.5f, 9f)
            arcTo(1.5f, 1.5f, 0f, true, true, 10.5f, 9f)
        }
    }

    val ImagePlay: ImageVector by lazy {
        outlineIcon("image-play") {
            moveTo(11f, 16f)
            lineToRelative(-5f, 5f)
            moveTo(15f, 21f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineTo(19f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineTo(11f)
            moveTo(10.5f, 9f)
            arcTo(1.5f, 1.5f, 0f, true, true, 7.5f, 9f)
            arcTo(1.5f, 1.5f, 0f, true, true, 10.5f, 9f)
            moveTo(15f, 15f)
            lineToRelative(6f, 3.5f)
            lineToRelative(-6f, 3.5f)
            close()
        }
    }

    val Paperclip: ImageVector by lazy {
        outlineIcon("paperclip") {
            moveTo(13.234f, 20.252f)
            lineTo(21f, 12.3f)
            arcToRelative(4.95f, 4.95f, 0f, false, false, -7f, -7f)
            lineTo(4.807f, 14.49f)
            arcToRelative(3.3f, 3.3f, 0f, false, false, 4.666f, 4.666f)
            lineToRelative(7.768f, -7.768f)
            arcToRelative(1.65f, 1.65f, 0f, false, false, -2.333f, -2.333f)
            lineTo(7.5f, 16.5f)
        }
    }

    val Telescope: ImageVector by lazy {
        outlineIcon("telescope") {
            moveTo(10.065f, 12.493f)
            lineToRelative(-6.18f, 1.318f)
            arcToRelative(0.934f, 0.934f, 0f, false, true, -1.108f, -0.702f)
            lineToRelative(-0.537f, -2.15f)
            arcToRelative(1.07f, 1.07f, 0f, false, true, 0.691f, -1.265f)
            lineToRelative(13.504f, -4.44f)
            moveTo(13.56f, 11.747f)
            lineToRelative(4.332f, -0.924f)
            moveTo(16f, 21f)
            lineToRelative(-3.105f, -6.21f)
            moveTo(16.485f, 5.94f)
            arcToRelative(2f, 2f, 0f, false, true, 1.455f, -2.425f)
            lineToRelative(1.09f, -0.272f)
            arcToRelative(1f, 1f, 0f, false, true, 1.212f, 0.727f)
            lineToRelative(1.515f, 6.06f)
            arcToRelative(1f, 1f, 0f, false, true, -0.727f, 1.213f)
            lineToRelative(-1.09f, 0.272f)
            arcToRelative(2f, 2f, 0f, false, true, -2.425f, -1.455f)
            close()
            moveTo(8f, 21f)
            lineToRelative(3.105f, -6.21f)
            moveTo(14f, 13f)
            arcTo(2f, 2f, 0f, true, true, 10f, 13f)
            arcTo(2f, 2f, 0f, true, true, 14f, 13f)
        }
    }

    val AppWindow: ImageVector by lazy {
        outlineIcon("app-window") {
            moveTo(4f, 4f)
            horizontalLineTo(20f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineTo(18f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(4f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(6f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            close()
            moveTo(10f, 4f)
            verticalLineTo(8f)
            moveTo(2f, 8f)
            horizontalLineTo(22f)
            moveTo(6f, 4f)
            verticalLineTo(8f)
        }
    }

    val FileText: ImageVector by lazy {
        outlineIcon("file-text") {
            moveTo(15f, 2f)
            horizontalLineTo(6f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            verticalLineTo(20f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            horizontalLineTo(18f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            verticalLineTo(7f)
            close()
            moveTo(14f, 2f)
            verticalLineTo(8f)
            horizontalLineTo(20f)
            moveTo(10f, 9f)
            horizontalLineTo(8f)
            moveTo(16f, 13f)
            horizontalLineTo(8f)
            moveTo(16f, 17f)
            horizontalLineTo(8f)
        }
    }

    val Ellipsis: ImageVector by lazy {
        outlineIcon("ellipsis") {
            moveTo(13f, 12f)
            arcTo(1f, 1f, 0f, true, true, 11f, 12f)
            arcTo(1f, 1f, 0f, true, true, 13f, 12f)
            moveTo(20f, 12f)
            arcTo(1f, 1f, 0f, true, true, 18f, 12f)
            arcTo(1f, 1f, 0f, true, true, 20f, 12f)
            moveTo(6f, 12f)
            arcTo(1f, 1f, 0f, true, true, 4f, 12f)
            arcTo(1f, 1f, 0f, true, true, 6f, 12f)
        }
    }

    val Share: ImageVector by lazy {
        outlineIcon("share") {
            moveTo(4f, 12f)
            verticalLineTo(20f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            horizontalLineTo(18f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            verticalLineTo(12f)
            moveTo(16f, 6f)
            lineToRelative(-4f, -4f)
            lineToRelative(-4f, 4f)
            moveTo(12f, 2f)
            verticalLineTo(15f)
        }
    }

    val Settings2: ImageVector by lazy {
        outlineIcon("settings-2") {
            moveTo(20f, 7f)
            horizontalLineTo(11f)
            moveTo(14f, 17f)
            horizontalLineTo(4f)
            moveTo(10f, 7f)
            arcTo(3f, 3f, 0f, true, true, 4f, 7f)
            arcTo(3f, 3f, 0f, true, true, 10f, 7f)
            moveTo(20f, 17f)
            arcTo(3f, 3f, 0f, true, true, 14f, 17f)
            arcTo(3f, 3f, 0f, true, true, 20f, 17f)
        }
    }

    val Folder: ImageVector by lazy {
        outlineIcon("folder") {
            moveTo(20f, 20f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            verticalLineTo(8f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, -2f)
            horizontalLineTo(12.07f)
            arcToRelative(2f, 2f, 0f, false, true, -1.69f, -0.9f)
            lineTo(9.6f, 3.9f)
            arcTo(2f, 2f, 0f, false, false, 7.93f, 3f)
            horizontalLineTo(4f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            verticalLineTo(18f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            close()
        }
    }

    // 3 squares + rotated diamond matching ChatGPT sidebar "查看更多"
    val Shapes: ImageVector by lazy {
        outlineIcon("shapes") {
            moveTo(4f, 3f)
            horizontalLineTo(9f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
            verticalLineTo(9f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, 1f)
            horizontalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, -1f)
            verticalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
            close()
            moveTo(4f, 14f)
            horizontalLineTo(9f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
            verticalLineTo(20f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, 1f)
            horizontalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, -1f)
            verticalLineTo(15f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
            close()
            moveTo(15f, 14f)
            horizontalLineTo(20f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
            verticalLineTo(20f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, 1f)
            horizontalLineTo(15f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, -1f)
            verticalLineTo(15f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
            close()
            moveTo(17.5f, 2.5f)
            lineTo(21.5f, 6.5f)
            lineTo(17.5f, 10.5f)
            lineTo(13.5f, 6.5f)
            close()
        }
    }

    val Pencil: ImageVector by lazy {
        outlineIcon("pencil") {
            moveTo(21.174f, 6.812f)
            arcToRelative(1f, 1f, 0f, false, false, -3.986f, -3.987f)
            lineTo(3.842f, 16.174f)
            arcToRelative(2f, 2f, 0f, false, false, -0.5f, 0.83f)
            lineToRelative(-1.321f, 4.352f)
            arcToRelative(0.5f, 0.5f, 0f, false, false, 0.623f, 0.622f)
            lineToRelative(4.353f, -1.32f)
            arcToRelative(2f, 2f, 0f, false, false, 0.83f, -0.497f)
            close()
            moveTo(15f, 5f)
            lineToRelative(4f, 4f)
        }
    }

    val Info: ImageVector by lazy {
        outlineIcon("info") {
            moveTo(22f, 12f)
            arcTo(10f, 10f, 0f, true, true, 2f, 12f)
            arcTo(10f, 10f, 0f, true, true, 22f, 12f)
            moveTo(12f, 16f)
            verticalLineTo(12f)
            moveTo(12f, 8f)
            horizontalLineTo(12.01f)
        }
    }

    val Bell: ImageVector by lazy {
        outlineIcon("bell") {
            moveTo(10.268f, 21f)
            arcToRelative(2f, 2f, 0f, false, false, 3.464f, 0f)
            moveTo(3.262f, 15.326f)
            arcTo(1f, 1f, 0f, false, false, 4f, 17f)
            horizontalLineTo(20f)
            arcToRelative(1f, 1f, 0f, false, false, 0.74f, -1.673f)
            curveTo(19.41f, 13.956f, 18f, 12.499f, 18f, 8f)
            arcTo(6f, 6f, 0f, false, false, 6f, 8f)
            curveToRelative(0f, 4.499f, -1.411f, 5.956f, -2.738f, 7.326f)
        }
    }

    val Sparkle: ImageVector by lazy {
        outlineIcon("sparkle") {
            moveTo(12f, 3f)
            quadToRelative(0.4f, 8.6f, 9f, 9f)
            quadToRelative(-8.6f, 0.4f, -9f, 9f)
            quadToRelative(-0.4f, -8.6f, -9f, -9f)
            quadToRelative(8.6f, -0.4f, 9f, -9f)
            close()
        }
    }

    val Check: ImageVector by lazy {
        outlineIcon("check", strokeWidth = 2.2f) {
            moveTo(20f, 6f)
            lineTo(9f, 17f)
            lineToRelative(-5f, -5f)
        }
    }

    val Eye: ImageVector by lazy {
        outlineIcon("eye") {
            moveTo(2.062f, 12.348f)
            arcToRelative(1f, 1f, 0f, false, true, 0f, -0.696f)
            arcToRelative(10.75f, 10.75f, 0f, false, true, 19.876f, 0f)
            arcToRelative(1f, 1f, 0f, false, true, 0f, 0.696f)
            arcToRelative(10.75f, 10.75f, 0f, false, true, -19.876f, 0f)
            moveTo(15f, 12f)
            arcTo(3f, 3f, 0f, true, true, 9f, 12f)
            arcTo(3f, 3f, 0f, true, true, 15f, 12f)
        }
    }

    val Download: ImageVector by lazy {
        outlineIcon("download") {
            moveTo(21f, 15f)
            verticalLineTo(19f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(15f)
            moveTo(7f, 10f)
            lineToRelative(5f, 5f)
            lineToRelative(5f, -5f)
            moveTo(12f, 15f)
            verticalLineTo(3f)
        }
    }

    val FileDiff: ImageVector by lazy {
        outlineIcon("file-diff") {
            moveTo(15f, 2f)
            horizontalLineTo(6f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            verticalLineTo(20f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            horizontalLineTo(18f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            verticalLineTo(7f)
            close()
            moveTo(9f, 10f)
            horizontalLineTo(15f)
            moveTo(12f, 7f)
            verticalLineTo(13f)
            moveTo(9f, 17f)
            horizontalLineTo(15f)
        }
    }

    val User: ImageVector by lazy {
        outlineIcon("user") {
            moveTo(19f, 21f)
            verticalLineTo(19f)
            arcToRelative(4f, 4f, 0f, false, false, -4f, -4f)
            horizontalLineTo(9f)
            arcToRelative(4f, 4f, 0f, false, false, -4f, 4f)
            verticalLineTo(21f)
            moveTo(16f, 7f)
            arcTo(4f, 4f, 0f, true, true, 8f, 7f)
            arcTo(4f, 4f, 0f, true, true, 16f, 7f)
        }
    }

    val MessageCircle: ImageVector by lazy {
        outlineIcon("message-circle") {
            moveTo(7.9f, 20f)
            arcTo(9f, 9f, 0f, true, false, 4f, 16.1f)
            lineTo(2f, 22f)
            close()
        }
    }

    val Code: ImageVector by lazy {
        outlineIcon("code") {
            moveTo(16f, 18f)
            lineToRelative(6f, -6f)
            lineToRelative(-6f, -6f)
            moveTo(8f, 6f)
            lineToRelative(-6f, 6f)
            lineToRelative(6f, 6f)
        }
    }

    private var _search: ImageVector? = null
    private var _settings: ImageVector? = null
    private var _squarePen: ImageVector? = null
    private var _x: ImageVector? = null
    private var _copy: ImageVector? = null
    private var _cursor: ImageVector? = null
    private var _mousePointer2: ImageVector? = null
    private var _mousePointer2WhiteFill: ImageVector? = null
    private var _rotateCcw: ImageVector? = null
    private var _trash2: ImageVector? = null
    private var _chartNoAxesColumn: ImageVector? = null
    private var _zap: ImageVector? = null
    private var _brain: ImageVector? = null
}
