package de.achalmgucker.healthdataviewer.data

import java.time.Duration

/**
 * Zerlegt eine Messreihe an Messlücken, damit das Diagramm keine Linie über Zeiträume
 * ohne Messwerte zieht.
 */
object GapSplitter {

    /** Standard: Liegt mehr als eine Stunde zwischen zwei Messwerten, gilt das als Lücke. */
    val DEFAULT_MAX_GAP: Duration = Duration.ofHours(1)

    /**
     * Teilt die (zeitlich sortierten) [points] in zusammenhängende Abschnitte. Ein neuer
     * Abschnitt beginnt, wenn der Abstand zum vorherigen Punkt **größer** als [maxGap] ist.
     */
    fun split(points: List<DataPoint>, maxGap: Duration = DEFAULT_MAX_GAP): List<List<DataPoint>> {
        if (points.isEmpty()) return emptyList()
        val segments = mutableListOf(mutableListOf(points.first()))
        points.zipWithNext().forEach { (previous, current) ->
            if (Duration.between(previous.time, current.time) > maxGap) {
                segments += mutableListOf(current)
            } else {
                segments.last() += current
            }
        }
        return segments
    }
}
