package com.measurepulse.ar.data.export

import android.content.Context
import com.measurepulse.ar.domain.floorplan.FloorPlan
import com.measurepulse.ar.domain.floorplan.FloorPlanFiles
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class PlanFileType(val extension: String) { CSV("csv"), DXF("dxf") }

/** Saves a floor plan as a CSV spreadsheet or DXF drawing next to the exported PDFs. */
@Singleton
class PlanFileExporter @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun export(plan: FloorPlan, title: String, type: PlanFileType): File = withContext(Dispatchers.IO) {
        val file = File(ExportLibrary.dir(context), "MeasurePulse_${ExportLibrary.safeName(title)}_Plan.${type.extension}")
        file.writeText(
            when (type) {
                // The byte-order mark makes Excel read accented names correctly.
                PlanFileType.CSV -> "\uFEFF" + FloorPlanFiles.csv(plan, title)
                PlanFileType.DXF -> FloorPlanFiles.dxf(plan, title)
            }
        )
        file
    }
}
