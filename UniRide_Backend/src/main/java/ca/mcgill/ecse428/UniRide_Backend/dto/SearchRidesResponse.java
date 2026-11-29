package ca.mcgill.ecse428.UniRide_Backend.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Body of a ride search (Feature ID04).
 *
 * @param message "No rides found" when nothing matches; left out of the JSON otherwise
 * @param rides   the matching rides, earliest departure first (empty when nothing matches)
 */
public record SearchRidesResponse(
        @JsonInclude(JsonInclude.Include.NON_NULL) String message,
        List<SearchRideResponse> rides) {

    public static SearchRidesResponse of(List<SearchRideResponse> rides) {
        return new SearchRidesResponse(null, List.copyOf(rides));
    }

    public static SearchRidesResponse noRides(String message) {
        return new SearchRidesResponse(message, List.of());
    }
}
