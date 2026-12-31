package com.measurepulse.ar.data

import com.measurepulse.ar.data.local.RoomScanDao
import com.measurepulse.ar.data.local.RoomScanEntity
import com.measurepulse.ar.data.ar.ArReading
import com.measurepulse.ar.data.local.SampleScans
import com.measurepulse.ar.data.local.ScanCategory
import com.measurepulse.ar.domain.floorplan.FloorPlan
import com.measurepulse.ar.domain.floorplan.FloorPlanCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomScanRepository @Inject constructor(
    private val dao: RoomScanDao,
    private val prefs: UserPreferencesRepository,
) {
    private val seedLock = Mutex()

    fun observeScans(): Flow<List<RoomScanEntity>> = dao.observeAll()

    fun observeScan(id: Long): Flow<RoomScanEntity?> = dao.observeById(id)

    suspend fun toggleFavorite(id: Long) = dao.toggleFavorite(id)

    suspend fun latest() = dao.latest()
    suspend fun latestRoom() = dao.latestRoom()
    suspend fun byId(id: Long) = dao.byId(id)
    suspend fun delete(id: Long) = dao.delete(id)
    suspend fun deleteSamples() = dao.deleteSamples()
    suspend fun rename(id: Long, title: String) { title.trim().takeIf { it.isNotEmpty() }?.let { dao.rename(id, it) } }

    /** Saves a finished AR measurement (line, height, path, angle, gap). Returns its id. */
    suspend fun saveMeasurement(title: String, reading: ArReading, detail: String, engineLabel: String, imageKey: String?): Long = dao.insert(
        RoomScanEntity(
            title = title, category = ScanCategory.MEASUREMENT,
            widthM = if (reading.isHeight) 0.0 else reading.lengthM ?: 0.0, lengthM = 0.0,
            ceilingM = if (reading.isHeight) reading.lengthM ?: 0.0 else 0.0,
            areaSqM = reading.areaSqM, wallCount = 0, detail = detail,
            qualityLabel = if (reading.angleDeg != null) "$engineLabel estimate"
            else "$engineLabel ±${"%.1f".format(Locale.US, reading.accuracyM * 100)} cm",
            imageKey = imageKey ?: "bg_city_lounge",
        )
    )

    /** Starts a rectangular floor plan from typed sizes: no camera or AR needed. Returns its id. */
    suspend fun createTypedRoom(title: String, widthM: Double, lengthM: Double, ceilingM: Double): Long {
        val plan = FloorPlan.rectangle(widthM, lengthM, ceilingM)
        return dao.insert(
            RoomScanEntity(
                title = title, category = ScanCategory.FLOORPLAN,
                widthM = widthM, lengthM = lengthM, ceilingM = ceilingM, areaSqM = plan.areaSqM, wallCount = plan.corners.size,
                qualityLabel = "Typed sizes", imageKey = "bg_city_lounge",
                polygonJson = FloorPlanCodec.encodeCorners(plan.corners),
            )
        )
    }

    /** Persists an edited floor plan and keeps the summary columns (area, footprint, walls) in sync. */
    suspend fun savePlan(scan: RoomScanEntity, plan: FloorPlan) {
        dao.update(
            scan.copy(
                polygonJson = FloorPlanCodec.encodeCorners(plan.corners),
                openingsJson = FloorPlanCodec.encodeOpenings(plan.openings),
                areaSqM = plan.areaSqM,
                widthM = plan.widthM,
                lengthM = plan.depthM,
                ceilingM = plan.ceilingM,
                wallCount = plan.corners.size,
            )
        )
    }

    /**
     * Saves a closed Room Chain as a floorplan project and returns its id (opened by Screen 4).
     * [floorPlan] is the 2D polygon in meters with the first corner at the origin.
     */
    suspend fun saveRoomChain(
        floorPlan: List<Pair<Double, Double>>,
        areaSqM: Double,
        accuracyM: Double,
        engineLabel: String,
        imageKey: String?,
        ceilingM: Double,
        title: String,
    ): Long {
        val xs = floorPlan.map { it.first }
        val ys = floorPlan.map { it.second }
        val json = floorPlan.joinToString(prefix = "[", postfix = "]") { (x, y) -> "[%.4f,%.4f]".format(Locale.US, x, y) }
        return dao.insert(
            RoomScanEntity(
                title = title,
                category = ScanCategory.FLOORPLAN,
                widthM = (xs.max() - xs.min()),
                lengthM = (ys.max() - ys.min()),
                ceilingM = ceilingM,
                areaSqM = areaSqM,
                wallCount = floorPlan.size,
                qualityLabel = "$engineLabel ±${"%.1f".format(Locale.US, accuracyM * 100)} cm",
                imageKey = imageKey ?: "bg_ocean_room_scan",
                polygonJson = json,
            )
        )
    }

    /** Saves a single-tool reading (rangefinder, caliper, level) as a project card. Returns its id. */
    suspend fun saveToolReading(
        title: String,
        category: ScanCategory,
        detail: String,
        qualityLabel: String,
        imageKey: String,
        widthM: Double = 0.0,
        lengthM: Double = 0.0,
        heightM: Double = 0.0,
    ): Long = dao.insert(
        RoomScanEntity(
            title = title, category = category, widthM = widthM, lengthM = lengthM, ceilingM = heightM,
            areaSqM = widthM * lengthM, wallCount = 0, detail = detail, qualityLabel = qualityLabel, imageKey = imageKey,
        )
    )

    /** Inserts the sample projects once, on the very first launch. Deleting everything does not bring them back. */
    suspend fun seedIfEmpty() = seedLock.withLock {
        if (prefs.samplesOffered()) return@withLock
        if (dao.count() == 0) dao.insertAll(SampleScans.build())
        prefs.setSamplesOffered()
    }

    companion object {
        /** A common ceiling height, offered only until the user measures or types their own. */
        const val DEFAULT_CEILING_M = 2.50

        /** "Room · Dec 31, 14:05" */
        fun datedTitle(name: String): String = "$name · " + SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
    }
}
