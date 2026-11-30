@ID07
Feature: Respond to Seat Request
  As a UniRide Driver
  I want to accept or reject seat requests for my ride
  So that I can manage who travels with me and ensure I don't exceed my vehicle's capacity

  Background:
    Given the current date and time is "2026-11-01 08:00"
    And the following drivers exist:
      | email                      | firstName | lastName | licenseNumber | student_id |
      | marc.lavoie@mail.mcgill.ca | Marc      | Lavoie   | QC123456      | 260100001  |
      | sara.nguyen@mail.mcgill.ca | Sara      | Nguyen   | QC654321      | 260100002  |
    And the following passengers exist:
      | email                     | studentID | firstName | lastName |
      | jef.smith@mail.mcgill.ca  | 260200001 | Jef       | Smith    |
      | alice.wong@mail.mcgill.ca | 260200002 | Alice     | Wong     |
    And the following rides exist:
      | ride_id | driver                     | origin   | destination | departure_date_time | total_seats | accepted_seats | price_per_seat | status |
      |       1 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2026-11-10 09:00 |           4 |              1 |          15.00 | Open   |
      |       2 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2026-11-10 14:00 |           4 |              4 |          15.00 | Full   |
      |       3 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2026-11-11 09:00 |           4 |              3 |          15.00 | Open   |

  Scenario Outline: Driver responds to a pending seat request (Normal Flow)
    Given passenger "jef.smith@mail.mcgill.ca" already has a seat request on ride 1 with status "Pending"
    When user "marc.lavoie@mail.mcgill.ca" responds to the seat request of passenger "jef.smith@mail.mcgill.ca" on ride 1 with "<new_status>"
    Then the seat request of passenger "jef.smith@mail.mcgill.ca" on ride 1 has status "<new_status>"

    Examples:
      | new_status |
      | Accepted   |
      | Rejected   |

  Scenario: Driver rejects a request on a full ride (Alternate Flow)
    Given passenger "alice.wong@mail.mcgill.ca" already has a seat request on ride 2 with status "Pending"
    When user "marc.lavoie@mail.mcgill.ca" responds to the seat request of passenger "alice.wong@mail.mcgill.ca" on ride 2 with "Rejected"
    Then the seat request of passenger "alice.wong@mail.mcgill.ca" on ride 2 has status "Rejected"

  Scenario: Driver accepts the request for the last available seat (Alternate Flow)
    Given passenger "jef.smith@mail.mcgill.ca" already has a seat request on ride 3 with status "Pending"
    When user "marc.lavoie@mail.mcgill.ca" responds to the seat request of passenger "jef.smith@mail.mcgill.ca" on ride 3 with "Accepted"
    Then the seat request of passenger "jef.smith@mail.mcgill.ca" on ride 3 has status "Accepted"
    And ride 3 has status "Full"

  Scenario: Another driver attempts to respond to a seat request (Error Flow)
    Given passenger "jef.smith@mail.mcgill.ca" already has a seat request on ride 1 with status "Pending"
    When user "sara.nguyen@mail.mcgill.ca" responds to the seat request of passenger "jef.smith@mail.mcgill.ca" on ride 1 with "Accepted"
    Then an "Only the ride owner can respond to seat requests" message is issued
    And the seat request of passenger "jef.smith@mail.mcgill.ca" on ride 1 has status "Pending"

  Scenario: Driver attempts to accept a seat request when the ride is full (Error Flow)
    Given passenger "alice.wong@mail.mcgill.ca" already has a seat request on ride 2 with status "Pending"
    When user "marc.lavoie@mail.mcgill.ca" responds to the seat request of passenger "alice.wong@mail.mcgill.ca" on ride 2 with "Accepted"
    Then a "Not enough seats available" message is issued
    And the seat request of passenger "alice.wong@mail.mcgill.ca" on ride 2 has status "Pending"

  Scenario Outline: Driver attempts to respond to a request that is not pending (Error Flow)
    Given passenger "jef.smith@mail.mcgill.ca" already has a seat request on ride 1 with status "<current_status>"
    When user "marc.lavoie@mail.mcgill.ca" responds to the seat request of passenger "jef.smith@mail.mcgill.ca" on ride 1 with "Accepted"
    Then an "Only pending seat requests can be answered" message is issued
    And the seat request of passenger "jef.smith@mail.mcgill.ca" on ride 1 has status "<current_status>"

    Examples:
      | current_status |
      | Accepted       |
      | Rejected       |
      | Cancelled      |

  Scenario: Driver attempts to respond to a seat request that does not exist (Error Flow)
    Given passenger "alice.wong@mail.mcgill.ca" has no seat request on ride 1
    When user "marc.lavoie@mail.mcgill.ca" responds to the seat request of passenger "alice.wong@mail.mcgill.ca" on ride 1 with "Accepted"
    Then a "Seat request not found" message is issued
