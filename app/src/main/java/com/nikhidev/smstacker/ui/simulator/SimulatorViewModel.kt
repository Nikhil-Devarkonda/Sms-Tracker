package com.nikhidev.smstacker.ui.simulator

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nikhidev.smstacker.broadcast.LocationPreview
import com.nikhidev.smstacker.broadcast.SimAlarmController
import com.nikhidev.smstacker.broadcast.SimGuardExecutor
import com.nikhidev.smstacker.broadcast.SimGuardInput
import com.nikhidev.smstacker.broadcast.SimSimulationSummary
import com.nikhidev.smstacker.broadcast.SmsActionExecutor
import com.nikhidev.smstacker.broadcast.SmsSimulationSummary
import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.ActivityLogRepository
import com.nikhidev.smstacker.data.AppSettings
import com.nikhidev.smstacker.data.DataStoreSettingsRepository
import com.nikhidev.smstacker.data.LogOutcomes
import com.nikhidev.smstacker.data.LogTriggerSources
import com.nikhidev.smstacker.data.SettingsRepository
import com.nikhidev.smstacker.data.SqliteActivityLogRepository
import com.nikhidev.smstacker.domain.CommandAction
import com.nikhidev.smstacker.domain.ReadinessSnapshot
import com.nikhidev.smstacker.domain.SimRemovalEvaluator
import com.nikhidev.smstacker.domain.SimulatorSmokeChecker
import com.nikhidev.smstacker.domain.SmokeCheckReport
import com.nikhidev.smstacker.domain.SmsCommandProcessor
import com.nikhidev.smstacker.domain.SmsMatchStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ResultTone {
    NEUTRAL,
    OK,
    WARN,
    ERROR,
    INFO
}

data class SimulationResultBanner(
    val chip: String,
    val tone: ResultTone,
    val title: String,
    val detail: String,
    val triggerSource: String
)

data class ActiveCountdown(
    val label: String,
    val remainingSeconds: Int
)

sealed interface PendingSmsAction {
    val recipient: String
    val actionDescription: String
    val locationPreview: LocationPreview?

    data class FindPhoneSms(
        override val recipient: String,
        val messageBody: String,
        override val locationPreview: LocationPreview?
    ) : PendingSmsAction {
        override val actionDescription: String = "Find My Phone (Location SMS Reply + Lock Wallpaper)"
    }

    data class SimSwapAlertSms(
        override val recipient: String
    ) : PendingSmsAction {
        override val actionDescription: String = "Untrusted SIM-Swap Alert SMS"
        override val locationPreview: LocationPreview? = null
    }
}

data class SimulatorUiState(
    val settings: AppSettings = AppSettings(),
    val isAlarmActive: Boolean = false,
    val isSoundPreviewPlaying: Boolean = false,
    val selectedTab: Int = 0,
    val senderPhone: String = "",
    val smsBody: String = "",
    val smsDelaySeconds: Int = 0,
    val simSlot: Int = 0,
    val simulatedDeviceLocked: Boolean = true,
    val simulatedAirplaneMode: Boolean = false,
    val useRealDebounce: Boolean = true,
    val simRemovalDelaySeconds: Int = 0,
    val readiness: ReadinessSnapshot = ReadinessSnapshot(),
    val isReadinessExpanded: Boolean = false,
    val smokeReport: SmokeCheckReport? = null,
    val activeCountdown: ActiveCountdown? = null,
    val isRunning: Boolean = false,
    val lastResult: SimulationResultBanner? = null,
    val recentLogs: List<ActivityLogEntry> = emptyList(),
    val isMiniLogExpanded: Boolean = false,
    val pendingSmsConfirmation: PendingSmsAction? = null
)

interface SimulatorActionDelegate {
    suspend fun executeSms(sender: String, body: String): SmsSimulationSummary
    suspend fun executeWallpaperOnly(sender: String): String
    fun previewLocation(): LocationPreview?
    suspend fun executeSimGuard(input: SimGuardInput): SimSimulationSummary
    fun startSoundPreview(uri: String?, name: String)
    fun stopSoundPreview()
    fun testStrobe3s()
    fun testNotification(): Boolean
    fun stopAlarm(forceAssumeLocked: Boolean): Boolean
}

interface PhonePersistence {
    fun load(): String
    fun save(phone: String)
}

class SharedPrefsPhonePersistence(context: Context) : PhonePersistence {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): String = prefs.getString(KEY_LAST_PHONE, "").orEmpty()

    override fun save(phone: String) {
        prefs.edit().putString(KEY_LAST_PHONE, phone).apply()
    }

    companion object {
        private const val PREFS_NAME = "simulator_prefs"
        private const val KEY_LAST_PHONE = "last_sender_phone"
    }
}

class AndroidSimulatorActionDelegate(
    private val context: Context,
    private val settingsRepository: DataStoreSettingsRepository,
    private val logRepository: SqliteActivityLogRepository
) : SimulatorActionDelegate {
    override suspend fun executeSms(sender: String, body: String): SmsSimulationSummary =
        SmsActionExecutor.processIncomingSms(
            context = context,
            repository = settingsRepository,
            logRepository = logRepository,
            sender = sender,
            body = body,
            simulated = true,
            allowOutboundSms = true
        )

    override suspend fun executeWallpaperOnly(sender: String): String =
        SmsActionExecutor.applyLockScreenWallpaperOnly(
            context = context,
            repository = settingsRepository,
            logRepository = logRepository,
            senderPhone = sender,
            simulated = true
        )

    override fun previewLocation(): LocationPreview? =
        SmsActionExecutor.resolveLastKnownLocationPreview(context)

    override suspend fun executeSimGuard(input: SimGuardInput): SimSimulationSummary =
        SimGuardExecutor.evaluateAndExecute(
            context = context,
            repository = settingsRepository,
            logRepository = logRepository,
            input = input,
            simulated = true,
            allowOutboundSms = true
        )

    override fun startSoundPreview(uri: String?, name: String) {
        SimAlarmController.previewAlarmSoundOnly(
            context = context,
            alarmUriString = uri,
            alarmName = name,
            simulated = true
        )
    }

    override fun stopSoundPreview() {
        SimAlarmController.stopAlarmSoundPreview()
    }

    override fun testStrobe3s() {
        SimAlarmController.testFlashlightStrobe(context = context, durationMs = 3_000L, simulated = true)
    }

    override fun testNotification(): Boolean =
        SimAlarmController.testOngoingNotification(context = context, simulated = true)

    override fun stopAlarm(forceAssumeLocked: Boolean): Boolean =
        SimAlarmController.stopAlarm(
            context = context,
            source = LogTriggerSources.USER_IN_APP,
            simulated = true,
            forceAssumeLocked = forceAssumeLocked
        )
}

class SimulatorViewModel(
    private val settingsRepository: SettingsRepository,
    private val logRepository: ActivityLogRepository,
    private val actionDelegate: SimulatorActionDelegate,
    private val phonePersistence: PhonePersistence? = null,
    private val readinessProvider: () -> ReadinessSnapshot = { ReadinessSnapshot() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SimulatorUiState(
            senderPhone = phonePersistence?.load().orEmpty(),
            readiness = readinessProvider()
        )
    )
    val uiState: StateFlow<SimulatorUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.update { current ->
                    val defaultBody = current.smsBody.ifEmpty { settings.soundVibrate.silentCommand }
                    current.copy(settings = settings, smsBody = defaultBody)
                }
            }
        }
        viewModelScope.launch {
            logRepository.logsFlow.collect { logs ->
                _uiState.update { it.copy(recentLogs = logs.take(5)) }
            }
        }
        viewModelScope.launch {
            SimAlarmController.isAlarmActive.collect { active ->
                _uiState.update { it.copy(isAlarmActive = active) }
            }
        }
    }

    fun refreshReadiness() {
        val snapshot = readinessProvider()
        _uiState.update { it.copy(readiness = snapshot) }
    }

    fun selectTab(index: Int) {
        _uiState.update { state ->
            val updatedBody = when (index) {
                1 -> state.settings.findPhone.command
                0 -> if (state.smsBody == state.settings.findPhone.command) {
                    state.settings.soundVibrate.silentCommand
                } else {
                    state.smsBody
                }
                else -> state.smsBody
            }
            state.copy(selectedTab = index, smsBody = updatedBody)
        }
    }

    fun updateSenderPhone(phone: String) {
        phonePersistence?.save(phone)
        _uiState.update { it.copy(senderPhone = phone) }
    }

    fun useTrustedContact() {
        val trusted = _uiState.value.settings.simGuard.trustedContactNumber
        if (trusted.isNotBlank()) {
            updateSenderPhone(trusted)
        }
    }

    fun updateSmsBody(body: String) {
        _uiState.update { it.copy(smsBody = body) }
    }

    fun setSmsDelaySeconds(seconds: Int) {
        _uiState.update { it.copy(smsDelaySeconds = seconds) }
    }

    fun setSimSlot(slot: Int) {
        _uiState.update { it.copy(simSlot = slot) }
    }

    fun setSimulatedDeviceLocked(locked: Boolean) {
        _uiState.update { it.copy(simulatedDeviceLocked = locked) }
    }

    fun setSimulatedAirplaneMode(on: Boolean) {
        _uiState.update { it.copy(simulatedAirplaneMode = on) }
    }

    fun setUseRealDebounce(enabled: Boolean) {
        _uiState.update { it.copy(useRealDebounce = enabled) }
    }

    fun setSimRemovalDelaySeconds(seconds: Int) {
        _uiState.update { it.copy(simRemovalDelaySeconds = seconds) }
    }

    fun toggleReadinessExpanded() {
        _uiState.update { it.copy(isReadinessExpanded = !it.isReadinessExpanded) }
    }

    fun toggleMiniLogExpanded() {
        _uiState.update { it.copy(isMiniLogExpanded = !it.isMiniLogExpanded) }
    }

    fun runSmokeCheck() {
        val snapshot = readinessProvider()
        val report = SimulatorSmokeChecker.evaluate(_uiState.value.settings, snapshot)
        _uiState.update { it.copy(readiness = snapshot, smokeReport = report) }
    }

    fun dismissSmokeReport() {
        _uiState.update { it.copy(smokeReport = null) }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        _uiState.update { it.copy(activeCountdown = null) }
    }

    fun triggerSmsCommand(body: String = _uiState.value.smsBody) {
        val state = _uiState.value
        val eval = SmsCommandProcessor.evaluateDetailed(body, state.settings)
        val willSendSms = eval.actions.contains(CommandAction.SendLocation)
        val sender = state.senderPhone.trim()

        if (willSendSms) {
            if (sender.isBlank()) {
                setResult(
                    chip = "BLOCKED",
                    tone = ResultTone.ERROR,
                    title = "Phone number required",
                    detail = "Enter a valid sender phone number to send a real location SMS reply.",
                    triggerSource = LogTriggerSources.SMS
                )
                return
            }
            val preview = actionDelegate.previewLocation()
            _uiState.update {
                it.copy(
                    pendingSmsConfirmation = PendingSmsAction.FindPhoneSms(
                        recipient = sender,
                        messageBody = body,
                        locationPreview = preview
                    )
                )
            }
            return
        }

        val delaySec = state.smsDelaySeconds
        if (delaySec > 0) {
            startCountdown(delaySec, "SMS \"$body\"") {
                executeSmsNow(sender.ifBlank { "Simulator" }, body)
            }
        } else {
            executeSmsNow(sender.ifBlank { "Simulator" }, body)
        }
    }

    fun confirmPendingSms() {
        val pending = _uiState.value.pendingSmsConfirmation ?: return
        _uiState.update { it.copy(pendingSmsConfirmation = null) }
        when (pending) {
            is PendingSmsAction.FindPhoneSms -> {
                val delaySec = _uiState.value.smsDelaySeconds
                if (delaySec > 0) {
                    startCountdown(delaySec, "SMS \"${pending.messageBody}\"") {
                        executeSmsNow(pending.recipient, pending.messageBody)
                    }
                } else {
                    executeSmsNow(pending.recipient, pending.messageBody)
                }
            }
            is PendingSmsAction.SimSwapAlertSms -> executeSimSwapNow()
        }
    }

    fun dismissPendingSms() {
        _uiState.update { it.copy(pendingSmsConfirmation = null) }
    }

    private fun executeSmsNow(sender: String, body: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRunning = true) }
            try {
                val summary = actionDelegate.executeSms(sender, body)
                val (chip, tone, title) = when (summary.status) {
                    SmsMatchStatus.MATCHED -> Triple(
                        "MATCHED",
                        ResultTone.OK,
                        summary.matchedFeatures.joinToString(", ").ifBlank { "Command Matched" }
                    )
                    SmsMatchStatus.DISABLED_SKIP -> Triple(
                        "DISABLED_SKIP",
                        ResultTone.WARN,
                        "Skipped (${summary.skippedDisabledFeatures.joinToString(", ")} OFF)"
                    )
                    SmsMatchStatus.TOO_LONG -> Triple(
                        "TOO_LONG",
                        ResultTone.WARN,
                        "Ignored (> ${SmsCommandProcessor.MAX_COMMAND_LENGTH} chars)"
                    )
                    SmsMatchStatus.UNMATCHED -> Triple(
                        "UNMATCHED",
                        ResultTone.INFO,
                        "No Command Matched"
                    )
                }
                val detail = summary.actionOutcomes.joinToString(" · ").ifBlank {
                    "Message: \"$body\""
                }
                setResult(chip, tone, title, detail, LogTriggerSources.SMS)
            } finally {
                _uiState.update { it.copy(isRunning = false) }
            }
        }
    }

    fun triggerWallpaperOnly() {
        val sender = _uiState.value.senderPhone.trim().ifBlank { "Simulator" }
        viewModelScope.launch {
            _uiState.update { it.copy(isRunning = true) }
            try {
                val outcome = actionDelegate.executeWallpaperOnly(sender)
                val tone = if (outcome.contains("Applied")) ResultTone.OK else ResultTone.WARN
                setResult(
                    chip = if (tone == ResultTone.OK) "SUCCESS" else "FAILED",
                    tone = tone,
                    title = "Lock Screen Wallpaper",
                    detail = outcome,
                    triggerSource = LogTriggerSources.SMS
                )
            } finally {
                _uiState.update { it.copy(isRunning = false) }
            }
        }
    }

    fun triggerSimRemoval() {
        val delaySec = _uiState.value.simRemovalDelaySeconds
        if (delaySec > 0) {
            startCountdown(delaySec, "SIM Removal (lock phone now)") {
                executeSimRemovalNow()
            }
        } else {
            executeSimRemovalNow()
        }
    }

    private fun executeSimRemovalNow() {
        val state = _uiState.value
        val slot = state.simSlot
        val input = SimGuardInput(
            previousStates = mapOf(slot to SimRemovalEvaluator.SIM_STATE_READY),
            currentStates = mapOf(slot to SimRemovalEvaluator.SIM_STATE_ABSENT),
            activeSubscriptionIds = emptySet(),
            isAirplaneModeOn = state.simulatedAirplaneMode,
            isDeviceLocked = state.simulatedDeviceLocked,
            debounceMs = if (state.useRealDebounce) SimGuardExecutor.DEFAULT_DEBOUNCE_MS else 0L,
            updateBaseline = false
        )
        runSimGuard(input)
    }

    fun triggerBriefTrayBump() {
        val state = _uiState.value
        val slot = state.simSlot
        val input = SimGuardInput(
            previousStates = mapOf(slot to SimRemovalEvaluator.SIM_STATE_READY),
            currentStates = mapOf(slot to SimRemovalEvaluator.SIM_STATE_ABSENT),
            activeSubscriptionIds = state.settings.simGuard.trustedSimSubscriptionIds,
            isAirplaneModeOn = state.simulatedAirplaneMode,
            isDeviceLocked = state.simulatedDeviceLocked,
            debounceMs = SimGuardExecutor.DEFAULT_DEBOUNCE_MS,
            updateBaseline = false,
            recheckProvider = {
                SimGuardInput(
                    previousStates = mapOf(slot to SimRemovalEvaluator.SIM_STATE_READY),
                    currentStates = mapOf(slot to SimRemovalEvaluator.SIM_STATE_READY),
                    activeSubscriptionIds = state.settings.simGuard.trustedSimSubscriptionIds,
                    isAirplaneModeOn = state.simulatedAirplaneMode,
                    isDeviceLocked = state.simulatedDeviceLocked,
                    debounceMs = 0L,
                    updateBaseline = false
                )
            }
        )
        runSimGuard(input)
    }

    fun triggerSimRearmed() {
        val state = _uiState.value
        val slot = state.simSlot
        val input = SimGuardInput(
            previousStates = mapOf(slot to SimRemovalEvaluator.SIM_STATE_ABSENT),
            currentStates = mapOf(slot to SimRemovalEvaluator.SIM_STATE_READY),
            activeSubscriptionIds = state.settings.simGuard.trustedSimSubscriptionIds,
            isAirplaneModeOn = false,
            isDeviceLocked = state.simulatedDeviceLocked,
            debounceMs = 0L,
            updateBaseline = false
        )
        runSimGuard(input)
    }

    fun requestSimSwapAlert() {
        val sim = _uiState.value.settings.simGuard
        if (!sim.simRemovalEnabled) {
            setResult(
                chip = "DISABLED",
                tone = ResultTone.WARN,
                title = "SIM Guard Disabled",
                detail = "Enable SIM Removal Detection on HomeScreen first.",
                triggerSource = LogTriggerSources.SIM_SWAP
            )
            return
        }
        if (!sim.simSwapSmsEnabled || sim.trustedContactNumber.isBlank()) {
            setResult(
                chip = "CONFIG",
                tone = ResultTone.WARN,
                title = "SIM-Swap Alert Not Configured",
                detail = "Enable SIM-Swap SMS and save a trusted contact on HomeScreen.",
                triggerSource = LogTriggerSources.SIM_SWAP
            )
            return
        }
        _uiState.update {
            it.copy(
                pendingSmsConfirmation = PendingSmsAction.SimSwapAlertSms(
                    recipient = sim.trustedContactNumber
                )
            )
        }
    }

    private fun executeSimSwapNow() {
        val state = _uiState.value
        val slot = state.simSlot
        val fakeUntrustedSubId = (state.settings.simGuard.trustedSimSubscriptionIds.maxOrNull() ?: 1) + 99
        val input = SimGuardInput(
            previousStates = mapOf(slot to SimRemovalEvaluator.SIM_STATE_ABSENT),
            currentStates = mapOf(slot to SimRemovalEvaluator.SIM_STATE_READY),
            activeSubscriptionIds = setOf(fakeUntrustedSubId),
            isAirplaneModeOn = false,
            isDeviceLocked = state.simulatedDeviceLocked,
            debounceMs = 0L,
            updateBaseline = false
        )
        runSimGuard(input)
    }

    private fun runSimGuard(input: SimGuardInput) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRunning = true) }
            try {
                val summary = actionDelegate.executeSimGuard(input)
                val tone = when (summary.outcome) {
                    LogOutcomes.ALERT_TRIGGERED -> ResultTone.ERROR
                    LogOutcomes.SUCCESS -> ResultTone.OK
                    else -> ResultTone.WARN
                }
                setResult(
                    chip = summary.outcome,
                    tone = tone,
                    title = summary.title,
                    detail = summary.detail,
                    triggerSource = summary.triggerSource
                )
            } finally {
                _uiState.update { it.copy(isRunning = false) }
            }
        }
    }

    fun toggleSoundPreview() {
        val state = _uiState.value
        if (state.isSoundPreviewPlaying) {
            actionDelegate.stopSoundPreview()
            _uiState.update { it.copy(isSoundPreviewPlaying = false) }
            setResult("STOPPED", ResultTone.INFO, "Sound Preview Stopped", "Stopped alarm audio preview.", LogTriggerSources.SIM_REMOVAL)
        } else {
            actionDelegate.startSoundPreview(
                state.settings.simGuard.simAlarmUri,
                state.settings.simGuard.simAlarmName
            )
            _uiState.update { it.copy(isSoundPreviewPlaying = true) }
            setResult("PLAYING", ResultTone.INFO, "Sound Only Preview", "Playing \"${state.settings.simGuard.simAlarmName}\"", LogTriggerSources.SIM_REMOVAL)
        }
    }

    fun testFlashlightStrobe() {
        actionDelegate.testStrobe3s()
        setResult("STROBE", ResultTone.INFO, "Flashlight Strobe (3s)", "Rear torch strobing at 300ms for 3 seconds.", LogTriggerSources.SIM_REMOVAL)
    }

    fun testNotification() {
        val posted = actionDelegate.testNotification()
        setResult(
            chip = if (posted) "POSTED" else "BLOCKED",
            tone = if (posted) ResultTone.OK else ResultTone.WARN,
            title = if (posted) "Alarm Notification Posted" else "Notification Blocked",
            detail = if (posted) "Ongoing Stop notification posted (ID 4004)." else "POST_NOTIFICATIONS permission not granted.",
            triggerSource = LogTriggerSources.SIM_REMOVAL
        )
    }

    fun testStopWhileLocked() {
        actionDelegate.stopAlarm(forceAssumeLocked = true)
        setResult(
            chip = "BLOCKED_LOCKED",
            tone = ResultTone.WARN,
            title = "Stop While Locked Simulated",
            detail = "Logged ALARM_STOP_BLOCKED without stopping alarm.",
            triggerSource = LogTriggerSources.USER_IN_APP
        )
    }

    fun stopActiveAlarm() {
        val stopped = actionDelegate.stopAlarm(forceAssumeLocked = false)
        setResult(
            chip = if (stopped) "SUCCESS" else "BLOCKED_LOCKED",
            tone = if (stopped) ResultTone.OK else ResultTone.WARN,
            title = if (stopped) "SIM Alarm Stopped" else "Stop Alarm Blocked",
            detail = if (stopped) "Alarm stopped via SimAlarmController." else "Unlock phone to stop alarm.",
            triggerSource = LogTriggerSources.USER_IN_APP
        )
    }

    private fun startCountdown(seconds: Int, label: String, onComplete: () -> Unit) {
        cancelCountdown()
        countdownJob = viewModelScope.launch {
            for (remaining in seconds downTo 1) {
                _uiState.update { it.copy(activeCountdown = ActiveCountdown(label, remaining)) }
                delay(1_000L)
            }
            _uiState.update { it.copy(activeCountdown = null) }
            onComplete()
        }
    }

    private fun setResult(
        chip: String,
        tone: ResultTone,
        title: String,
        detail: String,
        triggerSource: String
    ) {
        _uiState.update {
            it.copy(
                lastResult = SimulationResultBanner(
                    chip = chip,
                    tone = tone,
                    title = title,
                    detail = detail,
                    triggerSource = triggerSource
                )
            )
        }
    }

    override fun onCleared() {
        cancelCountdown()
        if (_uiState.value.isSoundPreviewPlaying) {
            actionDelegate.stopSoundPreview()
        }
        super.onCleared()
    }

    class Factory(
        private val context: Context,
        private val settingsRepository: DataStoreSettingsRepository,
        private val logRepository: SqliteActivityLogRepository,
        private val readinessProvider: () -> ReadinessSnapshot
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SimulatorViewModel(
                settingsRepository = settingsRepository,
                logRepository = logRepository,
                actionDelegate = AndroidSimulatorActionDelegate(context, settingsRepository, logRepository),
                phonePersistence = SharedPrefsPhonePersistence(context),
                readinessProvider = readinessProvider
            ) as T
        }
    }
}
