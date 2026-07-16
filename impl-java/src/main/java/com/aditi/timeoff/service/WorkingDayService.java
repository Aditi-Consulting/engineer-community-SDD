package com.aditi.timeoff.service;

import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Counts working days (Mon–Fri) inclusive between two dates.
 * No public holidays — per spec section 6.
 */
@Service
public class WorkingDayService {

    /**
     * Returns the number of Mon–Fri days in [start, end] inclusive.
     * Returns 0 if start is after end.
     */
    public int countWorkingDays(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) return 0;

        int count = 0;
        LocalDate current = start;
        while (!current.isAfter(end)) {
            DayOfWeek day = current.getDayOfWeek();
            if (day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY) {
                count++;
            }
            current = current.plusDays(1);
        }
        return count;
    }
}
