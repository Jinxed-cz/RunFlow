package com.example.data.local

import com.example.data.model.ProgramSegment
import com.example.data.model.ScaledProgramPreview
import com.example.data.model.SegmentType
import com.example.data.model.TrainingMode
import com.example.data.model.TreadmillSpec
import kotlin.math.roundToInt

/**
 * Curated library of 37 built-in treadmill training templates across 6 modes:
 * - FAT_BURN (7): 4 gentle Zone 2 / joint-friendly (incl. 12-3-30) + 3 HIIT-hybrid fat-burn plans
 * - HIIT (6): high-intensity afterburn intervals (30/90 × 8, 30/60 × 10, Tabata, EMOM, Hill HIIT, 45/45)
 * - STRENGTH (6): incline & glute power (incl. 3-2-1-2 × 3 & × 4, Alpine Pyramid, Power Walk 10 %)
 * - ENDURANCE (6): threshold & pyramid (incl. 5-4-3-2-3-4-5 pyramid, long Zone 2, negative split)
 * - SPEED (6): VO2 max, fartlek, track 400 m & neuromuscular cadence drills
 * - HEALTH (6): active recovery, joint-friendly walking, comeback walk-jog & wind-down
 */
object BuiltInPrograms {

    fun defaultEntities(): List<TrainingProgramEntity> = listOf(
        // ============================================================
        // 1. HUBNUTÍ & ZÓNA 2 (4 nenáročné + 3 s HIIT = 7 šablon)
        // ============================================================
        program(
            title = "Zóna 2: Souvislé spalování 40",
            mode = TrainingMode.FAT_BURN,
            description = "[Zóna 2 • nenáročné] 40 min plynulého pohybu při 60–70 % maxima tepovky. Mírný sklon 1–2 % simuluje venkovní běh a udrží konverzační tempo.",
            defaultLevel = 2,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 4.6, 0.5),
                ProgramSegment(SegmentType.RUN, 600, 6.0, 1.5),
                ProgramSegment(SegmentType.RUN, 600, 6.2, 2.0),
                ProgramSegment(SegmentType.RUN, 600, 6.2, 1.5),
                ProgramSegment(SegmentType.RUN, 240, 6.0, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 4.2, 0.0),
            ),
        ),
        program(
            title = "Metoda 12-3-30 (Klouby v bezpečí)",
            mode = TrainingMode.FAT_BURN,
            description = "[Zóna 2 • nenáročné] Legendární šetrná alternativa bez nárazů: sklon 10–12 %, rychlost 4,8 km/h (3 míle/h) po dobu 30 minut svižné chůze.",
            defaultLevel = 2,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 120, 3.8, 4.0),
                ProgramSegment(SegmentType.HILL, 1800, 4.8, 10.0),
                ProgramSegment(SegmentType.COOLDOWN, 120, 3.6, 1.0),
            ),
        ),
        program(
            title = "Spalování tuků 30",
            mode = TrainingMode.FAT_BURN,
            description = "[Zóna 2 • nenáročné] Plynulé vlny rychlosti a lehkého sklonu v aerobní zóně pro efektivní spalování energie bez vyčerpání.",
            defaultLevel = 2,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 5.0, 0.5),
                ProgramSegment(SegmentType.RUN, 240, 7.0, 1.0),
                ProgramSegment(SegmentType.HILL, 180, 6.8, 3.0),
                ProgramSegment(SegmentType.RECOVERY, 120, 5.5, 0.5),
                ProgramSegment(SegmentType.RUN, 240, 7.5, 1.5),
                ProgramSegment(SegmentType.HILL, 180, 7.0, 3.5),
                ProgramSegment(SegmentType.RECOVERY, 120, 5.5, 0.5),
                ProgramSegment(SegmentType.RUN, 240, 7.5, 1.0),
                ProgramSegment(SegmentType.HILL, 180, 6.8, 3.0),
                ProgramSegment(SegmentType.COOLDOWN, 120, 4.5, 0.0),
            ),
        ),
        program(
            title = "Svižný výdej do kopce 35",
            mode = TrainingMode.FAT_BURN,
            description = "[Zóna 2 • nenáročné] Šetrná varianta pro klouby: stabilní svižná chůze ve sklonu 4–6,5 % výrazně zvyšuje kalorický výdej.",
            defaultLevel = 2,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 4.5, 1.0),
                ProgramSegment(SegmentType.HILL, 360, 5.2, 4.0),
                ProgramSegment(SegmentType.HILL, 360, 5.0, 6.0),
                ProgramSegment(SegmentType.RECOVERY, 180, 4.6, 2.0),
                ProgramSegment(SegmentType.HILL, 360, 5.2, 5.0),
                ProgramSegment(SegmentType.HILL, 420, 5.0, 6.5),
                ProgramSegment(SegmentType.COOLDOWN, 240, 4.2, 0.0),
            ),
        ),
        program(
            title = "Zóna 2 + HIIT finiš 35",
            mode = TrainingMode.FAT_BURN,
            description = "[Kombinace s HIIT] 20 min klidného spalování v zóně 2 nastartuje tukový metabolismus a 6× 30s/60s HIIT přidá silný afterburn.",
            defaultLevel = 2,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 4.8, 0.5))
                add(ProgramSegment(SegmentType.RUN, 1020, 6.5, 1.5))
                repeat(6) {
                    add(ProgramSegment(SegmentType.SPRINT, 30, 12.0, 1.0))
                    add(ProgramSegment(SegmentType.RECOVERY, 60, 5.2, 0.5))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 180, 4.2, 0.0))
            },
        ),
        program(
            title = "Metabolické vlny HIIT 40",
            mode = TrainingMode.FAT_BURN,
            description = "[Kombinace s HIIT] Delší aerobní bloky proložené ostrými 60–90s intervaly udrží vysoké spalování po celý trénink.",
            defaultLevel = 3,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 240, 5.0, 0.5),
                ProgramSegment(SegmentType.RUN, 300, 7.2, 1.0),
                ProgramSegment(SegmentType.SPRINT, 90, 9.8, 1.0),
                ProgramSegment(SegmentType.RECOVERY, 150, 5.6, 0.5),
                ProgramSegment(SegmentType.RUN, 300, 7.5, 2.0),
                ProgramSegment(SegmentType.SPRINT, 90, 10.2, 1.0),
                ProgramSegment(SegmentType.RECOVERY, 150, 5.6, 0.5),
                ProgramSegment(SegmentType.RUN, 300, 7.6, 2.0),
                ProgramSegment(SegmentType.SPRINT, 90, 10.5, 1.5),
                ProgramSegment(SegmentType.RECOVERY, 150, 5.6, 0.5),
                ProgramSegment(SegmentType.RUN, 300, 7.2, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 240, 4.5, 0.0),
            ),
        ),
        program(
            title = "Spalovací pyramida HIIT 30",
            mode = TrainingMode.FAT_BURN,
            description = "[Kombinace s HIIT] Stupňovaná zátěž spojuje spalování v mírném tempu s rychlými špičkami, které nastartují výdej i po doběhu.",
            defaultLevel = 3,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 5.0, 0.5),
                ProgramSegment(SegmentType.RUN, 240, 6.8, 1.0),
                ProgramSegment(SegmentType.SPRINT, 45, 11.5, 1.0),
                ProgramSegment(SegmentType.RECOVERY, 75, 5.4, 0.5),
                ProgramSegment(SegmentType.RUN, 180, 7.5, 1.5),
                ProgramSegment(SegmentType.SPRINT, 60, 12.2, 1.0),
                ProgramSegment(SegmentType.RECOVERY, 90, 5.4, 0.5),
                ProgramSegment(SegmentType.RUN, 180, 7.5, 1.5),
                ProgramSegment(SegmentType.SPRINT, 45, 12.5, 1.5),
                ProgramSegment(SegmentType.RECOVERY, 75, 5.4, 0.5),
                ProgramSegment(SegmentType.RUN, 240, 6.8, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 4.3, 0.0),
            ),
        ),

        // ============================================================
        // 2. HIIT & AFTERBURN (6 šablon)
        // ============================================================
        program(
            title = "HIIT 30/90 (8× sprint)",
            mode = TrainingMode.HIIT,
            description = "[Afterburn • 8×] Přesně podle osvědčeného schématu: 30 s sprint (85–90 % maxima) + 90 s pomalá chůze či lehký klus na vydýchání.",
            defaultLevel = 2,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 5.5, 0.5))
                repeat(8) {
                    add(ProgramSegment(SegmentType.SPRINT, 30, 13.0, 0.5))
                    add(ProgramSegment(SegmentType.RECOVERY, 90, 5.0, 0.5))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 120, 4.2, 0.0))
            },
        ),
        program(
            title = "HIIT 30/60 (10× výbušný)",
            mode = TrainingMode.HIIT,
            description = "[Afterburn • 10×] Kratší pauza pro maximální efekt po doběhu: 30 s ostrý sprint + 60 s vydýchání, opakováno 10×.",
            defaultLevel = 3,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 5.8, 0.5))
                repeat(10) {
                    add(ProgramSegment(SegmentType.SPRINT, 30, 13.5, 0.5))
                    add(ProgramSegment(SegmentType.RECOVERY, 60, 5.2, 0.5))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 150, 4.5, 0.0))
            },
        ),
        program(
            title = "Tabata běh 20/40 (12×)",
            mode = TrainingMode.HIIT,
            description = "[Afterburn • krátký] 12 rychlých mikro-intervalů (20 s naplno / 40 s odpočinek) nastartuje tep i metabolismus za pouhých 18 min.",
            defaultLevel = 3,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 5.8, 0.5))
                repeat(12) {
                    add(ProgramSegment(SegmentType.SPRINT, 20, 14.0, 0.5))
                    add(ProgramSegment(SegmentType.RECOVERY, 40, 4.8, 0.5))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 180, 4.2, 0.0))
            },
        ),
        program(
            title = "EMOM sprinty 12×1 min",
            mode = TrainingMode.HIIT,
            description = "[Výbušnost] Každou minutu vyrazte na 20 s silného tempa a zbylých 40 s plynule vyklusávejte. Ideální pro nabitý den.",
            defaultLevel = 2,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 5.5, 0.5))
                repeat(12) {
                    add(ProgramSegment(SegmentType.SPRINT, 20, 12.8, 1.0))
                    add(ProgramSegment(SegmentType.RECOVERY, 40, 5.2, 0.5))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 180, 4.2, 0.0))
            },
        ),
        program(
            title = "HIIT do kopce 30/90 (8×)",
            mode = TrainingMode.HIIT,
            description = "[Šetrný HIIT] Explozivní 30s výstupy do sklonu 6–8 % šetří klouby před tvrdými nárazy a budují obrovskou sílu nohou.",
            defaultLevel = 2,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 5.0, 1.0))
                repeat(8) { idx ->
                    val inc = if (idx < 4) 6.5 else 8.0
                    add(ProgramSegment(SegmentType.HILL, 30, 9.2, inc))
                    add(ProgramSegment(SegmentType.RECOVERY, 90, 4.8, 1.0))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 180, 4.2, 0.0))
            },
        ),
        program(
            title = "Dvojitý afterburn 45/45 (10×)",
            mode = TrainingMode.HIIT,
            description = "[Náročný HIIT] Poměr 1:1 (45 s vysoké tempo / 45 s klus) prověří anaerobní kapacitu i mentální odolnost.",
            defaultLevel = 4,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 6.0, 0.5))
                repeat(10) {
                    add(ProgramSegment(SegmentType.SPRINT, 45, 12.5, 1.0))
                    add(ProgramSegment(SegmentType.RECOVERY, 45, 5.6, 0.5))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 180, 4.5, 0.0))
            },
        ),

        // ============================================================
        // 3. KOPCE & SÍLA (6 šablon)
        // ============================================================
        program(
            title = "Kopcovitý blok 3-2-1-2 (3×)",
            mode = TrainingMode.STRENGTH,
            description = "[Stálé tempo • sklon] 3 min 2 % → 2 min 5 % → 1 min 8–10 % → 2 min 1 % odpočinek. Celý blok 3× pro hýždě a zadní stehna.",
            defaultLevel = 2,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 5.2, 1.0))
                repeat(3) {
                    add(ProgramSegment(SegmentType.HILL, 180, 6.2, 2.0))
                    add(ProgramSegment(SegmentType.HILL, 120, 6.2, 5.0))
                    add(ProgramSegment(SegmentType.HILL, 60, 6.2, 8.5))
                    add(ProgramSegment(SegmentType.RECOVERY, 120, 6.0, 1.0))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 180, 4.5, 0.0))
            },
        ),
        program(
            title = "Kopcovitý blok 3-2-1-2 (4×)",
            mode = TrainingMode.STRENGTH,
            description = "[Stálé tempo • 4×] Prodloužená silová varianta: 4 kola sklonů 2 % → 5 % → 9,5 % → 1 % s minimálními nárazy na klouby.",
            defaultLevel = 3,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 5.4, 1.0))
                repeat(4) {
                    add(ProgramSegment(SegmentType.HILL, 180, 6.4, 2.0))
                    add(ProgramSegment(SegmentType.HILL, 120, 6.4, 5.0))
                    add(ProgramSegment(SegmentType.HILL, 60, 6.2, 9.5))
                    add(ProgramSegment(SegmentType.RECOVERY, 120, 6.0, 1.0))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 180, 4.6, 0.0))
            },
        ),
        program(
            title = "Alpská pyramida 30",
            mode = TrainingMode.STRENGTH,
            description = "Postupné stoupání sklonu až k vrcholu (8–10 %) a plynulý sestup dolů. Perfektní simulace horského výšlapu.",
            defaultLevel = 3,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 5.2, 1.0),
                ProgramSegment(SegmentType.HILL, 180, 6.5, 2.5),
                ProgramSegment(SegmentType.HILL, 180, 6.3, 4.5),
                ProgramSegment(SegmentType.HILL, 180, 6.0, 6.5),
                ProgramSegment(SegmentType.HILL, 180, 5.8, 8.5),
                ProgramSegment(SegmentType.HILL, 180, 6.0, 6.5),
                ProgramSegment(SegmentType.HILL, 180, 6.3, 4.5),
                ProgramSegment(SegmentType.HILL, 180, 6.5, 2.5),
                ProgramSegment(SegmentType.COOLDOWN, 180, 4.8, 0.0),
            ),
        ),
        program(
            title = "Power Walk 10 % (30 min)",
            mode = TrainingMode.STRENGTH,
            description = "Intenzivní silová chůze do strmého kopce zaměřená na hýžďové svaly, lýtka a hamstringy.",
            defaultLevel = 2,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 4.2, 2.0),
                ProgramSegment(SegmentType.HILL, 240, 4.8, 5.0),
                ProgramSegment(SegmentType.HILL, 240, 4.6, 8.0),
                ProgramSegment(SegmentType.RECOVERY, 120, 4.5, 3.0),
                ProgramSegment(SegmentType.HILL, 240, 4.4, 9.5),
                ProgramSegment(SegmentType.RECOVERY, 120, 4.5, 3.0),
                ProgramSegment(SegmentType.HILL, 240, 4.8, 7.5),
                ProgramSegment(SegmentType.COOLDOWN, 180, 4.0, 0.5),
            ),
        ),
        program(
            title = "Trailové vlny 35",
            mode = TrainingMode.STRENGTH,
            description = "Střídání kratších stoupání a rovinatých pasáží simuluje běh po horském hřebeni a učí práci s tempem v kopci.",
            defaultLevel = 2,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 5.4, 1.0),
                ProgramSegment(SegmentType.HILL, 240, 7.0, 4.0),
                ProgramSegment(SegmentType.RUN, 180, 7.8, 1.0),
                ProgramSegment(SegmentType.HILL, 180, 6.6, 6.5),
                ProgramSegment(SegmentType.RUN, 180, 7.8, 1.0),
                ProgramSegment(SegmentType.HILL, 120, 6.2, 8.5),
                ProgramSegment(SegmentType.RECOVERY, 180, 6.0, 1.0),
                ProgramSegment(SegmentType.HILL, 240, 6.8, 5.0),
                ProgramSegment(SegmentType.RUN, 180, 7.6, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 4.6, 0.0),
            ),
        ),
        program(
            title = "Síla do kopců + sprint na vrchol",
            mode = TrainingMode.STRENGTH,
            description = "Střídání rovinatého běhu, dlouhých kopců až 8 % a krátkého zrychlení na konci každého stoupání.",
            defaultLevel = 3,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 5.5, 1.0),
                ProgramSegment(SegmentType.HILL, 180, 7.0, 4.5),
                ProgramSegment(SegmentType.SPRINT, 30, 9.2, 6.0),
                ProgramSegment(SegmentType.RECOVERY, 150, 5.8, 1.0),
                ProgramSegment(SegmentType.HILL, 180, 7.0, 6.5),
                ProgramSegment(SegmentType.SPRINT, 30, 9.0, 7.5),
                ProgramSegment(SegmentType.RECOVERY, 150, 5.8, 1.0),
                ProgramSegment(SegmentType.HILL, 180, 6.8, 8.0),
                ProgramSegment(SegmentType.SPRINT, 30, 8.8, 8.5),
                ProgramSegment(SegmentType.RECOVERY, 150, 5.6, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 4.8, 0.0),
            ),
        ),

        // ============================================================
        // 4. VYTRVALOST & TEMPO (6 šablon)
        // ============================================================
        program(
            title = "Tempová pyramida 5-4-3-2-3-4-5",
            mode = TrainingMode.ENDURANCE,
            description = "[Pyramida • 26 min] Posouvá anaerobní práh: 5→4→3→2 min se zvyšováním tempa téměř na maximum a plynule zpět 3→4→5 min.",
            defaultLevel = 3,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 5.8, 0.5),
                ProgramSegment(SegmentType.RUN, 300, 8.2, 1.0),
                ProgramSegment(SegmentType.RUN, 240, 9.2, 1.0),
                ProgramSegment(SegmentType.RUN, 180, 10.4, 1.0),
                ProgramSegment(SegmentType.SPRINT, 120, 11.8, 1.0),
                ProgramSegment(SegmentType.RUN, 180, 10.2, 1.0),
                ProgramSegment(SegmentType.RUN, 240, 9.0, 1.0),
                ProgramSegment(SegmentType.RUN, 300, 8.0, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 5.0, 0.0),
            ),
        ),
        program(
            title = "Aerobní základ 35",
            mode = TrainingMode.ENDURANCE,
            description = "Stabilní souvislý běh s lehkým 1 % sklonem simulujícím odpor vzduchu venku. Buduje základní vytrvalost.",
            defaultLevel = 2,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 240, 6.0, 0.5),
                ProgramSegment(SegmentType.RUN, 600, 8.2, 1.0),
                ProgramSegment(SegmentType.RUN, 600, 8.6, 1.0),
                ProgramSegment(SegmentType.RUN, 480, 8.8, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 5.2, 0.0),
            ),
        ),
        program(
            title = "Dlouhý běh 50 (Zóna 2)",
            mode = TrainingMode.ENDURANCE,
            description = "[Vytrvalost • dlouhý] 50 minut rovnoměrného komfortního tempa pro rozvoj aerobní základny na 10 km a půlmaraton.",
            defaultLevel = 2,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 240, 5.8, 0.5),
                ProgramSegment(SegmentType.RUN, 900, 7.6, 1.0),
                ProgramSegment(SegmentType.RUN, 900, 7.8, 1.5),
                ProgramSegment(SegmentType.RUN, 720, 7.8, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 240, 5.0, 0.0),
            ),
        ),
        program(
            title = "Progresivní běh 5 km+",
            mode = TrainingMode.ENDURANCE,
            description = "Začněte komfortně a každých 6 minut mírně zvyšte rychlost. Skvělé pro nácvik zrychlování v závěru.",
            defaultLevel = 3,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 6.0, 0.5),
                ProgramSegment(SegmentType.RUN, 360, 7.8, 1.0),
                ProgramSegment(SegmentType.RUN, 360, 8.6, 1.0),
                ProgramSegment(SegmentType.RUN, 360, 9.4, 1.0),
                ProgramSegment(SegmentType.RUN, 360, 10.2, 1.0),
                ProgramSegment(SegmentType.RUN, 240, 10.8, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 5.2, 0.0),
            ),
        ),
        program(
            title = "Tempový běh 2×10 min",
            mode = TrainingMode.ENDURANCE,
            description = "Dva souvislé tempové bloky na hranici laktátového prahu pro výrazný posun tempa na 5 i 10 km.",
            defaultLevel = 3,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 240, 6.2, 0.5),
                ProgramSegment(SegmentType.RUN, 600, 9.8, 1.0),
                ProgramSegment(SegmentType.RECOVERY, 180, 6.5, 0.5),
                ProgramSegment(SegmentType.RUN, 600, 10.2, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 240, 5.0, 0.0),
            ),
        ),
        program(
            title = "Negativní split 40",
            mode = TrainingMode.ENDURANCE,
            description = "První polovina klidná a ekonomická, druhá polovina citelně svižnější — přesně jak se běhají osobní rekordy.",
            defaultLevel = 3,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 5.8, 0.5),
                ProgramSegment(SegmentType.RUN, 1020, 8.0, 1.0),
                ProgramSegment(SegmentType.RUN, 540, 9.2, 1.0),
                ProgramSegment(SegmentType.RUN, 480, 10.0, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 5.0, 0.0),
            ),
        ),

        // ============================================================
        // 5. RYCHLOST & SPRINT (6 šablon)
        // ============================================================
        program(
            title = "VO2 Max intervaly 60/60",
            mode = TrainingMode.SPEED,
            description = "7 rychlých minutových úseků s aktivním klusem pro maximální příjem kyslíku a běžeckou ekonomiku.",
            defaultLevel = 2,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 6.0, 0.5))
                repeat(7) {
                    add(ProgramSegment(SegmentType.SPRINT, 60, 12.0, 0.5))
                    add(ProgramSegment(SegmentType.RECOVERY, 60, 6.5, 0.5))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 180, 5.0, 0.0))
            },
        ),
        program(
            title = "Fartlek 30/90",
            mode = TrainingMode.SPEED,
            description = "Hra s rychlostí: krátké ostré zrychlení střídané plynulým tempovým během bez úplného zpomalení do chůze.",
            defaultLevel = 2,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 6.0, 0.5))
                repeat(8) {
                    add(ProgramSegment(SegmentType.SPRINT, 30, 13.5, 0.5))
                    add(ProgramSegment(SegmentType.RUN, 90, 8.5, 0.5))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 180, 5.0, 0.0))
            },
        ),
        program(
            title = "Rychlostní pyramida",
            mode = TrainingMode.SPEED,
            description = "Stupňované zrychlování od klusu po tempo sprintu (90 → 60 → 45 s) a návrat zpět dolů.",
            defaultLevel = 3,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 6.0, 0.5),
                ProgramSegment(SegmentType.RUN, 120, 9.0, 0.5),
                ProgramSegment(SegmentType.RECOVERY, 60, 6.5, 0.5),
                ProgramSegment(SegmentType.SPRINT, 90, 11.2, 0.5),
                ProgramSegment(SegmentType.RECOVERY, 60, 6.5, 0.5),
                ProgramSegment(SegmentType.SPRINT, 60, 13.0, 0.5),
                ProgramSegment(SegmentType.RECOVERY, 90, 6.2, 0.5),
                ProgramSegment(SegmentType.SPRINT, 45, 14.5, 0.5),
                ProgramSegment(SegmentType.RECOVERY, 90, 6.2, 0.5),
                ProgramSegment(SegmentType.SPRINT, 60, 13.0, 0.5),
                ProgramSegment(SegmentType.RECOVERY, 60, 6.5, 0.5),
                ProgramSegment(SegmentType.RUN, 120, 9.5, 0.5),
                ProgramSegment(SegmentType.COOLDOWN, 180, 5.0, 0.0),
            ),
        ),
        program(
            title = "Dráhové 400 m (6×)",
            mode = TrainingMode.SPEED,
            description = "Klasický atletický trénink: 6 rychlých úseků cca 400 m (110–120 s) prokládaných klidným meziklusem.",
            defaultLevel = 3,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 240, 6.0, 0.5))
                repeat(6) {
                    add(ProgramSegment(SegmentType.SPRINT, 110, 12.6, 0.5))
                    add(ProgramSegment(SegmentType.RECOVERY, 90, 6.2, 0.5))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 180, 5.0, 0.0))
            },
        ),
        program(
            title = "Závodní finiš 25",
            mode = TrainingMode.SPEED,
            description = "Rovnoměrný běh zakončený třemi stupňovanými finiši pro nácvik silného závěru závodu.",
            defaultLevel = 3,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 6.0, 0.5),
                ProgramSegment(SegmentType.RUN, 720, 8.8, 1.0),
                ProgramSegment(SegmentType.SPRINT, 60, 11.5, 0.5),
                ProgramSegment(SegmentType.RECOVERY, 60, 6.5, 0.5),
                ProgramSegment(SegmentType.SPRINT, 60, 12.8, 0.5),
                ProgramSegment(SegmentType.RECOVERY, 60, 6.5, 0.5),
                ProgramSegment(SegmentType.SPRINT, 60, 14.0, 0.5),
                ProgramSegment(SegmentType.COOLDOWN, 240, 5.0, 0.0),
            ),
        ),
        program(
            title = "Rychlé nohy 20/40",
            mode = TrainingMode.SPEED,
            description = "Krátké rovinky pro lepší kadenci kroku a dynamiku odrazu bez nadměrné únavy.",
            defaultLevel = 2,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 240, 6.0, 0.5))
                repeat(10) {
                    add(ProgramSegment(SegmentType.SPRINT, 20, 13.8, 0.5))
                    add(ProgramSegment(SegmentType.RECOVERY, 40, 6.5, 0.5))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 180, 5.0, 0.0))
            },
        ),

        // ============================================================
        // 6. ZDRAVÍ & REGENERACE (6 šablon)
        // ============================================================
        program(
            title = "Ranní rozhýbání 20",
            mode = TrainingMode.HEALTH,
            description = "Lehká chůze a pomalý výklus pro jemné nastartování krevního oběhu na začátku dne.",
            defaultLevel = 1,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 3.5, 0.0),
                ProgramSegment(SegmentType.RUN, 300, 4.8, 0.5),
                ProgramSegment(SegmentType.RUN, 300, 5.6, 1.0),
                ProgramSegment(SegmentType.RUN, 240, 4.8, 0.5),
                ProgramSegment(SegmentType.COOLDOWN, 180, 3.2, 0.0),
            ),
        ),
        program(
            title = "Aktivní regenerace 25",
            mode = TrainingMode.HEALTH,
            description = "Velmi lehký rytmus pro uvolnění nohou a vyplavení únavy po náročném tréninku.",
            defaultLevel = 1,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 4.2, 0.0),
                ProgramSegment(SegmentType.RECOVERY, 480, 6.0, 0.5),
                ProgramSegment(SegmentType.RECOVERY, 480, 6.4, 0.5),
                ProgramSegment(SegmentType.RECOVERY, 180, 5.2, 0.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 3.8, 0.0),
            ),
        ),
        program(
            title = "Zdravé srdce 30",
            mode = TrainingMode.HEALTH,
            description = "Pravidelné střídání svižné chůze a mírného stoupání bez sprintů pro stabilní kardio zátěž.",
            defaultLevel = 2,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 4.0, 0.0),
                ProgramSegment(SegmentType.RUN, 300, 5.2, 1.5),
                ProgramSegment(SegmentType.HILL, 180, 4.8, 3.0),
                ProgramSegment(SegmentType.RUN, 300, 5.4, 1.0),
                ProgramSegment(SegmentType.HILL, 180, 4.8, 3.5),
                ProgramSegment(SegmentType.RUN, 300, 5.2, 1.0),
                ProgramSegment(SegmentType.HILL, 180, 4.6, 2.5),
                ProgramSegment(SegmentType.COOLDOWN, 180, 3.5, 0.0),
            ),
        ),
        program(
            title = "Návrat po pauze 25 (Chůze/Klus)",
            mode = TrainingMode.HEALTH,
            description = "Bezpečný restart pro začátečníky nebo po zranění: střídání 2 min svižné chůze a 2 min lehkého klusu.",
            defaultLevel = 1,
            segments = buildList {
                add(ProgramSegment(SegmentType.WARMUP, 180, 3.8, 0.0))
                repeat(5) {
                    add(ProgramSegment(SegmentType.RECOVERY, 120, 4.4, 0.5))
                    add(ProgramSegment(SegmentType.RUN, 120, 6.4, 0.5))
                }
                add(ProgramSegment(SegmentType.COOLDOWN, 120, 3.6, 0.0))
            },
        ),
        program(
            title = "Kloubní chůze 35",
            mode = TrainingMode.HEALTH,
            description = "Zero-impact svižná chůze s jemným sklonem 1–2 %, která udržuje klouby bez rázů a posiluje kondici.",
            defaultLevel = 1,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 3.6, 0.0),
                ProgramSegment(SegmentType.RUN, 600, 4.8, 1.0),
                ProgramSegment(SegmentType.RUN, 600, 5.2, 2.0),
                ProgramSegment(SegmentType.RUN, 540, 4.8, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 3.4, 0.0),
            ),
        ),
        program(
            title = "Večerní uvolnění 20",
            mode = TrainingMode.HEALTH,
            description = "Klidný nízkotepový pohyb po práci pro vyčištění hlavy a lepší spánek bez přebuzení.",
            defaultLevel = 1,
            segments = listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 3.5, 0.0),
                ProgramSegment(SegmentType.RECOVERY, 420, 4.8, 0.5),
                ProgramSegment(SegmentType.RECOVERY, 420, 5.1, 1.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 3.2, 0.0),
            ),
        ),
    )

    private fun program(
        title: String,
        mode: TrainingMode,
        description: String,
        defaultLevel: Int,
        segments: List<ProgramSegment>,
    ) = TrainingProgramEntity(
        title = title,
        modeId = mode.id,
        description = description,
        isBuiltIn = true,
        ownerRunnerId = null,
        defaultLevel = defaultLevel,
        segmentsJson = JsonCodecs.encodeSegments(segments),
    )

    /**
     * Scales program segments according to difficulty level (1..5),
     * clamping safely to the active treadmill's speed and incline limits.
     */
    fun scaleSegments(
        baseSegments: List<ProgramSegment>,
        level: Int,
        addExtraWarmupCooldown: Boolean = false,
        minSpeed: Double = TreadmillSpec.MIN_SPEED_KMH,
        maxSpeed: Double = TreadmillSpec.MAX_SPEED_KMH,
        maxIncline: Double = TreadmillSpec.MAX_INCLINE_PCT,
    ): List<ProgramSegment> {
        val safeLevel = level.coerceIn(TreadmillSpec.LEVEL_RANGE)
        val speedDelta = when (safeLevel) {
            1 -> -1.2
            2 -> 0.0
            3 -> +1.1
            4 -> +2.3
            else -> +3.5
        }
        val inclineDelta = when (safeLevel) {
            1 -> -0.5
            2 -> 0.0
            3 -> +0.5
            4 -> +1.0
            else -> +1.5
        }

        val scaled = baseSegments.map { seg ->
            val segSpeedDelta = if (seg.type == SegmentType.WARMUP || seg.type == SegmentType.COOLDOWN) {
                speedDelta * 0.45
            } else {
                speedDelta
            }
            val segInclineDelta = if (seg.type == SegmentType.COOLDOWN || maxIncline <= 0.0) 0.0 else inclineDelta
            val newSpeed = ((seg.speedKmh + segSpeedDelta) * 10.0).roundToInt() / 10.0
            val newIncline = if (maxIncline <= 0.0) 0.0 else ((seg.inclinePct + segInclineDelta) * 2.0).roundToInt() / 2.0
            seg.copy(
                speedKmh = newSpeed.coerceIn(minSpeed, maxSpeed),
                inclinePct = newIncline.coerceIn(0.0, maxIncline),
            )
        }

        if (!addExtraWarmupCooldown || scaled.isEmpty()) return scaled

        val warmSpeed = ((scaled.first().speedKmh * 0.85).coerceIn(minSpeed, maxSpeed.coerceAtMost(6.5)) * 10.0).roundToInt() / 10.0
        val coolSpeed = ((scaled.last().speedKmh * 0.8).coerceIn(minSpeed, maxSpeed.coerceAtMost(5.5)) * 10.0).roundToInt() / 10.0
        return buildList {
            add(ProgramSegment(SegmentType.WARMUP, 180, warmSpeed, 0.0))
            addAll(scaled)
            add(ProgramSegment(SegmentType.COOLDOWN, 180, coolSpeed, 0.0))
        }
    }

    fun buildPreview(
        baseSegments: List<ProgramSegment>,
        level: Int,
        weightKg: Double,
        addExtraWarmupCooldown: Boolean = false,
        minSpeed: Double = TreadmillSpec.MIN_SPEED_KMH,
        maxSpeed: Double = TreadmillSpec.MAX_SPEED_KMH,
        maxIncline: Double = TreadmillSpec.MAX_INCLINE_PCT,
    ): ScaledProgramPreview {
        val segs = scaleSegments(baseSegments, level, addExtraWarmupCooldown, minSpeed, maxSpeed, maxIncline)
        var totalSec = 0
        var totalDist = 0.0
        var totalElev = 0.0
        var totalKcal = 0.0
        var maxSpd = 0.0
        var maxInc = 0.0

        for (seg in segs) {
            totalSec += seg.durationSec
            val dist = (seg.speedKmh / 3.6) * seg.durationSec
            totalDist += dist
            totalElev += dist * (seg.inclinePct / 100.0).coerceAtLeast(0.0)
            totalKcal += FitnessMath.caloriesForInterval(seg.speedKmh, seg.inclinePct, weightKg, seg.durationSec)
            if (seg.speedKmh > maxSpd) maxSpd = seg.speedKmh
            if (seg.inclinePct > maxInc) maxInc = seg.inclinePct
        }

        val avgSpd = if (totalSec > 0) (totalDist / totalSec) * 3.6 else 0.0
        return ScaledProgramPreview(
            segments = segs,
            totalDurationSec = totalSec,
            estimatedDistanceMeters = totalDist,
            estimatedElevationGainMeters = totalElev,
            estimatedCalories = totalKcal.roundToInt(),
            avgSpeedKmh = avgSpd,
            maxSpeedKmh = maxSpd,
            maxInclinePct = maxInc,
        )
    }

    fun levelLabel(level: Int): String = when (level.coerceIn(1, 5)) {
        1 -> "Lehký"
        2 -> "Střední"
        3 -> "Svižný"
        4 -> "Náročný"
        else -> "Expert"
    }
}
