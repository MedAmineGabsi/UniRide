// TID100, TID101, TID102
import { API_BASE_URL } from './config';
import type { AccessTokenProvider } from './rideApi';
import type { RatingErrors, RatingValues } from './ratingValidation';

const REQUEST_TIMEOUT_MS = 15000;

/** A driver's average, as returned by the backend (DriverRatingSummary). */
export interface DriverRating {
  /** Mean score rounded to 2 decimals, or null when the driver has no rating yet. */
  averageRating: number | null;
  ratingCount: number;
}

export type SubmitRatingResult =
  | { ok: true; driverRating: DriverRating }
  | {
      ok: false;
      message: string;
      errors: RatingErrors;
      authenticationRequired?: boolean;
      /** The trip can no longer be rated (already rated, not a passenger, ...): retrying will not help. */
      final?: boolean;
    };

export type DriverRatingResult =
  | { ok: true; driverRating: DriverRating }
  | { ok: false; message: string; authenticationRequired?: boolean };

/** Body of POST /api/rides/{rideId}/ratings (RatingDto.Request). */
export interface RateDriverRequest {
  score: number;
  comment?: string;
}

export function buildRateDriverRequest(values: RatingValues): RateDriverRequest {
  const comment = values.comment.trim();
  return comment ? { score: values.score as number, comment } : { score: values.score as number };
}

/** Backend messages that are about one field, so they are shown under it. */
const FIELD_MESSAGES: Record<string, keyof RatingErrors> = {
  'Score is required': 'score',
  'Score must be between 1 and 5': 'score',
  'Score must be a whole number': 'score',
  'Comment must be at most 500 characters': 'comment',
};

/** Backend messages shown as they are, with a hint for the passenger. */
const TRIP_MESSAGES: Record<string, string> = {
  'Ride not found': 'Ride not found. It may have been removed.',
  'Ride is not completed': 'Ride is not completed. You can rate the driver once the ride is finished.',
  'Not a passenger on this ride': 'Not a passenger on this ride. Only passengers can rate the driver.',
  'Already rated': 'Already rated. You can rate a driver only once per trip.',
  'Cannot rate yourself': 'Cannot rate yourself. You drove this trip.',
};

const SESSION_EXPIRED_MESSAGE = 'Unauthorized request. Please sign in again.';

async function token(getAccessToken: AccessTokenProvider): Promise<string | null> {
  try {
    return await getAccessToken();
  } catch {
    return null;
  }
}

async function messageOf(response: Response): Promise<string | null> {
  try {
    const body: unknown = await response.json();
    return body && typeof body === 'object' && 'message' in body && typeof body.message === 'string'
      ? body.message
      : null;
  } catch {
    return null;
  }
}

function toDriverRating(body: unknown): DriverRating | null {
  if (!body || typeof body !== 'object') return null;
  const payload = body as Record<string, unknown>;
  const average = 'averageRating' in payload ? payload.averageRating : payload.driverAverageRating;
  const count = 'ratingCount' in payload ? payload.ratingCount : payload.driverRatingCount;
  if (typeof count !== 'number' || !(average === null || typeof average === 'number')) return null;
  return { averageRating: count === 0 ? null : average, ratingCount: count };
}

/** POSTs the passenger's rating of the driver of a completed trip. */
export async function submitRating(
  rideId: number,
  values: RatingValues,
  getAccessToken: AccessTokenProvider,
): Promise<SubmitRatingResult> {
  if (!Number.isInteger(rideId) || rideId <= 0) {
    return { ok: false, message: 'Ride not found', errors: {}, final: true };
  }
  const bearer = await token(getAccessToken);
  if (!bearer) {
    return { ok: false, message: 'Please sign in before rating a driver.', errors: {}, authenticationRequired: true };
  }

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
  try {
    const response = await fetch(`${API_BASE_URL}/api/rides/${rideId}/ratings`, {
      method: 'POST',
      signal: controller.signal,
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${bearer}` },
      body: JSON.stringify(buildRateDriverRequest(values)),
    });
    if (response.ok || response.status === 201) {
      let body: unknown = null;
      try {
        body = await response.json();
      } catch {
        body = null;
      }
      return { ok: true, driverRating: toDriverRating(body) ?? { averageRating: null, ratingCount: 0 } };
    }
    if (response.status === 401) {
      return { ok: false, message: SESSION_EXPIRED_MESSAGE, errors: {}, authenticationRequired: true };
    }
    if (response.status >= 500) {
      return { ok: false, message: 'The server could not save your rating. Please try again later.', errors: {} };
    }

    const message = await messageOf(response);
    const field = message ? FIELD_MESSAGES[message] : undefined;
    if (message && field) {
      return { ok: false, message: 'Please correct the highlighted fields.', errors: { [field]: message } };
    }
    if (message && TRIP_MESSAGES[message]) {
      return { ok: false, message: TRIP_MESSAGES[message], errors: {}, final: message !== 'Ride is not completed' };
    }
    return { ok: false, message: message ?? 'Could not submit your rating. Please try again.', errors: {} };
  } catch {
    return {
      ok: false,
      message: 'Could not confirm whether your rating was saved. Please try again.',
      errors: {},
    };
  } finally {
    clearTimeout(timer);
  }
}

/** GETs a driver's average rating for their profile. */
export async function fetchDriverRating(
  driverId: number,
  getAccessToken: AccessTokenProvider,
): Promise<DriverRatingResult> {
  if (!Number.isInteger(driverId) || driverId <= 0) {
    return { ok: false, message: 'Driver not found' };
  }
  const bearer = await token(getAccessToken);
  if (!bearer) {
    return { ok: false, message: "Please sign in to see this driver's rating.", authenticationRequired: true };
  }

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
  try {
    const response = await fetch(`${API_BASE_URL}/api/drivers/${driverId}/rating`, {
      method: 'GET',
      signal: controller.signal,
      headers: { Authorization: `Bearer ${bearer}` },
    });
    if (response.ok) {
      let body: unknown = null;
      try {
        body = await response.json();
      } catch {
        body = null;
      }
      const driverRating = toDriverRating(body);
      return driverRating ? { ok: true, driverRating } : { ok: false, message: 'Could not load the rating.' };
    }
    if (response.status === 401) {
      return { ok: false, message: SESSION_EXPIRED_MESSAGE, authenticationRequired: true };
    }
    if (response.status >= 500) {
      return { ok: false, message: 'Could not load the rating. Please try again later.' };
    }
    return { ok: false, message: (await messageOf(response)) ?? 'Could not load the rating.' };
  } catch {
    return { ok: false, message: 'Could not reach the server. Please try again.' };
  } finally {
    clearTimeout(timer);
  }
}

/** "4.5" for 4.5, "4.33" for 4.333..., "5.0" for 5. */
export function formatAverage(average: number): string {
  const rounded = Math.round(average * 100) / 100;
  return Number.isInteger(rounded * 10) ? rounded.toFixed(1) : rounded.toFixed(2);
}

export function describeDriverRating({ averageRating, ratingCount }: DriverRating): string {
  if (ratingCount === 0 || averageRating === null) return 'No ratings yet';
  return `${formatAverage(averageRating)} out of 5 (${ratingCount} ${ratingCount === 1 ? 'rating' : 'ratings'})`;
}
