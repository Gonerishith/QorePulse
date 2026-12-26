package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.example.data.model.SportCategory
import com.example.data.model.SportModeSpec

/**
 * Crisp custom vector sport logos crafted on a 24x24 viewport (garmin / watch-OS inspired).
 * Using monoline strokes + solid silhouettes ensures sharp rendering inside Frozen Glass badges
 * across all screen densities without raster blur or generic placeholder icons.
 */
object SportLogos {

    private val strokeFill = SolidColor(Color.Black)

    private fun buildIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        width: Float = 1.9f,
        cap: StrokeCap = StrokeCap.Round,
        join: StrokeJoin = StrokeJoin.Round,
        builder: PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = strokeFill,
            strokeLineWidth = width,
            strokeLineCap = cap,
            strokeLineJoin = join,
            pathBuilder = builder
        )
    }

    private fun ImageVector.Builder.fillPath(
        builder: PathBuilder.() -> Unit
    ) {
        path(
            fill = strokeFill,
            stroke = null,
            pathBuilder = builder
        )
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx + r, cy)
        arcToRelative(r, r, 0f, isMoreThanHalf = true, isPositiveArc = false, -r * 2f, 0f)
        arcToRelative(r, r, 0f, isMoreThanHalf = true, isPositiveArc = false, r * 2f, 0f)
        close()
    }

    // Dynamic leaning sprinter silhouette (Running / Trail / Marathon)
    val Running: ImageVector by lazy {
        buildIcon("sport_running") {
            fillPath { circle(16.2f, 4.4f, 1.75f) }
            strokePath(2.0f) {
                // Torso
                moveTo(13.8f, 7.6f)
                lineTo(10.8f, 13.0f)
                // Leading bent arm
                moveTo(13.1f, 8.8f)
                lineTo(16.9f, 9.6f)
                lineTo(19.0f, 7.6f)
                // Trailing arm
                moveTo(13.1f, 8.8f)
                lineTo(9.4f, 8.1f)
                lineTo(6.8f, 10.6f)
                // Forward leg
                moveTo(10.8f, 13.0f)
                lineTo(15.2f, 14.5f)
                lineTo(14.6f, 19.8f)
                // Rear kicking leg
                moveTo(10.8f, 13.0f)
                lineTo(8.0f, 16.8f)
                lineTo(4.6f, 18.6f)
            }
        }
    }

    // Clean upright stride silhouette (Walking / Hiking base)
    val Walking: ImageVector by lazy {
        buildIcon("sport_walking") {
            fillPath { circle(12.8f, 4.2f, 1.75f) }
            strokePath(2.0f) {
                moveTo(12.4f, 7.5f)
                lineTo(11.4f, 13.2f)
                // Swing arms
                moveTo(12.1f, 8.8f)
                lineTo(15.6f, 11.4f)
                lineTo(16.6f, 13.4f)
                moveTo(12.1f, 8.8f)
                lineTo(8.8f, 10.8f)
                lineTo(7.4f, 13.2f)
                // Legs
                moveTo(11.4f, 13.2f)
                lineTo(14.4f, 16.8f)
                lineTo(15.2f, 20.6f)
                moveTo(11.4f, 13.2f)
                lineTo(9.2f, 17.0f)
                lineTo(7.2f, 20.6f)
            }
        }
    }

    // Classic diamond-frame road bicycle logo (Cycling / Road / MTB)
    val Cycling: ImageVector by lazy {
        buildIcon("sport_cycling") {
            strokePath(1.85f) {
                // Rear wheel
                circle(6.0f, 16.2f, 3.6f)
                // Front wheel
                circle(18.0f, 16.2f, 3.6f)
                // Diamond frame
                moveTo(6.0f, 16.2f)
                lineTo(10.8f, 16.2f)
                lineTo(14.8f, 10.4f)
                lineTo(8.8f, 10.4f)
                close()
                // Seat tube up
                moveTo(10.8f, 16.2f)
                lineTo(8.0f, 8.5f)
                // Saddle
                moveTo(6.4f, 8.4f)
                lineTo(9.8f, 8.4f)
                // Fork & drop handlebar
                moveTo(18.0f, 16.2f)
                lineTo(14.3f, 8.2f)
                lineTo(16.6f, 8.2f)
                arcToRelative(1.5f, 1.5f, 0f, false, true, 0f, 3.0f)
            }
        }
    }

    // Indoor flywheel spinning bike silhouette
    val SpinningBike: ImageVector by lazy {
        buildIcon("sport_spinning_bike") {
            strokePath(1.85f) {
                // Heavy front flywheel
                circle(16.5f, 15.6f, 3.4f)
                // Base stabilizer bar
                moveTo(4.0f, 19.6f)
                lineTo(20.0f, 19.6f)
                // Frame struts
                moveTo(7.0f, 19.6f)
                lineTo(9.0f, 10.4f)
                moveTo(16.5f, 15.6f)
                lineTo(14.2f, 9.0f)
                moveTo(8.6f, 12.6f)
                lineTo(15.2f, 11.4f)
                // Saddle & aero bars
                moveTo(6.8f, 10.2f)
                lineTo(10.8f, 10.2f)
                moveTo(12.8f, 9.0f)
                lineTo(16.0f, 7.2f)
                lineTo(17.6f, 7.6f)
            }
        }
    }

    // Hiker with backpack, trekking pole & mountain ridge
    val Hiking: ImageVector by lazy {
        buildIcon("sport_hiking") {
            fillPath { circle(10.8f, 4.4f, 1.6f) }
            strokePath(1.9f) {
                // Mountain silhouette behind
                moveTo(14.6f, 12.8f)
                lineTo(18.2f, 7.0f)
                lineTo(21.4f, 12.8f)
                // Hiker torso + legs
                moveTo(10.4f, 7.5f)
                lineTo(9.6f, 13.4f)
                moveTo(9.6f, 13.4f)
                lineTo(12.4f, 16.8f)
                lineTo(13.2f, 20.6f)
                moveTo(9.6f, 13.4f)
                lineTo(7.6f, 16.8f)
                lineTo(6.0f, 20.6f)
                // Arm + trekking pole
                moveTo(10.3f, 9.0f)
                lineTo(13.8f, 11.2f)
                moveTo(13.8f, 11.2f)
                lineTo(15.6f, 20.6f)
                // Backpack
                moveTo(7.4f, 8.2f)
                lineTo(6.8f, 12.6f)
                lineTo(9.1f, 12.8f)
                lineTo(9.4f, 8.4f)
                close()
            }
        }
    }

    // Rope skipping jumper with sweeping overhead rope arc
    val RopeSkipping: ImageVector by lazy {
        buildIcon("sport_rope_skipping") {
            fillPath { circle(12.0f, 6.2f, 1.55f) }
            strokePath(1.8f) {
                // Sweeping jump rope arc overhead down to hands
                moveTo(5.8f, 12.0f)
                curveTo(3.2f, 1.6f, 20.8f, 1.6f, 18.2f, 12.0f)
                // Bottom rope arc under feet
                moveTo(5.8f, 12.0f)
                curveTo(4.0f, 21.8f, 20.0f, 21.8f, 18.2f, 12.0f)
                // Arms out to handles
                moveTo(9.6f, 10.6f)
                lineTo(6.4f, 12.0f)
                moveTo(14.4f, 10.6f)
                lineTo(17.6f, 12.0f)
                // Body
                moveTo(12.0f, 8.8f)
                lineTo(12.0f, 13.8f)
                moveTo(10.0f, 10.2f)
                lineTo(14.0f, 10.2f)
                // Bent mid-air legs
                moveTo(12.0f, 13.8f)
                lineTo(10.2f, 16.4f)
                lineTo(10.6f, 18.2f)
                moveTo(12.0f, 13.8f)
                lineTo(13.8f, 16.4f)
                lineTo(13.4f, 18.2f)
            }
        }
    }

    // Freestyle swimmer + twin wave lines
    val Swimming: ImageVector by lazy {
        buildIcon("sport_swimming") {
            fillPath { circle(17.8f, 7.6f, 1.6f) }
            strokePath(1.85f) {
                // Swimmer torso & raised stroke arm
                moveTo(5.2f, 13.4f)
                lineTo(11.6f, 9.6f)
                lineTo(15.6f, 11.4f)
                moveTo(11.6f, 9.6f)
                lineTo(14.4f, 6.2f)
                // Lower wave
                moveTo(3.2f, 16.2f)
                curveTo(5.4f, 14.2f, 7.6f, 18.2f, 9.8f, 16.2f)
                curveTo(12.0f, 14.2f, 14.2f, 18.2f, 16.4f, 16.2f)
                curveTo(18.6f, 14.2f, 20.0f, 17.6f, 21.0f, 16.2f)
                // Second soft wave
                moveTo(3.2f, 19.6f)
                curveTo(5.4f, 17.8f, 7.6f, 21.2f, 9.8f, 19.6f)
                curveTo(12.0f, 17.8f, 14.2f, 21.2f, 16.4f, 19.6f)
                curveTo(18.6f, 17.8f, 20.0f, 20.8f, 21.0f, 19.6f)
            }
        }
    }

    // Sloped treadmill silhouette
    val Treadmill: ImageVector by lazy {
        buildIcon("sport_treadmill") {
            strokePath(1.9f) {
                // Running deck base
                moveTo(3.5f, 17.6f)
                lineTo(17.8f, 15.8f)
                // Rear support
                moveTo(5.2f, 19.6f)
                lineTo(18.4f, 19.6f)
                // Front upright mast & angled console
                moveTo(16.6f, 15.9f)
                lineTo(19.0f, 7.6f)
                moveTo(15.2f, 6.8f)
                lineTo(20.0f, 7.8f)
                // Handrail
                moveTo(18.2f, 10.6f)
                lineTo(13.6f, 10.6f)
            }
            fillPath { circle(9.6f, 6.8f, 1.45f) }
            strokePath(1.8f) {
                moveTo(9.0f, 9.4f)
                lineTo(7.8f, 13.0f)
                moveTo(8.8f, 10.4f)
                lineTo(12.0f, 11.4f)
                moveTo(7.8f, 13.0f)
                lineTo(10.6f, 15.2f)
                moveTo(7.8f, 13.0f)
                lineTo(5.2f, 15.6f)
            }
        }
    }

    // Elliptical cross-trainer silhouette
    val Elliptical: ImageVector by lazy {
        buildIcon("sport_elliptical") {
            strokePath(1.85f) {
                // Base rail
                moveTo(4.0f, 19.2f)
                lineTo(20.0f, 19.2f)
                // Rear flywheel ellipse
                circle(7.4f, 15.8f, 2.8f)
                // Moving pedal arm
                moveTo(7.4f, 15.8f)
                lineTo(15.8f, 14.0f)
                // Tall front handle column
                moveTo(16.8f, 19.2f)
                lineTo(16.8f, 8.0f)
                lineTo(18.6f, 6.0f)
                // Console
                moveTo(15.0f, 7.8f)
                lineTo(19.6f, 7.8f)
                // Moving stride handle
                moveTo(14.0f, 14.5f)
                lineTo(13.0f, 6.2f)
            }
        }
    }

    // Rowing machine / kayak paddle stroke silhouette
    val Rowing: ImageVector by lazy {
        buildIcon("sport_rowing") {
            strokePath(1.85f) {
                // Horizontal rail
                moveTo(3.5f, 18.2f)
                lineTo(20.0f, 18.2f)
                // Front flywheel
                circle(17.6f, 14.8f, 2.6f)
                // Upright seat mast
                moveTo(16.8f, 12.2f)
                lineTo(15.2f, 8.6f)
                // Rower pulling cable
                moveTo(8.0f, 18.2f)
                lineTo(8.0f, 15.6f)
                lineTo(11.4f, 15.2f)
                lineTo(14.0f, 12.6f)
                // Cable
                moveTo(11.2f, 10.6f)
                lineTo(15.4f, 13.0f)
                // Torso
                moveTo(8.6f, 15.4f)
                lineTo(6.8f, 9.8f)
            }
            fillPath { circle(6.4f, 6.4f, 1.45f) }
        }
    }

    // Yoga / Meditation lotus pose silhouette
    val Yoga: ImageVector by lazy {
        buildIcon("sport_yoga") {
            fillPath { circle(12.0f, 5.2f, 1.85f) }
            strokePath(1.9f) {
                // Torso
                moveTo(12.0f, 8.8f)
                lineTo(12.0f, 14.2f)
                // Relaxed arms onto knees
                moveTo(12.0f, 10.0f)
                lineTo(7.4f, 12.4f)
                lineTo(5.6f, 15.6f)
                moveTo(12.0f, 10.0f)
                lineTo(16.6f, 12.4f)
                lineTo(18.4f, 15.6f)
                // Cross-legged lotus base
                moveTo(12.0f, 14.2f)
                curveTo(7.6f, 14.2f, 4.8f, 17.6f, 6.8f, 19.2f)
                lineTo(17.2f, 19.2f)
                curveTo(19.2f, 17.6f, 16.4f, 14.2f, 12.0f, 14.2f)
            }
        }
    }

    // Classic Staunton Chess Knight/Rook emblem (unmistakably Chess!)
    val Chess: ImageVector by lazy {
        buildIcon("sport_chess") {
            fillPath {
                // Base plinth
                moveTo(6.2f, 20.4f)
                lineTo(17.8f, 20.4f)
                lineTo(17.8f, 18.6f)
                lineTo(6.2f, 18.6f)
                close()
                // Queen/King stepped chess silhouette (clean crown + collar + flared body)
                moveTo(8.0f, 17.6f)
                lineTo(16.0f, 17.6f)
                lineTo(14.8f, 11.4f)
                lineTo(16.0f, 10.2f)
                lineTo(15.2f, 9.2f)
                lineTo(13.8f, 9.2f)
                lineTo(15.6f, 6.2f)
                lineTo(13.4f, 7.6f)
                lineTo(12.0f, 4.2f)
                lineTo(10.6f, 7.6f)
                lineTo(8.4f, 6.2f)
                lineTo(10.2f, 9.2f)
                lineTo(8.8f, 9.2f)
                lineTo(8.0f, 10.2f)
                lineTo(9.2f, 11.4f)
                close()
            }
        }
    }

    // Checkered board / Board Games / Carrom emblem
    val BoardGames: ImageVector by lazy {
        buildIcon("sport_board_games") {
            strokePath(1.8f) {
                moveTo(4.6f, 4.6f)
                lineTo(19.4f, 4.6f)
                lineTo(19.4f, 19.4f)
                lineTo(4.6f, 19.4f)
                close()
            }
            fillPath {
                // Top-left & bottom-right squares
                moveTo(4.6f, 4.6f); lineTo(12f, 4.6f); lineTo(12f, 12f); lineTo(4.6f, 12f); close()
                moveTo(12f, 12f); lineTo(19.4f, 12f); lineTo(19.4f, 19.4f); lineTo(12f, 19.4f); close()
            }
        }
    }

    // Checkers stacked discs emblem
    val Checkers: ImageVector by lazy {
        buildIcon("sport_checkers") {
            strokePath(1.85f) {
                circle(12.0f, 12.0f, 8.0f)
                circle(12.0f, 12.0f, 4.4f)
            }
            fillPath { circle(12.0f, 12.0f, 2.0f) }
        }
    }

    // Crisp feathered Badminton shuttlecock logo
    val Badminton: ImageVector by lazy {
        buildIcon("sport_badminton") {
            fillPath {
                // Cork tip
                circle(7.2f, 16.8f, 2.6f)
            }
            strokePath(1.75f) {
                // Feather skirt cone
                moveTo(8.8f, 14.8f)
                lineTo(16.6f, 4.8f)
                lineTo(19.2f, 7.4f)
                lineTo(9.2f, 15.2f)
                moveTo(9.4f, 15.8f)
                lineTo(20.0f, 10.6f)
                moveTo(12.0f, 11.2f)
                lineTo(15.2f, 14.2f)
                // Inner feather spines
                moveTo(13.6f, 8.2f)
                lineTo(17.8f, 8.8f)
            }
        }
    }

    // Tennis / Squash / Pickleball racket & ball
    val Tennis: ImageVector by lazy {
        buildIcon("sport_tennis") {
            strokePath(1.8f) {
                // Oval racket head
                moveTo(17.6f, 6.4f)
                arcToRelative(4.2f, 5.2f, 45f, true, true, -7.2f, 7.2f)
                arcToRelative(4.2f, 5.2f, 45f, true, true, 7.2f, -7.2f)
                // Handle
                moveTo(10.4f, 13.6f)
                lineTo(5.0f, 19.0f)
                // Cross strings
                moveTo(11.0f, 7.8f)
                lineTo(16.2f, 13.0f)
                moveTo(12.8f, 5.8f)
                lineTo(18.2f, 11.2f)
            }
            fillPath { circle(18.0f, 17.8f, 2.0f) }
        }
    }

    // Classic Basketball with curved panel seams
    val Basketball: ImageVector by lazy {
        buildIcon("sport_basketball") {
            strokePath(1.8f) {
                circle(12.0f, 12.0f, 8.4f)
                moveTo(3.6f, 12.0f); lineTo(20.4f, 12.0f)
                moveTo(12.0f, 3.6f); lineTo(12.0f, 20.4f)
                moveTo(6.2f, 6.2f)
                curveTo(9.4f, 9.4f, 9.4f, 14.6f, 6.2f, 17.8f)
                moveTo(17.8f, 6.2f)
                curveTo(14.6f, 9.4f, 14.6f, 14.6f, 17.8f, 17.8f)
            }
        }
    }

    // Football / Soccer ball with pentagon patch
    val Football: ImageVector by lazy {
        buildIcon("sport_football") {
            strokePath(1.75f) {
                circle(12.0f, 12.0f, 8.4f)
                // Center pentagon spokes
                moveTo(12.0f, 8.6f); lineTo(12.0f, 4.0f)
                moveTo(15.2f, 10.9f); lineTo(19.6f, 9.5f)
                moveTo(14.0f, 14.7f); lineTo(16.8f, 18.6f)
                moveTo(10.0f, 14.7f); lineTo(7.2f, 18.6f)
                moveTo(8.8f, 10.9f); lineTo(4.4f, 9.5f)
            }
            fillPath {
                moveTo(12.0f, 8.6f)
                lineTo(15.2f, 10.9f)
                lineTo(14.0f, 14.7f)
                lineTo(10.0f, 14.7f)
                lineTo(8.8f, 10.9f)
                close()
            }
        }
    }

    // Volleyball curved panel seams
    val Volleyball: ImageVector by lazy {
        buildIcon("sport_volleyball") {
            strokePath(1.8f) {
                circle(12.0f, 12.0f, 8.4f)
                moveTo(12.0f, 12.0f)
                curveTo(12.0f, 7.6f, 14.8f, 4.8f, 17.8f, 5.8f)
                moveTo(12.0f, 12.0f)
                curveTo(8.2f, 14.0f, 7.2f, 17.6f, 9.2f, 20.0f)
                moveTo(12.0f, 12.0f)
                curveTo(15.8f, 13.8f, 18.8f, 12.2f, 20.2f, 9.4f)
                moveTo(4.4f, 9.2f)
                curveTo(7.2f, 10.4f, 9.8f, 9.6f, 12.0f, 12.0f)
            }
        }
    }

    // Cricket bat & ball emblem
    val Cricket: ImageVector by lazy {
        buildIcon("sport_cricket") {
            fillPath {
                // Angled cricket bat blade
                moveTo(5.6f, 17.4f)
                lineTo(13.8f, 9.2f)
                lineTo(16.2f, 11.6f)
                lineTo(8.0f, 19.8f)
                close()
                // Cricket ball
                circle(17.8f, 17.2f, 2.2f)
            }
            strokePath(2.0f) {
                // Bat handle
                moveTo(15.0f, 10.4f)
                lineTo(19.2f, 6.2f)
            }
        }
    }

    // Olympic Barbell / Weights logo
    val Strength: ImageVector by lazy {
        buildIcon("sport_strength") {
            strokePath(2.0f) {
                moveTo(3.2f, 12.0f)
                lineTo(20.8f, 12.0f)
            }
            fillPath {
                // Outer & inner left plates
                moveTo(4.6f, 8.6f); lineTo(6.4f, 8.6f); lineTo(6.4f, 15.4f); lineTo(4.6f, 15.4f); close()
                moveTo(7.2f, 6.6f); lineTo(9.4f, 6.6f); lineTo(9.4f, 17.4f); lineTo(7.2f, 17.4f); close()
                // Inner & outer right plates
                moveTo(14.6f, 6.6f); lineTo(16.8f, 6.6f); lineTo(16.8f, 17.4f); lineTo(14.6f, 17.4f); close()
                moveTo(17.6f, 8.6f); lineTo(19.4f, 8.6f); lineTo(19.4f, 15.4f); lineTo(17.6f, 15.4f); close()
            }
        }
    }

    // Boxing glove logo
    val Boxing: ImageVector by lazy {
        buildIcon("sport_boxing") {
            strokePath(1.85f) {
                // Glove dome + thumb
                moveTo(7.2f, 14.4f)
                lineTo(7.2f, 9.2f)
                curveTo(7.2f, 5.2f, 18.2f, 5.2f, 18.2f, 9.8f)
                lineTo(18.2f, 13.0f)
                curveTo(18.2f, 14.6f, 16.8f, 15.6f, 15.2f, 15.6f)
                lineTo(8.8f, 15.6f)
                // Thumb tuck
                moveTo(7.2f, 12.4f)
                curveTo(4.8f, 11.4f, 4.8f, 8.8f, 7.2f, 8.8f)
                // Wrist cuff
                moveTo(8.2f, 15.6f)
                lineTo(8.2f, 19.2f)
                lineTo(15.2f, 19.2f)
                lineTo(15.2f, 15.6f)
            }
        }
    }

    // Golf flag & ball on green
    val Golf: ImageVector by lazy {
        buildIcon("sport_golf") {
            strokePath(1.9f) {
                moveTo(9.2f, 19.4f)
                lineTo(9.2f, 4.4f)
                // Green arc
                moveTo(4.4f, 19.6f)
                curveTo(8.2f, 17.8f, 15.8f, 17.8f, 19.6f, 19.6f)
            }
            fillPath {
                // Pennant flag
                moveTo(9.2f, 4.8f)
                lineTo(17.2f, 7.6f)
                lineTo(9.2f, 10.6f)
                close()
                // Golf ball
                circle(16.4f, 16.0f, 1.85f)
            }
        }
    }

    // Target bullseye & dart/arrow (Darts & Archery)
    val Target: ImageVector by lazy {
        buildIcon("sport_target") {
            strokePath(1.75f) {
                circle(11.4f, 12.6f, 7.4f)
                circle(11.4f, 12.6f, 4.0f)
                // Angled arrow/dart into bullseye
                moveTo(11.4f, 12.6f)
                lineTo(19.6f, 4.4f)
                moveTo(16.6f, 4.4f)
                lineTo(19.6f, 4.4f)
                lineTo(19.6f, 7.4f)
            }
            fillPath { circle(11.4f, 12.6f, 1.45f) }
        }
    }

    // Sleek front-quarter Car logo (Driving)
    val Driving: ImageVector by lazy {
        buildIcon("sport_driving") {
            strokePath(1.85f) {
                // Cabin roof + hood
                moveTo(4.2f, 13.8f)
                lineTo(5.8f, 9.4f)
                curveTo(6.3f, 8.1f, 7.3f, 7.4f, 8.8f, 7.4f)
                lineTo(15.2f, 7.4f)
                curveTo(16.7f, 7.4f, 17.7f, 8.1f, 18.2f, 9.4f)
                lineTo(19.8f, 13.8f)
                // Lower bumper box
                moveTo(3.6f, 13.8f)
                lineTo(20.4f, 13.8f)
                lineTo(20.4f, 17.6f)
                lineTo(3.6f, 17.6f)
                close()
                // Tires
                moveTo(6.2f, 17.6f); lineTo(6.2f, 19.6f)
                moveTo(17.8f, 17.6f); lineTo(17.8f, 19.6f)
                // Windshield separator
                moveTo(6.0f, 11.4f); lineTo(18.0f, 11.4f)
            }
            fillPath {
                circle(7.4f, 15.6f, 1.1f)
                circle(16.6f, 15.6f, 1.1f)
            }
        }
    }

    // Motorcycle / Scooter silhouette
    val Motorbike: ImageVector by lazy {
        buildIcon("sport_motorbike") {
            strokePath(1.85f) {
                circle(6.2f, 16.4f, 3.2f)
                circle(17.8f, 16.4f, 3.2f)
                moveTo(6.2f, 16.4f)
                lineTo(10.0f, 11.8f)
                lineTo(14.8f, 11.8f)
                lineTo(17.8f, 16.4f)
                moveTo(14.8f, 11.8f)
                lineTo(13.6f, 8.2f)
                lineTo(16.4f, 8.2f)
                moveTo(6.4f, 11.4f)
                lineTo(10.2f, 11.4f)
            }
        }
    }

    // Surfing / Ocean Wave crest
    val Surfing: ImageVector by lazy {
        buildIcon("sport_surfing") {
            strokePath(1.9f) {
                moveTo(3.2f, 16.6f)
                curveTo(6.2f, 11.2f, 10.6f, 9.2f, 14.0f, 11.2f)
                curveTo(11.4f, 11.4f, 11.6f, 14.8f, 15.0f, 15.0f)
                curveTo(17.4f, 15.2f, 19.6f, 13.8f, 20.8f, 12.2f)
                // Surfboard arc above
                moveTo(4.6f, 18.8f)
                lineTo(19.6f, 18.8f)
            }
            fillPath { circle(11.8f, 5.2f, 1.45f) }
        }
    }

    // Skiing / Snowboarding downhill silhouette
    val Skiing: ImageVector by lazy {
        buildIcon("sport_skiing") {
            fillPath { circle(15.2f, 5.4f, 1.55f) }
            strokePath(1.9f) {
                // Leaning skier + skis
                moveTo(13.4f, 8.0f)
                lineTo(9.8f, 11.8f)
                lineTo(12.2f, 14.6f)
                lineTo(10.4f, 17.6f)
                // Pole
                moveTo(12.4f, 9.2f)
                lineTo(6.6f, 12.8f)
                // Angled downhill ski
                moveTo(4.8f, 16.4f)
                lineTo(18.6f, 20.0f)
            }
        }
    }

    // Bowling pin & ball
    val Bowling: ImageVector by lazy {
        buildIcon("sport_bowling") {
            strokePath(1.8f) {
                circle(14.6f, 15.8f, 4.2f)
                // Bowling pin
                moveTo(7.4f, 5.0f)
                arcToRelative(1.4f, 1.4f, 0f, true, true, 0f, 2.8f)
                lineTo(8.6f, 12.0f)
                curveTo(9.4f, 14.0f, 9.4f, 17.8f, 8.4f, 19.8f)
                lineTo(6.2f, 19.8f)
                curveTo(5.2f, 17.8f, 5.2f, 14.0f, 6.0f, 12.0f)
                close()
            }
            fillPath {
                circle(13.6f, 14.6f, 0.7f)
                circle(15.6f, 14.6f, 0.7f)
                circle(14.6f, 16.4f, 0.7f)
            }
        }
    }

    // Card Games (layered cards with diamond)
    val Cards: ImageVector by lazy {
        buildIcon("sport_cards") {
            strokePath(1.75f) {
                moveTo(7.6f, 4.6f)
                lineTo(18.0f, 4.6f)
                lineTo(18.0f, 19.4f)
                lineTo(7.6f, 19.4f)
                close()
                moveTo(4.8f, 7.8f)
                lineTo(7.6f, 7.8f)
                moveTo(4.8f, 7.8f)
                lineTo(4.8f, 18.6f)
                lineTo(7.6f, 18.6f)
            }
            fillPath {
                moveTo(12.8f, 8.8f)
                lineTo(15.2f, 12.0f)
                lineTo(12.8f, 15.2f)
                lineTo(10.4f, 12.0f)
                close()
            }
        }
    }

    // Billiards / Pool 8-ball logo
    val Billiards: ImageVector by lazy {
        buildIcon("sport_billiards") {
            strokePath(1.85f) {
                circle(12.0f, 12.0f, 8.2f)
                circle(12.0f, 10.6f, 3.6f)
                // Mini "8"
                circle(12.0f, 9.6f, 1.0f)
                circle(12.0f, 11.6f, 1.15f)
            }
        }
    }

    // Esports ergonomic controller
    val Esports: ImageVector by lazy {
        buildIcon("sport_esports") {
            strokePath(1.8f) {
                moveTo(7.4f, 8.4f)
                lineTo(16.6f, 8.4f)
                curveTo(19.2f, 8.4f, 20.6f, 12.6f, 20.0f, 16.0f)
                curveTo(19.6f, 17.8f, 17.6f, 18.2f, 16.2f, 16.4f)
                lineTo(14.8f, 14.6f)
                lineTo(9.2f, 14.6f)
                lineTo(7.8f, 16.4f)
                curveTo(6.4f, 18.2f, 4.4f, 17.8f, 4.0f, 16.0f)
                curveTo(3.4f, 12.6f, 4.8f, 8.4f, 7.4f, 8.4f)
                close()
                // D-pad
                moveTo(7.2f, 11.6f); lineTo(10.2f, 11.6f)
                moveTo(8.7f, 10.1f); lineTo(8.7f, 13.1f)
            }
            fillPath {
                circle(15.6f, 10.8f, 0.9f)
                circle(17.0f, 12.2f, 0.9f)
            }
        }
    }

    // Double music eighth note (Dance / Zumba)
    val Dance: ImageVector by lazy {
        buildIcon("sport_dance") {
            strokePath(1.9f) {
                moveTo(9.4f, 17.0f)
                lineTo(9.4f, 6.2f)
                lineTo(18.6f, 4.6f)
                lineTo(18.6f, 15.2f)
                moveTo(9.4f, 9.6f)
                lineTo(18.6f, 8.0f)
            }
            fillPath {
                circle(7.4f, 17.2f, 2.3f)
                circle(16.6f, 15.4f, 2.3f)
            }
        }
    }

    // Hi-Intensity pulse / flame logo (HIIT / Aerobics / Cross Training)
    val CardioFlame: ImageVector by lazy {
        buildIcon("sport_cardio_flame") {
            strokePath(1.85f) {
                moveTo(12.4f, 3.6f)
                curveTo(13.2f, 7.4f, 17.8f, 9.0f, 17.8f, 14.0f)
                curveTo(17.8f, 17.6f, 15.2f, 20.4f, 12.0f, 20.4f)
                curveTo(8.8f, 20.4f, 6.2f, 17.6f, 6.2f, 14.0f)
                curveTo(6.2f, 11.4f, 7.8f, 9.6f, 9.0f, 8.6f)
                curveTo(9.0f, 10.4f, 10.2f, 11.2f, 10.8f, 10.6f)
                curveTo(10.6f, 8.0f, 11.2f, 5.4f, 12.4f, 3.6f)
                close()
            }
        }
    }

    // Stair Climber / Stepper logo
    val Stairs: ImageVector by lazy {
        buildIcon("sport_stairs") {
            strokePath(2.0f) {
                moveTo(4.0f, 19.2f)
                lineTo(8.4f, 19.2f)
                lineTo(8.4f, 15.0f)
                lineTo(12.6f, 15.0f)
                lineTo(12.6f, 10.8f)
                lineTo(16.8f, 10.8f)
                lineTo(16.8f, 6.4f)
                lineTo(20.4f, 6.4f)
            }
        }
    }

    // Table Tennis paddle & ball
    val TableTennis: ImageVector by lazy {
        buildIcon("sport_table_tennis") {
            strokePath(1.85f) {
                circle(10.4f, 10.6f, 5.6f)
                moveTo(14.6f, 14.6f)
                lineTo(19.0f, 19.0f)
                moveTo(6.8f, 14.2f)
                lineTo(14.0f, 7.0f)
            }
            fillPath { circle(18.4f, 7.2f, 1.8f) }
        }
    }

    // Ice / Roller Skate boot logo
    val Skating: ImageVector by lazy {
        buildIcon("sport_skating") {
            strokePath(1.85f) {
                moveTo(7.4f, 5.2f)
                lineTo(12.4f, 5.2f)
                lineTo(12.4f, 11.0f)
                lineTo(17.6f, 12.4f)
                curveTo(19.2f, 12.8f, 19.4f, 15.4f, 17.6f, 15.4f)
                lineTo(6.8f, 15.4f)
                close()
                // Blade / wheels line
                moveTo(5.0f, 18.8f)
                lineTo(18.6f, 18.8f)
                arcToRelative(2.2f, 2.2f, 0f, false, false, 1.6f, -1.6f)
                moveTo(9.0f, 15.4f); lineTo(9.0f, 18.8f)
                moveTo(15.2f, 15.4f); lineTo(15.2f, 18.8f)
            }
        }
    }

    // Maps every single one of the 84 sport modes to an authentic custom logo.
    fun logoFor(spec: SportModeSpec): ImageVector = when (spec.id) {
        "running", "trail_running", "marathon", "parkour" -> Running
        "treadmill", "indoor_run" -> Treadmill
        "walking", "power_walking", "brisk_walking", "race_walking", "indoor_walking", "strolling" -> Walking
        "cycling", "road_cycling", "mountain_biking" -> Cycling
        "spinning_bike", "stationary_bike" -> SpinningBike
        "hiking", "mountaineering", "orienteering" -> Hiking
        "rope_skipping", "jumping_jacks" -> RopeSkipping
        "pool_swimming", "open_water_swimming" -> Swimming
        "elliptical" -> Elliptical
        "rowing_machine", "kayaking", "paddleboarding" -> Rowing
        "stair_climber", "step_training", "stepper" -> Stairs
        "hiit", "cross_training", "aerobics" -> CardioFlame
        "yoga", "pilates", "stretching", "meditation", "tai_chi" -> Yoga
        "chess" -> Chess
        "checkers", "carrom" -> Checkers
        "board_games", "table_football" -> BoardGames
        "card_games" -> Cards
        "billiards" -> Billiards
        "darts", "archery" -> Target
        "esports" -> Esports
        "badminton" -> Badminton
        "tennis", "squash", "pickleball" -> Tennis
        "table_tennis" -> TableTennis
        "basketball" -> Basketball
        "football", "rugby", "hockey", "handball" -> Football
        "volleyball" -> Volleyball
        "cricket", "baseball" -> Cricket
        "golf" -> Golf
        "boxing", "kickboxing", "martial_arts", "wrestling", "fencing" -> Boxing
        "driving" -> Driving
        "motorbike", "scooter" -> Motorbike
        "surfing" -> Surfing
        "skiing", "snowboarding" -> Skiing
        "ice_skating", "roller_skating", "skateboarding" -> Skating
        "bowling" -> Bowling
        "dance", "zumba" -> Dance
        "strength_training", "barbell", "calisthenics", "core_training", "pull_ups" -> Strength
        else -> when (spec.category) {
            SportCategory.OUTDOOR_CARDIO -> Running
            SportCategory.INDOOR_GYM -> Strength
            SportCategory.WATER_SNOW -> Swimming
            SportCategory.BALL_RACKET -> Basketball
            SportCategory.COMBAT_MIND -> Yoga
            SportCategory.DANCE_REC -> Dance
            SportCategory.INDOOR_GAMES -> BoardGames
            SportCategory.TRAVEL_COMMUTE -> Driving
        }
    }
}
