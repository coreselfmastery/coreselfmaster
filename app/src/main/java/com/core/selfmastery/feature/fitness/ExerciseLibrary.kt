package com.core.selfmastery.feature.fitness

/**
 * The exercise library: 16 categories, 64 movements with real instructions.
 * Difficulty: Beginner / Intermediate / Advanced.
 *
 * Every entry is a real, widely-taught bodyweight or minimal-equipment
 * movement with standard, safety-first instructions. No medical claims.
 */
data class Exercise(
    val id: String,
    val name: String,
    val category: String,
    val muscles: String,
    val equipment: String,
    val difficulty: String, // Beginner / Intermediate / Advanced
    val defaultSets: Int,
    val defaultReps: Int,
    val restSec: Int,
    val instructions: String,
)

object Categories {
    const val STRENGTH = "Strength"
    const val BODYWEIGHT = "Bodyweight"
    const val CALISTHENICS = "Calisthenics"
    const val CARDIO = "Cardio"
    const val HIIT = "HIIT"
    const val CORE = "Core"
    const val LEGS = "Legs"
    const val CHEST = "Chest"
    const val BACK = "Back"
    const val SHOULDERS = "Shoulders"
    const val ARMS = "Arms"
    const val MOBILITY = "Mobility"
    const val STRETCHING = "Stretching"
    const val YOGA = "Yoga"
    const val COMBAT = "Combat"
    const val RECOVERY = "Recovery"

    /** Display order for filter chips. */
    val ALL = listOf(
        STRENGTH, BODYWEIGHT, CALISTHENICS, CARDIO, HIIT, CORE, LEGS, CHEST,
        BACK, SHOULDERS, ARMS, MOBILITY, STRETCHING, YOGA, COMBAT, RECOVERY,
    )
}

object Difficulty {
    const val BEGINNER = "Beginner"
    const val INTERMEDIATE = "Intermediate"
    const val ADVANCED = "Advanced"
    val ALL = listOf(BEGINNER, INTERMEDIATE, ADVANCED)
}

object ExerciseLibrary {

    val ALL: List<Exercise> = listOf(
        // ------------------------------------------------------------------
        // STRENGTH
        // ------------------------------------------------------------------
        Exercise("pushup", "Push-ups", Categories.STRENGTH, "Chest, triceps, shoulders", "None", Difficulty.BEGINNER, 3, 12, 60,
            "Hands under shoulders, body rigid from head to heels. Lower with control until chest is a fist from the floor; press up fully. Keep the core braced — no sagging hips."),
        Exercise("squat", "Bodyweight squats", Categories.STRENGTH, "Quads, glutes, core", "None", Difficulty.BEGINNER, 4, 15, 60,
            "Feet shoulder-width. Sit back and down like reaching for a low stool, knees tracking over toes. Full depth if mobility allows; drive up through the heels."),
        Exercise("glute_bridge", "Glute bridge", Categories.STRENGTH, "Glutes, hamstrings", "Mat", Difficulty.BEGINNER, 3, 15, 45,
            "On your back, knees bent. Drive hips up by squeezing the glutes until the body is a straight line; hold one second at the top."),
        Exercise("wall_sit", "Wall sit", Categories.STRENGTH, "Quads, endurance", "Wall", Difficulty.BEGINNER, 3, 40, 45,
            "Back flat against a wall, thighs parallel to the floor, knees at 90 degrees. Hold. Breathe."),
        Exercise("single_leg_deadlift", "Single-leg deadlift", Categories.STRENGTH, "Hamstrings, glutes, balance", "None", Difficulty.INTERMEDIATE, 3, 8, 60,
            "Stand on one leg, hinge at the hips and reach the opposite hand toward the floor while the free leg extends behind. Keep the hips square; return by squeezing the standing glute."),
        Exercise("nordic_curl_negative", "Nordic curl negatives", Categories.STRENGTH, "Hamstrings", "Partner or anchor", Difficulty.ADVANCED, 3, 5, 90,
            "Kneel with ankles anchored. Lower the torso forward as slowly as possible, resisting with the hamstrings. Catch yourself with the hands, push back up lightly, reset."),

        // ------------------------------------------------------------------
        // BODYWEIGHT
        // ------------------------------------------------------------------
        Exercise("incline_pushup", "Incline push-ups", Categories.BODYWEIGHT, "Chest, triceps", "Bench or chair", Difficulty.BEGINNER, 3, 10, 60,
            "Hands on an elevated surface. The higher the surface, the easier. Same rigid body line; lower chest to the edge."),
        Exercise("lunge", "Lunges", Categories.BODYWEIGHT, "Quads, glutes, balance", "None", Difficulty.BEGINNER, 3, 10, 60,
            "Step forward, lower until both knees make ~90 degrees, back knee hovering. Push back to standing. Alternate legs."),
        Exercise("dip", "Chair dips", Categories.BODYWEIGHT, "Triceps, chest", "Chair or bench", Difficulty.BEGINNER, 3, 10, 60,
            "Hands on the edge behind you, legs forward. Lower until elbows reach ~90 degrees, press back up. Shoulders stay down and back."),
        Exercise("calf_raise", "Calf raises", Categories.BODYWEIGHT, "Calves", "None (a step helps)", Difficulty.BEGINNER, 3, 20, 30,
            "Rise to the balls of the feet, pause at the top, lower slowly below the step edge for a full stretch."),
        Exercise("step_up", "Step-ups", Categories.BODYWEIGHT, "Quads, glutes", "Sturdy step", Difficulty.BEGINNER, 3, 12, 45,
            "Place one foot fully on the step, drive up through the heel without pushing off the back foot. Lower with control; complete all reps, then switch sides."),
        Exercise("sit_to_stand", "Sit-to-stands", Categories.BODYWEIGHT, "Legs, elders-friendly", "Chair", Difficulty.BEGINNER, 3, 10, 45,
            "Sit on a chair, stand up fully without using the hands when possible, sit back down slowly. A gentle strength starter."),

        // ------------------------------------------------------------------
        // CALISTHENICS
        // ------------------------------------------------------------------
        Exercise("pullup", "Pull-ups", Categories.CALISTHENICS, "Back, biceps, grip", "Bar", Difficulty.ADVANCED, 4, 6, 90,
            "Dead hang, shoulders engaged before pulling. Drive elbows to the floor, chin over the bar, lower with control. Use negatives or bands if needed."),
        Exercise("pike_pushup", "Pike push-ups", Categories.CALISTHENICS, "Shoulders, triceps", "None", Difficulty.INTERMEDIATE, 3, 8, 75,
            "Hips high in a V shape. Bend the elbows to lower the crown of the head toward the floor, then press up. A step toward handstand push-ups."),
        Exercise("chinup", "Chin-ups", Categories.CALISTHENICS, "Biceps, back", "Bar", Difficulty.ADVANCED, 3, 6, 90,
            "Underhand grip, shoulder-width. Pull until the chin clears the bar, keep the chest proud, lower fully. Easier on the biceps than pull-ups."),
        Exercise("australian_row", "Australian rows", Categories.CALISTHENICS, "Back, rear shoulders", "Low bar or table edge", Difficulty.INTERMEDIATE, 3, 10, 75,
            "Lie under a low bar, chest to the bar, body straight. Pull the sternum to the bar, squeeze the shoulder blades, lower with control."),
        Exercise("dip_bar", "Parallel bar dips", Categories.CALISTHENICS, "Chest, triceps", "Parallel bars", Difficulty.ADVANCED, 3, 6, 90,
            "Support position on bars, shoulders down. Lean slightly forward, lower until shoulders dip below elbows, press to lockout. Keep ribs down."),
        Exercise("archer_pushup", "Archer push-ups", Categories.CALISTHENICS, "Chest, one-arm strength", "None", Difficulty.ADVANCED, 3, 5, 90,
            "Wide hands; lower toward one hand while the other arm straightens out to the side. Press back to center; alternate sides."),
        Exercise("muscle_up_drill", "Muscle-up transition drills", Categories.CALISTHENICS, "Full upper body", "Bar", Difficulty.ADVANCED, 3, 3, 120,
            "From a high pull-up position (chest to bar), practice the transition: pull the elbows back and up, then press out over the bar. Use bands to assist."),

        // ------------------------------------------------------------------
        // CARDIO
        // ------------------------------------------------------------------
        Exercise("jumping_jack", "Jumping jacks", Categories.CARDIO, "Full body, warm-up", "None", Difficulty.BEGINNER, 3, 30, 30,
            "Jump feet wide while raising the arms overhead; jump back in. Stay light on the feet. Excellent warm-up."),
        Exercise("high_knees", "High knees", Categories.CARDIO, "Quads, calves, cardio", "None", Difficulty.BEGINNER, 3, 30, 30,
            "Run in place, driving the knees to hip height. Tall posture, quick contacts with the floor, arms driving."),
        Exercise("march_in_place", "March in place", Categories.CARDIO, "Light cardio, warm-up", "None", Difficulty.BEGINNER, 2, 60, 20,
            "March with purpose, swinging the arms. A joint-friendly way to raise the heart rate — good first exercise of the day."),
        Exercise("burpee", "Burpees", Categories.CARDIO, "Full body", "None", Difficulty.INTERMEDIATE, 3, 10, 75,
            "Squat, kick back to a plank, optional push-up, jump feet in, jump up. Land soft. Pace yourself — form over speed."),
        Exercise("shadow_jog", "Jog in place", Categories.CARDIO, "Cardio base", "None", Difficulty.BEGINNER, 3, 60, 30,
            "Jog on the spot at a conversational pace. Land mid-foot, stay relaxed through the shoulders."),
        Exercise("stair_climb", "Stair climbs", Categories.CARDIO, "Legs, cardio", "Stairs", Difficulty.BEGINNER, 3, 45, 45,
            "Climb stairs at a steady pace, one or two steps at a time as strength allows. Use the rail if needed; descend carefully."),

        // ------------------------------------------------------------------
        // HIIT
        // ------------------------------------------------------------------
        Exercise("mountain_climber", "Mountain climbers", Categories.HIIT, "Core, shoulders", "None", Difficulty.BEGINNER, 3, 20, 45,
            "From a plank, drive knees toward the chest alternately at a controlled tempo. Hips stay low and level."),
        Exercise("squat_jump", "Squat jumps", Categories.HIIT, "Legs, power", "None", Difficulty.INTERMEDIATE, 3, 10, 60,
            "Quarter-to-half squat, explode upward, land soft with the knees tracking out. Reset between reps; stop when power drops."),
        Exercise("skater_hops", "Skater hops", Categories.HIIT, "Legs, lateral power", "None", Difficulty.INTERMEDIATE, 3, 16, 45,
            "Bound side to side, landing on one leg with a soft knee, the other leg swinging behind. Stabilize each landing."),
        Exercise("plank_jack", "Plank jacks", Categories.HIIT, "Core, shoulders", "None", Difficulty.INTERMEDIATE, 3, 16, 45,
            "From a high plank, jump both feet wide, then back in. Hips stay level; smaller jumps keep the core honest."),
        Exercise("burpee_tuck", "Burpee + tuck jump", Categories.HIIT, "Full body, power", "None", Difficulty.ADVANCED, 3, 8, 90,
            "Standard burpee, but the jump finishes with knees tucked to the chest. Land soft, absorb through the hips. High cost, high reward."),
        Exercise("sprint_intervals", "Sprint intervals", Categories.HIIT, "Cardio, speed", "Space", Difficulty.ADVANCED, 6, 20, 90,
            "20 seconds near-maximal effort (run, or in-place high knees), then 90 seconds easy walking. Warm up thoroughly first."),

        // ------------------------------------------------------------------
        // CORE
        // ------------------------------------------------------------------
        Exercise("plank", "Plank", Categories.CORE, "Abs, shoulders, back", "Mat", Difficulty.BEGINNER, 3, 30, 45,
            "Forearms down, body rigid. Squeeze glutes and abs; breathe steadily. Hold for the target seconds without hip sag."),
        Exercise("dead_bug", "Dead bug", Categories.CORE, "Deep abs", "Mat", Difficulty.BEGINNER, 3, 10, 45,
            "On your back, arms and knees up at 90 degrees. Extend opposite arm and leg slowly while the lower back stays glued to the floor."),
        Exercise("superman", "Superman holds", Categories.CORE, "Lower back, glutes", "Mat", Difficulty.BEGINNER, 3, 12, 45,
            "Face down, arms forward. Lift arms, chest and legs off the floor; hold two seconds; lower with control."),
        Exercise("high_plank_reach", "Plank shoulder taps", Categories.CORE, "Abs, shoulders, stability", "None", Difficulty.INTERMEDIATE, 3, 16, 45,
            "From a high plank, tap the opposite shoulder one hand at a time. Fight the hip rotation."),
        Exercise("side_plank", "Side plank", Categories.CORE, "Obliques", "Mat", Difficulty.INTERMEDIATE, 3, 20, 45,
            "Stack feet, forearm under shoulder, lift the hips into a straight line. Top hand on the hip or reaching skyward. Repeat on both sides."),
        Exercise("hollow_hold", "Hollow hold", Categories.CORE, "Whole abdominal wall", "Mat", Difficulty.ADVANCED, 3, 20, 60,
            "Lie down, press the lower back into the floor, lift shoulders and legs slightly. The lower back never leaves the floor; tuck more if it does."),
        Exercise("bicycle_crunch", "Bicycle crunches", Categories.CORE, "Obliques, abs", "Mat", Difficulty.INTERMEDIATE, 3, 16, 45,
            "On your back, alternate bringing the opposite elbow toward the opposite knee while extending the other leg. Slow beats fast."),

        // ------------------------------------------------------------------
        // LEGS
        // ------------------------------------------------------------------
        Exercise("bulgarian_split_squat", "Bulgarian split squats", Categories.LEGS, "Quads, glutes", "Bench", Difficulty.INTERMEDIATE, 3, 8, 75,
            "Rear foot on a bench, front foot far enough forward to lunge straight down. Torso tall; drive up through the front heel."),
        Exercise("pistol_squat_negative", "Pistol squat negatives", Categories.LEGS, "Quads, balance", "None", Difficulty.ADVANCED, 3, 4, 90,
            "Stand on one leg, extend the other forward. Lower slowly on one leg as deep as control allows; use the hands to assist back up."),
        Exercise("glute_kickback", "Quadruped kickbacks", Categories.LEGS, "Glutes", "Mat", Difficulty.BEGINNER, 3, 12, 45,
            "On all fours, drive one heel toward the ceiling by squeezing the glute — no lower-back arching. Controlled beats high."),
        Exercise("calf_raise_single", "Single-leg calf raises", Categories.LEGS, "Calves", "Step", Difficulty.INTERMEDIATE, 3, 12, 45,
            "One foot on a step, rise to the ball of the foot, pause, lower to a deep stretch. Hold a wall for balance only."),
        Exercise("lateral_lunge", "Lateral lunges", Categories.LEGS, "Adductors, glutes", "None", Difficulty.INTERMEDIATE, 3, 10, 60,
            "Step wide to one side, sit the hips back over that foot while the other leg stays straight. Push back to standing; alternate."),
        Exercise("isometric_squat", "Isometric squat hold", Categories.LEGS, "Quads", "None", Difficulty.INTERMEDIATE, 3, 30, 60,
            "Sink to a half squat and hold, thighs burning, spine neutral. Breathe through it; end before form breaks."),

        // ------------------------------------------------------------------
        // CHEST
        // ------------------------------------------------------------------
        Exercise("wide_pushup", "Wide push-ups", Categories.CHEST, "Outer chest", "None", Difficulty.INTERMEDIATE, 3, 10, 60,
            "Hands wider than shoulders. Lower the chest between the hands, elbows at ~45 degrees from the torso; press up."),
        Exercise("decline_pushup", "Decline push-ups", Categories.CHEST, "Upper chest, shoulders", "Bench", Difficulty.INTERMEDIATE, 3, 8, 75,
            "Feet elevated on a bench, hands on the floor. Lower the chest to the floor; the higher the feet, the harder."),
        Exercise("diamond_pushup", "Diamond push-ups", Categories.CHEST, "Inner chest, triceps", "None", Difficulty.ADVANCED, 3, 8, 75,
            "Hands together forming a diamond under the chest. Lower until the chest touches the hands, elbows brushing the ribs; press up."),
        Exercise("explosive_pushup", "Clap push-ups", Categories.CHEST, "Chest, power", "None", Difficulty.ADVANCED, 3, 5, 90,
            "Lower with control, press up explosively so the hands leave the floor, land soft with bent elbows. Only on good form, never to failure."),

        // ------------------------------------------------------------------
        // BACK
        // ------------------------------------------------------------------
        Exercise("superman_pull", "Superman pulls", Categories.BACK, "Lower back, rear delts", "Mat", Difficulty.BEGINNER, 3, 12, 45,
            "Face down, arms forward; lift the chest and pull the elbows back toward the ribs, squeezing the shoulder blades. Extend forward again."),
        Exercise("prone_ytwl", "Prone Y-T-W", Categories.BACK, "Rear shoulders, traps", "Mat", Difficulty.BEGINNER, 3, 8, 45,
            "Lying face down, lift the arms to make a Y, then a T, then a W, squeezing the shoulder blades each rep. Light and precise."),
        Exercise("doorway_row", "Doorway rows", Categories.BACK, "Lats, mid-back", "Doorway", Difficulty.BEGINNER, 3, 10, 60,
            "Grip a sturdy doorframe, lean back with a straight body, and pull the chest toward the frame. Squeeze the blades at the top."),
        Exercise("reverse_snow_angel", "Reverse snow angels", Categories.BACK, "Rear delts, upper back", "Mat", Difficulty.BEGINNER, 3, 10, 45,
            "Face down, arms at the sides. Sweep the straight arms overhead like a snow angel, thumbs up, then reverse. Keep the chest lightly lifted."),

        // ------------------------------------------------------------------
        // SHOULDERS
        // ------------------------------------------------------------------
        Exercise("pike_hold", "Pike hold", Categories.SHOULDERS, "Shoulders, stability", "None", Difficulty.INTERMEDIATE, 3, 20, 60,
            "Hips high, hands shoulder-width, weight stacked over the shoulders. Hold the inverted-V position with straight arms."),
        Exercise("wall_walk", "Wall walks", Categories.SHOULDERS, "Shoulders, handstand path", "Wall", Difficulty.ADVANCED, 3, 3, 90,
            "From a push-up position with the feet against a wall, walk the feet up and the hands toward the wall into a near-handstand; walk back down under control."),
        Exercise("arm_circles", "Arm circles", Categories.SHOULDERS, "Shoulder mobility, warm-up", "None", Difficulty.BEGINNER, 2, 20, 20,
            "Small to large circles forward, then backward, arms straight. A classic warm-up that prepares the shoulder joint."),
        Exercise("wall_handstand_hold", "Wall handstand hold", Categories.SHOULDERS, "Shoulders, core", "Wall", Difficulty.ADVANCED, 3, 20, 90,
            "Chest-to-wall or back-to-wall handstand with straight arms, ribs down, toes pointed. Build to 30 seconds over weeks."),

        // ------------------------------------------------------------------
        // ARMS
        // ------------------------------------------------------------------
        Exercise("close_pushup", "Close-grip push-ups", Categories.ARMS, "Triceps", "None", Difficulty.INTERMEDIATE, 3, 10, 60,
            "Hands directly under the chest, elbows brushing the ribs on the way down. Press to lockout; triceps do the work."),
        Exercise("bench_curl_negative", "Bench curl negatives", Categories.ARMS, "Biceps", "Bench, light dumbbell or pack", Difficulty.BEGINNER, 3, 6, 60,
            "Kneel by a bench, forearm on it with weight in hand; curl up with two hands, lower with one over 4-5 seconds. Minimal equipment bicep work."),
        Exercise("tricep_bench_dip", "Bench tricep extensions", Categories.ARMS, "Triceps", "Bench", Difficulty.INTERMEDIATE, 3, 8, 60,
            "Hands on a bench behind you, legs extended. Bend only the elbows to lower the hips, then press up. Keep the torso tall to stay on the triceps."),
        Exercise("towel_curl", "Towel curls (isometric)", Categories.ARMS, "Biceps", "Towel", Difficulty.BEGINNER, 3, 20, 30,
            "Hold a towel at both ends; one arm curls up while the other resists. Squeeze and hold at the hardest point; swap roles each set."),

        // ------------------------------------------------------------------
        // MOBILITY
        // ------------------------------------------------------------------
        Exercise("stretch_cat_cow", "Cat-cow", Categories.MOBILITY, "Spine", "Mat", Difficulty.BEGINNER, 2, 10, 15,
            "On all fours, alternate arching the spine (cow) and rounding it (cat) with the breath. Slow and smooth."),
        Exercise("hip_circles", "Hip circles", Categories.MOBILITY, "Hips", "None", Difficulty.BEGINNER, 2, 10, 20,
            "Hands on hips or a wall; make slow, large circles with one knee — forward, out, back, in. Swap direction and leg."),
        Exercise("thoracic_rotation", "Thoracic rotations", Categories.MOBILITY, "Upper spine", "Mat", Difficulty.BEGINNER, 2, 8, 20,
            "On all fours, one hand behind the head; rotate the elbow up toward the ceiling, following with the eyes. Move only the upper back."),
        Exercise("ankle_mobility", "Ankle rocks", Categories.MOBILITY, "Ankles", "Wall", Difficulty.BEGINNER, 2, 12, 20,
            "Hands on a wall, one foot forward; drive the knee over the toes while the heel stays down. Improves squat depth."),
        Exercise("shoulder_dislocates", "Broom shoulder passes", Categories.MOBILITY, "Shoulders", "Broom or towel", Difficulty.INTERMEDIATE, 2, 10, 30,
            "Hold a broom wide in front; pass it overhead and behind, then reverse. Go only as wide as needed — no pain, ever."),
        Exercise("worlds_greatest", "World's greatest stretch", Categories.MOBILITY, "Hips, thoracic, hamstrings", "None", Difficulty.INTERMEDIATE, 2, 6, 30,
            "Deep lunge, drop the same-side elbow toward the instep, then rotate that arm to the ceiling. One rep opens nearly everything."),

        // ------------------------------------------------------------------
        // STRETCHING
        // ------------------------------------------------------------------
        Exercise("stretch_hamstring", "Forward fold", Categories.STRETCHING, "Hamstrings, lower back", "None", Difficulty.BEGINNER, 2, 30, 20,
            "From standing, hinge at the hips and let the torso hang. Knees soft. Let gravity do the work; breathe into the stretch."),
        Exercise("stretch_chest", "Doorway chest stretch", Categories.STRETCHING, "Chest, shoulders", "Doorway", Difficulty.BEGINNER, 2, 30, 20,
            "Forearm on a doorframe, elbow at 90 degrees. Turn gently away until a stretch crosses the chest. Breathe."),
        Exercise("stretch_quad", "Standing quad stretch", Categories.STRETCHING, "Quads, hip flexors", "Wall", Difficulty.BEGINNER, 2, 30, 20,
            "Stand tall, pull one heel to the glute, knees together, hips forward. Hold a wall for balance."),
        Exercise("stretch_pigeon", "Figure-4 stretch", Categories.STRETCHING, "Glutes, deep hips", "Mat", Difficulty.INTERMEDIATE, 2, 40, 20,
            "On your back, ankle over the opposite knee, pull the supporting thigh toward the chest. Deep, patient breathing."),
        Exercise("stretch_childs", "Child's pose", Categories.STRETCHING, "Back, shoulders", "Mat", Difficulty.BEGINNER, 2, 45, 15,
            "Knees wide, big toes together, sit the hips back and rest the forehead down. Arms long or by the sides."),
        Exercise("stretch_neck", "Neck releases", Categories.STRETCHING, "Neck, traps", "None", Difficulty.BEGINNER, 2, 30, 15,
            "Slowly tilt the ear toward the shoulder, then rotate the chin toward the armpit — a gentle diagonal stretch. Never force."),

        // ------------------------------------------------------------------
        // YOGA
        // ------------------------------------------------------------------
        Exercise("yoga_downward_dog", "Downward dog", Categories.YOGA, "Whole back line", "Mat", Difficulty.BEGINNER, 2, 30, 20,
            "Hips high, hands shoulder-width, heels reaching down. Pedal the feet; let the head hang heavy between the arms."),
        Exercise("yoga_warrior2", "Warrior II", Categories.YOGA, "Legs, hips, focus", "Mat", Difficulty.BEGINNER, 2, 30, 20,
            "Wide stance, front knee bent over the ankle, arms parallel to the floor, gaze over the front hand. Stack the shoulders over the hips."),
        Exercise("yoga_tree", "Tree pose", Categories.YOGA, "Balance, ankles", "None", Difficulty.INTERMEDIATE, 2, 30, 20,
            "Stand on one leg, place the other foot on the inner thigh or calf (never the knee), hands at the heart or overhead. Drift is fine — keep returning."),
        Exercise("yoga_cobra", "Cobra", Categories.YOGA, "Spine, chest", "Mat", Difficulty.BEGINNER, 2, 8, 20,
            "Lie face down, hands under the shoulders, press the chest up with the elbows slightly bent, hips down. Long spine, gentle backbend."),
        Exercise("yoga_flow_sun", "Sun salutation flow", Categories.YOGA, "Whole body, breath", "Mat", Difficulty.INTERMEDIATE, 3, 5, 30,
            "One breath per movement: mountain, forward fold, half lift, plank, lower, cobra, downward dog, step or jump in, rise. Move with the breath."),

        // ------------------------------------------------------------------
        // COMBAT
        // ------------------------------------------------------------------
        Exercise("combat_jab", "Jab-cross combinations", Categories.COMBAT, "Shoulders, cardio", "None (shadow)", Difficulty.BEGINNER, 3, 30, 45,
            "Fighting stance; snap the lead hand out (jab), rotate the rear foot and hip and drive the cross. Snap every punch back to the guard."),
        Exercise("combat_knee", "Knee strikes", Categories.COMBAT, "Hips, core, cardio", "None", Difficulty.BEGINNER, 3, 20, 45,
            "From a stance, drive one knee up and forward while pulling the hands down and past it (like pulling a collar down). Swap sides."),
        Exercise("combat_footwork", "Boxer footwork drills", Categories.COMBAT, "Legs, coordination", "None", Difficulty.BEGINNER, 3, 45, 30,
            "Small steps on the balls of the feet — forward, back, left, right — never crossing the feet. Guard stays up; stay light."),
        Exercise("combat_kick", "Front kicks (shadow)", Categories.COMBAT, "Hips, legs, balance", "None", Difficulty.INTERMEDIATE, 3, 12, 60,
            "Lift the knee first, then extend the foot out from the hip and snap it back. Chamber-return on every kick; support foot pivots slightly."),
        Exercise("combat_burpee_combo", "Sprawls", Categories.COMBAT, "Full body, fight cardio", "None", Difficulty.INTERMEDIATE, 3, 12, 60,
            "From standing, drop the hands and shoot the legs back into a sprawl (chest low), hop the feet back in and stand. The grappler's burpee."),

        // ------------------------------------------------------------------
        // RECOVERY
        // ------------------------------------------------------------------
        Exercise("rec_legs_up_wall", "Legs up the wall", Categories.RECOVERY, "Legs, nervous system", "Wall", Difficulty.BEGINNER, 1, 120, 0,
            "Sit sideways against a wall, swing the legs up, lie flat. Arms wide, eyes closed. Two to five minutes of pure downshift."),
        Exercise("rec_breathing_444", "Box breathing cooldown", Categories.RECOVERY, "Nervous system", "None", Difficulty.BEGINNER, 1, 120, 0,
            "Inhale 4 seconds, hold 4, exhale 4, hold 4. Repeat for 2-5 minutes after hard sessions to shift into recovery."),
        Exercise("rec_foam_quads", "Foam roll quads", Categories.RECOVERY, "Quads, fascia", "Foam roller", Difficulty.BEGINNER, 1, 60, 0,
            "Forearm plank over the roller, roll slowly along the front of the thigh, pausing on tender spots until they soften. Breathe out on the spots."),
        Exercise("rec_foam_back", "Foam roll upper back", Categories.RECOVERY, "Thoracic spine", "Foam roller", Difficulty.BEGINNER, 1, 60, 0,
            "Roller under the shoulder blades, hands supporting the head, small rolls along the upper back. Never roll the lower back or neck."),
        Exercise("rec_walk", "Easy recovery walk", Categories.RECOVERY, "Whole body, active recovery", "None", Difficulty.BEGINNER, 1, 600, 0,
            "A 10-20 minute easy walk — conversational pace, tall posture. Movement on rest days speeds recovery more than lying still."),
    )

    private val byId = ALL.associateBy { it.id }
    fun byId(id: String): Exercise? = byId[id]

    fun byCategory(): Map<String, List<Exercise>> = ALL.groupBy { it.category }

    fun search(query: String): List<Exercise> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return ALL
        return ALL.filter {
            it.name.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.muscles.lowercase().contains(q) ||
                it.equipment.lowercase().contains(q)
        }
    }
}

data class WorkoutPlan(
    val id: String,
    val name: String,
    val focus: String,
    val level: String,
    val exerciseIds: List<String>,
    val minutes: Int,
)

object Plans {
    val ALL = listOf(
        WorkoutPlan("foundation", "Foundation", "Full body strength", Difficulty.BEGINNER,
            listOf("pushup", "squat", "plank", "glute_bridge", "jumping_jack"), 20),
        WorkoutPlan("iron_core", "Iron Core", "Core & stability", Difficulty.BEGINNER,
            listOf("plank", "dead_bug", "superman", "wall_sit", "high_plank_reach"), 18),
        WorkoutPlan("upper_push", "Upper Push", "Chest, shoulders, triceps", Difficulty.INTERMEDIATE,
            listOf("pushup", "pike_pushup", "dip", "decline_pushup"), 25),
        WorkoutPlan("upper_pull", "Upper Pull", "Back, biceps", Difficulty.INTERMEDIATE,
            listOf("pullup", "australian_row", "superman_pull", "prone_ytwl"), 25),
        WorkoutPlan("legs", "Leg Day", "Quads, glutes, calves", Difficulty.INTERMEDIATE,
            listOf("squat", "lunge", "glute_bridge", "calf_raise", "wall_sit"), 25),
        WorkoutPlan("cardio_burn", "Conditioning", "Cardio circuit", Difficulty.INTERMEDIATE,
            listOf("burpee", "mountain_climber", "jumping_jack", "high_plank_reach"), 18),
        WorkoutPlan("hiit_power", "HIIT Power", "Explosive intervals", Difficulty.ADVANCED,
            listOf("sprint_intervals", "squat_jump", "burpee_tuck", "skater_hops"), 22),
        WorkoutPlan("cali_skills", "Calisthenics Skills", "Bar work", Difficulty.ADVANCED,
            listOf("pullup", "dip_bar", "archer_pushup", "muscle_up_drill"), 28),
        WorkoutPlan("combat_condition", "Combat Conditioning", "Striking & footwork", Difficulty.INTERMEDIATE,
            listOf("combat_jab", "combat_knee", "combat_footwork", "combat_burpee_combo"), 20),
        WorkoutPlan("morning_mobility", "Morning Mobility", "Wake the body up", Difficulty.BEGINNER,
            listOf("march_in_place", "worlds_greatest", "stretch_cat_cow", "arm_circles", "yoga_downward_dog"), 12),
        WorkoutPlan("deep_stretch", "Deep Stretch", "Full-body flexibility", Difficulty.BEGINNER,
            listOf("stretch_hamstring", "stretch_pigeon", "stretch_chest", "stretch_childs", "stretch_neck"), 15),
        WorkoutPlan("recovery_day", "Recovery Day", "Active recovery", Difficulty.BEGINNER,
            listOf("rec_walk", "rec_foam_quads", "rec_foam_back", "rec_legs_up_wall", "rec_breathing_444"), 30),
    )

    fun exercisesOf(plan: WorkoutPlan): List<Exercise> =
        plan.exerciseIds.mapNotNull { ExerciseLibrary.byId(it) }
}
