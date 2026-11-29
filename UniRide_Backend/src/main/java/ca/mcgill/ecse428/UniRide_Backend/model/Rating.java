package ca.mcgill.ecse428.UniRide_Backend.model;

import java.time.LocalDateTime;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A passenger's rating of the driver of a ride (the "trip") they were on.
 * The driver is always the ride's driver: it is taken from the ride, never passed in.
 */
@Entity
@Table(name = "rating")
public class Rating {

    public static final String RIDE_REQUIRED_MESSAGE = "A rating must have a ride";
    public static final String PASSENGER_REQUIRED_MESSAGE = "A rating must have a passenger";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ride_id", nullable = false)
    private Ride ride;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "passenger_id", nullable = false)
    private Passenger passenger;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "driver_id", nullable = false)
    private Driver driver;

    @Column(nullable = false)
    private int score;

    /** Optional. */
    @Column(columnDefinition = "TEXT")
    private String comment;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected Rating() {
    }

    public Rating(Ride ride, Passenger passenger, int score, String comment, LocalDateTime createdAt) {
        this.ride = Objects.requireNonNull(ride, RIDE_REQUIRED_MESSAGE);
        this.passenger = Objects.requireNonNull(passenger, PASSENGER_REQUIRED_MESSAGE);
        this.driver = ride.getDriver();
        this.score = score;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    public Integer getId() {
        return id;
    }

    public Ride getRide() {
        return ride;
    }

    public Passenger getPassenger() {
        return passenger;
    }

    public Driver getDriver() {
        return driver;
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
