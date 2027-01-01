// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/** Why a message that was posted does not pop up in the car. Checked with the Desktop Head Unit on 2027-01-01. */
enum class CarObstacle {
    /** The notification is off, silent or not allowed to pop up: the car at most counts it. */
    SILENT,

    /** "Do not disturb" holds it back on the phone: the car shows nothing at all. */
    DO_NOT_DISTURB;

    companion object {
        /** `NotificationManager.IMPORTANCE_HIGH`: only from here on Android (and Android Auto) lets a message pop up. */
        private const val IMPORTANCE_HIGH = 4

        /** `NotificationManager.INTERRUPTION_FILTER_*`; 1 lets everything through, 0 is "unknown". */
        private const val FILTER_PRIORITY = 2
        private const val FILTER_NONE = 3
        private const val FILTER_ALARMS = 4

        /**
         * [importance] is the one of the message's channel (null before the first message), [filter] the phone's "Do not disturb"
         * and [overrides] whether the user lets this channel through it, which works only while priority messages are let through.
         */
        fun of(allowed: Boolean, importance: Int?, filter: Int, overrides: Boolean): CarObstacle? = when {
            !allowed || importance != null && importance < IMPORTANCE_HIGH -> SILENT
            filter == FILTER_NONE || filter == FILTER_ALARMS || filter == FILTER_PRIORITY && !overrides -> DO_NOT_DISTURB
            else -> null
        }
    }
}

/** What a Bluetooth device says about itself (`BluetoothClass.getDeviceClass`), to tell a car from headphones and watches. */
object CarSignals {
    private const val MAJOR = 0x1F00
    private const val HANDSFREE = 0x0408
    private const val HEADPHONES = 0x0418
    private const val CAR_AUDIO = 0x0420

    /** Phones, keyboards and the like, printers and cameras, watches, toys, health devices. */
    private val NEVER_A_CAR = setOf(0x0200, 0x0500, 0x0600, 0x0700, 0x0800, 0x0900)

    /** A car radio or a hands-free kit. */
    fun isCar(deviceClass: Int?): Boolean = deviceClass == CAR_AUDIO || deviceClass == HANDSFREE

    /** False only for what is surely something else: car radios and wireless adapters do not always say what they are. */
    fun mayBeCar(deviceClass: Int?): Boolean =
        deviceClass == null || deviceClass != HEADPHONES && (deviceClass and MAJOR) !in NEVER_A_CAR
}
