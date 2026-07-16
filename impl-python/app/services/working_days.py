from datetime import date, timedelta


def count_working_days(start: date, end: date) -> int:
    """
    Count working days (Mon–Fri) inclusive in [start, end].
    Returns 0 if start > end. Excludes weekends; no public holidays.
    """
    if start > end:
        return 0

    count = 0
    current = start
    while current <= end:
        if current.weekday() < 5:  # 0=Mon … 4=Fri
            count += 1
        current += timedelta(days=1)
    return count
