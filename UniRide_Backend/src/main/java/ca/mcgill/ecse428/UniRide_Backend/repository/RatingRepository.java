// TID095
package ca.mcgill.ecse428.UniRide_Backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ca.mcgill.ecse428.UniRide_Backend.dto.DriverRatingSummary;
import ca.mcgill.ecse428.UniRide_Backend.model.Driver;
import ca.mcgill.ecse428.UniRide_Backend.model.Passenger;
import ca.mcgill.ecse428.UniRide_Backend.model.Rating;
import ca.mcgill.ecse428.UniRide_Backend.model.Ride;

/** save_rating is the inherited {@code save} / {@code saveAndFlush}. */
public interface RatingRepository extends JpaRepository<Rating, Integer> {

    Optional<Rating> findByRideAndPassenger(Ride ride, Passenger passenger);

    // TID092: one rating per passenger per ride
    boolean existsByRideAndPassenger(Ride ride, Passenger passenger);

    // TID093: average and number of the driver's ratings, worked out by the database on each call
    @Query("""
            select new ca.mcgill.ecse428.UniRide_Backend.dto.DriverRatingSummary(avg(r.score), count(r))
            from Rating r
            where r.driver = :driver
            """)
    DriverRatingSummary getAverageForDriver(@Param("driver") Driver driver);
}
