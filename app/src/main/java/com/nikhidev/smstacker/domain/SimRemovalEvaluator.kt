package com.nikhidev.smstacker.domain

import com.nikhidev.smstacker.data.SimTriggerCondition

data class SimEvaluationResult(
    val isRemoved: Boolean,
    val removedSlots: List<Int>
)

data class SimSwapResult(
    val isUntrustedSimDetected: Boolean,
    val untrustedSubscriptionIds: List<Int>
)

/**
 * Pure Kotlin evaluator for physical SIM removal transitions and untrusted SIM-swap detection.
 * Uses TelephonyManager SIM_STATE integer constants so it can be unit-tested on the JVM.
 */
object SimRemovalEvaluator {

    const val SIM_STATE_UNKNOWN = 0
    const val SIM_STATE_ABSENT = 1
    const val SIM_STATE_READY = 5

    fun evaluate(
        previousSlotStates: Map<Int, Int>,
        currentSlotStates: Map<Int, Int>,
        isEnabled: Boolean,
        isAirplaneModeOn: Boolean,
        isDeviceLocked: Boolean,
        triggerCondition: SimTriggerCondition
    ): SimEvaluationResult {
        if (!isEnabled || isAirplaneModeOn) {
            return SimEvaluationResult(isRemoved = false, removedSlots = emptyList())
        }

        val lockMatches = when (triggerCondition) {
            SimTriggerCondition.LOCKED_ONLY -> isDeviceLocked
            SimTriggerCondition.UNLOCKED_ONLY -> !isDeviceLocked
            SimTriggerCondition.BOTH -> true
        }
        if (!lockMatches) {
            return SimEvaluationResult(isRemoved = false, removedSlots = emptyList())
        }

        val removedSlots = currentSlotStates.entries
            .filter { (slot, currentState) ->
                currentState == SIM_STATE_ABSENT && previousSlotStates[slot] == SIM_STATE_READY
            }
            .map { it.key }
            .sorted()

        return SimEvaluationResult(
            isRemoved = removedSlots.isNotEmpty(),
            removedSlots = removedSlots
        )
    }

    fun evaluateSimSwap(
        trustedSubscriptionIds: Set<Int>,
        activeSubscriptionIds: Set<Int>,
        isSwapAlertEnabled: Boolean
    ): SimSwapResult {
        if (!isSwapAlertEnabled || trustedSubscriptionIds.isEmpty()) {
            return SimSwapResult(isUntrustedSimDetected = false, untrustedSubscriptionIds = emptyList())
        }

        val untrusted = activeSubscriptionIds
            .filter { it !in trustedSubscriptionIds }
            .sorted()

        return SimSwapResult(
            isUntrustedSimDetected = untrusted.isNotEmpty(),
            untrustedSubscriptionIds = untrusted
        )
    }
}
