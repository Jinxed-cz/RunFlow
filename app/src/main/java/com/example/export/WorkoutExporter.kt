package com.example.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.local.JsonCodecs
import com.example.data.local.WorkoutEntity
import com.example.data.model.TrainingMode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ExportFormat(val ext: String, val mimeType: String, val labelCs: String) {
    TCX("tcx", "application/vnd.garmin.tcx+xml", "Strava TCX"),
    GPX("gpx", "application/gpx+xml", "GPX soubor"),
    CSV("csv", "text/csv", "CSV tabulka"),
}

object WorkoutExporter {
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    /**
     * Builds a Strava-compatible TCX file with speed, distance, altitude derived from T900D incline,
     * calories, and treadmill metadata, then opens the Android Share Sheet.
     */
    fun shareWorkout(context: Context, workout: WorkoutEntity, format: ExportFormat): Boolean {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = "domyos_t900d_${workout.id}_${System.currentTimeMillis()}.${format.ext}"
            val file = File(exportDir, safeName)

            val content = when (format) {
                ExportFormat.TCX -> buildTcx(workout)
                ExportFormat.GPX -> buildGpx(workout)
                ExportFormat.CSV -> buildCsv(listOf(workout))
            }
            file.writeText(content, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "RunFlow — ${workout.programTitle}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Trénink z běžeckého pásu (${TrainingMode.fromId(workout.modeId).titleCs}, " +
                        "Stupeň ${workout.level}) — připraveno k nahrání do Stravy.",
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            // Prefer Strava if installed and user picks TCX/GPX, while always letting them choose
            val chooser = Intent.createChooser(shareIntent, "Exportovat (${format.labelCs})")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun shareHistoryCsv(context: Context, workouts: List<WorkoutEntity>): Boolean {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "domyos_t900d_historie_${System.currentTimeMillis()}.csv")
            file.writeText(buildCsv(workouts), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "RunFlow — Historie aktivit")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Sdílet historii (CSV)")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun buildTcx(workout: WorkoutEntity): String {
        val samples = JsonCodecs.decodeSamples(workout.samplesJson)
        val startIso = isoFormat.format(Date(workout.startedAtMillis))
        val modeName = escapeXml(TrainingMode.fromId(workout.modeId).titleCs)
        val title = escapeXml(workout.programTitle)

        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<TrainingCenterDatabase xmlns="http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2">""")
        sb.appendLine("""  <Activities>""")
        sb.appendLine("""    <Activity Sport="Running">""")
        sb.appendLine("""      <Id>$startIso</Id>""")
        sb.appendLine("""      <Lap StartTime="$startIso">""")
        sb.appendLine("""        <TotalTimeSeconds>${workout.durationSec}</TotalTimeSeconds>""")
        sb.appendLine(String.format(Locale.US, "        <DistanceMeters>%.1f</DistanceMeters>", workout.distanceMeters))
        sb.appendLine(String.format(Locale.US, "        <MaximumSpeed>%.3f</MaximumSpeed>", workout.maxSpeedKmh / 3.6))
        sb.appendLine("""        <Calories>${workout.calories}</Calories>""")
        sb.appendLine("""        <Intensity>Active</Intensity>""")
        sb.appendLine("""        <TriggerMethod>Manual</TriggerMethod>""")
        sb.appendLine("""        <Track>""")

        var altitude = 200.0
        var prevDist = 0.0
        if (samples.isEmpty()) {
            val endIso = isoFormat.format(Date(workout.startedAtMillis + workout.durationSec * 1000L))
            sb.appendLine("""          <Trackpoint><Time>$startIso</Time><DistanceMeters>0.0</DistanceMeters><AltitudeMeters>200.0</AltitudeMeters></Trackpoint>""")
            sb.appendLine(String.format(Locale.US, "          <Trackpoint><Time>%s</Time><DistanceMeters>%.1f</DistanceMeters><AltitudeMeters>%.1f</AltitudeMeters></Trackpoint>", endIso, workout.distanceMeters, 200.0 + workout.elevationGainMeters))
        } else {
            for (s in samples) {
                val tpIso = isoFormat.format(Date(workout.startedAtMillis + s.elapsedSec * 1000L))
                val dd = (s.distanceMeters - prevDist).coerceAtLeast(0.0)
                altitude += dd * (s.inclinePct / 100.0).coerceAtLeast(0.0)
                prevDist = s.distanceMeters
                sb.appendLine("""          <Trackpoint>""")
                sb.appendLine("""            <Time>$tpIso</Time>""")
                sb.appendLine(String.format(Locale.US, "            <DistanceMeters>%.1f</DistanceMeters>", s.distanceMeters))
                sb.appendLine(String.format(Locale.US, "            <AltitudeMeters>%.1f</AltitudeMeters>", altitude))
                if (s.heartRateBpm != null && s.heartRateBpm > 0) {
                    sb.appendLine("""            <HeartRateBpm><Value>${s.heartRateBpm}</Value></HeartRateBpm>""")
                }
                sb.appendLine("""            <Extensions>""")
                sb.appendLine("""              <TPX xmlns="http://www.garmin.com/xmlschemas/ActivityExtension/v2">""")
                sb.appendLine(String.format(Locale.US, "                <Speed>%.3f</Speed>", s.speedKmh / 3.6))
                sb.appendLine("""              </TPX>""")
                sb.appendLine("""            </Extensions>""")
                sb.appendLine("""          </Trackpoint>""")
            }
        }

        sb.appendLine("""        </Track>""")
        sb.appendLine("""      </Lap>""")
        sb.appendLine("""      <Notes>RunFlow | $title ($modeName, Stupeň ${workout.level})</Notes>""")
        sb.appendLine("""    </Activity>""")
        sb.appendLine("""  </Activities>""")
        sb.appendLine("""</TrainingCenterDatabase>""")
        return sb.toString()
    }

    private fun buildGpx(workout: WorkoutEntity): String {
        val samples = JsonCodecs.decodeSamples(workout.samplesJson)
        val startIso = isoFormat.format(Date(workout.startedAtMillis))
        val name = escapeXml("${workout.programTitle} (RunFlow)")
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<gpx version="1.1" creator="RunFlow" xmlns="http://www.topografix.com/GPX/1/1">""")
        sb.appendLine("""  <metadata><name>$name</name><time>$startIso</time></metadata>""")
        sb.appendLine("""  <trk>""")
        sb.appendLine("""    <name>$name</name>""")
        sb.appendLine("""    <type>running</type>""")
        sb.appendLine("""    <trkseg>""")

        var altitude = 200.0
        var prevDist = 0.0
        // Straight virtual line starting near Prague for valid GPX geometry while preserving elevation & timestamps
        val baseLat = 50.0755
        val baseLon = 14.4378
        val metersPerDegLon = 71400.0
        if (samples.isEmpty()) {
            sb.appendLine(String.format(Locale.US, """      <trkpt lat="%.6f" lon="%.6f"><ele>%.1f</ele><time>%s</time></trkpt>""", baseLat, baseLon, altitude, startIso))
            val endIso = isoFormat.format(Date(workout.startedAtMillis + workout.durationSec * 1000L))
            val lonEnd = baseLon + workout.distanceMeters / metersPerDegLon
            sb.appendLine(String.format(Locale.US, """      <trkpt lat="%.6f" lon="%.6f"><ele>%.1f</ele><time>%s</time></trkpt>""", baseLat, lonEnd, altitude + workout.elevationGainMeters, endIso))
        } else {
            for (s in samples) {
                val dd = (s.distanceMeters - prevDist).coerceAtLeast(0.0)
                altitude += dd * (s.inclinePct / 100.0).coerceAtLeast(0.0)
                prevDist = s.distanceMeters
                val lon = baseLon + s.distanceMeters / metersPerDegLon
                val tpIso = isoFormat.format(Date(workout.startedAtMillis + s.elapsedSec * 1000L))
                sb.appendLine(String.format(Locale.US, """      <trkpt lat="%.6f" lon="%.6f"><ele>%.1f</ele><time>%s</time></trkpt>""", baseLat, lon, altitude, tpIso))
            }
        }
        sb.appendLine("""    </trkseg>""")
        sb.appendLine("""  </trk>""")
        sb.appendLine("""</gpx>""")
        return sb.toString()
    }

    private fun buildCsv(workouts: List<WorkoutEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("Datum,Program,Rezim,Stupen,Cas_s,Vzdalenost_km,Prum_rychlost_kmh,Max_rychlost_kmh,Prum_sklon_pct,Prevyseni_m,Kalorie,RPE,Poznamka")
        for (w in workouts) {
            val date = isoFormat.format(Date(w.startedAtMillis))
            val safeTitle = w.programTitle.replace("\"", "'")
            val safeNote = w.note.replace("\"", "'").replace("\n", " ")
            val mode = TrainingMode.fromId(w.modeId).titleCs
            sb.appendLine(
                String.format(
                    Locale.US,
                    "%s,\"%s\",\"%s\",%d,%d,%.2f,%.2f,%.2f,%.1f,%.0f,%d,%s,\"%s\"",
                    date, safeTitle, mode, w.level, w.durationSec,
                    w.distanceMeters / 1000.0, w.avgSpeedKmh, w.maxSpeedKmh,
                    w.avgInclinePct, w.elevationGainMeters, w.calories,
                    w.rpe?.toString() ?: "", safeNote,
                )
            )
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
