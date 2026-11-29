package ca.mcgill.ecse428.UniRide_Backend.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.mcgill.ecse428.UniRide_Backend.dto.SearchRideResponse;
import ca.mcgill.ecse428.UniRide_Backend.dto.SearchRidesResponse;
import ca.mcgill.ecse428.UniRide_Backend.exception.UniRideException;
import ca.mcgill.ecse428.UniRide_Backend.model.Person;
import ca.mcgill.ecse428.UniRide_Backend.model.Ride;
import ca.mcgill.ecse428.UniRide_Backend.repository.PersonRoleAssignmentRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.RideRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.RideSpecifications;

/** Search for rides (Feature ID04). */
@Service
public class RideSearchService {

    public static final String NO_RIDES_FOUND = "No rides found";

    private final SearchAuthorizationService searchAuthorizationService;
    private final RideSearchValidator rideSearchValidator;
    private final RideRepository rideRepository;
    private final PersonRoleAssignmentRepository assignmentRepository;
    private final SeatAvailabilityCalculator seatAvailabilityCalculator;

    public RideSearchService(SearchAuthorizationService searchAuthorizationService,
            RideSearchValidator rideSearchValidator, RideRepository rideRepository,
            PersonRoleAssignmentRepository assignmentRepository,
            SeatAvailabilityCalculator seatAvailabilityCalculator) {
        this.searchAuthorizationService = searchAuthorizationService;
        this.rideSearchValidator = rideSearchValidator;
        this.rideRepository = rideRepository;
        this.assignmentRepository = assignmentRepository;
        this.seatAvailabilityCalculator = seatAvailabilityCalculator;
    }

    /**
     * Open rides matching the criteria, earliest departure first. Every criterion is optional
     * (null or blank means no filter on it).
     *
     * @param userEmail     email of the signed-in user; they must be a registered UniRide user
     * @param departureDate yyyy-MM-dd, today or later
     * @return the matching rides, with the message "No rides found" when there are none
     * @throws UniRideException 401 "Unauthorized request" if the user is not registered;
     *                          400 "Invalid departure date" or "Departure date cannot be in the past"
     */
    @Transactional(readOnly = true)
    public SearchRidesResponse searchRides(String userEmail, String origin, String destination,
            String departureDate) {
        searchAuthorizationService.authorizeSearch(userEmail);
        rideSearchValidator.checkDepartureDate(departureDate).ifPresent(error -> {
            throw new UniRideException(HttpStatus.BAD_REQUEST, error);
        });
        LocalDate date = rideSearchValidator.toLocalDate(departureDate);

        List<SearchRideResponse> rides = rideRepository
                .findAll(RideSpecifications.openRidesMatching(origin, destination, date),
                        RideSpecifications.BY_DEPARTURE_TIME)
                .stream()
                .map(this::toResponse)
                .toList();
        return rides.isEmpty() ? SearchRidesResponse.noRides(NO_RIDES_FOUND) : SearchRidesResponse.of(rides);
    }

    private SearchRideResponse toResponse(Ride ride) {
        Person driver = assignmentRepository.findPersonByRoleId(ride.getDriver().getId())
                .orElseThrow(() -> new IllegalStateException("Ride " + ride.getId() + " has no driver"));
        return SearchRideResponse.from(ride, driver, seatAvailabilityCalculator.calculateAvailableSeats(ride));
    }
}
