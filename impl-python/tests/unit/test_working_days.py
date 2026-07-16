from datetime import date
from app.services.working_days import count_working_days


def test_single_monday_returns_one():
    assert count_working_days(date(2026, 7, 20), date(2026, 7, 20)) == 1


def test_monday_to_friday_returns_five():
    assert count_working_days(date(2026, 7, 20), date(2026, 7, 24)) == 5


def test_thursday_to_monday_spanning_weekend_returns_three():
    # Thu 16, Fri 17, (Sat 18, Sun 19 excluded), Mon 20 = 3
    assert count_working_days(date(2026, 7, 16), date(2026, 7, 20)) == 3


def test_saturday_alone_returns_zero():
    assert count_working_days(date(2026, 7, 18), date(2026, 7, 18)) == 0


def test_sunday_alone_returns_zero():
    assert count_working_days(date(2026, 7, 19), date(2026, 7, 19)) == 0


def test_start_after_end_returns_zero():
    assert count_working_days(date(2026, 7, 24), date(2026, 7, 20)) == 0


def test_full_week_monday_to_sunday_returns_five():
    assert count_working_days(date(2026, 7, 20), date(2026, 7, 26)) == 5
