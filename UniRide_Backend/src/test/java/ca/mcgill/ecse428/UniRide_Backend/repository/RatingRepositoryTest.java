// TID094, TID095
package ca.mcgill.ecse428.UniRide_Backend.repository;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import ca.mcgill.ecse428.UniRide_Backend.TestcontainersConfiguration;
import ca.mcgill.ecse428.UniRide_Backend.dto.DriverRatingSummary;
import ca.mcgill.ecse428.UniRide_Backend.model.Driver;
import ca.mcgill.ecse428.UniRide_Backend.model.Passenger;
import ca.mcgill.ecse428.UniRide_Backend.model.Rating;
import ca.mcgill.ecse428.UniRide_Backend.model.Ride;
import ca.mcgill.ecse428.UniRide_Backend.model.RideStatus;
import ca.mcgill.ecse428.UniRide_Backend.model.SeatRequest;
import ca.mcgill.ecse428.UniRide_Backend.model.SeatRequestStatus;
import jakarta.persistence.EntityManager;

/**
 * The rating constraints as the database enforces them (V8), even if the service checks were
 * skipped, and the rating repository queries. Each test rolls back.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class RatingRepositoryTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 10, 12, 0);

    @Autowired
    private EntityManager entityManager;
    @Autowired
    private RatingRepository ratings;
    @Autowired
    private SeatRequestRepository seatRequests;

    private Driver marc;
    private Passenger jef;
    private Passenger anna;
    private Ride ride1;
    private Ride ride2;

    @BeforeEach
    void createRides() {
        marc = persist(new Driver("QC123456"));
        jef = persist(new Passenger());
        anna = persist(new Passenger());
        ride1 = completedRide(marc, LocalDateTime.of(2026, 11, 1, 9, 0));
        ride2 = completedRide(marc, LocalDateTime.of(2026, 11, 3, 9, 0));
        entityManager.flush();
    }

    // --- TID089: score between 1 and 5 ---

    @ParameterizedTest
    @ValueSource(ints = { 1, 5 })
    void databaseAcceptsScoreAtTheLimits(int score) {
        assertDoesNotThrow(() -> ratings.saveAndFlush(new Rating(ride1, jef, score, null, NOW)));
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 6, -1 })
    void databaseRejectsScoreOutsideOneToFive(int score) {
        assertThrows(DataIntegrityViolationException.class,
                () -> ratings.saveAndFlush(new Rating(ride1, jef, score, null, NOW)));
    }

    // --- TID090: comment optional, at most 500 characters ---

    @Test
    void databaseAcceptsNoComment() {
        Rating saved = ratings.saveAndFlush(new Rating(ride1, jef, 4, null, NOW));
        assertNull(saved.getComment());
    }

    @Test
    void databaseAcceptsCommentOfExactly500Characters() {
        assertDoesNotThrow(() -> ratings.saveAndFlush(new Rating(ride1, jef, 4, "a".repeat(500), NOW)));
    }

    @Test
    void databaseRejectsCommentOver500Characters() {
        assertThrows(DataIntegrityViolationException.class,
                () -> ratings.saveAndFlush(new Rating(ride1, jef, 4, "a".repeat(501), NOW)));
    }

    // --- TID092: one rating per passenger per ride ---

    @Test
    void databaseRejectsSecondRatingOnSameRide() {
        ratings.saveAndFlush(new Rating(ride1, jef, 5, null, NOW));
        DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
                () -> ratings.saveAndFlush(new Rating(ride1, jef, 2, "Changed my mind", NOW)));
        assertTrue(e.getMostSpecificCause().getMessage().contains("rating_ride_passenger_key"));
    }

    @Test
    void samePassengerCanRateDifferentRides() {
        ratings.saveAndFlush(new Rating(ride1, jef, 5, null, NOW));
        assertDoesNotThrow(() -> ratings.saveAndFlush(new Rating(ride2, jef, 4, null, NOW)));
    }

    @Test
    void differentPassengersCanRateSameRide() {
        ratings.saveAndFlush(new Rating(ride1, jef, 5, null, NOW));
        assertDoesNotThrow(() -> ratings.saveAndFlush(new Rating(ride1, anna, 3, null, NOW)));
    }

    // --- TID095: repository queries ---

    @Test
    void findByRideAndPassengerReturnsTheRating() {
        Rating saved = ratings.saveAndFlush(new Rating(ride1, jef, 5, "Great", NOW));
        assertEquals(saved, ratings.findByRideAndPassenger(ride1, jef).orElseThrow());
        assertTrue(ratings.findByRideAndPassenger(ride1, anna).isEmpty());
        assertTrue(ratings.findByRideAndPassenger(ride2, jef).isEmpty());
    }

    @Test
    void existsByRideAndPassenger() {
        ratings.saveAndFlush(new Rating(ride1, jef, 5, null, NOW));
        assertTrue(ratings.existsByRideAndPassenger(ride1, jef));
        assertFalse(ratings.existsByRideAndPassenger(ride1, anna));
    }

    @Test
    void ratingTakesTheDriverOfItsRide() {
        Rating saved = ratings.saveAndFlush(new Rating(ride1, jef, 5, null, NOW));
        assertEquals(marc, saved.getDriver());
    }

    // --- TID093: average for a driver ---

    @Test
    void driverWithoutRatingsHasNoAverage() {
        DriverRatingSummary summary = ratings.getAverageForDriver(marc);
        assertEquals(0, summary.ratingCount());
        assertNull(summary.averageRating());
        assertFalse(summary.hasRatings());
    }

    @Test
    void averageCountsEveryRatingOfTheDriverAcrossRides() {
        ratings.saveAndFlush(new Rating(ride1, anna, 3, null, NOW));
        ratings.saveAndFlush(new Rating(ride1, jef, 4, null, NOW));
        ratings.saveAndFlush(new Rating(ride2, jef, 4, null, NOW));
        DriverRatingSummary summary = ratings.getAverageForDriver(marc);
        assertEquals(3, summary.ratingCount());
        assertEquals(3.67, summary.averageRating());
    }

    @Test
    void averageIgnoresOtherDrivers() {
        Driver sara = persist(new Driver("QC654321"));
        Ride sarasRide = completedRide(sara, LocalDateTime.of(2026, 11, 2, 9, 0));
        ratings.saveAndFlush(new Rating(ride1, jef, 5, null, NOW));
        ratings.saveAndFlush(new Rating(sarasRide, jef, 1, null, NOW));
        assertEquals(5.0, ratings.getAverageForDriver(marc).averageRating());
        assertEquals(1.0, ratings.getAverageForDriver(sara).averageRating());
    }

    // --- TID091: "was a passenger on the trip" query ---

    @Test
    void onlyAnAcceptedSeatRequestMakesSomeoneAPassengerOnTheRide() {
        saveSeatRequest(jef, ride1, SeatRequestStatus.ACCEPTED);
        saveSeatRequest(anna, ride1, SeatRequestStatus.PENDING);
        assertTrue(seatRequests.existsByPassengerAndRideAndStatus(jef, ride1, SeatRequestStatus.ACCEPTED));
        assertFalse(seatRequests.existsByPassengerAndRideAndStatus(anna, ride1, SeatRequestStatus.ACCEPTED));
        assertFalse(seatRequests.existsByPassengerAndRideAndStatus(jef, ride2, SeatRequestStatus.ACCEPTED));
    }

    // --- helpers ---

    private <T> T persist(T entity) {
        entityManager.persist(entity);
        return entity;
    }

    private Ride completedRide(Driver driver, LocalDateTime departure) {
        Ride ride = new Ride(driver, "Montreal", "Ottawa", departure, 60, 4, new BigDecimal("15.00"));
        ride.setStatus(RideStatus.COMPLETED);
        return persist(ride);
    }

    private void saveSeatRequest(Passenger passenger, Ride ride, SeatRequestStatus status) {
        SeatRequest request = new SeatRequest(passenger, ride, 1);
        request.setStatus(status);
        seatRequests.save(request);
        entityManager.flush();
    }
}
