// TID100, TID102
/**
 * Client-side checks for the rate-driver form, matching RatingValidator on the backend.
 * Who may rate (completed trip, was a passenger, not yet rated) is still checked by the backend.
 */

export const MIN_SCORE = 1;
export const MAX_SCORE = 5;
export const COMMENT_MAX_LENGTH = 500;

export const SCORE_REQUIRED_MESSAGE = 'Score is required';
export const SCORE_RANGE_MESSAGE = 'Score must be between 1 and 5';
export const SCORE_WHOLE_NUMBER_MESSAGE = 'Score must be a whole number';
export const COMMENT_TOO_LONG_MESSAGE = 'Comment must be at most 500 characters';

export interface RatingValues {
  /** Number of stars picked, or null while none is picked. */
  score: number | null;
  comment: string;
}

export type RatingField = keyof RatingValues;
export type RatingErrors = Partial<Record<RatingField, string>>;

export const EMPTY_RATING: RatingValues = { score: null, comment: '' };

/**
 * Characters as the backend counts them (code points, like Postgres char_length), so an emoji
 * counts as one character, not two.
 */
export function commentLength(comment: string): number {
  return Array.from(comment).length;
}

export function validateRating(values: RatingValues): RatingErrors {
  const errors: RatingErrors = {};
  const { score, comment } = values;

  if (score === null || score === undefined || Number.isNaN(score)) {
    errors.score = SCORE_REQUIRED_MESSAGE;
  } else if (!Number.isInteger(score)) {
    errors.score = SCORE_WHOLE_NUMBER_MESSAGE;
  } else if (score < MIN_SCORE || score > MAX_SCORE) {
    errors.score = SCORE_RANGE_MESSAGE;
  }

  if (commentLength(comment) > COMMENT_MAX_LENGTH) {
    errors.comment = COMMENT_TOO_LONG_MESSAGE;
  }

  return errors;
}
