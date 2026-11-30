@ID08
Feature: Rate Driver Experience
  As a UniRide Passenger
  I want to rate my driver from 1 to 5 stars, with an optional comment, after a completed ride
  So that other students can see how reliable and pleasant the driver is

  # Rules: the ride must be Completed and the rater must have an Accepted seat request on it.
  # A driver cannot rate their own ride. A passenger can rate a driver only once per ride. The score is required and is a whole number from 1 to 5.
  # The comment is optional and has at most 500 characters.

  Background:
    Given the current date and time is "2026-11-10 08:00"
    And the following drivers exist:
      | email                      | firstName | lastName | licenseNumber | student_id |
      | marc.lavoie@mail.mcgill.ca | Marc      | Lavoie   | QC123456      | 260100001  |
    And the following passengers exist:
      | email                    | studentID | firstName | lastName |
      | jef.smith@mail.mcgill.ca | 260200001 | Jef       | Smith    |
      | anna.lee@mail.mcgill.ca  | 260200002 | Anna      | Lee      |
      | tom.roy@mail.mcgill.ca   | 260200003 | Tom       | Roy      |
    And the following rides exist:
      | ride_id | driver                     | origin   | destination | departure_date_time | total_seats | accepted_seats | price_per_seat | status    |
      |       1 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2026-11-01 09:00 |           4 |              2 |          15.00 | Completed |
      |       2 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2026-11-03 09:00 |           4 |              1 |          15.00 | Completed |
      |       3 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2026-11-12 09:00 |           4 |              1 |          15.00 | Open      |
      |       4 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2026-11-13 09:00 |           4 |              4 |          15.00 | Full      |
      |       5 | marc.lavoie@mail.mcgill.ca | Montreal | Ottawa      |    2026-11-14 09:00 |           4 |              1 |          15.00 | Cancelled |
    And passenger "jef.smith@mail.mcgill.ca" already has a seat request on ride 1 with status "Accepted"
    And passenger "anna.lee@mail.mcgill.ca" already has a seat request on ride 1 with status "Accepted"
    And passenger "tom.roy@mail.mcgill.ca" already has a seat request on ride 1 with status "Rejected"
    And passenger "jef.smith@mail.mcgill.ca" already has a seat request on ride 2 with status "Accepted"
    And passenger "anna.lee@mail.mcgill.ca" already has a seat request on ride 2 with status "Pending"
    And passenger "jef.smith@mail.mcgill.ca" already has a seat request on ride 3 with status "Accepted"
    And passenger "jef.smith@mail.mcgill.ca" already has a seat request on ride 4 with status "Accepted"
    And passenger "jef.smith@mail.mcgill.ca" already has a seat request on ride 5 with status "Accepted"

  Scenario Outline: Passenger rates the driver of a completed ride (Normal Flow)
    When user "jef.smith@mail.mcgill.ca" rates the driver of ride 1 with score <score> and comment "<comment>"
    Then a rating is created by passenger "jef.smith@mail.mcgill.ca" for driver "marc.lavoie@mail.mcgill.ca" on ride 1 with score <score> and comment "<comment>"

    Examples:
      | score | comment                      |
      |     1 | Arrived 40 minutes late      |
      |     5 | Great driver, very punctual! |

  Scenario: Passenger rates the driver without a comment (Alternate Flow)
    When user "jef.smith@mail.mcgill.ca" rates the driver of ride 1 with score 3 and no comment
    Then a rating is created by passenger "jef.smith@mail.mcgill.ca" for driver "marc.lavoie@mail.mcgill.ca" on ride 1 with score 3 and no comment

  Scenario: Passenger rates the driver with a comment of the maximum length (Alternate Flow)
    When user "jef.smith@mail.mcgill.ca" rates the driver of ride 1 with score 4 and a comment of 500 characters
    Then a rating is created by passenger "jef.smith@mail.mcgill.ca" for driver "marc.lavoie@mail.mcgill.ca" on ride 1 with score 4 and a comment of 500 characters

  Scenario: Driver's average rating is updated after a new rating (Normal Flow)
    Given passenger "anna.lee@mail.mcgill.ca" has rated the driver of ride 1 with score 3
    When user "jef.smith@mail.mcgill.ca" rates the driver of ride 1 with score 4 and no comment
    Then driver "marc.lavoie@mail.mcgill.ca" has an average rating of 3.5 from 2 ratings

  Scenario: Driver's average rating includes ratings from different rides (Alternate Flow)
    Given passenger "jef.smith@mail.mcgill.ca" has rated the driver of ride 1 with score 5
    When user "jef.smith@mail.mcgill.ca" rates the driver of ride 2 with score 4 and no comment
    Then driver "marc.lavoie@mail.mcgill.ca" has an average rating of 4.5 from 2 ratings

  Scenario: Driver with no ratings has no average rating (Alternate Flow)
    When the average rating of driver "marc.lavoie@mail.mcgill.ca" is requested
    Then driver "marc.lavoie@mail.mcgill.ca" has no average rating

  Scenario Outline: Passenger gives a score outside 1 to 5 (Error Flow)
    When user "jef.smith@mail.mcgill.ca" rates the driver of ride 1 with score <score> and no comment
    Then a "Score must be between 1 and 5" message is issued
    And no rating is created

    Examples:
      | score |
      |     0 |
      |     6 |
      |    -1 |

  Scenario: Passenger submits a rating without a score (Error Flow)
    When user "jef.smith@mail.mcgill.ca" rates the driver of ride 1 without a score
    Then a "Score is required" message is issued
    And no rating is created

  Scenario: Passenger submits a comment that is too long (Error Flow)
    When user "jef.smith@mail.mcgill.ca" rates the driver of ride 1 with score 4 and a comment of 501 characters
    Then a "Comment must be at most 500 characters" message is issued
    And no rating is created

  Scenario Outline: Passenger rates the driver of a ride that is not completed (Error Flow)
    When user "jef.smith@mail.mcgill.ca" rates the driver of ride <ride_id> with score 4 and no comment
    Then a "Ride is not completed" message is issued
    And no rating is created

    Examples:
      | ride_id |
      |       3 |
      |       4 |
      |       5 |

  Scenario Outline: User without an accepted seat on the ride tries to rate the driver (Error Flow)
    When user "<email>" rates the driver of ride <ride_id> with score 4 and no comment
    Then a "Not a passenger on this ride" message is issued
    And no rating is created

    Examples:
      | email                   | ride_id |
      | tom.roy@mail.mcgill.ca  |       1 |
      | anna.lee@mail.mcgill.ca |       2 |
      | tom.roy@mail.mcgill.ca  |       2 |

  Scenario: Driver tries to rate themselves (Error Flow)
    When user "marc.lavoie@mail.mcgill.ca" rates the driver of ride 1 with score 5 and no comment
    Then a "Cannot rate yourself" message is issued
    And no rating is created

  Scenario: Passenger rates the same ride twice (Error Flow)
    Given passenger "jef.smith@mail.mcgill.ca" has rated the driver of ride 1 with score 5
    When user "jef.smith@mail.mcgill.ca" rates the driver of ride 1 with score 2 and no comment
    Then an "Already rated" message is issued
    And driver "marc.lavoie@mail.mcgill.ca" has an average rating of 5.0 from 1 ratings

  Scenario: Passenger rates the driver of a ride that does not exist (Error Flow)
    Given ride 99 does not exist
    When user "jef.smith@mail.mcgill.ca" rates the driver of ride 99 with score 4 and no comment
    Then a "Ride not found" message is issued
    And no rating is created

  Scenario: Unregistered user tries to rate a driver (Error Flow)
    Given no UniRide user exists with email "fred.smith@gmail.com"
    When user "fred.smith@gmail.com" rates the driver of ride 1 with score 4 and no comment
    Then a "User not found" message is issued
    And no rating is created
