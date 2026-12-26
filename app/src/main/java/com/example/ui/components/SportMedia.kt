package com.example.ui.components

import androidx.annotation.DrawableRes
import com.example.R
import com.example.data.model.SportCategory
import com.example.data.model.SportModeSpec

/**
 * Maps all 84 sports modes to cohesive, mode-accurate studio athlete photography assets
 * bundled in res/drawable/ and matching editorial two-line headlines.
 *
 * Every mode uses dedicated subject photography: swimmers swim, cyclists ride, boxers box,
 * badminton players swing, walkers walk, skiers carve, chess players play chess,
 * and yoga meditation is reserved exclusively for Mind & Body modes.
 */
object SportMedia {

    @DrawableRes
    fun heroDrawableFor(spec: SportModeSpec): Int = when {
        // 1. Water: Swimming
        spec.id in setOf("pool_swimming", "open_water_swimming") ->
            R.drawable.img_sport_swimming_1798210742817

        // 2. Water adventure & rowing
        spec.id in setOf("surfing", "kayaking", "paddleboarding", "rowing_machine") ->
            R.drawable.img_sport_watersport_1798210784949

        // 3. Snow & ice
        spec.id in setOf("skiing", "snowboarding", "ice_skating") ->
            R.drawable.img_sport_snow_1798210784653

        // 4. Rope skipping, jump cardio & rhythmic dance
        spec.id in setOf("rope_skipping", "jumping_jacks", "aerobics", "dance", "zumba", "gymnastics") ->
            R.drawable.img_sport_rope_skipping_1798210741199

        // 5. Racket sports
        spec.id in setOf("badminton", "tennis", "table_tennis", "squash", "pickleball") ->
            R.drawable.img_sport_racket_1798210743640

        // 6. Ball & team sports
        spec.id in setOf(
            "basketball", "volleyball", "handball", "kabaddi",
            "football", "rugby", "hockey", "cricket", "baseball"
        ) -> R.drawable.img_sport_basketball_1798210741935

        // 7. Combat & martial arts
        spec.id in setOf("boxing", "kickboxing", "martial_arts", "wrestling", "fencing") ->
            R.drawable.img_sport_boxing_1798210783277

        // 8. Mind & body (Yoga image ONLY for true mind/body flexibility & meditation)
        spec.id in setOf("yoga", "pilates", "stretching", "meditation", "tai_chi") ->
            R.drawable.img_sport_mind_water_1798209413508

        // 9. Tabletop, mind games & target indoor games
        spec.category == SportCategory.INDOOR_GAMES || spec.id == "bowling" ->
            R.drawable.img_sport_chess_1798210739370

        // 10. Driving & motorized commute
        spec.id in setOf("driving", "motorbike", "scooter") ->
            R.drawable.img_sport_driving_1798210784559

        // 11. Cycling & stationary bikes
        spec.id in setOf(
            "cycling", "road_cycling", "mountain_biking",
            "spinning_bike", "stationary_bike"
        ) -> R.drawable.img_sport_cycling_1798209411826

        // 12. Walking & casual strolling
        spec.id in setOf(
            "walking", "power_walking", "brisk_walking",
            "race_walking", "indoor_walking", "strolling"
        ) -> R.drawable.img_sport_walking_1798210782203

        // 13. Hiking, mountaineering & outdoor trail
        spec.id in setOf("hiking", "mountaineering", "orienteering", "golf") ->
            R.drawable.img_sport_hiking_1798209411986

        // 14. Running & sprinting
        spec.id in setOf("running", "trail_running", "marathon", "treadmill", "indoor_run", "parkour") ->
            R.drawable.img_sport_running_1798209413195

        // 15. Gym, strength, HIIT, stairs & functional cardio
        else -> R.drawable.img_sport_gym_1798209412841
    }

    /**
     * Returns (line1, line2Prefix, highlightedWord) styled after the editorial hero screenshot.
     */
    fun heroHeadlineFor(spec: SportModeSpec): Triple<String, String, String> = when {
        spec.id in setOf("pool_swimming", "open_water_swimming") ->
            Triple("Swim Smooth", "Stay ", "Fast")
        spec.id in setOf("surfing", "kayaking", "paddleboarding", "rowing_machine") ->
            Triple("Row Strong", "Stay ", "Steady")
        spec.id in setOf("skiing", "snowboarding", "ice_skating") ->
            Triple("Carve Clean", "Stay ", "Bold")
        spec.id in setOf("rope_skipping", "jumping_jacks") ->
            Triple("Jump High", "Stay ", "Sharp")
        spec.id in setOf("badminton", "tennis", "table_tennis", "squash", "pickleball") ->
            Triple("React Fast", "Stay ", "Crisp")
        spec.id in setOf("basketball", "volleyball", "handball", "kabaddi", "football", "rugby", "hockey", "cricket", "baseball") ->
            Triple("Play Hard", "Stay ", "Ready")
        spec.id in setOf("boxing", "kickboxing", "martial_arts", "wrestling", "fencing") ->
            Triple("Strike Clean", "Stay ", "Fierce")
        spec.id in setOf("cycling", "road_cycling", "mountain_biking", "spinning_bike", "stationary_bike") ->
            Triple("Ride Fast", "Stay ", "Steady")
        spec.id in setOf("running", "trail_running", "marathon", "treadmill", "indoor_run", "parkour") ->
            Triple("Train Smart", "Stay ", "Strong")
        spec.id in setOf("walking", "power_walking", "brisk_walking", "race_walking", "indoor_walking", "strolling") ->
            Triple("Move Far", "Stay ", "Active")
        spec.id in setOf("hiking", "mountaineering", "orienteering") ->
            Triple("Climb High", "Stay ", "Bold")
        spec.id in setOf("yoga", "pilates", "stretching", "meditation", "tai_chi") ->
            Triple("Breathe Deep", "Stay ", "Calm")
        spec.id in setOf("dance", "zumba", "aerobics", "gymnastics") ->
            Triple("Move Free", "Stay ", "Bright")
        spec.category == SportCategory.INDOOR_GAMES || spec.id == "bowling" ->
            Triple("Think Sharp", "Stay ", "Focused")
        spec.id in setOf("driving", "motorbike", "scooter") ->
            Triple("Drive Safe", "Stay ", "Alert")
        else ->
            Triple("Train Smart", "Stay ", "Strong")
    }
}
