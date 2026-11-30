// TID094, TID096, TID101
package ca.mcgill.ecse428.UniRide_Backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import ca.mcgill.ecse428.UniRide_Backend.dto.DriverRatingSummary;
import ca.mcgill.ecse428.UniRide_Backend.exception.UniRideException;
import ca.mcgill.ecse428.UniRide_Backend.model.Driver;
import ca.mcgill.ecse428.UniRide_Backend.model.Passenger;
import ca.mcgill.ecse428.UniRide_Backend.model.Person;
import ca.mcgill.ecse428.UniRide_Backend.model.Rating;
import ca.mcgill.ecse428.UniRide_Backend.model.Ride;
import ca.mcgill.ecse428.UniRide_Backend.model.RideStatus;
import ca.mcgill.ecse428.UniRide_Backend.model.SeatRequestStatus;
import ca.mcgill.ecse428.UniRide_Backend.repository.DriverRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.PassengerRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.PersonRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.RatingRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.RideRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.SeatRequestRepository;

@ExtendWith(MockitoExtension.class)
class RatingServiceTest {

    private static final String EMAIL = "jef.smith@mail.mcgill.ca";
    private static final int RIDE_ID = 1;

    /** 10:00 in Montréal on 2026-11-10. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-10T15:00:00Z"),
            ZoneId.of("America/Toronto"));

    @Mock private RatingRepository ratings;
    @Mock private RideRepository rides;
    @Mock private PersonRepository persons;
    @Mock private PassengerRepository passengers;
    @Mock private DriverRepository drivers;
    @Mock private SeatRequestRepository seatRequests;
    @Mock private Passenger passenger;
    @Mock private Driver rideDriver;
    @Mock private Ride ride;

    private RatingService service;

    @BeforeEach
    void setUp() {
        service = new RatingService(ratings, rides, persons, passengers, drivers, seatRequests, CLOCK);
    }

    /** Jef is a registered user with an ACCEPTED seat on the completed ride 1, not yet rated. */
    private void eligiblePassenger() {
        when(persons.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(mock(Person.class)));
        when(rides.findById(RIDE_ID)).thenReturn(Optional.of(ride));
        when(ride.getStatus()).thenReturn(RideStatus.COMPLETED);
        when(ride.getDriver()).thenReturn(rideDriver);
        when(rideDriver.getId()).thenReturn(10);
        when(drivers.findByPersonEmail(EMAIL)).thenReturn(Optional.empty());
        when(passengers.findByPersonEmail(EMAIL)).thenReturn(Optional.of(passenger));
        when(seatRequests.existsByPassengerAndRideAndStatus(passenger, ride, SeatRequestStatus.ACCEPTED))
                .thenReturn(true);
        // not reached when an earlier rule fails
        lenient().when(ratings.existsByRideAndPassenger(ride, passenger)).thenReturn(false);
    }

    private static void assertError(HttpStatus status, String message, UniRideException e) {
        assertEquals(status, e.getStatus());
        assertEquals(message, e.getMessage());
    }

    @Test
    void ratingIsSavedWithTheTimeOfTheClockAndTheNewAverageIsReturned() {
        eligiblePassenger();
        when(ratings.saveAndFlush(any(Rating.class))).thenAnswer(call -> call.getArgument(0));
        DriverRatingSummary average = new DriverRatingSummary(Double.valueOf(4.5), 2L);
        when(ratings.getAverageForDriver(rideDriver)).thenReturn(average);

        RatingService.RateDriverResult result = service.rateDriver(EMAIL, RIDE_ID, 4, "Smooth ride");

        ArgumentCaptor<Rating> saved = ArgumentCaptor.forClass(Rating.class);
        verify(ratings).saveAndFlush(saved.capture());
        assertSame(ride, saved.getValue().getRide());
        assertSame(passenger, saved.getValue().getPassenger());
        assertSame(rideDriver, saved.getValue().getDriver());
        assertEquals(4, saved.getValue().getScore());
        assertEquals("Smooth ride", saved.getValue().getComment());
        assertEquals(LocalDateTime.of(2026, 11, 10, 10, 0), saved.getValue().getCreatedAt());
        assertSame(average, result.driverRating());
    }

    @Test
    void blankCommentIsSavedAsNoComment() {
        eligiblePassenger();
        when(ratings.saveAndFlush(any(Rating.class))).thenAnswer(call -> call.getArgument(0));

        RatingService.RateDriverResult result = service.rateDriver(EMAIL, RIDE_ID, 3, "");

        assertNull(result.rating().getComment());
    }

    @Test
    void unregisteredUserIsUnauthorizedBeforeAnythingElse() {
        when(persons.findByEmailIgnoreCase("fred.smith@gmail.com")).thenReturn(Optional.empty());

        UniRideException e = assertThrows(UniRideException.class,
                () -> service.rateDriver("fred.smith@gmail.com", RIDE_ID, 0, null));

        assertError(HttpStatus.UNAUTHORIZED, "Unauthorized request", e);
        verifyNoInteractions(rides, ratings);
    }

    @Test
    void invalidScoreIsRejectedBeforeLookingUpTheRide() {
        when(persons.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(mock(Person.class)));

        UniRideException e = assertThrows(UniRideException.class,
                () -> service.rateDriver(EMAIL, RIDE_ID, 6, null));

        assertError(HttpStatus.BAD_REQUEST, "Score must be between 1 and 5", e);
        verifyNoInteractions(rides, ratings);
    }

    @Test
    void decimalScoreIsRejectedInsteadOfBeingCutToAWholeNumber() {
        when(persons.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(mock(Person.class)));

        UniRideException e = assertThrows(UniRideException.class,
                () -> service.rateDriver(EMAIL, RIDE_ID, 4.5, null));

        assertError(HttpStatus.BAD_REQUEST, "Score must be a whole number", e);
        verifyNoInteractions(rides, ratings);
    }

    @Test
    void unknownRideIsNotFound() {
        when(persons.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(mock(Person.class)));
        when(rides.findById(99)).thenReturn(Optional.empty());

        UniRideException e = assertThrows(UniRideException.class, () -> service.rateDriver(EMAIL, 99, 4, null));

        assertError(HttpStatus.NOT_FOUND, "Trip not found", e);
    }

    @Test
    void driverOfTheRideCannotRateThemselvesEvenWithoutPassengerRole() {
        String marc = "marc.lavoie@mail.mcgill.ca";
        when(persons.findByEmailIgnoreCase(marc)).thenReturn(Optional.of(mock(Person.class)));
        when(rides.findById(RIDE_ID)).thenReturn(Optional.of(ride));
        when(ride.getDriver()).thenReturn(rideDriver);
        when(rideDriver.getId()).thenReturn(10);
        when(drivers.findByPersonEmail(marc)).thenReturn(Optional.of(rideDriver));
        when(passengers.findByPersonEmail(marc)).thenReturn(Optional.empty());

        UniRideException e = assertThrows(UniRideException.class, () -> service.rateDriver(marc, RIDE_ID, 5, null));

        assertError(HttpStatus.FORBIDDEN, "Cannot rate yourself", e);
        verify(ratings, never()).saveAndFlush(any());
    }

    @Test
    void passengerWithoutAcceptedSeatIsNotAPassengerOnTheTrip() {
        eligiblePassenger();
        when(seatRequests.existsByPassengerAndRideAndStatus(passenger, ride, SeatRequestStatus.ACCEPTED))
                .thenReturn(false);

        UniRideException e = assertThrows(UniRideException.class, () -> service.rateDriver(EMAIL, RIDE_ID, 4, null));

        assertError(HttpStatus.FORBIDDEN, "Not a passenger on this trip", e);
        verify(ratings, never()).saveAndFlush(any());
    }

    @Test
    void secondRatingIsAConflict() {
        eligiblePassenger();
        when(ratings.existsByRideAndPassenger(ride, passenger)).thenReturn(true);

        UniRideException e = assertThrows(UniRideException.class, () -> service.rateDriver(EMAIL, RIDE_ID, 2, null));

        assertError(HttpStatus.CONFLICT, "Already rated", e);
        verify(ratings, never()).saveAndFlush(any());
    }

    @Test
    void duplicateCaughtByTheDatabaseIsAlsoAConflict() {
        eligiblePassenger();
        when(ratings.saveAndFlush(any(Rating.class))).thenThrow(new DataIntegrityViolationException("insert failed",
                new SQLException("duplicate key value violates unique constraint \"rating_ride_passenger_key\"")));

        UniRideException e = assertThrows(UniRideException.class, () -> service.rateDriver(EMAIL, RIDE_ID, 4, null));

        assertError(HttpStatus.CONFLICT, "Already rated", e);
    }

    @Test
    void otherDatabaseErrorsAreNotHidden() {
        eligiblePassenger();
        DataIntegrityViolationException other = new DataIntegrityViolationException("insert failed",
                new SQLException("violates check constraint \"rating_score_check\""));
        when(ratings.saveAndFlush(any(Rating.class))).thenThrow(other);

        assertSame(other, assertThrows(DataIntegrityViolationException.class,
                () -> service.rateDriver(EMAIL, RIDE_ID, 4, null)));
    }

    // ------------------------------------------------------------------ TID101: profile average

    @Test
    void driverProfileAverageIsLookedUpById() {
        DriverRatingSummary average = new DriverRatingSummary(Double.valueOf(4.33), 3L);
        when(drivers.findById(10)).thenReturn(Optional.of(rideDriver));
        when(ratings.getAverageForDriver(rideDriver)).thenReturn(average);

        assertSame(average, service.getAverageForDriverId(10));
    }

    @Test
    void driverProfileAverageOfAnUnknownDriverIsNotFound() {
        when(drivers.findById(99)).thenReturn(Optional.empty());

        UniRideException e = assertThrows(UniRideException.class, () -> service.getAverageForDriverId(99));

        assertError(HttpStatus.NOT_FOUND, "Driver not found", e);
        verifyNoInteractions(ratings);
    }

    @Test
    void driverProfileAverageWithoutAnIdIsNotFound() {
        UniRideException e = assertThrows(UniRideException.class, () -> service.getAverageForDriverId(null));

        assertError(HttpStatus.NOT_FOUND, "Driver not found", e);
        verifyNoInteractions(drivers, ratings);
    }
}
