package com.aditi.timeoff;

import com.aditi.timeoff.service.WorkingDayService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class WorkingDayServiceTest {

    private final WorkingDayService service = new WorkingDayService();

    @Test
    void givenSingleMonday_whenCounted_thenReturnsOne() {
        assertThat(service.countWorkingDays(
            LocalDate.of(2026, 7, 20), LocalDate.of(2026, 7, 20))).isEqualTo(1);
    }

    @Test
    void givenMondayToFriday_whenCounted_thenReturnsFive() {
        assertThat(service.countWorkingDays(
            LocalDate.of(2026, 7, 20), LocalDate.of(2026, 7, 24))).isEqualTo(5);
    }

    @Test
    void givenThursdayToMondaySpanningWeekend_whenCounted_thenReturnsThree() {
        // Thu 16, Fri 17, (Sat 18, Sun 19 excluded), Mon 20 = 3
        assertThat(service.countWorkingDays(
            LocalDate.of(2026, 7, 16), LocalDate.of(2026, 7, 20))).isEqualTo(3);
    }

    @Test
    void givenSaturdayAlone_whenCounted_thenReturnsZero() {
        assertThat(service.countWorkingDays(
            LocalDate.of(2026, 7, 18), LocalDate.of(2026, 7, 18))).isEqualTo(0);
    }

    @Test
    void givenSundayAlone_whenCounted_thenReturnsZero() {
        assertThat(service.countWorkingDays(
            LocalDate.of(2026, 7, 19), LocalDate.of(2026, 7, 19))).isEqualTo(0);
    }

    @Test
    void givenStartAfterEnd_whenCounted_thenReturnsZero() {
        assertThat(service.countWorkingDays(
            LocalDate.of(2026, 7, 24), LocalDate.of(2026, 7, 20))).isEqualTo(0);
    }

    @Test
    void givenFullWeekMondayToSunday_whenCounted_thenReturnsFive() {
        assertThat(service.countWorkingDays(
            LocalDate.of(2026, 7, 20), LocalDate.of(2026, 7, 26))).isEqualTo(5);
    }
}
