package com.anpaiss.axsratio

import io.hammerhead.karooext.models.DataType
import java.util.Locale
import kotlin.math.roundToInt

/** The rider's units in the Karoo's profile: speed and distance follow the distance unit, as on the Karoo's own fields. */
data class Units(val imperialDistance: Boolean = false, val imperialTemperature: Boolean = false) {
    companion object { val METRIC = Units() }
}

enum class Metric(
    val displayName: String,
    val streamType:  String,
    /** The field of the stream that holds the value: a stream can carry several (DataPoint.singleValue is just the first). */
    val field:       String,
    val widthDp:     Int,
    val heightDp:    Int,
    val textSizeSp:  Int,
) {
    GEAR   ("Gear",    DataType.Type.SHIFTING_REAR_GEAR, DataType.Field.SHIFTING_REAR_GEAR, 44, 40, 30),
    HR     ("HR",      DataType.Type.HEART_RATE,         DataType.Field.HEART_RATE, 64, 40, 24),
    POWER  ("Power",   DataType.Type.POWER,              DataType.Field.POWER, 64, 40, 24),
    CADENCE("Cadence", DataType.Type.CADENCE,            DataType.Field.CADENCE, 56, 40, 24),
    SPEED  ("Speed",   DataType.Type.SPEED,              DataType.Field.SPEED, 52, 40, 24),
    GRADE    ("Grade",       DataType.Type.ELEVATION_GRADE,       DataType.Field.ELEVATION_GRADE, 64, 40, 20),
    TEMP     ("Temp",        DataType.Type.TEMPERATURE,           DataType.Field.TEMPERATURE, 52, 40, 22),
    DIST_TURN("To next turn",DataType.Type.DISTANCE_TO_NEXT_TURN, DataType.Field.DISTANCE_TO_NEXT_TURN, 72, 40, 20),
    /** The Karoo's GPS accuracy in metres, from its location stream. The tile takes its colour. */
    GPS      ("GPS",         DataType.Type.LOCATION,              DataType.Field.LOC_ACCURACY, 56, 40, 20),
    ;

    /** The tile's text; the Karoo streams speed in m/s, temperature in °C, distance in metres. */
    fun format(value: Double?, units: Units = Units.METRIC): String = when (this) {
        // one digit on purpose, to keep the tile small: 10 to 13 show 0 to 3 on a black tile, the legs tell 3 from 13
        GEAR -> {
            val g = value?.roundToInt() ?: 0
            if (g <= 0) "-" else (g % 10).toString()
        }
        HR, POWER, CADENCE -> value?.roundToInt()?.toString() ?: "-"
        SPEED              -> value?.let { (it * if (units.imperialDistance) MS_TO_MPH else 3.6).roundToInt().toString() } ?: "-"
        // rounded first: -0.2 % is "+0%", not "-0%"
        GRADE              -> value?.let { String.format(Locale.US, "%+d%%", it.roundToInt()) } ?: "-"
        TEMP               -> value?.let { "${(if (units.imperialTemperature) it * 9 / 5 + 32 else it).roundToInt()}°" } ?: "-"
        GPS                -> value?.takeIf { it >= 0 }?.let {
            if (units.imperialDistance) "${(it * M_TO_FT).roundToInt()}ft" else "${it.roundToInt()}m"
        } ?: "GPS"
        DIST_TURN          -> value?.takeIf { it >= 0 }?.let {
            if (units.imperialDistance) {
                val ft = (it * M_TO_FT).roundToInt()
                if (ft < 1000) "${ft}ft" else String.format(Locale.US, "%.1fmi", it / M_PER_MI)
            } else {
                val m = it.roundToInt()
                if (m < 1000) "${m}m" else String.format(Locale.US, "%.1fk", m / 1000.0)
            }
        } ?: "-"
    }

    private companion object {
        const val MS_TO_MPH = 2.236936
        const val M_TO_FT = 3.280840
        const val M_PER_MI = 1609.344
    }

}
