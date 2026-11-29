-- Feature ID08 - Rate Driver Experience: rating constraints (TID089, TID090, TID092)
-- Eligibility (TID091: trip completed, rater was a passenger, no self-rating) spans several
-- tables, so it is checked by RatingValidator, not here.

-- TID089: score is required (NOT NULL, V7) and is a whole number from 1 to 5.
ALTER TABLE rating
    ADD CONSTRAINT rating_score_check CHECK (score BETWEEN 1 AND 5);

-- TID090: comment is optional (nullable, V7) and at most 500 characters.
ALTER TABLE rating
    ADD CONSTRAINT rating_comment_length_check CHECK (char_length(comment) <= 500);

-- TID092: a passenger can rate the driver only once per ride.
ALTER TABLE rating
    ADD CONSTRAINT rating_ride_passenger_key UNIQUE (ride_id, passenger_id);
