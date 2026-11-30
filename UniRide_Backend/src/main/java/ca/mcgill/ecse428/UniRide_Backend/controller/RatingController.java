// TID097
package ca.mcgill.ecse428.UniRide_Backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import ca.mcgill.ecse428.UniRide_Backend.dto.DriverRatingSummary;
import ca.mcgill.ecse428.UniRide_Backend.dto.RatingDto;
import ca.mcgill.ecse428.UniRide_Backend.exception.UniRideException;
import ca.mcgill.ecse428.UniRide_Backend.service.RatingService;

@CrossOrigin(origins = "*")
@RestController
public class RatingController {

    private static final List<String> EMAIL_CLAIMS = List.of("email", "preferred_username", "upn");

    private final RatingService ratingService;

    public RatingController(RatingService ratingService) {
        this.ratingService = ratingService;
    }

    /** The signed-in passenger rates the driver of this ride. */
    @PostMapping("/api/rides/{rideId}/ratings")
    public ResponseEntity<RatingDto.Response> rateDriver(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Integer rideId,
            @RequestBody RatingDto.Request request) {

        RatingService.RateDriverResult result = ratingService.rateDriver(
                emailOf(jwt), rideId, request.score(), request.comment());

        return new ResponseEntity<>(RatingDto.Response.from(result), HttpStatus.CREATED);
    }

    /**
     * TID101: a driver's average rating, for their profile. 200 with
     * {@code {"averageRating": 4.5, "ratingCount": 2}} (averageRating is null with no ratings),
     * 404 "Driver not found".
     */
    @GetMapping("/api/drivers/{driverId}/rating")
    public DriverRatingSummary getDriverRating(@PathVariable Integer driverId) {
        return ratingService.getAverageForDriverId(driverId);
    }

    private static String emailOf(Jwt jwt) {
        if (jwt == null) {
            throw new UniRideException(HttpStatus.UNAUTHORIZED, RatingService.UNAUTHORIZED_MESSAGE);
        }
        for (String claim : EMAIL_CLAIMS) {
            String value = jwt.getClaimAsString(claim);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        throw new UniRideException(HttpStatus.UNAUTHORIZED, RatingService.UNAUTHORIZED_MESSAGE);
    }
}
