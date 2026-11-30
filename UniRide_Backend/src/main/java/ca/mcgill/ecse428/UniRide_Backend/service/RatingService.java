// TID096
package ca.mcgill.ecse428.UniRide_Backend.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.mcgill.ecse428.UniRide_Backend.dto.DriverRatingSummary;
import ca.mcgill.ecse428.UniRide_Backend.exception.UniRideException;
import ca.mcgill.ecse428.UniRide_Backend.model.Driver;
import ca.mcgill.ecse428.UniRide_Backend.model.Passenger;
import ca.mcgill.ecse428.UniRide_Backend.model.Rating;
import ca.mcgill.ecse428.UniRide_Backend.model.Ride;
import ca.mcgill.ecse428.UniRide_Backend.model.SeatRequestStatus;
import ca.mcgill.ecse428.UniRide_Backend.repository.DriverRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.PassengerRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.PersonRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.RatingRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.RideRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.SeatRequestRepository;

@Service
public class RatingService {

    public static final String UNAUTHORIZED_MESSAGE = "Unauthorized request";
    public static final String USER_NOT_FOUND_MESSAGE = "User not found";
    public static final String TRIP_NOT_FOUND_MESSAGE = "Ride not found";
    public static final String DRIVER_NOT_FOUND_MESSAGE = "Driver not found";

    /** Name of the UNIQUE (ride_id, passenger_id) constraint (V8). */
    static final String UNIQUE_RATING_CONSTRAINT = "rating_ride_passenger_key";

    /** The saved rating, and the driver's average once it is counted. */
    public record RateDriverResult(Rating rating, DriverRatingSummary driverRating) {
    }

    private final RatingRepository ratingRepository;
    private final RideRepository rideRepository;
    private final PersonRepository personRepository;
    private final PassengerRepository passengerRepository;
    private final DriverRepository driverRepository;
    private final SeatRequestRepository seatRequestRepository;
    private final Clock clock;

    private final RatingValidator validator = new RatingValidator();

    public RatingService(RatingRepository ratingRepository, RideRepository rideRepository,
            PersonRepository personRepository, PassengerRepository passengerRepository,
            DriverRepository driverRepository, SeatRequestRepository seatRequestRepository, Clock clock) {
        this.ratingRepository = ratingRepository;
        this.rideRepository = rideRepository;
        this.personRepository = personRepository;
        this.passengerRepository = passengerRepository;
        this.driverRepository = driverRepository;
        this.seatRequestRepository = seatRequestRepository;
        this.clock = clock;
    }

    /**
     * The person with this email rates the driver of a ride. Checks run in this order: there is an
     * email (401), it belongs to a UniRide user (404), the score and comment are valid (400), the
     * ride exists (404), the rater may rate it (403 / 409), and has not rated it yet (409).
     */
    @Transactional
    public RateDriverResult rateDriver(String raterEmail, Integer rideId, Number score, String comment) {
        if (raterEmail == null) {
            throw new UniRideException(HttpStatus.UNAUTHORIZED, UNAUTHORIZED_MESSAGE);
        }
        if (personRepository.findByEmailIgnoreCase(raterEmail).isEmpty()) {
            throw new UniRideException(HttpStatus.NOT_FOUND, USER_NOT_FOUND_MESSAGE);
        }

        int validScore = validator.validateScore(score);
        validator.validateComment(comment);

        Ride ride = Optional.ofNullable(rideId).flatMap(rideRepository::findById)
                .orElseThrow(() -> new UniRideException(HttpStatus.NOT_FOUND, TRIP_NOT_FOUND_MESSAGE));

        // A driver has no Passenger role on their own ride, so this is checked before looking it up.
        Optional<Passenger> passenger = passengerRepository.findByPersonEmail(raterEmail);
        boolean hadAcceptedSeat = passenger
                .map(p -> seatRequestRepository.existsByPassengerAndRideAndStatus(p, ride, SeatRequestStatus.ACCEPTED))
                .orElse(false);
        validator.validateEligibility(ride, drivesTheRide(raterEmail, ride), hadAcceptedSeat);

        Passenger rater = passenger.orElseThrow();
        validator.validateNotAlreadyRated(ratingRepository.existsByRideAndPassenger(ride, rater));

        Rating rating = new Rating(ride, rater, validScore, validator.normalizeComment(comment),
                LocalDateTime.now(clock));
        try {
            rating = ratingRepository.saveAndFlush(rating);
        } catch (DataIntegrityViolationException e) {
            // Two identical requests at the same time: both passed the check above, the database
            // let only one through.
            if (isDuplicateRating(e)) {
                throw new UniRideException(HttpStatus.CONFLICT, RatingValidator.ALREADY_RATED_MESSAGE);
            }
            throw e;
        }

        return new RateDriverResult(rating, getAverageForDriver(ride.getDriver()));
    }

    /** TID093: the driver's average, worked out from their ratings now. */
    @Transactional(readOnly = true)
    public DriverRatingSummary getAverageForDriver(Driver driver) {
        return ratingRepository.getAverageForDriver(driver);
    }

    /** TID101: the average shown on a driver's profile; 404 if there is no such driver. */
    @Transactional(readOnly = true)
    public DriverRatingSummary getAverageForDriverId(Integer driverId) {
        Driver driver = Optional.ofNullable(driverId).flatMap(driverRepository::findById)
                .orElseThrow(() -> new UniRideException(HttpStatus.NOT_FOUND, DRIVER_NOT_FOUND_MESSAGE));
        return getAverageForDriver(driver);
    }

    /**
     * Whether the person with this email is the ride's driver. Passenger and Driver are separate
     * roles of the same person, so this compares the ride's Driver role with that person's.
     */
    private boolean drivesTheRide(String email, Ride ride) {
        Integer rideDriverId = ride.getDriver().getId();
        return driverRepository.findByPersonEmail(email)
                .map(driver -> driver.getId().equals(rideDriverId))
                .orElse(false);
    }

    private static boolean isDuplicateRating(DataIntegrityViolationException e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null && message.contains(UNIQUE_RATING_CONSTRAINT)) {
                return true;
            }
        }
        return false;
    }
}
