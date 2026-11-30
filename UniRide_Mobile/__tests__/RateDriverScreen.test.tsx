// TID103
import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import RateDriverScreen, { type CompletedTrip } from '../src/RateDriverScreen';
import { API_BASE_URL } from '../src/config';

const token = async () => 'test-token';
const trip: CompletedTrip = {
  rideId: 3,
  driverId: 12,
  driverName: 'Marc Dupont',
  origin: 'Montreal',
  destination: 'Ottawa',
  departureDateTime: '2026-11-20 09:00',
};
const originalFetch = globalThis.fetch;
afterEach(() => { globalThis.fetch = originalFetch; });

function respondWith(status: number, body?: unknown) {
  const fetchMock = jest.fn().mockResolvedValue({ ok: status >= 200 && status < 300, status, json: async () => body });
  globalThis.fetch = fetchMock;
  return fetchMock;
}

const star = (n: number) => screen.getByRole('radio', { name: n === 1 ? '1 star' : `${n} stars` });
const submit = () => fireEvent.press(screen.getByRole('button', { name: 'Submit rating' }));

async function renderForm(props: Partial<Parameters<typeof RateDriverScreen>[0]> = {}) {
  await render(<RateDriverScreen trip={trip} getAccessToken={token} {...props} />);
}

// ------------------------------------------------------------------ star selection

it('shows the trip and five unselected stars', async () => {
  await renderForm();

  expect(screen.getByText('Marc Dupont')).toBeTruthy();
  expect(screen.getByText('Montreal to Ottawa')).toBeTruthy();
  for (let n = 1; n <= 5; n++) expect(star(n)).not.toBeChecked();
  expect(screen.getByText('Tap a star to choose 1 to 5')).toBeTruthy();
  expect(screen.getByLabelText('Comment')).toHaveDisplayValue('');
});

it('selects a score and lets the passenger change it', async () => {
  await renderForm();

  await fireEvent.press(star(4));
  expect(star(4)).toBeChecked();
  expect(screen.getByText('4/5 · Very good')).toBeTruthy();
  expect(screen.getAllByText('★')).toHaveLength(4);

  await fireEvent.press(star(2));
  expect(star(2)).toBeChecked();
  expect(star(4)).not.toBeChecked();
  expect(screen.getAllByText('★')).toHaveLength(2);
});

// ------------------------------------------------------------------ error messages

it('shows "Score is required" and does not submit without a score', async () => {
  const fetchMock = respondWith(201);
  await renderForm();

  await submit();
  expect(screen.getByTestId('score-error')).toHaveTextContent('Score is required');
  expect(screen.getByText('Please correct the highlighted fields.')).toBeTruthy();
  expect(fetchMock).not.toHaveBeenCalled();

  await fireEvent.press(star(3));
  expect(screen.queryByTestId('score-error')).toBeNull();
});

it('shows an error for a comment over 500 characters and counts characters', async () => {
  const fetchMock = respondWith(201);
  await renderForm();

  await fireEvent.press(star(5));
  await fireEvent.changeText(screen.getByLabelText('Comment'), 'a'.repeat(501));
  expect(screen.getByTestId('comment-counter')).toHaveTextContent('501/500');
  await submit();

  expect(screen.getByTestId('comment-error')).toHaveTextContent('Comment must be at most 500 characters');
  expect(fetchMock).not.toHaveBeenCalled();

  await fireEvent.changeText(screen.getByLabelText('Comment'), 'a'.repeat(500));
  expect(screen.queryByTestId('comment-error')).toBeNull();
});

it('shows a score error returned by the backend under the stars', async () => {
  respondWith(400, { message: 'Score must be between 1 and 5' });
  await renderForm();

  await fireEvent.press(star(5));
  await submit();
  expect(await screen.findByTestId('score-error')).toHaveTextContent('Score must be between 1 and 5');
  expect(screen.getByRole('button', { name: 'Submit rating' })).toBeEnabled();
});

it.each([
  ['Already rated', 409],
  ['Not a passenger on this ride', 403],
  ['Ride not found', 404],
  ['Cannot rate yourself', 403],
])('shows "%s" and stops the passenger from retrying', async (message, status) => {
  respondWith(status, { message });
  await renderForm();

  await fireEvent.press(star(4));
  await submit();
  expect(await screen.findByTestId('rating-error')).toHaveTextContent(message, { exact: false });
  expect(screen.getByRole('button', { name: 'Submit rating' })).toBeDisabled();
  expect(star(1)).toBeDisabled();
});

it('shows "Ride is not completed" and keeps the form usable', async () => {
  respondWith(409, { message: 'Ride is not completed' });
  await renderForm();

  await fireEvent.press(star(4));
  await submit();
  expect(await screen.findByTestId('rating-error')).toHaveTextContent('Ride is not completed', { exact: false });
  expect(screen.getByRole('button', { name: 'Submit rating' })).toBeEnabled();
});

it('offers sign-in on "Unauthorized request"', async () => {
  respondWith(401, { message: 'Unauthorized request' });
  const onSignIn = jest.fn();
  await renderForm({ onSignIn });

  await fireEvent.press(star(4));
  await submit();
  expect(await screen.findByText('Unauthorized request. Please sign in again.')).toBeTruthy();
  await fireEvent.press(screen.getByRole('button', { name: 'Sign in' }));
  expect(onSignIn).toHaveBeenCalledTimes(1);
});

it('asks to sign in without calling the API when there is no session', async () => {
  const fetchMock = respondWith(201);
  await renderForm({ getAccessToken: async () => null });

  await fireEvent.press(star(4));
  await submit();
  expect(await screen.findByText('Please sign in before rating a driver.')).toBeTruthy();
  expect(fetchMock).not.toHaveBeenCalled();
});

// ------------------------------------------------------------------ submission

it('submits the score and optional comment, then shows the new average', async () => {
  const fetchMock = respondWith(201, { score: 4, driverAverageRating: 4.5, driverRatingCount: 2 });
  const onRated = jest.fn();
  await renderForm({ onRated });

  await fireEvent.press(star(4));
  await fireEvent.changeText(screen.getByLabelText('Comment'), 'Great music');
  await submit();

  expect(await screen.findByText('Thanks! Your rating was submitted.')).toBeTruthy();
  expect(screen.getByText("Marc Dupont's rating: 4.5 out of 5 (2 ratings)")).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Submit rating' })).toBeNull();
  expect(star(4)).toBeDisabled();
  expect(fetchMock).toHaveBeenCalledWith(`${API_BASE_URL}/api/rides/3/ratings`, expect.objectContaining({
    method: 'POST',
    body: JSON.stringify({ score: 4, comment: 'Great music' }),
  }));
  expect(onRated).toHaveBeenCalledWith(trip, { averageRating: 4.5, ratingCount: 2 });
});

it('submits without a comment', async () => {
  const fetchMock = respondWith(201, { driverAverageRating: 5, driverRatingCount: 1 });
  await renderForm();

  await fireEvent.press(star(5));
  await submit();

  expect(await screen.findByTestId('rating-success')).toBeTruthy();
  expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({ score: 5 });
});

it('sends only one request when submit is pressed twice', async () => {
  let finish!: (response: unknown) => void;
  const fetchMock = jest.fn().mockImplementation(() => new Promise((resolve) => { finish = resolve; }));
  globalThis.fetch = fetchMock;
  await renderForm();

  await fireEvent.press(star(3));
  const button = screen.getByTestId('submit-rating');
  const first = fireEvent.press(button);
  await waitFor(() => expect(fetchMock).toHaveBeenCalledTimes(1));
  expect(screen.getByText('Submitting…')).toBeTruthy();
  await fireEvent.press(button);
  expect(fetchMock).toHaveBeenCalledTimes(1);

  finish({ ok: true, status: 201, json: async () => ({ driverAverageRating: 3, driverRatingCount: 1 }) });
  await first;
  expect(await screen.findByTestId('rating-success')).toBeTruthy();
});

it('shows an empty state when there is no trip to rate', async () => {
  await render(<RateDriverScreen trip={null} getAccessToken={token} />);
  expect(screen.getByText('You have no completed trips to rate.')).toBeTruthy();
});
