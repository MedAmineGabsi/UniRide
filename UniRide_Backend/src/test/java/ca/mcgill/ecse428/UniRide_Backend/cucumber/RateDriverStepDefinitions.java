// TID094
package ca.mcgill.ecse428.UniRide_Backend.cucumber;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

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
 * passengers, rides, seat requests) and "ride ... does not exist" use the steps in
 * {@link SeatRequestStepDefinitions}.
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

    // ------------------------------------------------------------------ When

    @When("user {string} rates the driver of ride {int} with score {int} and comment {string}")
    public void userRatesWithComment(String email, int rideId, int score, String comment) throws Exception {
        rate(email, rideId, score, comment);
    }

    @When("user {string} rates the driver of ride {int} with score {int} and no comment")
    public void userRatesWithoutComment(String email, int rideId, int score) throws Exception {
        rate(email, rideId, score, null);
    }

    @When("user {string} rates the driver of ride {int} with score {int} and a comment of {int} characters")
    public void userRatesWithCommentOfLength(String email, int rideId, int score, int length) throws Exception {
        rate(email, rideId, score, "a".repeat(length));
    }

    @When("user {string} rates the driver of ride {int} without a score")
    public void userRatesWithoutScore(String email, int rideId) throws Exception {
        rate(email, rideId, null, null);
    }

    /** The profile endpoint needs a signed-in user; the driver asks for their own average. */
    @When("the average rating of driver {string} is requested")
    public void averageRatingIsRequested(String email) throws Exception {
        lastResponse.set(mockMvc.perform(get("/api/drivers/{driverId}/rating", driver(email).getId())
                .with(jwt().jwt(token -> token.claim("email", email))))
                .andReturn()
                .getResponse());
    }

    // ------------------------------------------------------------------ Then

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

    @Then("a rating is created by passenger {string} for driver {string} on ride {int} with score {int} and no comment")
    public void ratingIsCreatedWithoutComment(String passengerEmail, String driverEmail, int rideId, int score) {
        assertNull(createdRating(passengerEmail, driverEmail, rideId, score).getComment());
    }

    @Then("a rating is created by passenger {string} for driver {string} on ride {int} with score {int} and a comment of {int} characters")
    public void ratingIsCreatedWithCommentOfLength(String passengerEmail, String driverEmail, int rideId, int score,
            int length) {
        Rating rating = createdRating(passengerEmail, driverEmail, rideId, score);
        assertEquals("a".repeat(length), rating.getComment());
    }

    @Then("driver {string} has an average rating of {double} from {int} ratings")
    public void driverHasAverageRating(String email, double average, int count) {
        DriverRatingSummary summary = ratingService.getAverageForDriver(driver(email));
        assertEquals(count, summary.ratingCount());
        assertEquals(average, summary.averageRating());
    }

    /** Checks the answer to "the average rating of driver ... is requested". */
    @Then("driver {string} has no average rating")
    public void driverHasNoAverageRating(String email) throws Exception {
        MockHttpServletResponse response = lastResponse.get();
        assertEquals(HttpStatus.OK.value(), response.getStatus(), response.getContentAsString());
        DriverRatingSummary summary = jsonMapper.readValue(response.getContentAsString(), DriverRatingSummary.class);
        assertEquals(0, summary.ratingCount());
        assertNull(summary.averageRating());
    }

    @Then("no rating is created")
    public void noRatingIsCreated() throws Exception {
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
