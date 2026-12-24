package com.mindsictrakcer.app.data.importer

/** HH:MM:SS interval accepted by settings. WorkManager cannot honor sub-15-minute repeats. */
data class SyncInterval private constructor(val totalSeconds: Long) {
    val hours: Long get() = totalSeconds / 3600
    val minutes: Int get() = ((totalSeconds % 3600) / 60).toInt()
    val seconds: Int get() = (totalSeconds % 60).toInt()
    val workManagerIntervalMillis: Long get() = maxOf(totalSeconds * 1000L, MIN_WORK_INTERVAL_MILLIS)
    val requiresSystemDelayNotice: Boolean get() = totalSeconds * 1000L < MIN_WORK_INTERVAL_MILLIS

    override fun toString(): String = "%02d:%02d:%02d".format(hours, minutes, seconds)

    companion object {
        const val MAX_HOURS = 336L
        const val MIN_WORK_INTERVAL_MILLIS = 15L * 60L * 1000L

        fun parse(value: String): SyncInterval {
            val match = Regex("^(\\d{1,3}):(\\d{2}):(\\d{2})$").matchEntire(value.trim())
                ?: throw IllegalArgumentException("Интервал должен иметь формат HH:MM:SS.")
            val hours = match.groupValues[1].toLong()
            val minutes = match.groupValues[2].toInt()
            val seconds = match.groupValues[3].toInt()
            require(hours <= MAX_HOURS) { "Максимальный интервал — 336:00:00." }
            require(minutes in 0..59 && seconds in 0..59) { "Минуты и секунды должны быть от 00 до 59." }
            val total = hours * 3600L + minutes * 60L + seconds
            require(total > 0) { "Интервал должен быть больше нуля." }
            return SyncInterval(total)
        }
    }
}
