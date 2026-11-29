// TID094
package ca.mcgill.ecse428.UniRide_Backend.cucumber;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import ca.mcgill.ecse428.UniRide_Backend.dto.DriverRatingSummary;
import ca.mcgill.ecse428.UniRide_Backend.model.Driver;
import ca.mcgill.ecse428.UniRide_Backend.model.Passenger;
import ca.mcgill.ecse428.UniRide_Backend.model.Rating;
import ca.mcgill.ecse428.UniRide_Backend.model.Ride;
import ca.mcgill.ecse428.UniRide_Backend.repository.DriverRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.PassengerRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.RatingRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.RideRepository;
import ca.mcgill.ecse428.UniRide_Backend.service.RatingService;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import tools.jackson.databind.json.JsonMapper;

/**
 * Step definitions for ID08 Rate Driver Experience. The Background (current date, drivers,
 * passengers, rides, seat requests) uses the ID05 steps in {@link SeatRequestStepDefinitions}.
 */
public class RateDriverStepDefinitions {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private DriverRepository driverRepository;
    @Autowired
    private PassengerRepository passengerRepository;
    @Autowired
    private RideRepository rideRepository;
    @Autowired
    private RatingRepository ratingRepository;
    @Autowired
    private RatingService ratingService;
    @Autowired
    private LastResponse lastResponse;
    @Autowired
    private RideIds rideIds;

    private MockMvc mockMvc;
    private long ratingCountBefore;

    @Before("@ID08")
    public void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // ------------------------------------------------------------------ Given

    /** Saved directly, as the starting state of the scenario. */
    @Given("passenger {string} has rated the driver of ride {int} with score {int}")
    public void passengerHasRatedTheDriver(String email, int rideId, int score) {
        ratingRepository.save(new Rating(ride(rideId), passenger(email), score, null, LocalDateTime.now()));
    }

    @Given("ride {int} does not exist")
    public void rideDoesNotExist(int rideId) {
        assertFalse(rideRepository.existsById(rideIds.databaseIdOf(rideId)));
    }

    // ------------------------------------------------------------------ When

    /** {bigdecimal} so a score like 4.5 is sent as 4.5; whole scores are sent as integers (4). */
    @When("passenger {string} rates the driver of ride {int} with score {bigdecimal} and comment {string}")
    public void passengerRatesWithComment(String email, int rideId, BigDecimal score, String comment)
            throws Exception {
        rate(email, rideId, score, comment);
    }

    @When("passenger {string} rates the driver of ride {int} with score {int} and a comment of {int} characters")
    public void passengerRatesWithCommentOfLength(String email, int rideId, int score, int length) throws Exception {
        rate(email, rideId, score, "a".repeat(length));
    }

    @When("passenger {string} rates the driver of ride {int} without a score")
    public void passengerRatesWithoutScore(String email, int rideId) throws Exception {
        rate(email, rideId, null, null);
    }

    // ------------------------------------------------------------------ Then

    @Then("the rate-driver response status is {int}")
    public void theResponseStatusIs(int status) throws Exception {
        MockHttpServletResponse response = lastResponse.get();
        assertEquals(status, response.getStatus(), response.getContentAsString());
    }

    @Then("a rating is created by passenger {string} for driver {string} on ride {int} with score {int} and comment {string}")
    public void ratingIsCreatedWithComment(String passengerEmail, String driverEmail, int rideId, int score,
            String comment) {
        Rating rating = createdRating(passengerEmail, driverEmail, rideId, score);
        if (comment.isBlank()) {
            assertNull(rating.getComment(), "A blank comment is stored as no comment");
        } else {
            assertEquals(comment, rating.getComment());
        }
    }

    @Then("a rating is created by passenger {string} for driver {string} on ride {int} with score {int}")
    public void ratingIsCreated(String passengerEmail, String driverEmail, int rideId, int score) {
        createdRating(passengerEmail, driverEmail, rideId, score);
    }

    @Then("driver {string} has an average rating of {double} from {int} ratings")
    public void driverHasAverageRating(String email, double average, int count) {
        DriverRatingSummary summary = ratingService.getAverageForDriver(driver(email));
        assertEquals(count, summary.ratingCount());
        assertEquals(average, summary.averageRating());
    }

    @Then("driver {string} has no average rating")
    public void driverHasNoAverageRating(String email) {
        DriverRatingSummary summary = ratingService.getAverageForDriver(driver(email));
        assertEquals(0, summary.ratingCount());
        assertNull(summary.averageRating());
    }

    @Then("no rating is created")
    public void noRatingIsCreated() throws Exception {
        assertNoRatingCreated();
    }

    @Then("no additional rating is created")
    public void noAdditionalRatingIsCreated() throws Exception {
        assertNoRatingCreated();
    }

    // ------------------------------------------------------------------ helpers

    private void rate(String email, int rideId, Number score, String comment) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        if (score != null) {
            body.put("score", score);
        }
        if (comment != null) {
            body.put("comment", comment);
        }
        ratingCountBefore = ratingRepository.count();
        lastResponse.set(mockMvc.perform(post("/api/rides/{rideId}/ratings", rideIds.databaseIdOf(rideId))
                .with(jwt().jwt(token -> token.claim("email", email)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(body)))
                .andReturn()
                .getResponse());
    }

    private Rating createdRating(String passengerEmail, String driverEmail, int rideId, int score) {
        MockHttpServletResponse response = lastResponse.get();
        assertEquals(HttpStatus.CREATED.value(), response.getStatus());
        Rating rating = ratingRepository.findByRideAndPassenger(ride(rideId), passenger(passengerEmail))
                .orElseThrow(() -> new AssertionError("No rating by " + passengerEmail + " on ride " + rideId));
        assertEquals(driver(driverEmail).getId(), rating.getDriver().getId());
        assertEquals(score, rating.getScore());
        return rating;
    }

    private void assertNoRatingCreated() throws Exception {
        MockHttpServletResponse response = lastResponse.get();
        assertNotEquals(HttpStatus.CREATED.value(), response.getStatus(), response.getContentAsString());
        assertEquals(ratingCountBefore, ratingRepository.count(), "No rating should be saved");
    }

    private Ride ride(int rideId) {
        return rideRepository.findById(rideIds.databaseIdOf(rideId)).orElseThrow();
    }

    private Passenger passenger(String email) {
        return passengerRepository.findByPersonEmail(email).orElseThrow();
    }

    private Driver driver(String email) {
        return driverRepository.findByPersonEmail(email).orElseThrow();
    }
}
