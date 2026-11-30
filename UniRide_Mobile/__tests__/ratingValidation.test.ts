// TID103
import { commentLength, validateRating } from '../src/ratingValidation';

describe('score', () => {
  it.each([1, 2, 3, 4, 5])('accepts %i stars', (score) => {
    expect(validateRating({ score, comment: '' })).toEqual({});
  });

  it('is required', () => {
    expect(validateRating({ score: null, comment: 'Nice' })).toEqual({ score: 'Score is required' });
    expect(validateRating({ score: Number.NaN, comment: '' })).toEqual({ score: 'Score is required' });
  });

  it.each([0, -1, 6, 10])('rejects %i as outside 1 to 5', (score) => {
    expect(validateRating({ score, comment: '' })).toEqual({ score: 'Score must be between 1 and 5' });
  });

  it.each([4.5, 0.5, 2.01])('rejects %d as not a whole number', (score) => {
    expect(validateRating({ score, comment: '' })).toEqual({ score: 'Score must be a whole number' });
  });
});

describe('comment', () => {
  it('is optional', () => {
    expect(validateRating({ score: 3, comment: '' })).toEqual({});
    expect(validateRating({ score: 3, comment: '   ' })).toEqual({});
  });

  it('accepts exactly 500 characters', () => {
    expect(validateRating({ score: 3, comment: 'a'.repeat(500) })).toEqual({});
  });

  it('rejects 501 characters', () => {
    expect(validateRating({ score: 3, comment: 'a'.repeat(501) }))
      .toEqual({ comment: 'Comment must be at most 500 characters' });
  });

  it('counts an emoji as one character, like the backend', () => {
    expect(commentLength('👍')).toBe(1);
    expect(validateRating({ score: 3, comment: '👍'.repeat(500) })).toEqual({});
    expect(validateRating({ score: 3, comment: '👍'.repeat(501) }))
      .toEqual({ comment: 'Comment must be at most 500 characters' });
  });
});

it('reports a missing score and a long comment together', () => {
  expect(validateRating({ score: null, comment: 'a'.repeat(501) })).toEqual({
    score: 'Score is required',
    comment: 'Comment must be at most 500 characters',
  });
});
