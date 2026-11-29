// TID089, TID090, TID091, TID092
package ca.mcgill.ecse428.UniRide_Backend.service;

import java.math.BigDecimal;

import org.springframework.http.HttpStatus;

import ca.mcgill.ecse428.UniRide_Backend.exception.UniRideException;
import ca.mcgill.ecse428.UniRide_Backend.model.Ride;
import ca.mcgill.ecse428.UniRide_Backend.model.RideStatus;

/**
 * Rules for a passenger rating the driver of a ride. The same rules are enforced in the
 * database (V8) where a single table is enough: score range, comment length, uniqueness.
 */
public class RatingValidator {

    public static final int MIN_SCORE = 1;
    public static final int MAX_SCORE = 5;
    public static final int COMMENT_MAX_LENGTH = 500;

    public static final String SCORE_REQUIRED_MESSAGE = "Score is required";
    public static final String SCORE_RANGE_MESSAGE = "Score must be between 1 and 5";
    public static final String SCORE_WHOLE_NUMBER_MESSAGE = "Score must be a whole number";
    public static final String COMMENT_TOO_LONG_MESSAGE = "Comment must be at most 500 characters";
    public static final String TRIP_NOT_COMPLETED_MESSAGE = "Trip is not completed";
    public static final String NOT_A_PASSENGER_MESSAGE = "Not a passenger on this trip";
    public static final String CANNOT_RATE_YOURSELF_MESSAGE = "Cannot rate yourself";
    public static final String ALREADY_RATED_MESSAGE = "Already rated";

    /**
     * TID089: required, whole number from 1 to 5. Takes the number as sent (e.g. 4.5 stays 4.5
     * instead of being cut to 4) and returns it as an int once it is valid. 4.0 counts as 4.
     */
    public int validateScore(Number score) {
        if (score == null) {
            throw new UniRideException(HttpStatus.BAD_REQUEST, SCORE_REQUIRED_MESSAGE);
        }
        BigDecimal value = new BigDecimal(score.toString());
        if (value.signum() != 0 && value.stripTrailingZeros().scale() > 0) {
            throw new UniRideException(HttpStatus.BAD_REQUEST, SCORE_WHOLE_NUMBER_MESSAGE);
        }
        if (value.compareTo(BigDecimal.valueOf(MIN_SCORE)) < 0 || value.compareTo(BigDecimal.valueOf(MAX_SCORE)) > 0) {
            throw new UniRideException(HttpStatus.BAD_REQUEST, SCORE_RANGE_MESSAGE);
        }
        return value.intValueExact();
    }

    /**
     * TID090: optional, at most 500 characters. Counts characters the same way as Postgres
     * {@code char_length} (code points), so an emoji counts as one.
     */
    public void validateComment(String comment) {
        if (comment != null && comment.codePointCount(0, comment.length()) > COMMENT_MAX_LENGTH) {
            throw new UniRideException(HttpStatus.BAD_REQUEST, COMMENT_TOO_LONG_MESSAGE);
        }
    }

    /** An empty or blank comment means "no comment" and is stored as null. */
    public String normalizeComment(String comment) {
        return comment == null || comment.isBlank() ? null : comment;
    }

    /**
     * TID091: who may rate the driver of this ride. The caller works out both facts by comparing
     * the person behind the roles (Driver and Passenger are separate roles of the same person).
     *
     * @param raterDrivesTheRide  the rater is the ride's driver
     * @param raterHadAcceptedSeat the rater had an ACCEPTED seat request on the ride
     */
    public void validateEligibility(Ride ride, boolean raterDrivesTheRide, boolean raterHadAcceptedSeat) {
        if (raterDrivesTheRide) {
            throw new UniRideException(HttpStatus.FORBIDDEN, CANNOT_RATE_YOURSELF_MESSAGE);
        }
        if (ride.getStatus() != RideStatus.COMPLETED) {
            throw new UniRideException(HttpStatus.CONFLICT, TRIP_NOT_COMPLETED_MESSAGE);
        }
        if (!raterHadAcceptedSeat) {
            throw new UniRideException(HttpStatus.FORBIDDEN, NOT_A_PASSENGER_MESSAGE);
        }
    }

    /** TID092: one rating per passenger per ride. */
    public void validateNotAlreadyRated(boolean alreadyRated) {
        if (alreadyRated) {
            throw new UniRideException(HttpStatus.CONFLICT, ALREADY_RATED_MESSAGE);
        }
    }
}
