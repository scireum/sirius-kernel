/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.timer

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import sirius.kernel.SiriusExtension
import sirius.kernel.async.Future
import sirius.kernel.commons.TimeProvider
import sirius.kernel.commons.Wait
import sirius.kernel.di.std.Part
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests the [EveryDay] class.
 */
@ExtendWith(SiriusExtension::class)
class EveryDayTaskTest {

    @Test
    fun `EveryDayTask is executed`() {
        // We pretend that it is the start hour to execute all tasks...
        timeProvider.setClock(localClockAt(LocalDateTime.of(2020, 2, 20, 22, 2, 42)))
        timers.runEveryDayTimers(22)
        EndOfDayTestTask.executed.await(Duration.ofSeconds(30))

        assertTrue { EndOfDayTestTask.executed.isSuccessful }

        // Reset the clock to the current time...
        timeProvider.setClock(Clock.systemDefaultZone())
    }

    @Test
    fun `EveryDayTask is not executed if timeout is reached`() {
        EndOfDayTestTask.executed = Future()
        // We set an artificial clock in the morning where no tasks should run anymore...
        timeProvider.setClock(localClockAt(LocalDateTime.of(2020, 2, 20, 6, 2, 42)))
        // We pretend it to be the start hour of end of day tasks...
        timers.runEveryDayTimers(22)
        Wait.seconds(2.0)
        assertFalse { EndOfDayTestTask.executed.isSuccessful }

        // Reset the clock to the current time...
        timeProvider.setClock(Clock.systemDefaultZone())
    }

    /**
     * Creates a fixed clock showing the given local date and time in the system time zone, so that the hour seen by
     * the timers does not depend on the zone of the machine running the test.
     */
    private fun localClockAt(localDateTime: LocalDateTime): Clock {
        val zone = ZoneId.systemDefault()
        return Clock.fixed(localDateTime.atZone(zone).toInstant(), zone)
    }

    companion object {
        @Part
        @JvmStatic
        private lateinit var timeProvider: TimeProvider

        @Part
        @JvmStatic
        private lateinit var endOfDayTaskExecutor: EndOfDayTaskExecutor

        @Part
        @JvmStatic
        private lateinit var timers: Timers
    }
}
