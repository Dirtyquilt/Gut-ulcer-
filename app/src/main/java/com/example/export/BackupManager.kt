package com.example.export

import android.content.Context
import android.net.Uri
import com.example.data.local.BowelEntry
import com.example.data.local.DailyContext
import com.example.data.local.DailyUlcerLog
import com.example.data.local.MedicationRecord
import com.example.data.local.UlcerEntity
import com.example.data.local.UlcerFollowUp
import com.example.data.local.UlcerPhoto
import com.example.data.repository.AllHealthData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full offline JSON backup and restore preserving all 7 Room tables accurately.
 */
object BackupManager {
    private const val FORMAT_VERSION = 1

    fun serialize(data: AllHealthData): String {
        val root = JSONObject()
        root.put("formatVersion", FORMAT_VERSION)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val bowelArr = JSONArray()
        data.bowelEntries.forEach { b ->
            bowelArr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("dateIso", b.dateIso)
                    put("timestampMillis", b.timestampMillis)
                    put("timeSlot", b.timeSlot)
                    put("preset", b.preset)
                    put("isNoBm", b.isNoBm)
                    putNullable("quantity", b.quantity)
                    putNullable("bristolType", b.bristolType)
                    putNullable("satisfaction", b.satisfaction)
                    putNullable("straining", b.straining)
                    putNullable("incompleteEvacuation", b.incompleteEvacuation)
                    putNullable("bloating", b.bloating)
                    putNullable("abdominalDiscomfort", b.abdominalDiscomfort)
                    putNullable("painDuringDefecation", b.painDuringDefecation)
                    putNullable("notes", b.notes)
                    put("fromEveningCheckIn", b.fromEveningCheckIn)
                }
            )
        }
        root.put("bowelEntries", bowelArr)

        val ulcerLogArr = JSONArray()
        data.dailyUlcerLogs.forEach { l ->
            ulcerLogArr.put(
                JSONObject().apply {
                    put("dateIso", l.dateIso)
                    put("timestampMillis", l.timestampMillis)
                    put("activeUlcerCount", l.activeUlcerCount)
                    put("exactCountKnown", l.exactCountKnown)
                    put("overallPain", l.overallPain)
                    put("overallSeverity", l.overallSeverity)
                    put("changeFromYesterday", l.changeFromYesterday)
                    put("eatingDifficulty", l.eatingDifficulty)
                    put("speakingDifficulty", l.speakingDifficulty)
                    putNullable("notes", l.notes)
                    put("fromEveningCheckIn", l.fromEveningCheckIn)
                }
            )
        }
        root.put("dailyUlcerLogs", ulcerLogArr)

        val ulcersArr = JSONArray()
        data.ulcers.forEach { u ->
            ulcersArr.put(
                JSONObject().apply {
                    put("id", u.id)
                    put("code", u.code)
                    put("location", u.location)
                    put("appearedDateIso", u.appearedDateIso)
                    putNullable("healedDateIso", u.healedDateIso)
                    putNullable("initialDiameterMm", u.initialDiameterMm)
                    putNullable("currentDiameterMm", u.currentDiameterMm)
                    put("initialPain", u.initialPain)
                    put("currentPain", u.currentPain)
                    put("initialSeverity", u.initialSeverity)
                    putNullable("description", u.description)
                    put("isActive", u.isActive)
                }
            )
        }
        root.put("ulcers", ulcersArr)

        val followArr = JSONArray()
        data.followUps.forEach { f ->
            followArr.put(
                JSONObject().apply {
                    put("id", f.id)
                    put("ulcerId", f.ulcerId)
                    put("dateIso", f.dateIso)
                    put("timestampMillis", f.timestampMillis)
                    put("status", f.status)
                    putNullable("pain", f.pain)
                    putNullable("diameterMm", f.diameterMm)
                    putNullable("notes", f.notes)
                }
            )
        }
        root.put("followUps", followArr)

        val photosArr = JSONArray()
        data.photos.forEach { p ->
            photosArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("ulcerId", p.ulcerId)
                    put("dateIso", p.dateIso)
                    put("timestampMillis", p.timestampMillis)
                    put("localFilePath", p.localFilePath)
                    putNullable("caption", p.caption)
                }
            )
        }
        root.put("photos", photosArr)

        val ctxArr = JSONArray()
        data.contexts.forEach { c ->
            ctxArr.put(
                JSONObject().apply {
                    put("dateIso", c.dateIso)
                    put("updatedAtMillis", c.updatedAtMillis)
                    putNullable("waterLitres", c.waterLitres)
                    putNullable("dietaryFibre", c.dietaryFibre)
                    putNullable("fruitsAndVeg", c.fruitsAndVeg)
                    putNullable("spicyOrAcidicFood", c.spicyOrAcidicFood)
                    putNullable("outsideFood", c.outsideFood)
                    putNullable("sleepHours", c.sleepHours)
                    putNullable("sleepQuality", c.sleepQuality)
                    putNullable("stress", c.stress)
                    putNullable("physicalActivity", c.physicalActivity)
                    putNullable("feverOrIllness", c.feverOrIllness)
                    putNullable("eveningBowelSummary", c.eveningBowelSummary)
                    putNullable("eveningUlcerSummary", c.eveningUlcerSummary)
                    putNullable("eveningUnusualEvent", c.eveningUnusualEvent)
                    putNullable("notes", c.notes)
                }
            )
        }
        root.put("contexts", ctxArr)

        val medArr = JSONArray()
        data.medications.forEach { m ->
            medArr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("type", m.type)
                    put("dose", m.dose)
                    put("startDateIso", m.startDateIso)
                    putNullable("endDateIso", m.endDateIso)
                    putNullable("notes", m.notes)
                }
            )
        }
        root.put("medications", medArr)

        return root.toString(2)
    }

    fun deserialize(jsonText: String): AllHealthData {
        val root = JSONObject(jsonText)

        val bowel = mutableListOf<BowelEntry>()
        root.optJSONArray("bowelEntries")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                bowel.add(
                    BowelEntry(
                        id = o.optLong("id", 0L),
                        dateIso = o.getString("dateIso"),
                        timestampMillis = o.getLong("timestampMillis"),
                        timeSlot = o.getString("timeSlot"),
                        preset = o.getString("preset"),
                        isNoBm = o.optBoolean("isNoBm", false),
                        quantity = o.optStringOrNull("quantity"),
                        bristolType = o.optIntOrNull("bristolType"),
                        satisfaction = o.optIntOrNull("satisfaction"),
                        straining = o.optStringOrNull("straining"),
                        incompleteEvacuation = o.optBoolOrNull("incompleteEvacuation"),
                        bloating = o.optIntOrNull("bloating"),
                        abdominalDiscomfort = o.optIntOrNull("abdominalDiscomfort"),
                        painDuringDefecation = o.optBoolOrNull("painDuringDefecation"),
                        notes = o.optStringOrNull("notes"),
                        fromEveningCheckIn = o.optBoolean("fromEveningCheckIn", false)
                    )
                )
            }
        }

        val dailyLogs = mutableListOf<DailyUlcerLog>()
        root.optJSONArray("dailyUlcerLogs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                dailyLogs.add(
                    DailyUlcerLog(
                        dateIso = o.getString("dateIso"),
                        timestampMillis = o.getLong("timestampMillis"),
                        activeUlcerCount = o.getInt("activeUlcerCount"),
                        exactCountKnown = o.optBoolean("exactCountKnown", true),
                        overallPain = o.getInt("overallPain"),
                        overallSeverity = o.getString("overallSeverity"),
                        changeFromYesterday = o.getString("changeFromYesterday"),
                        eatingDifficulty = o.optString("eatingDifficulty", "NONE"),
                        speakingDifficulty = o.optString("speakingDifficulty", "NONE"),
                        notes = o.optStringOrNull("notes"),
                        fromEveningCheckIn = o.optBoolean("fromEveningCheckIn", false)
                    )
                )
            }
        }

        val ulcers = mutableListOf<UlcerEntity>()
        root.optJSONArray("ulcers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                ulcers.add(
                    UlcerEntity(
                        id = o.optLong("id", 0L),
                        code = o.getString("code"),
                        location = o.getString("location"),
                        appearedDateIso = o.getString("appearedDateIso"),
                        healedDateIso = o.optStringOrNull("healedDateIso"),
                        initialDiameterMm = o.optDoubleOrNull("initialDiameterMm"),
                        currentDiameterMm = o.optDoubleOrNull("currentDiameterMm"),
                        initialPain = o.optInt("initialPain", 0),
                        currentPain = o.optInt("currentPain", 0),
                        initialSeverity = o.optString("initialSeverity", "MILD"),
                        description = o.optStringOrNull("description"),
                        isActive = o.optBoolean("isActive", true)
                    )
                )
            }
        }

        val followUps = mutableListOf<UlcerFollowUp>()
        root.optJSONArray("followUps")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                followUps.add(
                    UlcerFollowUp(
                        id = o.optLong("id", 0L),
                        ulcerId = o.getLong("ulcerId"),
                        dateIso = o.getString("dateIso"),
                        timestampMillis = o.getLong("timestampMillis"),
                        status = o.getString("status"),
                        pain = o.optIntOrNull("pain"),
                        diameterMm = o.optDoubleOrNull("diameterMm"),
                        notes = o.optStringOrNull("notes")
                    )
                )
            }
        }

        val photos = mutableListOf<UlcerPhoto>()
        root.optJSONArray("photos")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                photos.add(
                    UlcerPhoto(
                        id = o.optLong("id", 0L),
                        ulcerId = o.getLong("ulcerId"),
                        dateIso = o.getString("dateIso"),
                        timestampMillis = o.getLong("timestampMillis"),
                        localFilePath = o.getString("localFilePath"),
                        caption = o.optStringOrNull("caption")
                    )
                )
            }
        }

        val contexts = mutableListOf<DailyContext>()
        root.optJSONArray("contexts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                contexts.add(
                    DailyContext(
                        dateIso = o.getString("dateIso"),
                        updatedAtMillis = o.optLong("updatedAtMillis", 0L),
                        waterLitres = o.optDoubleOrNull("waterLitres"),
                        dietaryFibre = o.optStringOrNull("dietaryFibre"),
                        fruitsAndVeg = o.optStringOrNull("fruitsAndVeg"),
                        spicyOrAcidicFood = o.optBoolOrNull("spicyOrAcidicFood"),
                        outsideFood = o.optBoolOrNull("outsideFood"),
                        sleepHours = o.optDoubleOrNull("sleepHours"),
                        sleepQuality = o.optIntOrNull("sleepQuality"),
                        stress = o.optIntOrNull("stress"),
                        physicalActivity = o.optStringOrNull("physicalActivity"),
                        feverOrIllness = o.optBoolOrNull("feverOrIllness"),
                        eveningBowelSummary = o.optStringOrNull("eveningBowelSummary"),
                        eveningUlcerSummary = o.optStringOrNull("eveningUlcerSummary"),
                        eveningUnusualEvent = o.optStringOrNull("eveningUnusualEvent"),
                        notes = o.optStringOrNull("notes")
                    )
                )
            }
        }

        val meds = mutableListOf<MedicationRecord>()
        root.optJSONArray("medications")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                meds.add(
                    MedicationRecord(
                        id = o.optLong("id", 0L),
                        name = o.getString("name"),
                        type = o.optString("type", "MEDICATION"),
                        dose = o.optString("dose", ""),
                        startDateIso = o.getString("startDateIso"),
                        endDateIso = o.optStringOrNull("endDateIso"),
                        notes = o.optStringOrNull("notes")
                    )
                )
            }
        }

        return AllHealthData(
            bowelEntries = bowel,
            dailyUlcerLogs = dailyLogs,
            ulcers = ulcers,
            followUps = followUps,
            photos = photos,
            contexts = contexts,
            medications = meds
        )
    }

    suspend fun writeToUri(context: Context, uri: Uri, data: AllHealthData): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val json = serialize(data)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Could not open destination file")
            }
        }

    suspend fun readFromUri(context: Context, uri: Uri): Result<AllHealthData> =
        withContext(Dispatchers.IO) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                } ?: error("Could not open backup file")
                deserialize(text)
            }
        }

    private fun JSONObject.putNullable(key: String, value: Any?) {
        if (value == null) put(key, JSONObject.NULL) else put(key, value)
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key)

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (!has(key) || isNull(key)) null else optDouble(key)

    private fun JSONObject.optBoolOrNull(key: String): Boolean? =
        if (!has(key) || isNull(key)) null else optBoolean(key)
}
