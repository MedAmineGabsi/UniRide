package ca.mcgill.ecse428.UniRide_Backend.cucumber;

import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClasspathResource;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectUniqueId;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.ClassOrderer;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.MethodDescriptor;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.MethodOrdererContext;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestClassOrder;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.platform.engine.DiscoverySelector;
import org.junit.platform.engine.TestSource;
import org.junit.platform.engine.support.descriptor.ClasspathResourceSource;
import org.junit.platform.engine.support.descriptor.FilePosition;
import org.junit.platform.engine.support.descriptor.FileSource;
import org.junit.platform.launcher.EngineFilter;
import org.junit.platform.launcher.Launcher;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
import org.junit.platform.launcher.listeners.TestExecutionSummary;

/**
 * Acceptance tests: one test per Gherkin scenario, named after it.
 *
 * <p>Naming rule (one-to-one with the feature files):
 * <ul>
 *   <li>one {@code @Nested} class per feature file, named after the file
 *       ({@code ID05-Request_For_Seat.feature} → {@code ID05_Request_For_Seat});</li>
 *   <li>one method per scenario, named {@code <feature ID>_<scenario name>}, where every run of
 *       characters other than letters and digits becomes {@code _}
 *       ({@code Search is not case sensitive (Alternate Flow)} in ID04 →
 *       {@code ID04_Search_is_not_case_sensitive_Alternate_Flow});</li>
 *   <li>a {@code Scenario} is a {@code @Test} calling {@link #scenario()}; a
 *       {@code Scenario Outline} is a {@code @TestFactory} returning {@link #outline()}, which
 *       shows each example row as its own test.</li>
 * </ul>
 * The method finds its scenario from its own name, and {@link #every_scenario_has_exactly_one_test()}
 * fails if a scenario has no test, a test has no scenario, or two scenarios share a name.
 * Every scenario / example row is run by the Cucumber engine with the usual glue and Spring context.
 */
@DisplayNameGeneration(DisplayNameGenerator.Simple.class)
@TestClassOrder(ClassOrderer.ClassName.class) // ID01, ID03, ID04, ID05, ID07, ID08, ID15, ID20, ID21
class AcceptanceTest {

    @Test
    void every_scenario_has_exactly_one_test() {
        Set<String> expected = Features.SCENARIOS.stream().map(Scenario::qualifiedName)
                .collect(Collectors.toCollection(TreeSet::new));
        Set<String> declared = Stream.of(AcceptanceTest.class.getDeclaredClasses())
                .filter(c -> c.isAnnotationPresent(Nested.class))
                .flatMap(c -> Stream.of(c.getDeclaredMethods())
                        .filter(m -> m.isAnnotationPresent(Test.class) || m.isAnnotationPresent(TestFactory.class))
                        .map(m -> c.getSimpleName() + "." + m.getName()))
                .collect(Collectors.toCollection(TreeSet::new));
        List<String> duplicates = Features.SCENARIOS.stream()
                .collect(Collectors.groupingBy(Scenario::qualifiedName, LinkedHashMap::new, Collectors.counting()))
                .entrySet().stream().filter(e -> e.getValue() > 1).map(Map.Entry::getKey).toList();

        List<String> problems = new ArrayList<>();
        expected.stream().filter(name -> !declared.contains(name))
                .forEach(name -> problems.add("Scenario without a test: " + name));
        declared.stream().filter(name -> !expected.contains(name))
                .forEach(name -> problems.add("Test without a scenario: " + name));
        duplicates.forEach(name -> problems.add("Several scenarios named: " + name));
        if (!problems.isEmpty()) {
            throw new AssertionError(String.join(System.lineSeparator(), problems));
        }
    }

    @Nested
    @TestMethodOrder(FeatureFileOrder.class)
    class ID01_Add_New_User {

        @TestFactory
        Stream<DynamicNode> ID01_Different_types_of_users_Normal_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID01_Email_is_not_case_sensitive_Normal_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID01_Non_McGill_Student_Attempts_to_become_user_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID01_Existing_user_attempts_to_become_a_user_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID01_Student_registers_with_a_duplicate_student_ID_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID01_Driver_registers_with_a_duplicate_license_number_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID01_Registration_with_an_invalid_email_format_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID01_Registration_with_a_missing_required_field_Error_Flow() {
            return outline();
        }

        @Test
        void ID01_Driver_registration_with_a_missing_license_number_Error_Flow() throws Throwable {
            scenario();
        }

        @TestFactory
        Stream<DynamicNode> ID01_Registration_with_a_weak_password_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID01_Password_confirmation_does_not_match_Error_Flow() {
            return outline();
        }
    }

    @Nested
    @TestMethodOrder(FeatureFileOrder.class)
    class ID03_Create_Ride_Listing {

        @TestFactory
        Stream<DynamicNode> ID03_Create_different_rides_Normal_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID03_A_non_driver_user_attempts_to_create_a_ride_listing_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID03_A_driver_attempts_to_create_a_ride_listing_with_invalid_details_Error_Flow() {
            return outline();
        }
    }

    @Nested
    @TestMethodOrder(FeatureFileOrder.class)
    class ID04_Search_For_Rides {

        @Test
        void ID04_Passenger_searches_for_rides_with_several_matches_Normal_Flow() throws Throwable {
            scenario();
        }

        @TestFactory
        Stream<DynamicNode> ID04_Passenger_searches_for_rides_with_a_single_match_Normal_Flow() {
            return outline();
        }

        @Test
        void ID04_Search_results_only_show_details_relevant_to_the_passenger_Normal_Flow() throws Throwable {
            scenario();
        }

        @TestFactory
        Stream<DynamicNode> ID04_Passenger_searches_with_only_some_of_the_criteria_Alternate_Flow() {
            return outline();
        }

        @Test
        void ID04_Passenger_searches_with_all_criteria_empty_Alternate_Flow() throws Throwable {
            scenario();
        }

        @TestFactory
        Stream<DynamicNode> ID04_Search_is_not_case_sensitive_Alternate_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID04_Rides_that_are_not_open_are_excluded_from_the_results_Alternate_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID04_No_rides_match_the_search_criteria_Alternate_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID04_Passenger_searches_with_an_invalid_departure_date_Error_Flow() {
            return outline();
        }

        @Test
        void ID04_Passenger_searches_for_rides_on_a_past_date_Error_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID04_Unregistered_user_attempts_to_search_for_rides_Error_Flow() throws Throwable {
            scenario();
        }
    }

    @Nested
    @TestMethodOrder(FeatureFileOrder.class)
    class ID05_Request_For_Seat {

        @TestFactory
        Stream<DynamicNode> ID05_Passenger_requests_seats_on_an_open_ride_Normal_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID05_Passenger_requests_more_seats_than_remaining_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID05_Passenger_already_has_a_seat_request_on_the_ride_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID05_Passenger_requests_seats_on_a_ride_that_is_not_open_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID05_Passenger_requests_zero_or_negative_seats_Error_Flow() {
            return outline();
        }
    }

    @Nested
    @TestMethodOrder(FeatureFileOrder.class)
    class ID07_Respond_A_Seat_Request {

        @TestFactory
        Stream<DynamicNode> ID07_Driver_responds_to_a_pending_seat_request_Normal_Flow() {
            return outline();
        }

        @Test
        void ID07_Driver_rejects_a_request_on_a_full_ride_Alternate_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID07_Driver_accepts_the_request_for_the_last_available_seat_Alternate_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID07_Another_driver_attempts_to_respond_to_a_seat_request_Error_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID07_Driver_attempts_to_accept_a_seat_request_when_the_ride_is_full_Error_Flow() throws Throwable {
            scenario();
        }

        @TestFactory
        Stream<DynamicNode> ID07_Driver_attempts_to_respond_to_a_request_that_is_not_pending_Error_Flow() {
            return outline();
        }

        @Test
        void ID07_Driver_attempts_to_respond_to_a_seat_request_that_does_not_exist_Error_Flow() throws Throwable {
            scenario();
        }
    }

    @Nested
    @TestMethodOrder(FeatureFileOrder.class)
    class ID08_Rate_Driver_Experience {

        @TestFactory
        Stream<DynamicNode> ID08_Passenger_rates_the_driver_of_a_completed_ride_Normal_Flow() {
            return outline();
        }

        @Test
        void ID08_Passenger_rates_the_driver_without_a_comment_Alternate_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID08_Passenger_rates_the_driver_with_a_comment_of_the_maximum_length_Alternate_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID08_Driver_s_average_rating_is_updated_after_a_new_rating_Normal_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID08_Driver_s_average_rating_includes_ratings_from_different_rides_Alternate_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID08_Driver_with_no_ratings_has_no_average_rating_Alternate_Flow() throws Throwable {
            scenario();
        }

        @TestFactory
        Stream<DynamicNode> ID08_Passenger_gives_a_score_outside_1_to_5_Error_Flow() {
            return outline();
        }

        @Test
        void ID08_Passenger_submits_a_rating_without_a_score_Error_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID08_Passenger_submits_a_comment_that_is_too_long_Error_Flow() throws Throwable {
            scenario();
        }

        @TestFactory
        Stream<DynamicNode> ID08_Passenger_rates_the_driver_of_a_ride_that_is_not_completed_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID08_User_without_an_accepted_seat_on_the_ride_tries_to_rate_the_driver_Error_Flow() {
            return outline();
        }

        @Test
        void ID08_Driver_tries_to_rate_themselves_Error_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID08_Passenger_rates_the_same_ride_twice_Error_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID08_Passenger_rates_the_driver_of_a_ride_that_does_not_exist_Error_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID08_Unregistered_user_tries_to_rate_a_driver_Error_Flow() throws Throwable {
            scenario();
        }
    }

    @Nested
    @TestMethodOrder(FeatureFileOrder.class)
    class ID15_Add_Vehicle_Details {

        @TestFactory
        Stream<DynamicNode> ID15_Driver_adds_the_details_of_their_vehicle_Normal_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID15_Driver_adds_a_vehicle_whose_license_plate_is_not_in_the_standard_format_Alternate_Flow() {
            return outline();
        }

        @Test
        void ID15_A_passenger_attempts_to_add_vehicle_details_Error_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID15_An_unregistered_user_attempts_to_add_vehicle_details_Error_Flow() throws Throwable {
            scenario();
        }

        @TestFactory
        Stream<DynamicNode> ID15_Driver_adds_a_vehicle_with_missing_or_invalid_details_Error_Flow() {
            return outline();
        }

        @Test
        void ID15_Driver_who_already_has_a_vehicle_attempts_to_add_another_one_Error_Flow() throws Throwable {
            scenario();
        }

        @TestFactory
        Stream<DynamicNode> ID15_Driver_adds_a_vehicle_with_a_license_plate_that_is_already_registered_Error_Flow() {
            return outline();
        }
    }

    @Nested
    @TestMethodOrder(FeatureFileOrder.class)
    class ID20_Finish_A_Ride {

        @Test
        void ID20_Driver_finishes_their_full_ride_Normal_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID20_Driver_finishes_an_open_ride_exactly_at_its_scheduled_arrival_Alternate_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID20_Driver_attempts_to_finish_a_ride_before_its_scheduled_arrival_Error_Flow() throws Throwable {
            scenario();
        }

        @TestFactory
        Stream<DynamicNode> ID20_Someone_other_than_the_ride_s_driver_attempts_to_finish_it_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID20_Driver_attempts_to_finish_a_ride_that_is_not_open_or_full_Error_Flow() {
            return outline();
        }

        @Test
        void ID20_Driver_attempts_to_finish_a_ride_that_does_not_exist_Error_Flow() throws Throwable {
            scenario();
        }
    }

    @Nested
    @TestMethodOrder(FeatureFileOrder.class)
    class ID21_Cancel_A_Ride {

        @Test
        void ID21_Driver_cancels_their_open_ride_Normal_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID21_Driver_cancels_their_full_ride_Alternate_Flow() throws Throwable {
            scenario();
        }

        @Test
        void ID21_Pending_and_accepted_seat_requests_are_cancelled_with_the_ride_Normal_Flow() throws Throwable {
            scenario();
        }

        @TestFactory
        Stream<DynamicNode> ID21_Someone_other_than_the_ride_s_driver_attempts_to_cancel_it_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID21_Driver_attempts_to_cancel_a_ride_that_has_already_departed_Error_Flow() {
            return outline();
        }

        @TestFactory
        Stream<DynamicNode> ID21_Driver_attempts_to_cancel_a_ride_that_is_not_open_or_full_Error_Flow() {
            return outline();
        }

        @Test
        void ID21_Driver_attempts_to_cancel_a_ride_that_does_not_exist_Error_Flow() throws Throwable {
            scenario();
        }
    }


    // ---------------------------------------------------------------------------------------------
    // Running a scenario from the test method named after it
    // ---------------------------------------------------------------------------------------------

    private static final String FEATURES_DIR = "features";
    private static final String GLUE = "ca.mcgill.ecse428.UniRide_Backend.cucumber";
    private static final Pattern FEATURE_ID = Pattern.compile("^(ID\\d+)");

    /** Runs the plain Scenario named after the calling test method. */
    private static void scenario() throws Throwable {
        Scenario scenario = Features.named(callingTest());
        if (!scenario.node().isTest()) {
            throw new IllegalStateException(scenario.testName()
                    + " is a Scenario Outline: declare it as a @TestFactory returning outline()");
        }
        run(scenario.node());
    }

    /** The example rows of the Scenario Outline named after the calling test method. */
    private static Stream<DynamicNode> outline() {
        Scenario scenario = Features.named(callingTest());
        if (scenario.node().isTest()) {
            throw new IllegalStateException(scenario.testName()
                    + " is a plain Scenario: declare it as a @Test calling scenario()");
        }
        return scenario.plan().getChildren(scenario.node()).stream()
                .map(child -> toDynamicNode(scenario, child));
    }

    /** Name of the test method that called scenario() / outline(). */
    private static String callingTest() {
        // frames: [0] callingTest, [1] scenario/outline, [2] the test method
        return StackWalker.getInstance().walk(frames -> frames.skip(2).findFirst()).orElseThrow().getMethodName();
    }

    private static DynamicNode toDynamicNode(Scenario scenario, TestIdentifier node) {
        String name = displayName(node, scenario.lines());
        URI source = line(node).map(line -> URI.create("classpath:/" + scenario.feature() + "?line=" + line))
                .orElse(null);
        if (node.isTest()) {
            return DynamicTest.dynamicTest(name, source, () -> run(node));
        }
        return DynamicContainer.dynamicContainer(name, source, scenario.plan().getChildren(node).stream()
                .map(child -> toDynamicNode(scenario, child)));
    }

    /** Runs one scenario / example row through Cucumber and reports its outcome. */
    private static void run(TestIdentifier scenario) throws Throwable {
        SummaryGeneratingListener listener = new SummaryGeneratingListener();
        Features.LAUNCHER.execute(request(selectUniqueId(scenario.getUniqueIdObject())), listener);
        TestExecutionSummary summary = listener.getSummary();
        if (!summary.getFailures().isEmpty()) {
            throw summary.getFailures().get(0).getException();
        }
        Assumptions.assumeTrue(summary.getTestsAbortedCount() == 0 && summary.getTestsSkippedCount() == 0,
                "Scenario was skipped or aborted by Cucumber");
        if (summary.getTestsSucceededCount() == 0) {
            throw new AssertionError("Cucumber did not run " + scenario.getDisplayName());
        }
    }

    private static LauncherDiscoveryRequest request(DiscoverySelector selector) {
        return LauncherDiscoveryRequestBuilder.request()
                .selectors(selector)
                .filters(EngineFilter.includeEngines("cucumber"))
                .configurationParameter(GLUE_PROPERTY_NAME, GLUE)
                .configurationParameter(PLUGIN_PROPERTY_NAME, "pretty")
                // scenario nodes carry the bare scenario name, which the test names are built from
                .configurationParameter("cucumber.junit-platform.naming-strategy", "short")
                .build();
    }

    // ---------------------------------------------------------------------------------------------
    // Scenarios of the feature files
    // ---------------------------------------------------------------------------------------------

    /** One scenario (or scenario outline) of a feature file and the test that must run it. */
    private record Scenario(String feature, String featureClass, String testName, int line,
            TestIdentifier node, TestPlan plan, List<String> lines) {

        String qualifiedName() {
            return featureClass + "." + testName;
        }
    }

    /** Every scenario of every feature file under {@value #FEATURES_DIR}, discovered once. */
    private static final class Features {

        static final Launcher LAUNCHER = LauncherFactory.create();
        static final List<Scenario> SCENARIOS = discover();

        static Scenario named(String testName) {
            return SCENARIOS.stream().filter(s -> s.testName().equals(testName)).findFirst()
                    .orElseThrow(() -> new IllegalStateException("No scenario matches the test name " + testName
                            + "; it must be <feature ID>_<scenario name> (see AcceptanceTest)"));
        }

        static int lineOf(String testName) {
            return SCENARIOS.stream().filter(s -> s.testName().equals(testName)).findFirst()
                    .map(Scenario::line).orElse(Integer.MAX_VALUE);
        }

        private static List<Scenario> discover() {
            List<Scenario> scenarios = new ArrayList<>();
            for (String file : featureFiles()) {
                Matcher id = FEATURE_ID.matcher(file);
                if (!id.find()) {
                    throw new IllegalStateException("Feature file name must start with its ID (e.g. ID04_...): " + file);
                }
                String path = FEATURES_DIR + "/" + file;
                String featureClass = javaName(file.substring(0, file.length() - ".feature".length()));
                TestPlan plan = LAUNCHER.discover(request(selectClasspathResource(path)));
                List<String> lines = readLines(path);
                plan.getRoots().stream()                                           // Cucumber engine
                        .flatMap(engine -> plan.getChildren(engine).stream())       // Feature
                        .flatMap(feature -> plan.getChildren(feature).stream())     // Scenarios / Outlines
                        .forEach(node -> scenarios.add(new Scenario(path, featureClass,
                                id.group(1) + "_" + javaName(node.getDisplayName()),
                                line(node).orElse(0), node, plan, lines)));
            }
            return scenarios;
        }

        private static List<String> featureFiles() {
            URL dir = AcceptanceTest.class.getClassLoader().getResource(FEATURES_DIR);
            if (dir == null) {
                throw new IllegalStateException("No " + FEATURES_DIR + " directory on the test classpath");
            }
            try (Stream<Path> files = Files.list(Path.of(dir.toURI()))) {
                return files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(".feature")).sorted()
                        .toList();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            } catch (URISyntaxException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** Orders the tests of a feature like the scenarios in its feature file. */
    static final class FeatureFileOrder implements MethodOrderer {
        @Override
        public void orderMethods(MethodOrdererContext context) {
            context.getMethodDescriptors().sort(
                    Comparator.comparingInt((MethodDescriptor m) -> Features.lineOf(m.getMethod().getName())));
        }
    }

    /** "Search is not case sensitive (Alternate Flow)" → "Search_is_not_case_sensitive_Alternate_Flow". */
    private static String javaName(String text) {
        return text.replaceAll("[^A-Za-z0-9]+", "_").replaceAll("^_+|_+$", "");
    }

    /**
     * The Cucumber name of the node; for an example row, followed by its values from the feature
     * file. Parentheses are swapped for look-alikes because the VS Code Java test runner cuts a
     * dynamic test's name at its last "(" (it takes it for a method signature).
     */
    private static String displayName(TestIdentifier node, List<String> lines) {
        String name = node.getDisplayName();
        Optional<String> row = node.isTest() ? exampleRow(node, lines) : Optional.empty();
        if (row.isPresent()) {
            name += ": " + row.get();
        }
        return name.replace('(', '（').replace(')', '）');
    }

    /** "column=value, ..." for an example row, empty for a plain scenario. */
    private static Optional<String> exampleRow(TestIdentifier node, List<String> lines) {
        Optional<Integer> line = line(node);
        if (line.isEmpty() || line.get() < 1 || line.get() > lines.size() || !isTableRow(lines.get(line.get() - 1))) {
            return Optional.empty();
        }
        int header = line.get() - 1;
        while (header > 0 && isTableRow(lines.get(header - 1))) {
            header--;
        }
        List<String> columns = cells(lines.get(header));
        List<String> values = cells(lines.get(line.get() - 1));
        List<String> pairs = new ArrayList<>();
        for (int i = 0; i < Math.min(columns.size(), values.size()); i++) {
            String value = values.get(i);
            pairs.add(columns.get(i) + "=" + (value.isEmpty() ? "\"\"" : value));
        }
        return Optional.of(String.join(", ", pairs));
    }

    private static boolean isTableRow(String line) {
        return line.trim().startsWith("|");
    }

    private static List<String> cells(String row) {
        String trimmed = row.trim();
        String inner = trimmed.substring(1, trimmed.endsWith("|") ? trimmed.length() - 1 : trimmed.length());
        return Stream.of(inner.split("\\|", -1)).map(String::trim).collect(Collectors.toList());
    }

    /** Line of the node in its feature file. */
    private static Optional<Integer> line(TestIdentifier node) {
        Optional<TestSource> source = node.getSource();
        Optional<FilePosition> position = Optional.empty();
        if (source.isPresent() && source.get() instanceof ClasspathResourceSource classpath) {
            position = classpath.getPosition();
        } else if (source.isPresent() && source.get() instanceof FileSource file) {
            position = file.getPosition();
        }
        return position.map(FilePosition::getLine);
    }

    private static List<String> readLines(String path) {
        InputStream in = AcceptanceTest.class.getClassLoader().getResourceAsStream(path);
        if (in == null) {
            throw new IllegalStateException("Feature file not found on the classpath: " + path);
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return reader.lines().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
