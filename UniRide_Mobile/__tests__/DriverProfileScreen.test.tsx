// TID103 (TID101)
import { fireEvent, render, screen } from '@testing-library/react-native';
import App from '../App';
import DriverProfileScreen from '../src/DriverProfileScreen';
import { API_BASE_URL } from '../src/config';

const token = async () => 'test-token';
const driver = { id: 12, name: 'Marc Dupont', email: 'marc.dupont@mail.mcgill.ca' };
const originalFetch = globalThis.fetch;
afterEach(() => { globalThis.fetch = originalFetch; });

function respondWith(status: number, body?: unknown) {
  const fetchMock = jest.fn().mockResolvedValue({ ok: status >= 200 && status < 300, status, json: async () => body });
  globalThis.fetch = fetchMock;
  return fetchMock;
}

it("shows the driver's average rating and number of ratings", async () => {
  const fetchMock = respondWith(200, { averageRating: 4.33, ratingCount: 3 });
  await render(<DriverProfileScreen driver={driver} getAccessToken={token} />);

  expect(screen.getByText('Marc Dupont')).toBeTruthy();
  expect(await screen.findByTestId('driver-average-rating')).toHaveTextContent('4.33 / 5');
  expect(screen.getByTestId('driver-rating-count')).toHaveTextContent('3 ratings');
  expect(screen.getByText('★★★★☆')).toBeTruthy();
  expect(screen.getByLabelText('Average rating 4.33 out of 5 (3 ratings)')).toBeTruthy();
  expect(fetchMock).toHaveBeenCalledWith(`${API_BASE_URL}/api/drivers/12/rating`, expect.anything());
});

it('shows "No ratings yet" for a driver without ratings', async () => {
  respondWith(200, { averageRating: null, ratingCount: 0 });
  await render(<DriverProfileScreen driver={driver} getAccessToken={token} />);

  expect(await screen.findByTestId('driver-average-rating')).toHaveTextContent('No ratings yet');
});

it('shows an error and loads again on retry', async () => {
  globalThis.fetch = jest.fn()
    .mockResolvedValueOnce({ ok: false, status: 500, json: async () => ({}) })
    .mockResolvedValueOnce({ ok: true, status: 200, json: async () => ({ averageRating: 5, ratingCount: 1 }) });
  await render(<DriverProfileScreen driver={driver} getAccessToken={token} />);

  expect(await screen.findByText('Could not load the rating. Please try again later.')).toBeTruthy();
  await fireEvent.press(screen.getByRole('button', { name: 'Try again' }));
  expect(await screen.findByTestId('driver-average-rating')).toHaveTextContent('5.0 / 5');
  expect(screen.getByTestId('driver-rating-count')).toHaveTextContent('1 rating');
});

it('offers sign-in when there is no session', async () => {
  const fetchMock = respondWith(200, {});
  const onSignIn = jest.fn();
  await render(<DriverProfileScreen driver={driver} getAccessToken={async () => null} onSignIn={onSignIn} />);

  expect(await screen.findByText("Please sign in to see this driver's rating.")).toBeTruthy();
  await fireEvent.press(screen.getByRole('button', { name: 'Sign in' }));
  expect(onSignIn).toHaveBeenCalledTimes(1);
  expect(fetchMock).not.toHaveBeenCalled();
});

it('rates a driver from the app and shows the updated average on their profile', async () => {
  globalThis.fetch = jest.fn().mockImplementation(async (url: string) => (
    url.endsWith('/ratings')
      ? { ok: true, status: 201, json: async () => ({ driverAverageRating: 4.5, driverRatingCount: 2 }) }
      : { ok: true, status: 200, json: async () => ({ averageRating: 4.5, ratingCount: 2 }) }
  ));
  await render(<App getAccessToken={token} tripToRate={{
    rideId: 3, driverId: 12, driverName: 'Marc Dupont',
    origin: 'Montreal', destination: 'Ottawa', departureDateTime: '2026-11-20 09:00',
  }} />);

  await fireEvent.press(screen.getByRole('tab', { name: 'Rate driver' }));
  await fireEvent.press(screen.getByRole('radio', { name: '4 stars' }));
  await fireEvent.press(screen.getByRole('button', { name: 'Submit rating' }));
  expect(await screen.findByText('Thanks! Your rating was submitted.')).toBeTruthy();

  await fireEvent.press(screen.getByRole('tab', { name: 'Driver profile' }));
  expect(screen.getByRole('tab', { name: 'Driver profile' })).toBeSelected();
  expect(await screen.findByTestId('driver-average-rating')).toHaveTextContent('4.5 / 5');
});
