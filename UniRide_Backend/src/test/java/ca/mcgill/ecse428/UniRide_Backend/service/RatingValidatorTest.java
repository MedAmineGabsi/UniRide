// TID089, TID090, TID091, TID092
package ca.mcgill.ecse428.UniRide_Backend.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;

import ca.mcgill.ecse428.UniRide_Backend.exception.UniRideException;
import ca.mcgill.ecse428.UniRide_Backend.model.Ride;
import ca.mcgill.ecse428.UniRide_Backend.model.RideStatus;

class RatingValidatorTest {

    private final RatingValidator validator = new RatingValidator();

    private static void assertError(HttpStatus status, String message, Runnable action) {
        UniRideException e = assertThrows(UniRideException.class, action::run);
        assertEquals(status, e.getStatus());
        assertEquals(message, e.getMessage());
    }

    private static Ride rideWithStatus(RideStatus status) {
        Ride ride = Mockito.mock(Ride.class);
        when(ride.getStatus()).thenReturn(status);
        return ride;
    }

    // --- TID089: score ---

    @ParameterizedTest
    @ValueSource(ints = { 1, 2, 3, 4, 5 })
    void scoreFromOneToFiveIsAccepted(int score) {
        assertDoesNotThrow(() -> validator.validateScore(score));
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 6, -1 })
    void scoreOutsideOneToFiveIsRejected(int score) {
        assertError(HttpStatus.BAD_REQUEST, "Score must be between 1 and 5", () -> validator.validateScore(score));
    }

    @ParameterizedTest
    @ValueSource(doubles = { 4.5, 0.5, 2.25, 5.01 })
    void scoreThatIsNotAWholeNumberIsRejected(double score) {
        assertError(HttpStatus.BAD_REQUEST, "Score must be a whole number", () -> validator.validateScore(score));
    }

    @Test
    void wholeNumberWrittenWithDecimalsIsAccepted() {
        assertEquals(4, validator.validateScore(4.0));
        assertEquals(5, validator.validateScore(new BigDecimal("5.00")));
    }

    @Test
    void scoreIsReturnedAsAnInt() {
        assertEquals(3, validator.validateScore(3));
    }

    @Test
    void hugeScoreIsOutOfRangeNotAnOverflow() {
        assertError(HttpStatus.BAD_REQUEST, "Score must be between 1 and 5",
                () -> validator.validateScore(Long.MAX_VALUE));
        assertError(HttpStatus.BAD_REQUEST, "Score must be between 1 and 5", () -> validator.validateScore(1e20));
    }

    @Test
    void missingScoreIsRejected() {
        assertError(HttpStatus.BAD_REQUEST, "Score is required", () -> validator.validateScore(null));
    }

    // --- TID090: comment ---

    @Test
    void missingCommentIsAccepted() {
        assertDoesNotThrow(() -> validator.validateComment(null));
    }

    @Test
    void commentOfExactlyMaxLengthIsAccepted() {
        assertDoesNotThrow(() -> validator.validateComment("a".repeat(500)));
    }

    @Test
    void commentOverMaxLengthIsRejected() {
        assertError(HttpStatus.BAD_REQUEST, "Comment must be at most 500 characters",
                () -> validator.validateComment("a".repeat(501)));
    }

    @Test
    void emojiCountsAsOneCharacter() {
        // 500 emojis = 1000 Java chars, but 500 characters for the database
        assertDoesNotThrow(() -> validator.validateComment("😀".repeat(500)));
    }

    @Test
    void blankCommentIsStoredAsNull() {
        assertNull(validator.normalizeComment(""));
        assertNull(validator.normalizeComment("   "));
        assertNull(validator.normalizeComment(null));
        assertEquals("Smooth ride", validator.normalizeComment("Smooth ride"));
    }

    // --- TID091: eligibility ---

    @Test
    void passengerOfCompletedTripIsEligible() {
        assertDoesNotThrow(() -> validator.validateEligibility(rideWithStatus(RideStatus.COMPLETED), false, true));
    }

    @ParameterizedTest
    @EnumSource(value = RideStatus.class, names = { "OPEN", "FULL", "CANCELLED" })
    void tripThatIsNotCompletedIsRejected(RideStatus status) {
        assertError(HttpStatus.CONFLICT, "Trip is not completed",
                () -> validator.validateEligibility(rideWithStatus(status), false, true));
    }

    @Test
    void userWithoutAcceptedSeatIsRejected() {
        assertError(HttpStatus.FORBIDDEN, "Not a passenger on this trip",
                () -> validator.validateEligibility(rideWithStatus(RideStatus.COMPLETED), false, false));
    }

    @Test
    void driverCannotRateThemselves() {
        assertError(HttpStatus.FORBIDDEN, "Cannot rate yourself",
                () -> validator.validateEligibility(rideWithStatus(RideStatus.COMPLETED), true, false));
    }

    // --- TID092: uniqueness ---

    @Test
    void secondRatingOnSameTripIsRejected() {
        assertError(HttpStatus.CONFLICT, "Already rated", () -> validator.validateNotAlreadyRated(true));
    }

    @Test
    void firstRatingOnTripIsAccepted() {
        assertDoesNotThrow(() -> validator.validateNotAlreadyRated(false));
    }
}
