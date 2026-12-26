// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/** Whether the action the app was started with (say a plate, a shared text) is still to be done; it is done once. */
object EntryAction {
    /**
     * [saved] is the answer a recreated activity kept, null at a new start. A start [fromRecents] brings the old action
     * along although nobody asked for it again.
     */
    fun isPending(saved: Boolean?, fromRecents: Boolean): Boolean = saved ?: !fromRecents
}
