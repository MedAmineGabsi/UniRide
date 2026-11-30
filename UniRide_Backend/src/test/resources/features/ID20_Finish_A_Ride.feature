@ID20
Feature: Finish a Ride
  As a UniRide Driver
  I want to mark my ride as finished
  So that the ride is recorded as completed and passengers can rate me afterwards

  # Rules: only the driver who posted the ride can finish it.
  # Open and Full rides can be finished at or after their scheduled arrival,
  # which is one hour after the departure time.

  Background:
    Given the current date and time is "2027-05-08 13:00"
    And the following drivers exist:
      | email                      | firstName | lastName | licenseNumber | student_id |
      | marc.lavoie@mail.mcgill.ca | Marc      | Lavoie   | QC123456      | 260100001  |
      | sara.nguyen@mail.mcgill.ca | Sara      | Nguyen   | QC654321      | 260100002  |
    And the following passengers exist:
      | email                    | studentID | firstName | lastName |
      | jef.smith@mail.mcgill.ca | 260200001 | Jef       | Smith    |
    And the following rides exist:
      | ride_id | driver                     | origin   | destination | departure_date_time | total_seats | accepted_seats | price_per_seat | status    |
      |       1 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2027-05-08 11:00 |           4 |              4 |          15.00 | Full      |
      |       2 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2027-05-08 11:00 |           4 |              0 |          15.00 | Cancelled |
      |       3 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2027-05-08 12:00 |           4 |              1 |          15.00 | Open      |
      |       4 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2027-05-08 12:01 |           4 |              1 |          15.00 | Open      |
      |       5 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2027-05-08 11:00 |           4 |              2 |          15.00 | Completed |

  Scenario: Driver finishes their full ride (Normal Flow)
    When user "marc.lavoie@mail.mcgill.ca" attempts to finish ride 1
    Then ride 1 has status "Completed"

  Scenario: Driver finishes an open ride exactly at its scheduled arrival (Alternate Flow)
    When user "marc.lavoie@mail.mcgill.ca" attempts to finish ride 3
    Then ride 3 has status "Completed"

  Scenario: Driver attempts to finish a ride before its scheduled arrival (Error Flow)
    When user "marc.lavoie@mail.mcgill.ca" attempts to finish ride 4
    Then a "Ride cannot be finished before its scheduled arrival" message is issued
    And ride 4 has status "Open"

  Scenario Outline: Someone other than the ride's driver attempts to finish it (Error Flow)
    When user "<email>" attempts to finish ride 1
    Then an "Only the ride owner can finish it" message is issued
    And ride 1 has status "Full"

    Examples:
      | email                      |
      | sara.nguyen@mail.mcgill.ca |
      | jef.smith@mail.mcgill.ca   |

  Scenario Outline: Driver attempts to finish a ride that is not open or full (Error Flow)
    When user "marc.lavoie@mail.mcgill.ca" attempts to finish ride <ride_id>
    Then an "Only open or full rides can be finished" message is issued
    And ride <ride_id> has status "<status>"

    Examples:
      | ride_id | status    |
      |       2 | Cancelled |
      |       5 | Completed |

  Scenario: Driver attempts to finish a ride that does not exist (Error Flow)
    Given ride 99 does not exist
    When user "marc.lavoie@mail.mcgill.ca" attempts to finish ride 99
    Then a "Ride not found" message is issued
