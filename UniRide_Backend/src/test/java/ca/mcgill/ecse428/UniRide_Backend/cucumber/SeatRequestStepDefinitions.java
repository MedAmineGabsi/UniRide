// TID076
package ca.mcgill.ecse428.UniRide_Backend.cucumber;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import ca.mcgill.ecse428.UniRide_Backend.model.Driver;
import ca.mcgill.ecse428.UniRide_Backend.model.Passenger;
import ca.mcgill.ecse428.UniRide_Backend.model.Person;
import ca.mcgill.ecse428.UniRide_Backend.model.PersonRole;
import ca.mcgill.ecse428.UniRide_Backend.model.PersonRoleAssignment;
import ca.mcgill.ecse428.UniRide_Backend.model.Ride;
import ca.mcgill.ecse428.UniRide_Backend.model.RideStatus;
import ca.mcgill.ecse428.UniRide_Backend.model.SeatRequest;
import ca.mcgill.ecse428.UniRide_Backend.model.SeatRequestStatus;
import ca.mcgill.ecse428.UniRide_Backend.repository.DriverRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.PassengerRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.PersonRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.PersonRoleAssignmentRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.PersonRoleRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.RideRepository;
import ca.mcgill.ecse428.UniRide_Backend.repository.SeatRequestRepository;
import ca.mcgill.ecse428.UniRide_Backend.service.RideValidator;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Step definitions for ID05 Request For Seat. The Background steps (current date, drivers,
 * passengers, rides) are also used by ID04 Search For Rides.
 */
public class SeatRequestStepDefinitions {

    private static final String SEAT_REQUESTS_URL = "/seat-requests";

    /** The feature files have no duration column. */
    private static final int DEFAULT_DURATION_MINUTES = 60;

    /** Owner of the accepted seat requests that make up each ride's accepted_seats. */
    private static final String OTHER_PASSENGER_EMAIL = "accepted.seats@mail.mcgill.ca";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PersonRepository personRepository;
    @Autowired
    private PersonRoleRepository personRoleRepository;
    @Autowired
    private PersonRoleAssignmentRepository assignmentRepository;
    @Autowired
    private DriverRepository driverRepository;
    @Autowired
    private PassengerRepository passengerRepository;
    @Autowired
    private RideRepository rideRepository;
    @Autowired
    private SeatRequestRepository seatRequestRepository;
    @Autowired
    private TestClock testClock;
    @Autowired
    private LastResponse lastResponse;
    @Autowired
    private RideIds rideIds;

    private MockMvc mockMvc;

    private Passenger otherPassenger;
    private int nextStudentId = 260800000;
    private long seatRequestCountBefore;

    // ------------------------------------------------------------------ hooks

    @Before
    public void setUp() {
        jdbcTemplate.execute("TRUNCATE TABLE seat_request, ride, person_role_assignment, driver, passenger, "
                + "person_role, person RESTART IDENTITY CASCADE");
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @After
    public void resetClock() {
        testClock.reset();
    }

    // ------------------------------------------------------------------ Background

    /** "Now" becomes the start of that day in Montréal, so every ride later that day is still ahead. */
    @Given("the current date is {string}")
    public void theCurrentDateIs(String date) {
        testClock.setTo(LocalDate.parse(date).atStartOfDay());
    }

    @Given("the current date and time is {string}")
    public void theCurrentDateAndTimeIs(String dateTime) {
        testClock.setTo(LocalDateTime.parse(dateTime, RideValidator.DEPARTURE_FORMAT));
    }

    @Given("the following drivers exist:")
    public void theFollowingDriversExist(DataTable drivers) {
        for (Map<String, String> row : drivers.asMaps()) {
            Person person = savePerson(row.get("email"), studentIdIn(row), row.get("firstName"), row.get("lastName"));
            assign(person, new Driver(row.get("licenseNumber")));
        }
    }

    @Given("the following passengers exist:")
    public void theFollowingPassengersExist(DataTable passengers) {
        for (Map<String, String> row : passengers.asMaps()) {
            Person person = savePerson(row.get("email"), studentIdIn(row), row.get("firstName"), row.get("lastName"));
            assign(person, new Passenger());
        }
    }

    /**
     * Rides are saved directly, without the ride creation rules, so the tables can use short
     * places like "Montreal". accepted_seats becomes one ACCEPTED request from another passenger.
     */
    @Given("the following rides exist:")
    public void theFollowingRidesExist(DataTable rides) {
        for (Map<String, String> row : rides.asMaps()) {
            Driver driver = driverRepository.findByPersonEmail(row.get("driver"))
                    .orElseThrow(() -> new IllegalStateException("No driver with email " + row.get("driver")));
            Ride ride = new Ride(driver, row.get("origin"), row.get("destination"),
                    LocalDateTime.parse(row.get("departure_date_time"), RideValidator.DEPARTURE_FORMAT),
                    DEFAULT_DURATION_MINUTES, Integer.parseInt(row.get("total_seats")),
                    new BigDecimal(row.get("price_per_seat")));
            ride.setStatus(RideStatus.valueOf(row.get("status").trim().toUpperCase(Locale.ROOT)));
            ride = rideRepository.save(ride);
            rideIds.put(Integer.parseInt(row.get("ride_id")), ride.getId());

            String acceptedSeats = row.get("accepted_seats");
            int accepted = acceptedSeats == null || acceptedSeats.isBlank() ? 0 : Integer.parseInt(acceptedSeats);
            if (accepted > 0) {
                saveSeatRequest(otherPassenger(), ride, accepted, SeatRequestStatus.ACCEPTED);
            }
        }
    }

    @Given("ride {int} does not exist")
    public void rideDoesNotExist(int rideId) {
        assertFalse(rideRepository.existsById(databaseIdOf(rideId)));
    }

    @Then("ride {int} has status {string}")
    public void rideHasStatus(int rideId, String status) {
        Ride ride = rideRepository.findById(databaseIdOf(rideId)).orElseThrow();
        assertEquals(RideStatus.valueOf(status.toUpperCase(Locale.ROOT)), ride.getStatus());
    }

    @When("driver {string} attempts to finish ride {int}")
    public void driverAttemptsToFinishRide(String email, int rideId) throws Exception {
        lastResponse.set(mockMvc.perform(post("/api/rides/{rideId}/finish", databaseIdOf(rideId))
                .with(jwt().jwt(token -> token.claim("email", email))))
                .andReturn().getResponse());
    }

    @Then("the finish-ride response status is {int}")
    public void finishRideResponseStatusIs(int status) throws Exception {
        MockHttpServletResponse response = lastResponse.get();
        assertEquals(status, response.getStatus(), response.getContentAsString());
    }

    // ------------------------------------------------------------------ ID21

    @When("user {string} attempts to cancel ride {int}")
    public void userAttemptsToCancelRide(String email, int rideId) throws Exception {
        lastResponse.set(mockMvc.perform(post("/api/rides/{rideId}/cancel", databaseIdOf(rideId))
                .with(jwt().jwt(token -> token.claim("email", email))))
                .andReturn().getResponse());
    }

    @Then("the cancel-ride response status is {int}")
    public void cancelRideResponseStatusIs(int status) throws Exception {
        MockHttpServletResponse response = lastResponse.get();
        assertEquals(status, response.getStatus(), response.getContentAsString());
    }

    @Then("the seat request of passenger {string} on ride {int} has status {string}")
    public void seatRequestHasStatus(String email, int rideId, String status) {
        String actual = jdbcTemplate.queryForObject("""
                SELECT s.status
                FROM seat_request s
                JOIN person_role_assignment a ON a.role_id = s.passenger_id
                JOIN person p ON p.id = a.person_id
                WHERE lower(p.email) = lower(?) AND s.ride_id = ?
                """, String.class, email, databaseIdOf(rideId));
        assertEquals(status.trim().toUpperCase(Locale.ROOT), actual);
    }

    // ------------------------------------------------------------------ ID05

    @Given("passenger {string} already has a seat request on ride {int} with status {string}")
    public void passengerAlreadyHasSeatRequest(String email, int rideId, String status) {
        Passenger passenger = passengerRepository.findByPersonEmail(email).orElseThrow();
        Ride ride = rideRepository.findById(databaseIdOf(rideId)).orElseThrow();
        saveSeatRequest(passenger, ride, 1, SeatRequestStatus.valueOf(status.trim().toUpperCase(Locale.ROOT)));
    }

    @When("passenger {string} requests {int} seats on ride {int}")
    public void passengerRequestsSeatsOnRide(String email, int seats, int rideId) throws Exception {
        seatRequestCountBefore = seatRequestRepository.count();
        lastResponse.set(mockMvc.perform(post(SEAT_REQUESTS_URL)
                .with(jwt().jwt(token -> token.claim("email", email)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rideId\": " + databaseIdOf(rideId) + ", \"seatsRequested\": " + seats + "}"))
                .andReturn()
                .getResponse());
    }

    @Then("a seat request is created for passenger {string} on ride {int} for {int} seats with status {string}")
    public void seatRequestIsCreated(String email, int rideId, int seats, String status) throws Exception {
        MockHttpServletResponse response = lastResponse.get();
        assertEquals(HttpStatus.CREATED.value(), response.getStatus(), response.getContentAsString());
        Integer matching = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM seat_request s
                JOIN person_role_assignment a ON a.role_id = s.passenger_id
                JOIN person p ON p.id = a.person_id
                WHERE lower(p.email) = lower(?) AND s.ride_id = ? AND s.seats_requested = ? AND s.status = ?
                """, Integer.class, email, databaseIdOf(rideId), seats, status.trim().toUpperCase(Locale.ROOT));
        assertEquals(1, matching, "Expected exactly one matching seat request");
    }

    @Then("no seat request is created")
    public void noSeatRequestIsCreated() throws Exception {
        assertNoSeatRequestCreated();
    }

    @Then("no additional seat request is created")
    public void noAdditionalSeatRequestIsCreated() throws Exception {
        assertNoSeatRequestCreated();
    }

    @When("driver {string} responds to the seat request for passenger {string} on ride {int} with {string}")
    public void driverRespondsToSeatRequest(String driverEmail, String passengerEmail, int rideId, String newStatus) throws Exception {
        // Find the specific request ID
        Integer requestId = jdbcTemplate.queryForObject("""
                SELECT s.id
                FROM seat_request s
                JOIN person_role_assignment a ON a.role_id = s.passenger_id
                JOIN person p ON p.id = a.person_id
                WHERE lower(p.email) = lower(?) AND s.ride_id = ?
                """, Integer.class, passengerEmail, databaseIdOf(rideId));

        lastResponse.set(mockMvc.perform(patch(SEAT_REQUESTS_URL + "/" + requestId)
                .with(jwt().jwt(token -> token.claim("email", driverEmail)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"" + newStatus.toUpperCase(Locale.ROOT) + "\"}"))
                .andReturn()
                .getResponse());
    }

    @Then("the seat request for passenger {string} on ride {int} has status {string}")
    public void seatRequestHasStatus(String passengerEmail, int rideId, String expectedStatus) {
        String actualStatus = jdbcTemplate.queryForObject("""
                SELECT s.status
                FROM seat_request s
                JOIN person_role_assignment a ON a.role_id = s.passenger_id
                JOIN person p ON p.id = a.person_id
                WHERE lower(p.email) = lower(?) AND s.ride_id = ?
                """, String.class, passengerEmail, databaseIdOf(rideId));
        
        assertEquals(expectedStatus.trim().toUpperCase(Locale.ROOT), actualStatus);
    }

    @Then("ride {int} has status {string}")
    public void rideHasStatus(int rideId, String expectedStatus) {
        Ride ride = rideRepository.findById(databaseIdOf(rideId)).orElseThrow();
        assertEquals(RideStatus.valueOf(expectedStatus.trim().toUpperCase(Locale.ROOT)), ride.getStatus());
    }

    // ------------------------------------------------------------------ helpers

    private void assertNoSeatRequestCreated() throws Exception {
        MockHttpServletResponse response = lastResponse.get();
        assertNotEquals(HttpStatus.CREATED.value(), response.getStatus(), response.getContentAsString());
        assertEquals(seatRequestCountBefore, seatRequestRepository.count(), "No seat request should be saved");
    }

    private int databaseIdOf(int rideId) {
        return rideIds.databaseIdOf(rideId);
    }

    private Person savePerson(String email, String studentId, String firstName, String lastName) {
        return personRepository.save(new Person(studentId, email, "test-password-hash", firstName, lastName, null));
    }

    private void assign(Person person, PersonRole role) {
        PersonRole saved = personRoleRepository.save(role);
        assignmentRepository.save(new PersonRoleAssignment(person, saved));
    }

    /** studentID or student_id column if the table has one, otherwise a unique generated id. */
    private String studentIdIn(Map<String, String> row) {
        String studentId = row.containsKey("studentID") ? row.get("studentID") : row.get("student_id");
        return studentId == null || studentId.isBlank() ? String.valueOf(nextStudentId++) : studentId;
    }

    private Passenger otherPassenger() {
        if (otherPassenger == null) {
            Person person = savePerson(OTHER_PASSENGER_EMAIL, String.valueOf(nextStudentId++), "Other", "Passenger");
            Passenger passenger = personRoleRepository.save(new Passenger());
            assignmentRepository.save(new PersonRoleAssignment(person, passenger));
            otherPassenger = passenger;
        }
        return otherPassenger;
    }

    private void saveSeatRequest(Passenger passenger, Ride ride, int seats, SeatRequestStatus status) {
        SeatRequest request = new SeatRequest(passenger, ride, seats);
        request.setStatus(status);
        seatRequestRepository.save(request);
    }
}
