package com.nikhidev.smstacker.domain

import com.nikhidev.smstacker.data.SimTriggerCondition
import com.nikhidev.smstacker.domain.SimRemovalEvaluator.SIM_STATE_ABSENT
import com.nikhidev.smstacker.domain.SimRemovalEvaluator.SIM_STATE_READY
import com.nikhidev.smstacker.domain.SimRemovalEvaluator.SIM_STATE_UNKNOWN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimRemovalEvaluatorTest {

    @Test
    fun `READY to ABSENT with airplane mode off and matching lock state triggers removal`() {
        val result = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_READY),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = true,
            triggerCondition = SimTriggerCondition.LOCKED_ONLY
        )
        assertTrue(result.isRemoved)
        assertEquals(listOf(0), result.removedSlots)
    }

    @Test
    fun `signal loss keeping SIM_STATE_READY does not trigger removal`() {
        val result = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_READY),
            currentSlotStates = mapOf(0 to SIM_STATE_READY),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = true,
            triggerCondition = SimTriggerCondition.BOTH
        )
        assertFalse(result.isRemoved)
        assertTrue(result.removedSlots.isEmpty())
    }

    @Test
    fun `airplane mode on suppresses transient SIM_STATE_ABSENT`() {
        val result = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_READY),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = true,
            isDeviceLocked = true,
            triggerCondition = SimTriggerCondition.BOTH
        )
        assertFalse(result.isRemoved)
    }

    @Test
    fun `LOCKED_ONLY suppresses when unlocked and triggers when locked`() {
        val unlocked = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_READY),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = false,
            triggerCondition = SimTriggerCondition.LOCKED_ONLY
        )
        assertFalse(unlocked.isRemoved)

        val locked = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_READY),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = true,
            triggerCondition = SimTriggerCondition.LOCKED_ONLY
        )
        assertTrue(locked.isRemoved)
    }

    @Test
    fun `UNLOCKED_ONLY suppresses when locked and triggers when unlocked`() {
        val locked = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_READY),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = true,
            triggerCondition = SimTriggerCondition.UNLOCKED_ONLY
        )
        assertFalse(locked.isRemoved)

        val unlocked = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_READY),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = false,
            triggerCondition = SimTriggerCondition.UNLOCKED_ONLY
        )
        assertTrue(unlocked.isRemoved)
    }

    @Test
    fun `BOTH triggers whether locked or unlocked`() {
        val locked = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_READY),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = true,
            triggerCondition = SimTriggerCondition.BOTH
        )
        val unlocked = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_READY),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = false,
            triggerCondition = SimTriggerCondition.BOTH
        )
        assertTrue(locked.isRemoved)
        assertTrue(unlocked.isRemoved)
    }

    @Test
    fun `dual SIM identifies exact removed slot`() {
        val result = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_READY, 1 to SIM_STATE_READY),
            currentSlotStates = mapOf(0 to SIM_STATE_READY, 1 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = true,
            triggerCondition = SimTriggerCondition.LOCKED_ONLY
        )
        assertTrue(result.isRemoved)
        assertEquals(listOf(1), result.removedSlots)
    }

    @Test
    fun `disabled feature or missing baseline or repeated ABSENT does not trigger`() {
        val disabled = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_READY),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = false,
            isAirplaneModeOn = false,
            isDeviceLocked = true,
            triggerCondition = SimTriggerCondition.BOTH
        )
        assertFalse(disabled.isRemoved)

        val missingBaseline = SimRemovalEvaluator.evaluate(
            previousSlotStates = emptyMap(),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = true,
            triggerCondition = SimTriggerCondition.BOTH
        )
        assertFalse(missingBaseline.isRemoved)

        val unknownBaseline = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_UNKNOWN),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = true,
            triggerCondition = SimTriggerCondition.BOTH
        )
        assertFalse(unknownBaseline.isRemoved)

        val repeatedAbsent = SimRemovalEvaluator.evaluate(
            previousSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            currentSlotStates = mapOf(0 to SIM_STATE_ABSENT),
            isEnabled = true,
            isAirplaneModeOn = false,
            isDeviceLocked = true,
            triggerCondition = SimTriggerCondition.BOTH
        )
        assertFalse(repeatedAbsent.isRemoved)
    }

    @Test
    fun `evaluateSimSwap detects untrusted subscriptionId and ignores trusted`() {
        val untrusted = SimRemovalEvaluator.evaluateSimSwap(
            trustedSubscriptionIds = setOf(1, 2),
            activeSubscriptionIds = setOf(1, 99),
            isSwapAlertEnabled = true
        )
        assertTrue(untrusted.isUntrustedSimDetected)
        assertEquals(listOf(99), untrusted.untrustedSubscriptionIds)

        val trustedOnly = SimRemovalEvaluator.evaluateSimSwap(
            trustedSubscriptionIds = setOf(1, 2),
            activeSubscriptionIds = setOf(1),
            isSwapAlertEnabled = true
        )
        assertFalse(trustedOnly.isUntrustedSimDetected)

        val disabled = SimRemovalEvaluator.evaluateSimSwap(
            trustedSubscriptionIds = setOf(1),
            activeSubscriptionIds = setOf(99),
            isSwapAlertEnabled = false
        )
        assertFalse(disabled.isUntrustedSimDetected)

        val noTrustedBaseline = SimRemovalEvaluator.evaluateSimSwap(
            trustedSubscriptionIds = emptySet(),
            activeSubscriptionIds = setOf(99),
            isSwapAlertEnabled = true
        )
        assertFalse(noTrustedBaseline.isUntrustedSimDetected)
    }
}
