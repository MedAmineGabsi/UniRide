package ca.mcgill.ecse428.UniRide_Backend.cucumber;

import java.util.HashMap;
import java.util.Map;

import io.cucumber.spring.ScenarioScope;

/**
 * Maps the ride_id used in the feature files to the id the database generated, for the current
 * scenario. Filled by the {@code the following rides exist:} step and shared by every step
 * definition class.
 */
@ScenarioScope
public class RideIds {

    private final Map<Integer, Integer> featureToDatabase = new HashMap<>();

    public void put(int featureId, int databaseId) {
        featureToDatabase.put(featureId, databaseId);
    }

    /** Database id of a feature file ride; an unknown ride_id is returned as is, so it is not found. */
    public int databaseIdOf(int featureId) {
        return featureToDatabase.getOrDefault(featureId, featureId);
    }

    /** Feature file ride_id of a database id; an unknown id is returned as is. */
    public int featureIdOf(int databaseId) {
        return featureToDatabase.entrySet().stream()
                .filter(entry -> entry.getValue() == databaseId)
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(databaseId);
    }
}
