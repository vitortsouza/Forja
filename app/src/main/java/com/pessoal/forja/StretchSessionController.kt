package com.pessoal.forja

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import com.pessoal.forja.data.GymRepository
import com.pessoal.forja.data.StretchRoutineEntity
import com.pessoal.forja.data.StretchSessionStore
import com.pessoal.forja.service.StretchTimerService
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Dono do ciclo de vida da rotina de alongamento: timer ancorado no relógio,
 * pausa entre posições, rascunho persistido e saved state do serviço em
 * primeiro plano. O ViewModel apenas delega as ações da tela.
 */
class StretchSessionController(
    private val app: Application,
    private val repository: GymRepository,
    private val state: MutableStateFlow<AppUiState>,
    private val scope: CoroutineScope,
    private val errorHandler: CoroutineExceptionHandler
) {

    private var job: Job? = null
    private var tone: ToneGenerator? = null

    private fun launch(block: suspend CoroutineScope.() -> Unit): Job =
        scope.launch(errorHandler, block = block)

    fun start(routine: StretchRoutineEntity) {
        launch {
            val steps = repository.routineSteps(routine)
            if (steps.isEmpty()) {
                state.update { it.copy(message = "Rotina sem exercícios.") }
                return@launch
            }
            val stretches = steps.map { it.stretch }
            val durations = steps.map { it.seconds }
            val sessionId = repository.startStretchSession(routine, stretches.size)
            val firstSeconds = durations.firstOrNull() ?: routine.holdSeconds
            state.update {
                it.copy(
                    stretchSession = StretchSessionUi(
                        sessionId = sessionId,
                        routineTitle = routine.title,
                        stretches = stretches,
                        holdSeconds = routine.holdSeconds,
                        durations = durations,
                        remainingSeconds = firstSeconds,
                        endsAtElapsed = SystemClock.elapsedRealtime() + firstSeconds * 1000L
                    )
                )
            }
            state.value.stretchSession?.let(::persist)
            StretchTimerService.start(app, routine.title)
            beep()
            runTimer()
        }
    }

    fun skip() {
        advance(countAsCompleted = false)
    }

    /** Encerra a pausa antes dos 5 segundos. */
    fun skipBreak() {
        val session = state.value.stretchSession ?: return
        if (session.onBreak) startNext()
    }

    fun previous() {
        val now = SystemClock.elapsedRealtime()
        updateSession { session ->
            val newIndex = if (session.onBreak) {
                session.index
            } else {
                (session.index - 1).coerceAtLeast(0)
            }
            val seconds = session.durations.getOrElse(newIndex) { session.holdSeconds }
            session.copy(
                index = newIndex,
                remainingSeconds = seconds,
                completedCount = (session.completedCount - 1).coerceAtLeast(0),
                onBreak = false,
                breakRemaining = 0,
                running = true,
                endsAtElapsed = now + seconds * 1000L
            )
        }
        state.value.stretchSession?.let(::persist)
    }

    fun togglePause() {
        val now = SystemClock.elapsedRealtime()
        updateSession { session ->
            if (session.running) {
                if (session.onBreak) {
                    session.copy(
                        running = false,
                        breakRemaining = secondsUntil(session.breakEndsAtElapsed, now)
                    )
                } else {
                    session.copy(
                        running = false,
                        remainingSeconds = secondsUntil(session.endsAtElapsed, now)
                    )
                }
            } else {
                if (session.onBreak) {
                    session.copy(
                        running = true,
                        breakEndsAtElapsed = now + session.breakRemaining * 1000L
                    )
                } else {
                    session.copy(
                        running = true,
                        endsAtElapsed = now + session.remainingSeconds * 1000L
                    )
                }
            }
        }
        state.value.stretchSession?.let(::persist)
    }

    fun finish(completed: Int? = null) {
        val session = state.value.stretchSession ?: return
        job?.cancel()
        StretchTimerService.stop(app)
        StretchSessionStore.clear(app)
        val done = (completed ?: session.completedCount).coerceAtMost(session.stretches.size)
        val summary = SessionSummaryUi(
            title = session.routineTitle,
            kind = "stretch",
            durationSeconds = ((System.currentTimeMillis() - session.startedAt) / 1000L)
                .toInt().coerceAtLeast(0),
            setsDone = done,
            setsTotal = session.stretches.size,
            volumeKg = 0.0,
            exercises = session.stretches.size
        )
        launch {
            repository.finishStretchSession(
                sessionId = session.sessionId,
                completed = done,
                total = session.stretches.size
            )
            val sessions = repository.stretchSessions()
            val streak = repository.stretchStreak()
            val progress = repository.loadProgress()
            state.update {
                it.copy(
                    stretchSession = null,
                    stretchSessions = sessions,
                    stretchStreak = streak,
                    progress = progress,
                    summary = summary,
                    message = "Alongamento salvo."
                )
            }
        }
    }

    /** Restaura o rascunho salvo se o Android encerrou o processo no meio da rotina. */
    fun restore() {
        val saved = StretchSessionStore.load(app) ?: return
        val age = System.currentTimeMillis() - saved.savedAt
        if (age > MAX_SAVED_STRETCH_AGE_MILLIS || age < 0) {
            StretchSessionStore.clear(app)
            return
        }
        launch {
            val all = repository.loadStretches()
            val stretches = saved.stretchIds.mapNotNull { id -> all.firstOrNull { it.id == id } }
            if (stretches.size != saved.stretchIds.size || stretches.isEmpty()) {
                StretchSessionStore.clear(app)
                return@launch
            }
            if (state.value.stretchSession != null) return@launch
            state.update {
                it.copy(
                    stretchSession = StretchSessionUi(
                        sessionId = saved.sessionId,
                        routineTitle = saved.routineTitle,
                        stretches = stretches,
                        holdSeconds = saved.holdSeconds,
                        durations = saved.durations,
                        index = saved.index.coerceAtMost(stretches.lastIndex),
                        remainingSeconds = saved.remainingSeconds,
                        running = false,
                        completedCount = saved.completedCount,
                        startedAt = saved.startedAt,
                        onBreak = saved.onBreak,
                        breakRemaining = saved.remainingSeconds,
                        breakTotal = BREAK_SECONDS
                    )
                )
            }
            StretchTimerService.start(app, saved.routineTitle)
            runTimer()
        }
    }

    /** Encerra a sessão sem salvar (importação de backup, por exemplo). */
    fun discard() {
        job?.cancel()
        StretchTimerService.stop(app)
        StretchSessionStore.clear(app)
        state.update { it.copy(stretchSession = null) }
    }

    fun release() {
        tone?.release()
        tone = null
    }

    private fun runTimer() {
        job?.cancel()
        job = launch {
            while (isActive) {
                val session = state.value.stretchSession ?: break
                if (!session.running) {
                    delay(200)
                    continue
                }
                val now = SystemClock.elapsedRealtime()
                if (session.onBreak) {
                    val remaining = secondsUntil(session.breakEndsAtElapsed, now)
                    if (remaining > 0) {
                        if (remaining != session.breakRemaining) {
                            updateSession { it.copy(breakRemaining = remaining) }
                        }
                        delay(200)
                    } else {
                        startNext()
                    }
                } else {
                    val remaining = secondsUntil(session.endsAtElapsed, now)
                    if (remaining > 0) {
                        if (remaining != session.remainingSeconds) {
                            updateSession { it.copy(remainingSeconds = remaining) }
                        }
                        delay(200)
                    } else {
                        advance()
                    }
                }
            }
        }
    }

    private fun secondsUntil(deadline: Long, now: Long): Int {
        if (deadline <= 0L) return 0
        return (((deadline - now) + 999L) / 1000L).toInt().coerceAtLeast(0)
    }

    /**
     * Encerra a posição atual e entra na pausa de [BREAK_SECONDS] segundos,
     * já exibindo o próximo alongamento. Pular não conta como concluído.
     */
    private fun advance(countAsCompleted: Boolean = true) {
        val session = state.value.stretchSession ?: return
        val completed = session.completedCount + if (countAsCompleted) 1 else 0
        if (session.isLast) {
            finish(completed)
            return
        }
        val nextIndex = session.index + 1
        val nextSeconds = session.durations.getOrElse(nextIndex) { session.holdSeconds }
        val now = SystemClock.elapsedRealtime()
        updateSession {
            it.copy(
                index = nextIndex,
                completedCount = completed,
                onBreak = true,
                breakRemaining = BREAK_SECONDS,
                breakTotal = BREAK_SECONDS,
                breakEndsAtElapsed = now + BREAK_SECONDS * 1000L,
                remainingSeconds = nextSeconds,
                running = true
            )
        }
        state.value.stretchSession?.let(::persist)
        beep()
    }

    private fun startNext() {
        val session = state.value.stretchSession ?: return
        val seconds = session.currentSeconds
        updateSession {
            it.copy(
                onBreak = false,
                breakRemaining = 0,
                remainingSeconds = seconds,
                endsAtElapsed = SystemClock.elapsedRealtime() + seconds * 1000L,
                running = true
            )
        }
        state.value.stretchSession?.let(::persist)
        beep()
    }

    private fun updateSession(transform: (StretchSessionUi) -> StretchSessionUi) {
        state.update { current ->
            val session = current.stretchSession ?: return@update current
            current.copy(stretchSession = transform(session))
        }
    }

    private fun persist(session: StretchSessionUi) {
        StretchSessionStore.save(
            context = app,
            sessionId = session.sessionId,
            routineTitle = session.routineTitle,
            stretchIds = session.stretches.map { it.id },
            durations = session.durations,
            holdSeconds = session.holdSeconds,
            index = session.index,
            completedCount = session.completedCount,
            remainingSeconds = if (session.onBreak) {
                session.breakRemaining.coerceAtLeast(1)
            } else {
                session.remainingSeconds.coerceAtLeast(1)
            },
            onBreak = session.onBreak,
            startedAt = session.startedAt
        )
    }

    private fun beep() {
        try {
            tone?.release()
            val generator = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
            tone = generator
            generator.startTone(ToneGenerator.TONE_CDMA_PIP, 150)
            launch {
                delay(300)
                generator.release()
                if (tone === generator) tone = null
            }
        } catch (_: Throwable) {
        }
    }

    private companion object {
        const val BREAK_SECONDS = 5
        const val MAX_SAVED_STRETCH_AGE_MILLIS = 12L * 60L * 60L * 1000L
    }
}
