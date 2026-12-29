package com.example.data.local

import com.example.data.model.ProgramSegment
import com.example.data.model.SegmentType
import com.example.data.model.WorkoutSample
import org.json.JSONArray
import org.json.JSONObject

object JsonCodecs {
    fun encodeSegments(segments: List<ProgramSegment>): String {
        val arr = JSONArray()
        for (seg in segments) {
            val obj = JSONObject()
            obj.put("t", seg.type.id)
            obj.put("d", seg.durationSec)
            obj.put("s", seg.speedKmh)
            obj.put("i", seg.inclinePct)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeSegments(json: String): List<ProgramSegment> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (idx in 0 until arr.length()) {
                    val obj = arr.getJSONObject(idx)
                    add(
                        ProgramSegment(
                            type = SegmentType.fromId(obj.optString("t", "run")),
                            durationSec = obj.optInt("d", 60).coerceAtLeast(10),
                            speedKmh = obj.optDouble("s", 6.0),
                            inclinePct = obj.optDouble("i", 0.0),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeSamples(samples: List<WorkoutSample>): String {
        val arr = JSONArray()
        for (s in samples) {
            val obj = JSONObject()
            obj.put("e", s.elapsedSec)
            obj.put("v", s.speedKmh)
            obj.put("i", s.inclinePct)
            obj.put("d", s.distanceMeters)
            obj.put("c", s.calories)
            if (s.heartRateBpm != null) obj.put("h", s.heartRateBpm)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeSamples(json: String): List<WorkoutSample> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (idx in 0 until arr.length()) {
                    val obj = arr.getJSONObject(idx)
                    val hr = if (obj.has("h") && !obj.isNull("h")) obj.optInt("h") else null
                    add(
                        WorkoutSample(
                            elapsedSec = obj.optInt("e", 0),
                            speedKmh = obj.optDouble("v", 0.0),
                            inclinePct = obj.optDouble("i", 0.0),
                            distanceMeters = obj.optDouble("d", 0.0),
                            calories = obj.optInt("c", 0),
                            heartRateBpm = hr,
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
