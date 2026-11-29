package ca.mcgill.ecse428.UniRide_Backend.cucumber;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import ca.mcgill.ecse428.UniRide_Backend.model.RideStatus;
import ca.mcgill.ecse428.UniRide_Backend.repository.RideRepository;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.Before;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import tools.jackson.databind.json.JsonMapper;

/**
 * Step definitions for ID04 Search For Rides. The Background steps are in
 * {@link SeatRequestStepDefinitions}; the {@code a "..." message is issued} step is in
 * {@link AddNewUserStepDefinitions}.
 */
public class SearchRidesStepDefinitions {

    private static final String SEARCH_URL = "/api/rides";

    /** Field names that would expose the driver's private details. */
    private static final List<String> PRIVATE_DRIVER_FIELDS = List.of("email", "phone", "license");

    /** Field names that would expose the ride's seat bookkeeping. */
    private static final List<String> SEAT_BOOKKEEPING_FIELDS = List.of("total", "accepted");

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private RideRepository rideRepository;
    @Autowired
    private LastResponse lastResponse;
    @Autowired
    private RideIds rideIds;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // ------------------------------------------------------------------ When

    @When("user {string} searches for rides with origin {string}, destination {string} and departure date {string}")
    public void userSearchesForRides(String email, String origin, String destination, String departureDate)
            throws Exception {
        lastResponse.set(mockMvc.perform(get(SEARCH_URL)
                .with(jwt().jwt(token -> token.claim("email", email)))
                .param("origin", origin)
                .param("destination", destination)
                .param("departureDate", departureDate))
                .andReturn()
                .getResponse());
    }

    // ------------------------------------------------------------------ Then

    @Then("the following rides are returned in order of departure time:")
    public void theFollowingRidesAreReturned(DataTable expectedRides) throws Exception {
        List<Map<String, String>> expected = expectedRides.asMaps();
        List<Map<String, Object>> actual = returnedRides();
        assertEquals(expected.size(), actual.size(), "Number of rides returned: " + body());

        for (int i = 0; i < expected.size(); i++) {
            Map<String, String> want = expected.get(i);
            Map<String, Object> got = actual.get(i);
            String where = "ride #" + (i + 1) + " of " + body();
            assertEquals(Integer.parseInt(want.get("ride_id")), featureIdOf(got), where);
            assertEquals(want.get("driver"), got.get("driver"), where);
            assertEquals(want.get("origin"), got.get("origin"), where);
            assertEquals(want.get("destination"), got.get("destination"), where);
            assertEquals(want.get("departure_date_time"), got.get("departure_date_time"), where);
            assertEquals(0, new BigDecimal(want.get("price_per_seat"))
                    .compareTo(new BigDecimal(String.valueOf(got.get("price_per_seat")))), where);
            assertEquals(Integer.parseInt(want.get("available_seats")),
                    ((Number) got.get("available_seats")).intValue(), where);
        }
    }

    @Then("the rides {string} are returned in order of departure time")
    public void theRidesAreReturned(String rideIdList) throws Exception {
        List<Integer> expected = Arrays.stream(rideIdList.split(","))
                .map(String::trim)
                .map(Integer::valueOf)
                .toList();
        assertEquals(expected, returnedFeatureIds(), body());
    }

    @Then("ride {string} with status {string} is not returned")
    public void rideIsNotReturned(String rideId, String status) throws Exception {
        int featureId = Integer.parseInt(rideId.trim());
        RideStatus actualStatus = rideRepository.findById(rideIds.databaseIdOf(featureId)).orElseThrow().getStatus();
        assertEquals(RideStatus.valueOf(status.trim().toUpperCase(Locale.ROOT)), actualStatus,
                "Status of ride " + rideId + " in the Background");
        assertFalse(returnedFeatureIds().contains(featureId), body());
    }

    /** A successful search with an empty list, or an error response that has no rides at all. */
    @Then("no rides are returned")
    public void noRidesAreReturned() throws Exception {
        Map<String, Object> body = bodyAsMap();
        if (lastResponse.get().getStatus() == HttpStatus.OK.value()) {
            assertTrue(returnedRides().isEmpty(), body());
        } else {
            assertFalse(body.containsKey("rides"), body());
        }
    }

    @Then("each returned ride does not show the driver's email, phone number or license number")
    public void ridesDoNotShowDriverPrivateDetails() throws Exception {
        Set<String> privateValues = new HashSet<>();
        privateValues.addAll(jdbcTemplate.queryForList("SELECT email FROM person", String.class));
        privateValues.addAll(jdbcTemplate.queryForList(
                "SELECT phone_number FROM person WHERE phone_number IS NOT NULL", String.class));
        privateValues.addAll(jdbcTemplate.queryForList("SELECT license_number FROM driver", String.class));

        List<Map<String, Object>> rides = returnedRides();
        assertFalse(rides.isEmpty(), "Expected at least one ride to check: " + body());
        for (Map<String, Object> ride : rides) {
            assertNoFieldNamed(ride, PRIVATE_DRIVER_FIELDS);
            for (Object value : ride.values()) {
                assertFalse(privateValues.contains(String.valueOf(value)),
                        "Ride shows a private driver detail: " + ride);
            }
        }
    }

    @Then("each returned ride does not show its total seats or accepted seat requests")
    public void ridesDoNotShowSeatBookkeeping() throws Exception {
        List<Map<String, Object>> rides = returnedRides();
        assertFalse(rides.isEmpty(), "Expected at least one ride to check: " + body());
        for (Map<String, Object> ride : rides) {
            assertNoFieldNamed(ride, SEAT_BOOKKEEPING_FIELDS);
        }
    }

    // ------------------------------------------------------------------ helpers

    private String body() throws Exception {
        MockHttpServletResponse response = lastResponse.get();
        return "HTTP " + response.getStatus() + " " + response.getContentAsString();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> bodyAsMap() throws Exception {
        return jsonMapper.readValue(lastResponse.get().getContentAsString(), Map.class);
    }

    /** The rides of a successful search; fails if the search did not succeed. */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> returnedRides() throws Exception {
        assertEquals(HttpStatus.OK.value(), lastResponse.get().getStatus(), body());
        Object rides = bodyAsMap().get("rides");
        assertTrue(rides instanceof List, "Response has no rides list: " + body());
        return (List<Map<String, Object>>) rides;
    }

    private List<Integer> returnedFeatureIds() throws Exception {
        return returnedRides().stream().map(this::featureIdOf).toList();
    }

    private int featureIdOf(Map<String, Object> ride) {
        return rideIds.featureIdOf(((Number) ride.get("ride_id")).intValue());
    }

    private static void assertNoFieldNamed(Map<String, Object> ride, List<String> forbidden) {
        for (String field : ride.keySet()) {
            String name = field.toLowerCase(Locale.ROOT);
            for (String word : forbidden) {
                assertFalse(name.contains(word), "Ride should not show '" + field + "': " + ride);
            }
        }
    }
}
