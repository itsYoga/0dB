package com.zerodb.audio.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Bespoke 0dB Studio Industrial Icon System (24x24 optical grid).
 *
 * Designed specifically for audiophile hardware & DSP workflows — inspired by
 * Dieter Rams / Braun, Teenage Engineering, Apple SF Symbols, and FabFilter:
 * - Layered duotone opacity surfaces (0.14–0.22 alpha) preserved cleanly through
 *   Compose's single-color tinting across Daylight, Paper, Mono, and Dark themes.
 * - True negative-space cutouts via `PathFillType.EvenOdd` for active tab states.
 * - Zero generic clichés (no 5-bar waveform, no 1998 USB trident, no sun-asterisk gear,
 *   no duplicate eighth-notes, no jagged lightning bolt).
 */
object ZeroDbIcons {

    private fun studioIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()
    }

    // -------------------------------------------------------------------------
    // 1. Tab Bar Icons (Paired Outline + Active Filled/Duotone States)
    // -------------------------------------------------------------------------

    /**
     * Sound Tab (Inactive): Precision Anodized Audio DAC / Gain Console.
     * Rounded-square machined chassis + centered circular rotary attenuator knob
     * with angled unity pointer + pinpoint corner status LED (Teenage Engineering / Braun).
     */
    val SoundDial: ImageVector by lazy {
        studioIcon("SoundDial") {
            // Subtle duotone machined chassis surface
            path(fill = SolidColor(Color.White), fillAlpha = 0.12f) {
                moveTo(7.4f, 3.6f)
                horizontalLineTo(16.6f)
                curveTo(18.7f, 3.6f, 20.4f, 5.3f, 20.4f, 7.4f)
                verticalLineTo(16.6f)
                curveTo(20.4f, 18.7f, 18.7f, 20.4f, 16.6f, 20.4f)
                horizontalLineTo(7.4f)
                curveTo(5.3f, 20.4f, 3.6f, 18.7f, 3.6f, 16.6f)
                verticalLineTo(7.4f)
                curveTo(3.6f, 5.3f, 5.3f, 3.6f, 7.4f, 3.6f)
                close()
            }
            // Precision chassis frame + centered rotary knob + angled 1:30 gain pointer
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Machined rounded-square hardware faceplate
                moveTo(7.4f, 3.6f)
                horizontalLineTo(16.6f)
                curveTo(18.7f, 3.6f, 20.4f, 5.3f, 20.4f, 7.4f)
                verticalLineTo(16.6f)
                curveTo(20.4f, 18.7f, 18.7f, 20.4f, 16.6f, 20.4f)
                horizontalLineTo(7.4f)
                curveTo(5.3f, 20.4f, 3.6f, 18.7f, 3.6f, 16.6f)
                verticalLineTo(7.4f)
                curveTo(3.6f, 5.3f, 5.3f, 3.6f, 7.4f, 3.6f)
                close()
                // Centered precision rotary attenuator knob (r = 4.3 at 12, 12.6)
                moveTo(12f, 8.3f)
                arcTo(4.3f, 4.3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 8.3f)
                // Precision angled gain pointer needle (pointing to 1:30)
                moveTo(12f, 12.6f)
                lineTo(14.7f, 9.9f)
            }
            // Top-left micro status LED dot
            path(fill = SolidColor(Color.White)) {
                moveTo(7.2f, 6.2f)
                arcTo(1.0f, 1.0f, 0f, isMoreThanHalf = true, isPositiveArc = true, 7.19f, 6.2f)
                close()
            }
        }
    }

    /**
     * Sound Tab (Active): Solid machined DAC Console with negative-space rotary knob recess
     * and crisp solid inner dial with angled pointer (EvenOdd).
     */
    val SoundDialFilled: ImageVector by lazy {
        studioIcon("SoundDialFilled") {
            // Solid rounded-square anodized chassis with negative-space rotary ring & LED cutout
            path(
                fill = SolidColor(Color.White),
                pathFillType = PathFillType.EvenOdd,
            ) {
                // Outer solid chassis
                moveTo(7.4f, 3.4f)
                horizontalLineTo(16.6f)
                curveTo(18.8f, 3.4f, 20.6f, 5.2f, 20.6f, 7.4f)
                verticalLineTo(16.6f)
                curveTo(20.6f, 18.8f, 18.8f, 20.6f, 16.6f, 20.6f)
                horizontalLineTo(7.4f)
                curveTo(5.2f, 20.6f, 3.4f, 18.8f, 3.4f, 16.6f)
                verticalLineTo(7.4f)
                curveTo(3.4f, 5.2f, 5.2f, 3.4f, 7.4f, 3.4f)
                close()
                // Negative-space outer bevel ring of rotary knob (r = 4.9 at 12, 12.6)
                moveTo(12f, 7.7f)
                arcTo(4.9f, 4.9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 7.7f)
                close()
                // Solid inner knob disc restored via EvenOdd (r = 3.1 at 12, 12.6)
                moveTo(12f, 9.5f)
                arcTo(3.1f, 3.1f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 9.5f)
                close()
                // Negative-space top-left LED pinpoint dot
                moveTo(7.2f, 6.0f)
                arcTo(1.1f, 1.1f, 0f, isMoreThanHalf = true, isPositiveArc = true, 7.19f, 6.0f)
                close()
            }
            // Crisp diagonal unity-gain notch accent bridging the bezel at 1:30
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(13.8f, 10.8f)
                lineTo(15.4f, 9.2f)
            }
        }
    }

    /**
     * Equalizer Tab (Inactive): Parametric Bell Curve with two hollow control nodes
     * and clean vector line-breaks at node borders (inspired by FabFilter Pro-Q).
     */
    val PeqCurve: ImageVector by lazy {
        studioIcon("PeqCurve") {
            // Subtle 0 dB horizontal reference axis
            path(
                stroke = SolidColor(Color.White),
                strokeAlpha = 0.35f,
                strokeLineWidth = 1.25f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(2.5f, 13.0f)
                horizontalLineTo(21.5f)
            }
            // Parametric curve segments with clean breaks at nodes (8.2, 7.2) and (15.8, 17.2)
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Left rise into Peak node
                moveTo(2.5f, 13.0f)
                curveTo(4.2f, 13.0f, 5.0f, 8.2f, 6.3f, 7.4f)
                // Peak node down into Notch node
                moveTo(10.1f, 7.5f)
                curveTo(11.9f, 8.6f, 12.2f, 16.0f, 13.9f, 17.0f)
                // Notch node recovery to 0 dB
                moveTo(17.7f, 16.9f)
                curveTo(19.0f, 16.0f, 19.8f, 13.0f, 21.5f, 13.0f)
            }
            // Two hollow precision control nodes
            path(
                fill = SolidColor(Color.White),
                fillAlpha = 0.14f,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.75f,
            ) {
                moveTo(8.2f, 5.1f)
                arcTo(2.1f, 2.1f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8.19f, 5.1f)
                close()
                moveTo(15.8f, 15.1f)
                arcTo(2.1f, 2.1f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.79f, 15.1f)
                close()
            }
        }
    }

    /**
     * Equalizer Tab (Active): Duotone-shaded EQ response curve + solid active control nodes.
     */
    val PeqCurveFilled: ImageVector by lazy {
        studioIcon("PeqCurveFilled") {
            // Subtle shaded frequency-response envelope relative to 0 dB axis
            path(fill = SolidColor(Color.White), fillAlpha = 0.22f) {
                moveTo(2.5f, 13.0f)
                curveTo(4.8f, 13.0f, 5.5f, 7.2f, 8.2f, 7.2f)
                curveTo(11.4f, 7.2f, 12.4f, 17.2f, 15.8f, 17.2f)
                curveTo(18.5f, 17.2f, 19.5f, 13.0f, 21.5f, 13.0f)
                close()
            }
            // Reference 0 dB hairline
            path(
                stroke = SolidColor(Color.White),
                strokeAlpha = 0.35f,
                strokeLineWidth = 1.25f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(2.5f, 13.0f)
                horizontalLineTo(21.5f)
            }
            // Bold parametric curve
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2.5f, 13.0f)
                curveTo(4.8f, 13.0f, 5.5f, 7.2f, 8.2f, 7.2f)
                curveTo(11.4f, 7.2f, 12.4f, 17.2f, 15.8f, 17.2f)
                curveTo(18.5f, 17.2f, 19.5f, 13.0f, 21.5f, 13.0f)
            }
            // Solid control nodes
            path(fill = SolidColor(Color.White)) {
                moveTo(8.2f, 4.7f)
                arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8.19f, 4.7f)
                close()
                moveTo(15.8f, 14.7f)
                arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.79f, 14.7f)
                close()
            }
        }
    }

    /**
     * Profiles Tab (Inactive): Architectural Reference Studio Headphones
     * with sculpted anodized capsule earcups and tapered headband bridge.
     */
    val ProfilesHeadphone: ImageVector by lazy {
        studioIcon("ProfilesHeadphone") {
            // Subtle duotone fill inside sculpted earcups
            path(fill = SolidColor(Color.White), fillAlpha = 0.14f) {
                // Left earcup capsule
                moveTo(5.6f, 12.0f)
                curveTo(6.9f, 12.0f, 7.8f, 12.9f, 7.8f, 14.2f)
                verticalLineTo(17.8f)
                curveTo(7.8f, 19.1f, 6.9f, 20.0f, 5.6f, 20.0f)
                curveTo(4.2f, 20.0f, 3.2f, 19.0f, 3.2f, 17.6f)
                verticalLineTo(14.4f)
                curveTo(3.2f, 13.0f, 4.2f, 12.0f, 5.6f, 12.0f)
                close()
                // Right earcup capsule
                moveTo(18.4f, 12.0f)
                curveTo(19.8f, 12.0f, 20.8f, 13.0f, 20.8f, 14.4f)
                verticalLineTo(17.6f)
                curveTo(20.8f, 19.0f, 19.8f, 20.0f, 18.4f, 20.0f)
                curveTo(17.1f, 20.0f, 16.2f, 19.1f, 16.2f, 17.8f)
                verticalLineTo(14.2f)
                curveTo(16.2f, 12.9f, 17.1f, 12.0f, 18.4f, 12.0f)
                close()
            }
            // Precision headband arch + sculpted earcup outlines
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Smooth headband arch
                moveTo(3.8f, 14.0f)
                verticalLineTo(11.6f)
                arcTo(8.2f, 8.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.2f, 11.6f)
                verticalLineTo(14.0f)
                // Left earcup capsule
                moveTo(5.6f, 12.0f)
                curveTo(6.9f, 12.0f, 7.8f, 12.9f, 7.8f, 14.2f)
                verticalLineTo(17.8f)
                curveTo(7.8f, 19.1f, 6.9f, 20.0f, 5.6f, 20.0f)
                curveTo(4.2f, 20.0f, 3.2f, 19.0f, 3.2f, 17.6f)
                verticalLineTo(14.4f)
                curveTo(3.2f, 13.0f, 4.2f, 12.0f, 5.6f, 12.0f)
                close()
                // Right earcup capsule
                moveTo(18.4f, 12.0f)
                curveTo(19.8f, 12.0f, 20.8f, 13.0f, 20.8f, 14.4f)
                verticalLineTo(17.6f)
                curveTo(20.8f, 19.0f, 19.8f, 20.0f, 18.4f, 20.0f)
                curveTo(17.1f, 20.0f, 16.2f, 19.1f, 16.2f, 17.8f)
                verticalLineTo(14.2f)
                curveTo(16.2f, 12.9f, 17.1f, 12.0f, 18.4f, 12.0f)
                close()
            }
        }
    }

    /**
     * Profiles Tab (Active): Solid sculpted earcups with micro acoustic vent cutouts.
     */
    val ProfilesHeadphoneFilled: ImageVector by lazy {
        studioIcon("ProfilesHeadphoneFilled") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(3.8f, 14.2f)
                verticalLineTo(11.6f)
                arcTo(8.2f, 8.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.2f, 11.6f)
                verticalLineTo(14.2f)
            }
            path(
                fill = SolidColor(Color.White),
                pathFillType = PathFillType.EvenOdd,
            ) {
                // Left solid earcup
                moveTo(5.7f, 11.6f)
                curveTo(7.2f, 11.6f, 8.2f, 12.7f, 8.2f, 14.1f)
                verticalLineTo(17.9f)
                curveTo(8.2f, 19.3f, 7.2f, 20.4f, 5.7f, 20.4f)
                curveTo(4.0f, 20.4f, 2.8f, 19.2f, 2.8f, 17.6f)
                verticalLineTo(14.4f)
                curveTo(2.8f, 12.8f, 4.0f, 11.6f, 5.7f, 11.6f)
                close()
                // Micro acoustic slit inside left cup
                moveTo(5.1f, 14.5f)
                horizontalLineTo(6.1f)
                verticalLineTo(17.5f)
                horizontalLineTo(5.1f)
                close()
                // Right solid earcup
                moveTo(18.3f, 11.6f)
                curveTo(20.0f, 11.6f, 21.2f, 12.8f, 21.2f, 14.4f)
                verticalLineTo(17.6f)
                curveTo(21.2f, 19.2f, 20.0f, 20.4f, 18.3f, 20.4f)
                curveTo(16.8f, 20.4f, 15.8f, 19.3f, 15.8f, 17.9f)
                verticalLineTo(14.1f)
                curveTo(15.8f, 12.7f, 16.8f, 11.6f, 18.3f, 11.6f)
                close()
                // Micro acoustic slit inside right cup
                moveTo(17.9f, 14.5f)
                horizontalLineTo(18.9f)
                verticalLineTo(17.5f)
                horizontalLineTo(17.9f)
                close()
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. Bespoke Audiophile Hardware & Feature Icons
    // -------------------------------------------------------------------------

    /**
     * Header Settings: Exact 6-lobe chamfered mechanical encoder nut / studio gear + shaft bore.
     * Replaces the sun-like circle+spokes icon with an unmistakable precision hardware control.
     */
    val StudioGear: ImageVector by lazy {
        // Exact precomputed polar points around (12, 12):
        // Lobes at -90°, -30°, 30°, 90°, 150°, 210° (6-fold symmetry)
        // Outer corners: R = 9.1 at θ ± 10.5°; inner roots: R = 6.9 at θ ± 20°
        val lobes = intArrayOf(-90, -30, 30, 90, 150, 210)
        fun px(r: Double, deg: Double) = (12.0 + r * kotlin.math.cos(Math.toRadians(deg))).toFloat()
        fun py(r: Double, deg: Double) = (12.0 + r * kotlin.math.sin(Math.toRadians(deg))).toFloat()

        studioIcon("StudioGear") {
            path(
                fill = SolidColor(Color.White),
                fillAlpha = 0.14f,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathFillType = PathFillType.EvenOdd,
            ) {
                lobes.forEachIndexed { i, deg ->
                    val d = deg.toDouble()
                    val x0 = px(6.9, d - 20.0); val y0 = py(6.9, d - 20.0)
                    val x1 = px(9.1, d - 10.5); val y1 = py(9.1, d - 10.5)
                    val x2 = px(9.1, d + 10.5); val y2 = py(9.1, d + 10.5)
                    val x3 = px(6.9, d + 20.0); val y3 = py(6.9, d + 20.0)
                    if (i == 0) moveTo(x0, y0) else lineTo(x0, y0)
                    lineTo(x1, y1)
                    lineTo(x2, y2)
                    lineTo(x3, y3)
                }
                close()
                // Precision center bore hole (radius 3.0)
                moveTo(12f, 9.0f)
                arcTo(3.0f, 3.0f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 9.0f)
                close()
            }
        }
    }

    /**
     * USB-C DAC Hardware: Precision 3.5 mm TRS Studio Audio Jack & Anodized DAC Barrel.
     * Replaces the dated 1998 USB-A trident with an authentic Hi-Fi audio connector.
     */
    val UsbDac: ImageVector by lazy {
        studioIcon("UsbDac") {
            // Subtle duotone fill on the machined DAC barrel housing
            path(fill = SolidColor(Color.White), fillAlpha = 0.18f) {
                moveTo(9.8f, 9.2f)
                horizontalLineTo(14.2f)
                curveTo(15.2f, 9.2f, 16.0f, 10.0f, 16.0f, 11.0f)
                verticalLineTo(15.8f)
                curveTo(16.0f, 16.8f, 15.2f, 17.6f, 14.2f, 17.6f)
                horizontalLineTo(9.8f)
                curveTo(8.8f, 17.6f, 8.0f, 16.8f, 8.0f, 15.8f)
                verticalLineTo(11.0f)
                curveTo(8.0f, 10.0f, 8.8f, 9.2f, 9.8f, 9.2f)
                close()
            }
            // Precision 3.5 mm TRS stepped tip, insulating rings, barrel & cable lead
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // 3.5 mm TRS plug shaft & tapered bullet tip
                moveTo(10.6f, 9.2f)
                verticalLineTo(4.0f)
                lineTo(12.0f, 2.3f)
                lineTo(13.4f, 4.0f)
                verticalLineTo(9.2f)
                // Two crisp TRS ring grooves (Tip / Ring / Sleeve)
                moveTo(10.6f, 5.5f); horizontalLineTo(13.4f)
                moveTo(10.6f, 7.3f); horizontalLineTo(13.4f)
                // Anodized DAC cylindrical barrel
                moveTo(9.8f, 9.2f)
                horizontalLineTo(14.2f)
                curveTo(15.2f, 9.2f, 16.0f, 10.0f, 16.0f, 11.0f)
                verticalLineTo(15.8f)
                curveTo(16.0f, 16.8f, 15.2f, 17.6f, 14.2f, 17.6f)
                horizontalLineTo(9.8f)
                curveTo(8.8f, 17.6f, 8.0f, 16.8f, 8.0f, 15.8f)
                verticalLineTo(11.0f)
                curveTo(8.0f, 10.0f, 8.8f, 9.2f, 9.8f, 9.2f)
                close()
                // Strain-relief collar + braided audio lead
                moveTo(10.3f, 17.6f); lineTo(10.8f, 19.6f); horizontalLineTo(13.2f); lineTo(13.7f, 17.6f)
                moveTo(12.0f, 19.6f); verticalLineTo(21.8f)
            }
            // Centered precision status LED dot on DAC housing
            path(fill = SolidColor(Color.White)) {
                moveTo(12.0f, 12.3f)
                arcTo(1.1f, 1.1f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 12.3f)
                close()
            }
        }
    }

    /**
     * Now Playing Card: Minimalist Lossless Master Disc with Concentric Acoustic Grooves.
     * Distinct from Profiles tab so Now Playing has its own signature playback emblem.
     */
    val NowPlayingDisc: ImageVector by lazy {
        studioIcon("NowPlayingDisc") {
            // Subtle duotone outer disc face (EvenOdd leaving center spindle clear)
            path(
                fill = SolidColor(Color.White),
                fillAlpha = 0.14f,
                pathFillType = PathFillType.EvenOdd,
            ) {
                moveTo(12f, 3.0f)
                arcTo(9.0f, 9.0f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 3.0f)
                close()
                moveTo(12f, 9.0f)
                arcTo(3.0f, 3.0f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 9.0f)
                close()
            }
            // Crisp disc perimeter + center label ring
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 3.0f)
                arcTo(9.0f, 9.0f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 3.0f)
                moveTo(12f, 9.0f)
                arcTo(3.0f, 3.0f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 9.0f)
            }
            // Two delicate specular groove reflection arcs
            path(
                stroke = SolidColor(Color.White),
                strokeAlpha = 0.72f,
                strokeLineWidth = 1.35f,
                strokeLineCap = StrokeCap.Round,
            ) {
                // Top-right groove arc (r = 5.9, -65° to -15°)
                moveTo(14.5f, 6.65f)
                arcTo(5.9f, 5.9f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.7f, 10.47f)
                // Bottom-left groove arc (r = 5.9, 115° to 165°)
                moveTo(9.5f, 17.35f)
                arcTo(5.9f, 5.9f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.3f, 13.53f)
            }
            // Center spindle pinpoint
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 11.1f)
                arcTo(0.9f, 0.9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 11.1f)
                close()
            }
        }
    }

    /**
     * Custom In-Ear Monitor (IEM) Shell + Over-Ear Memory Wire.
     * Optically scaled to fill the 24x24 studio badge cleanly with balanced presence.
     */
    val IemMonitor: ImageVector by lazy {
        studioIcon("IemMonitor") {
            // Subtle duotone fill on custom ergonomic IEM faceplate shell
            path(fill = SolidColor(Color.White), fillAlpha = 0.18f) {
                moveTo(6.8f, 10.6f)
                curveTo(9.6f, 8.0f, 14.4f, 8.9f, 15.9f, 12.4f)
                curveTo(16.9f, 14.9f, 15.5f, 18.6f, 12.4f, 19.6f)
                curveTo(9.2f, 20.6f, 5.3f, 18.9f, 4.8f, 15.6f)
                curveTo(4.4f, 13.5f, 5.3f, 11.9f, 6.8f, 10.6f)
                close()
            }
            // Ergonomic IEM faceplate + angled acoustic nozzle + graceful memory-wire earhook
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.8f, 10.6f)
                curveTo(9.6f, 8.0f, 14.4f, 8.9f, 15.9f, 12.4f)
                curveTo(16.9f, 14.9f, 15.5f, 18.6f, 12.4f, 19.6f)
                curveTo(9.2f, 20.6f, 5.3f, 18.9f, 4.8f, 15.6f)
                curveTo(4.4f, 13.5f, 5.3f, 11.9f, 6.8f, 10.6f)
                close()
                // Angled acoustic sound-bore nozzle + silicone tip flare
                moveTo(15.3f, 16.8f)
                lineTo(18.6f, 18.9f)
                moveTo(17.7f, 20.4f)
                lineTo(19.9f, 17.5f)
                // Graceful over-ear memory wire curving over ear
                moveTo(9.2f, 9.2f)
                curveTo(9.0f, 4.2f, 13.2f, 1.8f, 17.4f, 3.8f)
                curveTo(20.1f, 5.1f, 21.0f, 8.4f, 20.3f, 12.0f)
            }
            // Delicate multi-driver faceplate vent dot
            path(fill = SolidColor(Color.White)) {
                moveTo(10.0f, 13.2f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9.99f, 13.2f)
                close()
            }
        }
    }

    /**
     * Wireless Over-Ear Headphones (AirPods Max / Bluetooth Output):
     * Sculpted headphone cup + crisp dual acoustic RF arcs.
     */
    val WirelessAudio: ImageVector by lazy {
        studioIcon("WirelessAudio") {
            // Subtle duotone wireless earcup fill
            path(fill = SolidColor(Color.White), fillAlpha = 0.16f) {
                moveTo(5.6f, 13.0f)
                curveTo(6.8f, 13.0f, 7.6f, 13.8f, 7.6f, 15.0f)
                verticalLineTo(18.0f)
                curveTo(7.6f, 19.2f, 6.8f, 20.0f, 5.6f, 20.0f)
                curveTo(4.3f, 20.0f, 3.4f, 19.1f, 3.4f, 17.8f)
                verticalLineTo(15.2f)
                curveTo(3.4f, 13.9f, 4.3f, 13.0f, 5.6f, 13.0f)
                close()
                moveTo(16.4f, 13.0f)
                curveTo(17.7f, 13.0f, 18.6f, 13.9f, 18.6f, 15.2f)
                verticalLineTo(17.8f)
                curveTo(18.6f, 19.1f, 17.7f, 20.0f, 16.4f, 20.0f)
                curveTo(15.2f, 20.0f, 14.4f, 19.2f, 14.4f, 18.0f)
                verticalLineTo(15.0f)
                curveTo(14.4f, 13.8f, 15.2f, 13.0f, 16.4f, 13.0f)
                close()
            }
            // Sculpted wireless headband + earcups + crisp top-right RF signal arcs
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.9f, 14.8f)
                verticalLineTo(12.6f)
                arcTo(7.1f, 7.1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.1f, 12.6f)
                verticalLineTo(14.8f)
                // Left cup
                moveTo(5.6f, 13.0f)
                curveTo(6.8f, 13.0f, 7.6f, 13.8f, 7.6f, 15.0f)
                verticalLineTo(18.0f)
                curveTo(7.6f, 19.2f, 6.8f, 20.0f, 5.6f, 20.0f)
                curveTo(4.3f, 20.0f, 3.4f, 19.1f, 3.4f, 17.8f)
                verticalLineTo(15.2f)
                curveTo(3.4f, 13.9f, 4.3f, 13.0f, 5.6f, 13.0f)
                close()
                // Right cup
                moveTo(16.4f, 13.0f)
                curveTo(17.7f, 13.0f, 18.6f, 13.9f, 18.6f, 15.2f)
                verticalLineTo(17.8f)
                curveTo(18.6f, 19.1f, 17.7f, 20.0f, 16.4f, 20.0f)
                curveTo(15.2f, 20.0f, 14.4f, 19.2f, 14.4f, 18.0f)
                verticalLineTo(15.0f)
                curveTo(14.4f, 13.8f, 15.2f, 13.0f, 16.4f, 13.0f)
                close()
                // Dual wireless signal arcs at top-right
                moveTo(16.8f, 5.6f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.2f, 8.0f)
                moveTo(17.5f, 3.0f)
                arcTo(5.6f, 5.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.6f, 7.2f)
            }
        }
    }

    /**
     * Hardware Gain Unlock CTA: Minimalist Precision Open Padlock with Unity Aperture.
     * Replaces the generic lightning bolt with an unmistakable hardware-unlock silhouette.
     */
    val GainUnlock: ImageVector by lazy {
        studioIcon("GainUnlock") {
            // Subtle duotone lock body
            path(fill = SolidColor(Color.White), fillAlpha = 0.20f) {
                moveTo(7.4f, 10.8f)
                horizontalLineTo(16.6f)
                curveTo(17.9f, 10.8f, 19.0f, 11.9f, 19.0f, 13.2f)
                verticalLineTo(18.0f)
                curveTo(19.0f, 19.3f, 17.9f, 20.4f, 16.6f, 20.4f)
                horizontalLineTo(7.4f)
                curveTo(6.1f, 20.4f, 5.0f, 19.3f, 5.0f, 18.0f)
                verticalLineTo(13.2f)
                curveTo(5.0f, 11.9f, 6.1f, 10.8f, 7.4f, 10.8f)
                close()
            }
            // Machined lock housing + clean open shackle
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7.4f, 10.8f)
                horizontalLineTo(16.6f)
                curveTo(17.9f, 10.8f, 19.0f, 11.9f, 19.0f, 13.2f)
                verticalLineTo(18.0f)
                curveTo(19.0f, 19.3f, 17.9f, 20.4f, 16.6f, 20.4f)
                horizontalLineTo(7.4f)
                curveTo(6.1f, 20.4f, 5.0f, 19.3f, 5.0f, 18.0f)
                verticalLineTo(13.2f)
                curveTo(5.0f, 11.9f, 6.1f, 10.8f, 7.4f, 10.8f)
                close()
                // Open shackle rising cleanly from left post and halting open on the right
                moveTo(8.2f, 10.8f)
                verticalLineTo(7.2f)
                arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.6f, 6.0f)
            }
            // Clean precision center keyhole aperture
            path(fill = SolidColor(Color.White)) {
                moveTo(12.0f, 14.3f)
                arcTo(1.3f, 1.3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 14.3f)
                close()
            }
        }
    }

    /**
     * Ear-Canal Resonance Scan: Logarithmic Acoustic Chirp Sine-Sweep.
     * Wide low-frequency wave on left smoothly accelerating into tight high-frequency
     * treble sweep on right, framed by delicate studio measurement brackets.
     */
    val ResonanceScan: ImageVector by lazy {
        studioIcon("ResonanceScan") {
            // Subtle calibration reference baseline
            path(
                stroke = SolidColor(Color.White),
                strokeAlpha = 0.28f,
                strokeLineWidth = 1.15f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(2.5f, 12.0f)
                horizontalLineTo(21.5f)
            }
            // Continuous logarithmic swept sine wave (low -> mid -> high frequency)
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2.6f, 12.0f)
                // Wide slow cycle (2 kHz)
                curveTo(4.2f, 5.2f, 6.4f, 5.2f, 8.0f, 12.0f)
                curveTo(9.4f, 18.0f, 11.0f, 18.0f, 12.4f, 12.0f)
                // Medium cycle (6 kHz)
                curveTo(13.4f, 6.8f, 14.6f, 6.8f, 15.6f, 12.0f)
                curveTo(16.4f, 16.8f, 17.4f, 16.8f, 18.2f, 12.0f)
                // Tight high-frequency treble sweep (12 kHz)
                curveTo(18.8f, 8.0f, 19.6f, 8.0f, 20.1f, 12.0f)
                curveTo(20.5f, 15.0f, 21.1f, 15.0f, 21.5f, 12.0f)
            }
        }
    }

    // -------------------------------------------------------------------------
    // 3. Optically Rounded Media Transport & Utility Icons
    // -------------------------------------------------------------------------

    /** Optically centered Apple-style Play glyph with smooth rounded vertices. */
    val Play: ImageVector by lazy {
        studioIcon("Play") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7.8f, 6.1f)
                curveTo(7.8f, 4.95f, 9.05f, 4.25f, 10.02f, 4.84f)
                lineTo(18.92f, 10.74f)
                curveTo(19.82f, 11.32f, 19.82f, 12.68f, 18.92f, 13.26f)
                lineTo(10.02f, 19.16f)
                curveTo(9.05f, 19.75f, 7.8f, 19.05f, 7.8f, 17.9f)
                close()
            }
        }
    }

    /** Sleek rounded dual-pill Pause glyph. */
    val Pause: ImageVector by lazy {
        studioIcon("Pause") {
            path(fill = SolidColor(Color.White)) {
                // Left rounded bar
                moveTo(7.6f, 5.0f)
                horizontalLineTo(8.8f)
                curveTo(9.57f, 5.0f, 10.2f, 5.63f, 10.2f, 6.4f)
                verticalLineTo(17.6f)
                curveTo(10.2f, 18.37f, 9.57f, 19.0f, 8.8f, 19.0f)
                horizontalLineTo(7.6f)
                curveTo(6.83f, 19.0f, 6.2f, 18.37f, 6.2f, 17.6f)
                verticalLineTo(6.4f)
                curveTo(6.2f, 5.63f, 6.83f, 5.0f, 7.6f, 5.0f)
                close()
                // Right rounded bar
                moveTo(15.2f, 5.0f)
                horizontalLineTo(16.4f)
                curveTo(17.17f, 5.0f, 17.8f, 5.63f, 17.8f, 6.4f)
                verticalLineTo(17.6f)
                curveTo(17.8f, 18.37f, 17.17f, 19.0f, 16.4f, 19.0f)
                horizontalLineTo(15.2f)
                curveTo(14.43f, 19.0f, 13.8f, 18.37f, 13.8f, 17.6f)
                verticalLineTo(6.4f)
                curveTo(13.8f, 5.63f, 14.43f, 5.0f, 15.2f, 5.0f)
                close()
            }
        }
    }

    /** Optically rounded Skip Next glyph. */
    val SkipNext: ImageVector by lazy {
        studioIcon("SkipNext") {
            path(fill = SolidColor(Color.White)) {
                moveTo(5.6f, 6.8f)
                curveTo(5.6f, 5.9f, 6.6f, 5.35f, 7.36f, 5.84f)
                lineTo(14.6f, 10.95f)
                curveTo(15.28f, 11.43f, 15.28f, 12.57f, 14.6f, 13.05f)
                lineTo(7.36f, 18.16f)
                curveTo(6.6f, 18.65f, 5.6f, 18.1f, 5.6f, 17.2f)
                close()
                // Rounded end-stop bar
                moveTo(17.2f, 5.8f)
                horizontalLineTo(17.6f)
                curveTo(18.26f, 5.8f, 18.8f, 6.34f, 18.8f, 7.0f)
                verticalLineTo(17.0f)
                curveTo(18.8f, 17.66f, 18.26f, 18.2f, 17.6f, 18.2f)
                horizontalLineTo(17.2f)
                curveTo(16.54f, 18.2f, 16.0f, 17.66f, 16.0f, 17.0f)
                verticalLineTo(7.0f)
                curveTo(16.0f, 6.34f, 16.54f, 5.8f, 17.2f, 5.8f)
                close()
            }
        }
    }

    /** Optically rounded Skip Previous glyph. */
    val SkipPrevious: ImageVector by lazy {
        studioIcon("SkipPrevious") {
            path(fill = SolidColor(Color.White)) {
                moveTo(18.4f, 6.8f)
                curveTo(18.4f, 5.9f, 17.4f, 5.35f, 16.64f, 5.84f)
                lineTo(9.4f, 10.95f)
                curveTo(8.72f, 11.43f, 8.72f, 12.57f, 9.4f, 13.05f)
                lineTo(16.64f, 18.16f)
                curveTo(17.4f, 18.65f, 18.4f, 18.1f, 18.4f, 17.2f)
                close()
                // Rounded start-stop bar
                moveTo(6.4f, 5.8f)
                horizontalLineTo(6.8f)
                curveTo(7.46f, 5.8f, 8.0f, 6.34f, 8.0f, 7.0f)
                verticalLineTo(17.0f)
                curveTo(8.0f, 17.66f, 7.46f, 18.2f, 6.8f, 18.2f)
                horizontalLineTo(6.4f)
                curveTo(5.74f, 18.2f, 5.2f, 17.66f, 5.2f, 17.0f)
                verticalLineTo(7.0f)
                curveTo(5.2f, 6.34f, 5.74f, 5.8f, 6.4f, 5.8f)
                close()
            }
        }
    }

    /** Precision circular rescan / sync glyph. */
    val Refresh: ImageVector by lazy {
        studioIcon("Refresh") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19.6f, 12.6f)
                arcTo(7.6f, 7.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17.8f, 6.9f)
                moveTo(18.8f, 3.6f)
                verticalLineTo(7.6f)
                horizontalLineTo(14.8f)
            }
        }
    }

    /** Optical search loupe with delicate glass duotone fill. */
    val Search: ImageVector by lazy {
        studioIcon("Search") {
            path(fill = SolidColor(Color.White), fillAlpha = 0.10f) {
                moveTo(10.6f, 4.2f)
                arcTo(6.4f, 6.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.59f, 4.2f)
                close()
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(10.6f, 4.2f)
                arcTo(6.4f, 6.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.59f, 4.2f)
                moveTo(15.4f, 15.4f)
                lineTo(19.8f, 19.8f)
            }
        }
    }

    val Add: ImageVector by lazy {
        studioIcon("Add") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.95f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 5.5f); verticalLineTo(18.5f)
                moveTo(5.5f, 12f); horizontalLineTo(18.5f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        studioIcon("ChevronRight") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.2f, 6.2f); lineTo(15.0f, 12.0f); lineTo(9.2f, 17.8f)
            }
        }
    }

    val Close: ImageVector by lazy {
        studioIcon("Close") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.95f, strokeLineCap = StrokeCap.Round) {
                moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f)
                moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f)
            }
        }
    }
}
