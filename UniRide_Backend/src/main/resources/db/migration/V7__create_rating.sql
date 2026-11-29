-- Feature ID08 - Rate Driver Experience: rating table (TID087, TID088)
-- A passenger rates the driver of a ride they were on.
-- Score range (TID089), comment length (TID090) and one rating per passenger per ride (TID092)
-- are added by their own migrations.

CREATE TABLE rating (
    id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ride_id INTEGER NOT NULL REFERENCES ride (id),
    passenger_id INTEGER NOT NULL REFERENCES passenger (id),
    -- Always the driver of ride_id; stored so a driver's average is a single-table query.
    driver_id INTEGER NOT NULL REFERENCES driver (id),
    score INTEGER NOT NULL,
    comment TEXT, -- optional
    created_at TIMESTAMP NOT NULL -- LocalDateTime côté Java
);

CREATE INDEX idx_rating_ride ON rating (ride_id);

CREATE INDEX idx_rating_passenger ON rating (passenger_id);

CREATE INDEX idx_rating_driver ON rating (driver_id);
