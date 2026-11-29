// TID097
package ca.mcgill.ecse428.UniRide_Backend.dto;

import java.time.LocalDateTime;

import ca.mcgill.ecse428.UniRide_Backend.service.RatingService.RateDriverResult;

public class RatingDto {

    /**
     * Body of POST /api/rides/{rideId}/ratings.
     *
     * @param score   whole number from 1 to 5. A Number, not an int, so a missing score stays null
     *                and 4.5 reaches the validator as 4.5 instead of being cut to 4
     * @param comment optional, at most 500 characters
     */
    public record Request(Number score, String comment) {
    }

    /** The new rating, with the driver's average once it is counted. */
    public record Response(
            Integer id,
            Integer rideId,
            Integer passengerId,
            Integer driverId,
            int score,
            String comment,
            LocalDateTime createdAt,
            Double driverAverageRating,
            long driverRatingCount) {

        public static Response from(RateDriverResult result) {
            var rating = result.rating();
            return new Response(
                    rating.getId(),
                    rating.getRide().getId(),
                    rating.getPassenger().getId(),
                    rating.getDriver().getId(),
                    rating.getScore(),
                    rating.getComment(),
                    rating.getCreatedAt(),
                    result.driverRating().averageRating(),
                    result.driverRating().ratingCount());
        }
    }
}
