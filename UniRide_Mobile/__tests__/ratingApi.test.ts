// TID103
import { API_BASE_URL } from '../src/config';
import {
  buildRateDriverRequest,
  describeDriverRating,
  fetchDriverRating,
  formatAverage,
  submitRating,
} from '../src/ratingApi';

const token = async () => 'test-token';
const originalFetch = globalThis.fetch;
afterEach(() => { globalThis.fetch = originalFetch; });

function respondWith(status: number, body?: unknown) {
  const fetchMock = jest.fn().mockResolvedValue({
    ok: status >= 200 && status < 300,
    status,
    json: async () => body,
  });
  globalThis.fetch = fetchMock;
  return fetchMock;
}

describe('submitRating', () => {
  it('POSTs the score and trimmed comment with the bearer token', async () => {
    const fetchMock = respondWith(201, { score: 4, driverAverageRating: 4.5, driverRatingCount: 2 });

    expect(await submitRating(7, { score: 4, comment: '  Smooth ride ' }, token))
      .toEqual({ ok: true, driverRating: { averageRating: 4.5, ratingCount: 2 } });
    expect(fetchMock).toHaveBeenCalledWith(`${API_BASE_URL}/api/rides/7/ratings`, expect.objectContaining({
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer test-token' },
      body: JSON.stringify({ score: 4, comment: 'Smooth ride' }),
    }));
  });

  it('leaves out an empty comment', () => {
    expect(buildRateDriverRequest({ score: 5, comment: '   ' })).toEqual({ score: 5 });
  });

  it('does not send without a valid trip or a session', async () => {
    const fetchMock = jest.fn();
    globalThis.fetch = fetchMock;

    expect(await submitRating(0, { score: 4, comment: '' }, token)).toMatchObject({ ok: false, final: true });
    expect(await submitRating(7, { score: 4, comment: '' }, async () => null))
      .toMatchObject({ ok: false, authenticationRequired: true, message: 'Please sign in before rating a driver.' });
    expect(await submitRating(7, { score: 4, comment: '' }, async () => { throw new Error('expired'); }))
      .toMatchObject({ ok: false, authenticationRequired: true });
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it.each([
    ['Score is required', 'score'],
    ['Score must be between 1 and 5', 'score'],
    ['Score must be a whole number', 'score'],
    ['Comment must be at most 500 characters', 'comment'],
  ])('shows "%s" under the %s field', async (message, field) => {
    respondWith(400, { message, errors: {} });

    expect(await submitRating(7, { score: 4, comment: '' }, token)).toEqual({
      ok: false,
      message: 'Please correct the highlighted fields.',
      errors: { [field]: message },
    });
  });

  it.each([
    [404, 'Trip not found', true],
    [409, 'Trip is not completed', false],
    [403, 'Not a passenger on this trip', true],
    [409, 'Already rated', true],
    [403, 'Cannot rate yourself', true],
  ])('returns the %i "%s" error', async (status, message, final) => {
    respondWith(status, { message, errors: {} });

    const result = await submitRating(7, { score: 4, comment: '' }, token);
    expect(result).toMatchObject({ ok: false, errors: {}, final });
    expect(!result.ok && result.message.startsWith(message)).toBe(true);
  });

  it('asks to sign in again on "Unauthorized request"', async () => {
    respondWith(401, { message: 'Unauthorized request' });

    expect(await submitRating(7, { score: 4, comment: '' }, token)).toEqual({
      ok: false,
      message: 'Unauthorized request. Please sign in again.',
      errors: {},
      authenticationRequired: true,
    });
  });

  it('handles server errors, unknown errors and network failures', async () => {
    respondWith(500);
    expect(await submitRating(7, { score: 4, comment: '' }, token))
      .toMatchObject({ ok: false, message: 'The server could not save your rating. Please try again later.' });

    respondWith(400, 'not json');
    expect(await submitRating(7, { score: 4, comment: '' }, token))
      .toMatchObject({ ok: false, message: 'Could not submit your rating. Please try again.' });

    globalThis.fetch = jest.fn().mockRejectedValue(new Error('offline'));
    expect(await submitRating(7, { score: 4, comment: '' }, token))
      .toMatchObject({ ok: false, message: 'Could not confirm whether your rating was saved. Please try again.' });
  });
});

describe('fetchDriverRating', () => {
  it('GETs the driver average with the bearer token', async () => {
    const fetchMock = respondWith(200, { averageRating: 4.33, ratingCount: 3 });

    expect(await fetchDriverRating(12, token))
      .toEqual({ ok: true, driverRating: { averageRating: 4.33, ratingCount: 3 } });
    expect(fetchMock).toHaveBeenCalledWith(`${API_BASE_URL}/api/drivers/12/rating`, expect.objectContaining({
      method: 'GET',
      headers: { Authorization: 'Bearer test-token' },
    }));
  });

  it('returns no average for a driver with no ratings', async () => {
    respondWith(200, { averageRating: null, ratingCount: 0 });
    expect(await fetchDriverRating(12, token))
      .toEqual({ ok: true, driverRating: { averageRating: null, ratingCount: 0 } });
  });

  it('returns the backend errors', async () => {
    respondWith(404, { message: 'Driver not found' });
    expect(await fetchDriverRating(12, token)).toEqual({ ok: false, message: 'Driver not found' });

    respondWith(401, { message: 'Unauthorized request' });
    expect(await fetchDriverRating(12, token)).toMatchObject({ ok: false, authenticationRequired: true });

    respondWith(200, { unexpected: true });
    expect(await fetchDriverRating(12, token)).toMatchObject({ ok: false });
  });

  it('does not send without a valid id or a session', async () => {
    const fetchMock = jest.fn();
    globalThis.fetch = fetchMock;
    expect(await fetchDriverRating(-1, token)).toMatchObject({ ok: false });
    expect(await fetchDriverRating(12, async () => null)).toMatchObject({ ok: false, authenticationRequired: true });
    expect(fetchMock).not.toHaveBeenCalled();
  });
});

it('formats the average for display', () => {
  expect(formatAverage(5)).toBe('5.0');
  expect(formatAverage(4.5)).toBe('4.5');
  expect(formatAverage(4.333)).toBe('4.33');
  expect(describeDriverRating({ averageRating: 4.5, ratingCount: 2 })).toBe('4.5 out of 5 (2 ratings)');
  expect(describeDriverRating({ averageRating: 3, ratingCount: 1 })).toBe('3.0 out of 5 (1 rating)');
  expect(describeDriverRating({ averageRating: null, ratingCount: 0 })).toBe('No ratings yet');
});
