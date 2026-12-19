package com.ember.reader.core.model

/**
 * How long the reader keeps the screen on. [SYSTEM] leaves it to the device's timeout and
 * [ALWAYS] holds it on while a book is open; the others hold it on until the reader has been
 * left untouched for [idleMinutes], after which the device's own timeout takes over.
 */
enum class KeepScreenOn(val displayName: String, val idleMinutes: Int?) {
    SYSTEM("System", null),
    MINUTES_2("2 min", 2),
    MINUTES_5("5 min", 5),
    MINUTES_10("10 min", 10),
    MINUTES_20("20 min", 20),
    MINUTES_30("30 min", 30),
    ALWAYS("Always", null),
    ;

    companion object {
        /**
         * Reads the stored setting. Before there was a choice it was on or off: on is
         * [ALWAYS], off or nothing stored is [SYSTEM].
         */
        fun fromStored(name: String?, legacyEnabled: Boolean?): KeepScreenOn =
            name?.let { runCatching { valueOf(it) }.getOrNull() }
                ?: if (legacyEnabled == true) ALWAYS else SYSTEM
    }
}
