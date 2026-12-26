package com.example.data.model

import kotlin.math.roundToInt

enum class SportCategory(val label: String) {
    OUTDOOR_CARDIO("Outdoor"),
    INDOOR_GYM("Indoor & Gym"),
    WATER_SNOW("Water & Snow"),
    BALL_RACKET("Ball & Racket"),
    COMBAT_MIND("Combat & Mind"),
    DANCE_REC("Dance & Rec"),
    INDOOR_GAMES("Indoor Games"),
    TRAVEL_COMMUTE("Drive & Travel")
}

/**
 * Pastel shortcut filter pills matching the Sports mode picker design.
 */
enum class SportShortcut(val label: String) {
    ALL("All"),
    OUTDOOR("Outdoor"),
    INDOOR("Indoor"),
    CARDIO("Cardio"),
    MIND_BODY("Mind & Body"),
    WATER_SNOW("Water"),
    BALL_RACKET("Ball & Racket"),
    GAMES("Games"),
    DRIVE("Drive")
}

/**
 * Defines which live metrics are displayed for a given sport mode.
 * Walking & Running -> Timer + Steps + BPM + KM + Calories
 * Cycling -> Timer + BPM + KM + Calories (no Steps)
 * Rope Skipping -> Timer + Jumps + BPM + Calories (no KM)
 * Driving -> Timer + KM + BPM + Calories (no Steps)
 * Chess / Checkers / Board Games -> Timer + BPM + Calories (no Steps, no KM)
 */
enum class SportMetricField {
    STEPS,
    JUMPS,
    BPM,
    DISTANCE,
    CALORIES,
    SPEED_OR_PACE
}

data class SportModeSpec(
    val id: String,
    val label: String,
    val category: SportCategory,
    val metrics: List<SportMetricField>,
    val met: Double,
    val subLabel: String = category.label,
    val usesGps: Boolean = false,
    val usesSteps: Boolean = false,
    val isFeatured: Boolean = false,
    val isCardio: Boolean = false,
    val isIndoor: Boolean = false,
    val exerciseTypeCode: Int = 0
)

/**
 * Pure deterministic sport calculation helpers using standard Compendium MET values
 * and height-based stride length estimates (never invents fake heart rate or GPS points).
 */
object SportsCatalog {

    val allModes: List<SportModeSpec> = buildList {
        val walkRunMetrics = listOf(
            SportMetricField.STEPS,
            SportMetricField.BPM,
            SportMetricField.DISTANCE,
            SportMetricField.CALORIES
        )
        val cyclingMetrics = listOf(
            SportMetricField.BPM,
            SportMetricField.DISTANCE,
            SportMetricField.CALORIES
        )
        val ropeMetrics = listOf(
            SportMetricField.JUMPS,
            SportMetricField.BPM,
            SportMetricField.CALORIES
        )
        val cardioStepsOnly = listOf(
            SportMetricField.STEPS,
            SportMetricField.BPM,
            SportMetricField.CALORIES
        )
        val cardioDistanceNoSteps = listOf(
            SportMetricField.BPM,
            SportMetricField.DISTANCE,
            SportMetricField.CALORIES
        )
        val bpmAndCaloriesOnly = listOf(
            SportMetricField.BPM,
            SportMetricField.CALORIES
        )

        // ── Quick Start 2×2 (Walk, Run, Cycling, Hiking) ──────────────────────
        add(SportModeSpec("walking", "Walking", SportCategory.OUTDOOR_CARDIO, walkRunMetrics, met = 3.5, subLabel = "Outdoor", usesGps = true, usesSteps = true, isFeatured = true, isCardio = true, exerciseTypeCode = 79))
        add(SportModeSpec("running", "Running", SportCategory.OUTDOOR_CARDIO, walkRunMetrics, met = 9.8, subLabel = "Outdoor", usesGps = true, usesSteps = true, isFeatured = true, isCardio = true, exerciseTypeCode = 56))
        add(SportModeSpec("cycling", "Cycling", SportCategory.OUTDOOR_CARDIO, cyclingMetrics, met = 7.5, subLabel = "Outdoor", usesGps = true, usesSteps = false, isFeatured = true, isCardio = true, exerciseTypeCode = 8))
        add(SportModeSpec("hiking", "Hiking", SportCategory.OUTDOOR_CARDIO, walkRunMetrics, met = 6.0, subLabel = "Trail", usesGps = true, usesSteps = true, isFeatured = true, exerciseTypeCode = 37))

        // ── Primary All Sports list (matching reference order) ────────────────
        add(SportModeSpec("spinning_bike", "Spinning Bike", SportCategory.INDOOR_GYM, cyclingMetrics, met = 8.5, subLabel = "Indoor Cardio", usesGps = false, usesSteps = false, isCardio = true, isIndoor = true, exerciseTypeCode = 9))
        add(SportModeSpec("rope_skipping", "Rope Skipping", SportCategory.INDOOR_GYM, ropeMetrics, met = 11.0, subLabel = "Cardio", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 42))
        add(SportModeSpec("pool_swimming", "Swimming", SportCategory.WATER_SNOW, cardioDistanceNoSteps, met = 7.0, subLabel = "Pool & Open Water", usesGps = false, usesSteps = false, isCardio = true, isIndoor = true, exerciseTypeCode = 74))
        add(SportModeSpec("elliptical", "Elliptical Machine", SportCategory.INDOOR_GYM, walkRunMetrics, met = 5.0, subLabel = "Indoor Cardio", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 25))
        add(SportModeSpec("yoga", "Yoga", SportCategory.COMBAT_MIND, bpmAndCaloriesOnly, met = 3.0, subLabel = "Mind & Body", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 83))
        add(SportModeSpec("basketball", "Basketball", SportCategory.BALL_RACKET, cardioStepsOnly, met = 8.0, subLabel = "Ball Sport", usesGps = false, usesSteps = true, isCardio = true, exerciseTypeCode = 4))
        add(SportModeSpec("volleyball", "Volleyball", SportCategory.BALL_RACKET, cardioStepsOnly, met = 4.5, subLabel = "Ball Sport", usesGps = false, usesSteps = true, exerciseTypeCode = 78))
        add(SportModeSpec("badminton", "Badminton", SportCategory.BALL_RACKET, cardioStepsOnly, met = 5.5, subLabel = "Racket Sport", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 2))

        // ── More Outdoor & Cardio ─────────────────────────────────────────────
        add(SportModeSpec("trail_running", "Trail Running", SportCategory.OUTDOOR_CARDIO, walkRunMetrics, met = 10.5, subLabel = "Trail Cardio", usesGps = true, usesSteps = true, isCardio = true, exerciseTypeCode = 56))
        add(SportModeSpec("power_walking", "Power Walking", SportCategory.OUTDOOR_CARDIO, walkRunMetrics, met = 4.8, subLabel = "Outdoor Cardio", usesGps = true, usesSteps = true, isCardio = true, exerciseTypeCode = 79))
        add(SportModeSpec("brisk_walking", "Brisk Walking", SportCategory.OUTDOOR_CARDIO, walkRunMetrics, met = 4.3, subLabel = "Outdoor", usesGps = true, usesSteps = true, isCardio = true, exerciseTypeCode = 79))
        add(SportModeSpec("race_walking", "Race Walking", SportCategory.OUTDOOR_CARDIO, walkRunMetrics, met = 6.5, subLabel = "Outdoor Cardio", usesGps = true, usesSteps = true, isCardio = true, exerciseTypeCode = 79))
        add(SportModeSpec("marathon", "Marathon", SportCategory.OUTDOOR_CARDIO, walkRunMetrics, met = 11.5, subLabel = "Endurance Run", usesGps = true, usesSteps = true, isCardio = true, exerciseTypeCode = 56))
        add(SportModeSpec("mountaineering", "Mountaineering", SportCategory.OUTDOOR_CARDIO, walkRunMetrics, met = 8.0, subLabel = "Trail", usesGps = true, usesSteps = true, exerciseTypeCode = 37))
        add(SportModeSpec("road_cycling", "Road Cycling", SportCategory.OUTDOOR_CARDIO, cyclingMetrics, met = 8.5, subLabel = "Outdoor Cardio", usesGps = true, usesSteps = false, isCardio = true, exerciseTypeCode = 8))
        add(SportModeSpec("mountain_biking", "Mountain Biking", SportCategory.OUTDOOR_CARDIO, cyclingMetrics, met = 8.5, subLabel = "Trail", usesGps = true, usesSteps = false, isCardio = true, exerciseTypeCode = 8))
        add(SportModeSpec("orienteering", "Orienteering", SportCategory.OUTDOOR_CARDIO, walkRunMetrics, met = 9.0, subLabel = "Trail", usesGps = true, usesSteps = true, exerciseTypeCode = 37))
        add(SportModeSpec("roller_skating", "Roller Skating", SportCategory.OUTDOOR_CARDIO, cardioDistanceNoSteps, met = 7.0, subLabel = "Outdoor", usesGps = true, usesSteps = false, isCardio = true, exerciseTypeCode = 65))

        // ── More Indoor & Gym ─────────────────────────────────────────────────
        add(SportModeSpec("treadmill", "Treadmill", SportCategory.INDOOR_GYM, walkRunMetrics, met = 8.5, subLabel = "Indoor Cardio", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 57))
        add(SportModeSpec("indoor_run", "Indoor Run", SportCategory.INDOOR_GYM, walkRunMetrics, met = 8.8, subLabel = "Indoor Cardio", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 57))
        add(SportModeSpec("indoor_walking", "Indoor Walking", SportCategory.INDOOR_GYM, walkRunMetrics, met = 3.2, subLabel = "Indoor", usesGps = false, usesSteps = true, isIndoor = true, exerciseTypeCode = 79))
        add(SportModeSpec("stationary_bike", "Stationary Bike", SportCategory.INDOOR_GYM, cyclingMetrics, met = 6.8, subLabel = "Indoor Cardio", usesGps = false, usesSteps = false, isCardio = true, isIndoor = true, exerciseTypeCode = 9))
        add(SportModeSpec("rowing_machine", "Rowing Machine", SportCategory.INDOOR_GYM, cardioDistanceNoSteps, met = 7.0, subLabel = "Indoor Cardio", usesGps = false, usesSteps = false, isCardio = true, isIndoor = true, exerciseTypeCode = 54))
        add(SportModeSpec("stair_climber", "Stair Climber", SportCategory.INDOOR_GYM, cardioStepsOnly, met = 9.0, subLabel = "Indoor Cardio", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 68))
        add(SportModeSpec("strength_training", "Strength Training", SportCategory.INDOOR_GYM, bpmAndCaloriesOnly, met = 5.0, subLabel = "Indoor Gym", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 70))
        add(SportModeSpec("cross_training", "Cross Training", SportCategory.INDOOR_GYM, bpmAndCaloriesOnly, met = 8.0, subLabel = "Indoor Cardio", usesGps = false, usesSteps = false, isCardio = true, isIndoor = true, exerciseTypeCode = 14))
        add(SportModeSpec("hiit", "HIIT", SportCategory.INDOOR_GYM, bpmAndCaloriesOnly, met = 10.0, subLabel = "Cardio", usesGps = false, usesSteps = false, isCardio = true, isIndoor = true, exerciseTypeCode = 36))
        add(SportModeSpec("aerobics", "Aerobics", SportCategory.INDOOR_GYM, cardioStepsOnly, met = 6.5, subLabel = "Indoor Cardio", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 1))
        add(SportModeSpec("calisthenics", "Calisthenics", SportCategory.INDOOR_GYM, bpmAndCaloriesOnly, met = 6.0, subLabel = "Indoor Gym", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 13))
        add(SportModeSpec("core_training", "Core Training", SportCategory.INDOOR_GYM, bpmAndCaloriesOnly, met = 4.0, subLabel = "Indoor Gym", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 13))
        add(SportModeSpec("jumping_jacks", "Jumping Jacks", SportCategory.INDOOR_GYM, ropeMetrics, met = 8.0, subLabel = "Cardio", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 13))
        add(SportModeSpec("step_training", "Step Training", SportCategory.INDOOR_GYM, cardioStepsOnly, met = 7.0, subLabel = "Indoor Cardio", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 68))
        add(SportModeSpec("barbell", "Barbell / Weights", SportCategory.INDOOR_GYM, bpmAndCaloriesOnly, met = 5.5, subLabel = "Indoor Gym", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 81))
        add(SportModeSpec("pull_ups", "Pull-ups & Push-ups", SportCategory.INDOOR_GYM, bpmAndCaloriesOnly, met = 5.8, subLabel = "Indoor Gym", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 13))
        add(SportModeSpec("stepper", "Stepper", SportCategory.INDOOR_GYM, cardioStepsOnly, met = 7.5, subLabel = "Indoor Cardio", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 68))

        // ── More Water & Snow ─────────────────────────────────────────────────
        add(SportModeSpec("open_water_swimming", "Open Water Swim", SportCategory.WATER_SNOW, cardioDistanceNoSteps, met = 8.0, subLabel = "Open Water", usesGps = true, usesSteps = false, isCardio = true, exerciseTypeCode = 73))
        add(SportModeSpec("surfing", "Surfing", SportCategory.WATER_SNOW, cardioDistanceNoSteps, met = 5.0, subLabel = "Water Sport", usesGps = true, usesSteps = false, exerciseTypeCode = 72))
        add(SportModeSpec("kayaking", "Kayaking", SportCategory.WATER_SNOW, cardioDistanceNoSteps, met = 5.0, subLabel = "Water Sport", usesGps = true, usesSteps = false, exerciseTypeCode = 43))
        add(SportModeSpec("paddleboarding", "Paddleboarding", SportCategory.WATER_SNOW, cardioDistanceNoSteps, met = 6.0, subLabel = "Water Sport", usesGps = true, usesSteps = false, exerciseTypeCode = 51))
        add(SportModeSpec("skiing", "Skiing", SportCategory.WATER_SNOW, cardioDistanceNoSteps, met = 7.0, subLabel = "Snow Sport", usesGps = true, usesSteps = false, exerciseTypeCode = 66))
        add(SportModeSpec("snowboarding", "Snowboarding", SportCategory.WATER_SNOW, cardioDistanceNoSteps, met = 6.8, subLabel = "Snow Sport", usesGps = true, usesSteps = false, exerciseTypeCode = 67))
        add(SportModeSpec("ice_skating", "Ice Skating", SportCategory.WATER_SNOW, cardioDistanceNoSteps, met = 7.0, subLabel = "Snow & Ice", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 65))

        // ── More Ball & Racket Sports ─────────────────────────────────────────
        add(SportModeSpec("football", "Football / Soccer", SportCategory.BALL_RACKET, walkRunMetrics, met = 8.5, subLabel = "Ball Sport", usesGps = true, usesSteps = true, isCardio = true, exerciseTypeCode = 28))
        add(SportModeSpec("cricket", "Cricket", SportCategory.BALL_RACKET, walkRunMetrics, met = 4.8, subLabel = "Ball Sport", usesGps = true, usesSteps = true, exerciseTypeCode = 15))
        add(SportModeSpec("tennis", "Tennis", SportCategory.BALL_RACKET, cardioStepsOnly, met = 7.3, subLabel = "Racket Sport", usesGps = false, usesSteps = true, isCardio = true, exerciseTypeCode = 76))
        add(SportModeSpec("table_tennis", "Table Tennis", SportCategory.BALL_RACKET, cardioStepsOnly, met = 4.0, subLabel = "Racket Sport", usesGps = false, usesSteps = true, isIndoor = true, exerciseTypeCode = 75))
        add(SportModeSpec("baseball", "Baseball", SportCategory.BALL_RACKET, cardioStepsOnly, met = 5.0, subLabel = "Ball Sport", usesGps = true, usesSteps = true, exerciseTypeCode = 3))
        add(SportModeSpec("rugby", "Rugby", SportCategory.BALL_RACKET, walkRunMetrics, met = 8.3, subLabel = "Ball Sport", usesGps = true, usesSteps = true, isCardio = true, exerciseTypeCode = 55))
        add(SportModeSpec("hockey", "Hockey", SportCategory.BALL_RACKET, walkRunMetrics, met = 8.0, subLabel = "Ball Sport", usesGps = true, usesSteps = true, isCardio = true, exerciseTypeCode = 27))
        add(SportModeSpec("golf", "Golf", SportCategory.BALL_RACKET, walkRunMetrics, met = 4.3, subLabel = "Outdoor Sport", usesGps = true, usesSteps = true, exerciseTypeCode = 32))
        add(SportModeSpec("squash", "Squash", SportCategory.BALL_RACKET, cardioStepsOnly, met = 9.0, subLabel = "Racket Sport", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 64))
        add(SportModeSpec("handball", "Handball", SportCategory.BALL_RACKET, cardioStepsOnly, met = 8.0, subLabel = "Ball Sport", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 35))
        add(SportModeSpec("bowling", "Bowling", SportCategory.BALL_RACKET, cardioStepsOnly, met = 3.0, subLabel = "Indoor Sport", usesGps = false, usesSteps = true, isIndoor = true, exerciseTypeCode = 0))
        add(SportModeSpec("kabaddi", "Kabaddi", SportCategory.BALL_RACKET, cardioStepsOnly, met = 7.5, subLabel = "Team Sport", usesGps = false, usesSteps = true, isCardio = true, exerciseTypeCode = 0))
        add(SportModeSpec("pickleball", "Pickleball", SportCategory.BALL_RACKET, cardioStepsOnly, met = 5.5, subLabel = "Racket Sport", usesGps = false, usesSteps = true, isCardio = true, exerciseTypeCode = 76))

        // ── More Combat & Mind-Body ───────────────────────────────────────────
        add(SportModeSpec("pilates", "Pilates", SportCategory.COMBAT_MIND, bpmAndCaloriesOnly, met = 3.5, subLabel = "Mind & Body", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 52))
        add(SportModeSpec("stretching", "Stretching", SportCategory.COMBAT_MIND, bpmAndCaloriesOnly, met = 2.3, subLabel = "Mind & Body", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 71))
        add(SportModeSpec("meditation", "Meditation", SportCategory.COMBAT_MIND, bpmAndCaloriesOnly, met = 1.3, subLabel = "Mind & Body", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 0))
        add(SportModeSpec("boxing", "Boxing", SportCategory.COMBAT_MIND, bpmAndCaloriesOnly, met = 9.0, subLabel = "Combat Cardio", usesGps = false, usesSteps = false, isCardio = true, isIndoor = true, exerciseTypeCode = 11))
        add(SportModeSpec("kickboxing", "Kickboxing", SportCategory.COMBAT_MIND, bpmAndCaloriesOnly, met = 10.0, subLabel = "Combat Cardio", usesGps = false, usesSteps = false, isCardio = true, isIndoor = true, exerciseTypeCode = 11))
        add(SportModeSpec("martial_arts", "Martial Arts", SportCategory.COMBAT_MIND, bpmAndCaloriesOnly, met = 8.5, subLabel = "Combat", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 47))
        add(SportModeSpec("tai_chi", "Tai Chi", SportCategory.COMBAT_MIND, bpmAndCaloriesOnly, met = 3.0, subLabel = "Mind & Body", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 47))
        add(SportModeSpec("fencing", "Fencing", SportCategory.COMBAT_MIND, cardioStepsOnly, met = 6.0, subLabel = "Combat Sport", usesGps = false, usesSteps = true, isIndoor = true, exerciseTypeCode = 26))
        add(SportModeSpec("wrestling", "Wrestling", SportCategory.COMBAT_MIND, bpmAndCaloriesOnly, met = 6.0, subLabel = "Combat Sport", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 47))

        // ── Dance & Recreation ────────────────────────────────────────────────
        add(SportModeSpec("dance", "Dance", SportCategory.DANCE_REC, cardioStepsOnly, met = 5.5, subLabel = "Dance Cardio", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 16))
        add(SportModeSpec("zumba", "Zumba", SportCategory.DANCE_REC, cardioStepsOnly, met = 7.0, subLabel = "Dance Cardio", usesGps = false, usesSteps = true, isCardio = true, isIndoor = true, exerciseTypeCode = 16))
        add(SportModeSpec("gymnastics", "Gymnastics", SportCategory.DANCE_REC, bpmAndCaloriesOnly, met = 4.5, subLabel = "Indoor", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 34))
        add(SportModeSpec("skateboarding", "Skateboarding", SportCategory.DANCE_REC, cardioDistanceNoSteps, met = 5.0, subLabel = "Outdoor", usesGps = true, usesSteps = false, exerciseTypeCode = 65))
        add(SportModeSpec("frisbee", "Frisbee", SportCategory.DANCE_REC, cardioStepsOnly, met = 4.5, subLabel = "Outdoor", usesGps = true, usesSteps = true, exerciseTypeCode = 29))
        add(SportModeSpec("parkour", "Parkour", SportCategory.DANCE_REC, walkRunMetrics, met = 8.5, subLabel = "Outdoor Cardio", usesGps = true, usesSteps = true, isCardio = true, exerciseTypeCode = 0))

        // ── Indoor Games & Tabletop ───────────────────────────────────────────
        add(SportModeSpec("chess", "Chess", SportCategory.INDOOR_GAMES, bpmAndCaloriesOnly, met = 1.5, subLabel = "Indoor Game", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 0))
        add(SportModeSpec("checkers", "Checkers", SportCategory.INDOOR_GAMES, bpmAndCaloriesOnly, met = 1.4, subLabel = "Indoor Game", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 0))
        add(SportModeSpec("board_games", "Board Games", SportCategory.INDOOR_GAMES, bpmAndCaloriesOnly, met = 1.5, subLabel = "Indoor Game", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 0))
        add(SportModeSpec("carrom", "Carrom", SportCategory.INDOOR_GAMES, bpmAndCaloriesOnly, met = 1.8, subLabel = "Indoor Game", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 0))
        add(SportModeSpec("card_games", "Card Games", SportCategory.INDOOR_GAMES, bpmAndCaloriesOnly, met = 1.4, subLabel = "Indoor Game", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 0))
        add(SportModeSpec("billiards", "Billiards / Pool", SportCategory.INDOOR_GAMES, cardioStepsOnly, met = 2.5, subLabel = "Indoor Game", usesGps = false, usesSteps = true, isIndoor = true, exerciseTypeCode = 0))
        add(SportModeSpec("darts", "Darts", SportCategory.INDOOR_GAMES, cardioStepsOnly, met = 2.5, subLabel = "Indoor Game", usesGps = false, usesSteps = true, isIndoor = true, exerciseTypeCode = 0))
        add(SportModeSpec("archery", "Archery", SportCategory.INDOOR_GAMES, bpmAndCaloriesOnly, met = 3.5, subLabel = "Target Sport", usesGps = false, usesSteps = false, exerciseTypeCode = 0))
        add(SportModeSpec("esports", "Esports / Gaming", SportCategory.INDOOR_GAMES, bpmAndCaloriesOnly, met = 1.4, subLabel = "Indoor Game", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 0))
        add(SportModeSpec("table_football", "Foosball", SportCategory.INDOOR_GAMES, bpmAndCaloriesOnly, met = 2.8, subLabel = "Indoor Game", usesGps = false, usesSteps = false, isIndoor = true, exerciseTypeCode = 0))

        // ── Drive & Travel ────────────────────────────────────────────────────
        add(SportModeSpec("driving", "Driving", SportCategory.TRAVEL_COMMUTE, cardioDistanceNoSteps, met = 1.5, subLabel = "GPS Route", usesGps = true, usesSteps = false, exerciseTypeCode = 0))
        add(SportModeSpec("motorbike", "Motorbike Riding", SportCategory.TRAVEL_COMMUTE, cardioDistanceNoSteps, met = 2.5, subLabel = "GPS Route", usesGps = true, usesSteps = false, exerciseTypeCode = 0))
        add(SportModeSpec("scooter", "Scooter Ride", SportCategory.TRAVEL_COMMUTE, cardioDistanceNoSteps, met = 2.2, subLabel = "GPS Route", usesGps = true, usesSteps = false, exerciseTypeCode = 0))
        add(SportModeSpec("strolling", "Casual Stroll", SportCategory.TRAVEL_COMMUTE, walkRunMetrics, met = 2.8, subLabel = "Outdoor", usesGps = true, usesSteps = true, exerciseTypeCode = 79))
    }

    /** Exact 2×2 Quick Start cards matching the Sports mode UI. */
    val featuredModes: List<SportModeSpec> = listOfNotNull(
        findById("walking"),
        findById("running"),
        findById("cycling"),
        findById("hiking")
    )

    val browseModes: List<SportModeSpec> = allModes.filterNot { spec ->
        spec.id in setOf("walking", "running", "cycling", "hiking")
    }

    fun findById(id: String): SportModeSpec? = allModes.firstOrNull { it.id == id }

    fun filter(
        query: String,
        category: SportCategory?
    ): List<SportModeSpec> {
        val trimmed = query.trim().lowercase()
        return allModes.filter { spec ->
            val catOk = category == null || spec.category == category
            val qOk = trimmed.isEmpty() ||
                spec.label.lowercase().contains(trimmed) ||
                spec.subLabel.lowercase().contains(trimmed) ||
                spec.category.label.lowercase().contains(trimmed)
            catOk && qOk
        }
    }

    fun filterByShortcut(
        query: String,
        shortcut: SportShortcut,
        includeQuickStartInAll: Boolean = false
    ): List<SportModeSpec> {
        val trimmed = query.trim().lowercase()
        val base = if (shortcut == SportShortcut.ALL && trimmed.isEmpty() && !includeQuickStartInAll) {
            browseModes
        } else {
            allModes
        }
        return base.filter { spec ->
            val matchesShortcut = when (shortcut) {
                SportShortcut.ALL -> true
                SportShortcut.OUTDOOR -> spec.usesGps || spec.category == SportCategory.OUTDOOR_CARDIO
                SportShortcut.INDOOR -> spec.isIndoor
                SportShortcut.CARDIO -> spec.isCardio
                SportShortcut.MIND_BODY -> spec.category == SportCategory.COMBAT_MIND
                SportShortcut.WATER_SNOW -> spec.category == SportCategory.WATER_SNOW
                SportShortcut.BALL_RACKET -> spec.category == SportCategory.BALL_RACKET
                SportShortcut.GAMES -> spec.category == SportCategory.INDOOR_GAMES
                SportShortcut.DRIVE -> spec.category == SportCategory.TRAVEL_COMMUTE
            }
            val matchesQuery = trimmed.isEmpty() ||
                spec.label.lowercase().contains(trimmed) ||
                spec.subLabel.lowercase().contains(trimmed) ||
                spec.category.label.lowercase().contains(trimmed)
            matchesShortcut && matchesQuery
        }
    }

    /**
     * Stride length in meters estimated from user height (standard biomechanics ratio).
     */
    fun estimateStrideMeters(heightCm: Double, isRunning: Boolean): Double {
        val safeHeightCm = heightCm.coerceIn(110.0, 230.0)
        val factor = if (isRunning) 0.65 else 0.414
        return (safeHeightCm * factor) / 100.0
    }

    /**
     * Active calories burned (kcal) via Compendium MET formula:
     * kcal = MET * weightKg * durationHours
     */
    fun estimateCaloriesKcal(
        met: Double,
        weightKg: Double,
        elapsedSeconds: Long
    ): Double {
        if (elapsedSeconds <= 0L) return 0.0
        val safeWeight = weightKg.coerceIn(25.0, 250.0)
        val hours = elapsedSeconds.toDouble() / 3600.0
        return (met * safeWeight * hours).coerceAtLeast(0.0)
    }

    fun formatElapsedTimer(elapsedSeconds: Long): String {
        val safe = elapsedSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    fun formatDistanceValueOnly(meters: Double, unitSystem: UnitSystem): Pair<String, String> {
        return if (unitSystem == UnitSystem.IMPERIAL) {
            val miles = meters / 1609.344
            "%.2f".format(miles) to "mi"
        } else {
            val km = meters / 1000.0
            "%.2f".format(km) to "km"
        }
    }

    fun formatStepsLabel(count: Long): String = String.format("%,d", count.coerceAtLeast(0L))

    fun formatCaloriesWhole(kcal: Double): String = kcal.roundToInt().coerceAtLeast(0).toString()
}
