package com.example.export

import android.content.Context
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.local.BrowserBookmarkEntity
import com.example.data.local.DlnaServerEntity
import com.example.data.local.FavoriteProgramEntity
import com.example.data.local.RunnerProfileEntity
import com.example.data.local.TrainingProgramEntity
import com.example.data.local.WeightEntryEntity
import com.example.data.local.WorkoutEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object JsonBackupManager {
    private const val BACKUP_VERSION = 1

    suspend fun exportToUri(context: Context, db: AppDatabase, uri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val runners = db.runnerProfileDao().getAll()
                val weights = db.weightEntryDao().getAll()
                val workouts = db.workoutDao().getAll()
                val customPrograms = db.trainingProgramDao().getAll().filter { !it.isBuiltIn }
                val favorites = db.favoriteProgramDao().getAll()
                val bookmarks = db.browserBookmarkDao().getAll()
                val servers = db.dlnaServerDao().getAll()

                val root = JSONObject().apply {
                    put("app", "RunFlow")
                    put("backupVersion", BACKUP_VERSION)
                    put("exportedAt", System.currentTimeMillis())

                    put("runners", JSONArray().apply {
                        runners.forEach { r ->
                            put(JSONObject().apply {
                                put("id", r.id)
                                put("name", r.name)
                                put("weightKg", r.weightKg)
                                put("heightCm", r.heightCm)
                                put("weeklyGoalKm", r.weeklyGoalKm)
                                put("weeklyGoalMinutes", r.weeklyGoalMinutes)
                                put("weeklyGoalRuns", r.weeklyGoalRuns)
                                put("colorIndex", r.colorIndex)
                                put("preferredMediaSource", r.preferredMediaSource)
                                put("lastBrowserUrl", r.lastBrowserUrl)
                                put("createdAt", r.createdAt)
                            })
                        }
                    })

                    put("weights", JSONArray().apply {
                        weights.forEach { w ->
                            put(JSONObject().apply {
                                put("id", w.id)
                                put("runnerId", w.runnerId)
                                put("weightKg", w.weightKg)
                                put("recordedAtMillis", w.recordedAtMillis)
                                put("note", w.note)
                            })
                        }
                    })

                    put("workouts", JSONArray().apply {
                        workouts.forEach { w ->
                            put(JSONObject().apply {
                                put("runnerId", w.runnerId)
                                put("programId", w.programId ?: JSONObject.NULL)
                                put("programTitle", w.programTitle)
                                put("modeId", w.modeId)
                                put("level", w.level)
                                put("startedAtMillis", w.startedAtMillis)
                                put("durationSec", w.durationSec)
                                put("distanceMeters", w.distanceMeters)
                                put("calories", w.calories)
                                put("avgSpeedKmh", w.avgSpeedKmh)
                                put("maxSpeedKmh", w.maxSpeedKmh)
                                put("avgInclinePct", w.avgInclinePct)
                                put("maxInclinePct", w.maxInclinePct)
                                put("elevationGainMeters", w.elevationGainMeters)
                                put("gapPaceSecPerKm", w.gapPaceSecPerKm)
                                put("avgHeartRateBpm", w.avgHeartRateBpm ?: JSONObject.NULL)
                                put("rpe", w.rpe ?: JSONObject.NULL)
                                put("note", w.note)
                                put("isSimulated", w.isSimulated)
                                put("samplesJson", w.samplesJson)
                            })
                        }
                    })

                    put("customPrograms", JSONArray().apply {
                        customPrograms.forEach { p ->
                            put(JSONObject().apply {
                                put("id", p.id)
                                put("title", p.title)
                                put("modeId", p.modeId)
                                put("description", p.description)
                                put("ownerRunnerId", p.ownerRunnerId ?: JSONObject.NULL)
                                put("defaultLevel", p.defaultLevel)
                                put("segmentsJson", p.segmentsJson)
                                put("createdAt", p.createdAt)
                            })
                        }
                    })

                    put("favorites", JSONArray().apply {
                        favorites.forEach { f ->
                            put(JSONObject().apply {
                                put("runnerId", f.runnerId)
                                put("programId", f.programId)
                                put("level", f.level)
                            })
                        }
                    })

                    put("bookmarks", JSONArray().apply {
                        bookmarks.forEach { b ->
                            put(JSONObject().apply {
                                put("title", b.title)
                                put("url", b.url)
                                put("isDefault", b.isDefault)
                            })
                        }
                    })

                    put("dlnaServers", JSONArray().apply {
                        servers.forEach { s ->
                            put(JSONObject().apply {
                                put("name", s.name)
                                put("baseUrl", s.baseUrl)
                                put("controlUrl", s.controlUrl)
                                put("isManual", s.isManual)
                            })
                        }
                    })
                }

                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open destination stream")

                workouts.size + runners.size
            }
        }

    suspend fun importFromUri(context: Context, db: AppDatabase, uri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                } ?: error("Cannot read backup file")
                val root = JSONObject(text)
                var importedCount = 0

                val runnersArr = root.optJSONArray("runners") ?: JSONArray()
                val runnerIdMap = mutableMapOf<Long, Long>()
                if (runnersArr.length() > 0) {
                    db.runnerProfileDao().deleteAll()
                    for (i in 0 until runnersArr.length()) {
                        val o = runnersArr.getJSONObject(i)
                        val oldId = o.optLong("id", (i + 1).toLong())
                        val newId = db.runnerProfileDao().insert(
                            RunnerProfileEntity(
                                name = o.optString("name", "Běžec"),
                                weightKg = o.optDouble("weightKg", 75.0),
                                heightCm = o.optInt("heightCm", 175),
                                weeklyGoalKm = o.optDouble("weeklyGoalKm", 20.0),
                                weeklyGoalMinutes = o.optInt("weeklyGoalMinutes", 150),
                                weeklyGoalRuns = o.optInt("weeklyGoalRuns", 3),
                                colorIndex = o.optInt("colorIndex", 0),
                                preferredMediaSource = o.optString("preferredMediaSource", "browser"),
                                lastBrowserUrl = o.optString("lastBrowserUrl", "https://m.youtube.com"),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            )
                        )
                        runnerIdMap[oldId] = newId
                        importedCount++
                    }
                }

                val weightsArr = root.optJSONArray("weights") ?: JSONArray()
                if (weightsArr.length() > 0) {
                    db.weightEntryDao().deleteAll()
                    for (i in 0 until weightsArr.length()) {
                        val o = weightsArr.getJSONObject(i)
                        val mappedRunner = runnerIdMap[o.optLong("runnerId")] ?: runnerIdMap.values.firstOrNull() ?: continue
                        db.weightEntryDao().insert(
                            WeightEntryEntity(
                                runnerId = mappedRunner,
                                weightKg = o.optDouble("weightKg", 75.0),
                                recordedAtMillis = o.optLong("recordedAtMillis", System.currentTimeMillis()),
                                note = o.optString("note", ""),
                            )
                        )
                    }
                }

                val workoutsArr = root.optJSONArray("workouts") ?: JSONArray()
                if (workoutsArr.length() > 0) {
                    db.workoutDao().deleteAll()
                    for (i in 0 until workoutsArr.length()) {
                        val o = workoutsArr.getJSONObject(i)
                        val mappedRunner = runnerIdMap[o.optLong("runnerId")] ?: runnerIdMap.values.firstOrNull() ?: continue
                        db.workoutDao().insert(
                            WorkoutEntity(
                                runnerId = mappedRunner,
                                programId = if (o.isNull("programId")) null else o.optLong("programId"),
                                programTitle = o.optString("programTitle", "Trénink"),
                                modeId = o.optString("modeId", "endurance"),
                                level = o.optInt("level", 2),
                                startedAtMillis = o.optLong("startedAtMillis", System.currentTimeMillis()),
                                durationSec = o.optInt("durationSec", 60),
                                distanceMeters = o.optDouble("distanceMeters", 100.0),
                                calories = o.optInt("calories", 10),
                                avgSpeedKmh = o.optDouble("avgSpeedKmh", 6.0),
                                maxSpeedKmh = o.optDouble("maxSpeedKmh", 6.0),
                                avgInclinePct = o.optDouble("avgInclinePct", 0.0),
                                maxInclinePct = o.optDouble("maxInclinePct", 0.0),
                                elevationGainMeters = o.optDouble("elevationGainMeters", 0.0),
                                gapPaceSecPerKm = o.optInt("gapPaceSecPerKm", 360),
                                avgHeartRateBpm = if (o.isNull("avgHeartRateBpm")) null else o.optInt("avgHeartRateBpm"),
                                rpe = if (o.isNull("rpe")) null else o.optInt("rpe"),
                                note = o.optString("note", ""),
                                isSimulated = o.optBoolean("isSimulated", false),
                                samplesJson = o.optString("samplesJson", "[]"),
                            )
                        )
                        importedCount++
                    }
                }

                val customArr = root.optJSONArray("customPrograms") ?: JSONArray()
                if (customArr.length() > 0) {
                    db.trainingProgramDao().deleteAllCustom()
                    for (i in 0 until customArr.length()) {
                        val o = customArr.getJSONObject(i)
                        db.trainingProgramDao().insert(
                            TrainingProgramEntity(
                                title = o.optString("title", "Vlastní program"),
                                modeId = o.optString("modeId", "custom"),
                                description = o.optString("description", ""),
                                isBuiltIn = false,
                                ownerRunnerId = if (o.isNull("ownerRunnerId")) null else runnerIdMap[o.optLong("ownerRunnerId")],
                                defaultLevel = o.optInt("defaultLevel", 2),
                                segmentsJson = o.optString("segmentsJson", "[]"),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            )
                        )
                    }
                }

                val bmArr = root.optJSONArray("bookmarks") ?: JSONArray()
                if (bmArr.length() > 0) {
                    db.browserBookmarkDao().deleteAll()
                    for (i in 0 until bmArr.length()) {
                        val o = bmArr.getJSONObject(i)
                        db.browserBookmarkDao().insert(
                            BrowserBookmarkEntity(
                                title = o.optString("title", "Web"),
                                url = o.optString("url", "https://m.youtube.com"),
                                isDefault = o.optBoolean("isDefault", false),
                            )
                        )
                    }
                }

                val dlnaArr = root.optJSONArray("dlnaServers") ?: JSONArray()
                if (dlnaArr.length() > 0) {
                    db.dlnaServerDao().deleteAll()
                    for (i in 0 until dlnaArr.length()) {
                        val o = dlnaArr.getJSONObject(i)
                        db.dlnaServerDao().insert(
                            DlnaServerEntity(
                                name = o.optString("name", "DLNA"),
                                baseUrl = o.optString("baseUrl"),
                                controlUrl = o.optString("controlUrl"),
                                isManual = o.optBoolean("isManual", true),
                            )
                        )
                    }
                }

                importedCount
            }
        }
}
