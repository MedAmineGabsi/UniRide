// TID100, TID102
import { useRef, useState } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import type { AccessTokenProvider } from './rideApi';
import { describeDriverRating, submitRating, type DriverRating } from './ratingApi';
import {
  COMMENT_MAX_LENGTH,
  EMPTY_RATING,
  MAX_SCORE,
  commentLength,
  validateRating,
  type RatingErrors,
  type RatingValues,
} from './ratingValidation';

/** A completed trip the signed-in passenger can rate the driver of. */
export interface CompletedTrip {
  rideId: number;
  driverId: number;
  driverName: string;
  origin: string;
  destination: string;
  departureDateTime: string;
}

interface RateDriverScreenProps {
  trip?: CompletedTrip | null;
  getAccessToken: AccessTokenProvider;
  onSignIn?: () => void;
  /** Called with the driver's new average once the rating is saved. */
  onRated?: (trip: CompletedTrip, driverRating: DriverRating) => void;
}

export const CORRECT_FIELDS_MESSAGE = 'Please correct the highlighted fields.';

const SCORE_LABELS = ['', 'Poor', 'Fair', 'Good', 'Very good', 'Excellent'];

export default function RateDriverScreen({ trip, getAccessToken, onSignIn, onRated }: RateDriverScreenProps) {
  const [values, setValues] = useState<RatingValues>(EMPTY_RATING);
  const [errors, setErrors] = useState<RatingErrors>({});
  const [message, setMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [needsSignIn, setNeedsSignIn] = useState(false);
  const [locked, setLocked] = useState(false);
  const [result, setResult] = useState<DriverRating | null>(null);
  const busy = useRef(false);

  if (!trip) {
    return (
      <View style={styles.container}>
        <Text style={styles.title}>Rate your driver</Text>
        <Text style={styles.muted} testID="no-trip-to-rate">You have no completed trips to rate.</Text>
      </View>
    );
  }

  const update = (next: RatingValues, changed: keyof RatingValues) => {
    setValues(next);
    // Clear a field's error as soon as it is fixed, but do not show new ones while typing.
    if (errors[changed] && !validateRating(next)[changed]) {
      setErrors((current) => ({ ...current, [changed]: undefined }));
    }
  };

  const submit = async () => {
    if (busy.current || locked) return;
    setNeedsSignIn(false);

    const clientErrors = validateRating(values);
    if (Object.values(clientErrors).some(Boolean)) {
      setErrors(clientErrors);
      setMessage(CORRECT_FIELDS_MESSAGE);
      return;
    }

    busy.current = true;
    setSubmitting(true);
    setErrors({});
    setMessage('');
    try {
      const response = await submitRating(trip.rideId, values, getAccessToken);
      if (response.ok) {
        setResult(response.driverRating);
        setLocked(true);
        onRated?.(trip, response.driverRating);
      } else {
        setErrors(response.errors);
        setMessage(response.message);
        setNeedsSignIn(!!response.authenticationRequired);
        if (response.final) setLocked(true);
      }
    } finally {
      busy.current = false;
      setSubmitting(false);
    }
  };

  const length = commentLength(values.comment);
  const disabled = submitting || locked;

  return (
    <ScrollView contentContainerStyle={styles.container} keyboardShouldPersistTaps="handled">
      <Text style={styles.title}>Rate your driver</Text>
      <Text style={styles.driverName}>{trip.driverName}</Text>
      <Text style={styles.muted}>{trip.origin} to {trip.destination}</Text>
      <Text style={styles.muted}>{trip.departureDateTime}</Text>

      <Text style={styles.label} nativeID="score-label">Score</Text>
      <View
        accessibilityRole="radiogroup"
        accessibilityLabel="Score"
        style={styles.stars}
        testID="score-selector"
      >
        {Array.from({ length: MAX_SCORE }, (_, index) => index + 1).map((star) => {
          const filled = values.score !== null && star <= values.score;
          return (
            <Pressable
              key={star}
              accessibilityRole="radio"
              accessibilityLabel={`${star} ${star === 1 ? 'star' : 'stars'}`}
              accessibilityState={{ checked: values.score === star, disabled }}
              disabled={disabled}
              hitSlop={6}
              onPress={() => update({ ...values, score: star }, 'score')}
              testID={`star-${star}`}
            >
              <Text style={[styles.star, filled ? styles.starFilled : null]}>{filled ? '★' : '☆'}</Text>
            </Pressable>
          );
        })}
      </View>
      <Text style={styles.muted} testID="score-description">
        {values.score ? `${values.score}/5 · ${SCORE_LABELS[values.score]}` : 'Tap a star to choose 1 to 5'}
      </Text>
      {errors.score ? (
        <Text accessibilityRole="alert" style={styles.fieldError} testID="score-error">{errors.score}</Text>
      ) : null}

      <Text style={styles.label}>Comment (optional)</Text>
      <TextInput
        accessibilityLabel="Comment"
        editable={!disabled}
        multiline
        onChangeText={(comment) => update({ ...values, comment }, 'comment')}
        placeholder="How was the trip?"
        style={[styles.input, errors.comment ? styles.inputError : null]}
        testID="comment-input"
        value={values.comment}
      />
      <Text
        style={[styles.counter, length > COMMENT_MAX_LENGTH ? styles.counterOver : null]}
        testID="comment-counter"
      >
        {length}/{COMMENT_MAX_LENGTH}
      </Text>
      {errors.comment ? (
        <Text accessibilityRole="alert" style={styles.fieldError} testID="comment-error">{errors.comment}</Text>
      ) : null}

      {result ? (
        <View accessibilityRole="alert" accessibilityLiveRegion="polite" style={styles.success} testID="rating-success">
          <Text style={styles.successText}>Thanks! Your rating was submitted.</Text>
          <Text style={styles.successText}>
            {trip.driverName}&apos;s rating: {describeDriverRating(result)}
          </Text>
        </View>
      ) : (
        <Pressable
          accessibilityRole="button"
          accessibilityState={{ disabled, busy: submitting }}
          disabled={disabled}
          onPress={submit}
          style={[styles.button, disabled ? styles.buttonDisabled : null]}
          testID="submit-rating"
        >
          <Text style={styles.buttonText}>{submitting ? 'Submitting…' : 'Submit rating'}</Text>
        </Pressable>
      )}

      {message ? (
        <Text accessibilityRole="alert" accessibilityLiveRegion="polite" style={styles.formError} testID="rating-error">
          {message}
        </Text>
      ) : null}
      {needsSignIn && onSignIn ? (
        <Pressable accessibilityRole="button" onPress={onSignIn}>
          <Text style={styles.signIn}>Sign in</Text>
        </Pressable>
      ) : null}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 20, paddingTop: 32 },
  title: { fontSize: 22, fontWeight: '700', marginBottom: 12 },
  driverName: { fontSize: 18, fontWeight: '700' },
  muted: { color: '#555', marginTop: 4 },
  label: { fontWeight: '600', marginTop: 20, marginBottom: 6 },
  stars: { flexDirection: 'row', gap: 8 },
  star: { fontSize: 36, color: '#9e9e9e' },
  starFilled: { color: '#f9a825' },
  input: {
    borderWidth: 1, borderColor: '#bbb', borderRadius: 6, padding: 10,
    minHeight: 90, textAlignVertical: 'top',
  },
  inputError: { borderColor: '#c62828' },
  counter: { alignSelf: 'flex-end', color: '#555', marginTop: 4 },
  counterOver: { color: '#c62828', fontWeight: '600' },
  fieldError: { color: '#c62828', marginTop: 6 },
  formError: { color: '#c62828', marginTop: 12 },
  button: { backgroundColor: '#1565c0', borderRadius: 6, padding: 14, alignItems: 'center', marginTop: 24 },
  buttonDisabled: { opacity: 0.6 },
  buttonText: { color: '#fff', fontWeight: '700' },
  success: { backgroundColor: '#2e7d32', borderRadius: 8, padding: 14, marginTop: 24 },
  successText: { color: '#fff', fontWeight: '600', textAlign: 'center' },
  signIn: { color: '#1565c0', marginTop: 8, fontWeight: '600' },
});
