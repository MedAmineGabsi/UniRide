// TID093
package ca.mcgill.ecse428.UniRide_Backend.dto;

/**
 * A driver's average rating, worked out from their ratings each time it is asked for (never
 * stored).
 *
 * @param averageRating mean score rounded to 2 decimals, or null when the driver has no rating
 * @param ratingCount   number of ratings the driver has received
 */
public record DriverRatingSummary(Double averageRating, long ratingCount) {

    /** Built by the {@code RatingRepository.getAverageForDriver} query: avg() and count(). */
    public DriverRatingSummary(Double averageRating, Long ratingCount) {
        this(averageRating, ratingCount == null ? 0L : ratingCount.longValue());
    }

    public DriverRatingSummary {
        if (ratingCount == 0) {
            averageRating = null;
        } else if (averageRating != null) {
            averageRating = Math.round(averageRating * 100) / 100.0;
        }
    }

    public boolean hasRatings() {
        return ratingCount > 0;
    }
}
