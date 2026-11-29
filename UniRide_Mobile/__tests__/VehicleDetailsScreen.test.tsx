import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import { TextInput } from 'react-native';
import App from '../App';
import VehicleDetailsScreen from '../src/VehicleDetailsScreen';
import { createVehicleSubmitter } from '../src/vehicleApi';
import { API_BASE_URL } from '../src/config';

const LABELS = ['Make', 'Model', 'Color', 'License plate', 'Seat capacity'];
const VALID: Record<string, string> = {
  Make: 'Toyota', Model: 'Corolla', Color: 'Silver', 'License plate': 'xyz 789', 'Seat capacity': '5',
};

const token = async () => 'test-token';
const originalFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = originalFetch;
  jest.restoreAllMocks();
});

/** The form wired to the real API client, with fetch mocked by each test. */
async function renderForm() {
  await render(<VehicleDetailsScreen submitVehicle={createVehicleSubmitter(token)} />);
}

async function fill(overrides: Record<string, string> = {}) {
  for (const [label, value] of Object.entries({ ...VALID, ...overrides })) {
    await fireEvent.changeText(screen.getByLabelText(label), value);
  }
}

const save = () => fireEvent.press(screen.getByRole('button', { name: 'Save vehicle' }));

function respondWith(status: number, body?: unknown) {
  const fetchMock = jest.fn().mockResolvedValue({ status, json: async () => body });
  globalThis.fetch = fetchMock;
  return fetchMock;
}

// ------------------------------------------------------------------ rendering

it('renders the five vehicle fields empty, with the save button enabled', async () => {
  globalThis.fetch = jest.fn();
  await renderForm();

  expect(screen.getByText('Vehicle details')).toBeTruthy();
  for (const label of LABELS) {
    expect(screen.getByLabelText(label)).toHaveDisplayValue('');
  }
  expect(screen.getByRole('button', { name: 'Save vehicle' })).toBeEnabled();
  expect(screen.queryByText(/is required/)).toBeNull();
  expect(globalThis.fetch).not.toHaveBeenCalled();
});

it('limits text lengths to the backend columns and uses suitable keyboards', async () => {
  await renderForm();

  expect(screen.getByLabelText('Make').props.maxLength).toBe(50);
  expect(screen.getByLabelText('Model').props.maxLength).toBe(50);
  expect(screen.getByLabelText('Color').props.maxLength).toBe(30);
  expect(screen.getByLabelText('License plate').props.maxLength).toBe(20);
  expect(screen.getByLabelText('License plate').props.autoCapitalize).toBe('characters');
  expect(screen.getByLabelText('Seat capacity').props.keyboardType).toBe('number-pad');
});

// ------------------------------------------------------------------ normal flow

it('submits the vehicle to the backend and shows success', async () => {
  const fetchMock = respondWith(201);
  await renderForm();
  await fill({ Make: ' Toyota ' });
  await save();

  expect(await screen.findByText('Your vehicle details were saved.')).toBeTruthy();
  expect(fetchMock).toHaveBeenCalledTimes(1);
  expect(fetchMock).toHaveBeenCalledWith(`${API_BASE_URL}/api/cars`, expect.objectContaining({
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer test-token' },
  }));
  expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
    make: 'Toyota', model: 'Corolla', color: 'Silver', licensePlate: 'xyz 789', seatCapacity: 5,
  });
});

it('locks the form after a successful save', async () => {
  respondWith(201);
  await renderForm();
  await fill();
  await save();

  await screen.findByText('Your vehicle details were saved.');
  expect(screen.queryByRole('button', { name: 'Save vehicle' })).toBeNull();
  for (const label of LABELS) {
    expect(screen.getByLabelText(label).props.editable).toBe(false);
  }
});

// ------------------------------------------------------------------ empty fields

it('shows a required error under every empty field and does not submit', async () => {
  globalThis.fetch = jest.fn();
  await renderForm();
  await save();

  expect(screen.getByTestId('error-make')).toHaveTextContent('Make is required');
  expect(screen.getByTestId('error-model')).toHaveTextContent('Model is required');
  expect(screen.getByTestId('error-color')).toHaveTextContent('Color is required');
  expect(screen.getByTestId('error-licensePlate')).toHaveTextContent('License plate is required');
  expect(screen.getByTestId('error-seatCapacity')).toHaveTextContent('Seat capacity is required');
  expect(screen.getByTestId('server-error')).toHaveTextContent('Please correct the highlighted fields.');
  expect(globalThis.fetch).not.toHaveBeenCalled();
});

it.each(LABELS.map((label) => [label]))('treats a %s of only spaces as empty', async (label) => {
  globalThis.fetch = jest.fn();
  await renderForm();
  await fill({ [label]: '   ' });
  await save();

  expect(screen.getByText(`${label} is required`)).toBeTruthy();
  expect(screen.getAllByText(/is required/)).toHaveLength(1);
  expect(globalThis.fetch).not.toHaveBeenCalled();
});

// ------------------------------------------------------------------ invalid input

it.each([
  ['1', 'Seat capacity must be greater than 1'],
  ['0', 'Seat capacity must be greater than 1'],
  ['-3', 'Seat capacity must be greater than 1'],
  ['abc', 'Seat capacity must be a whole number'],
  ['2.5', 'Seat capacity must be a whole number'],
  ['99999999999', 'Seat capacity is too large'],
])('shows an error for seat capacity %j', async (seats, message) => {
  globalThis.fetch = jest.fn();
  await renderForm();
  await fill({ 'Seat capacity': seats });
  await save();

  expect(screen.getByTestId('error-seatCapacity')).toHaveTextContent(message);
  expect(globalThis.fetch).not.toHaveBeenCalled();
});

it.each(['-', '- - -'])('rejects a license plate of only dashes: %j', async (plate) => {
  globalThis.fetch = jest.fn();
  await renderForm();
  await fill({ 'License plate': plate });
  await save();

  expect(screen.getByTestId('error-licensePlate')).toHaveTextContent('License plate is required');
  expect(globalThis.fetch).not.toHaveBeenCalled();
});

it('moves the cursor to the first invalid field', async () => {
  const focus = jest.spyOn(TextInput.prototype as unknown as { focus: () => void }, 'focus')
    .mockImplementation(() => {});
  // React Native's jest setup already mocks focus, so drop calls made by earlier tests.
  focus.mockClear();
  await renderForm();
  await fill({ Color: '', 'Seat capacity': '1' });
  await save();

  expect(focus).toHaveBeenCalledTimes(1);
  expect((focus.mock.contexts[0] as { props: { accessibilityLabel: string } }).props.accessibilityLabel)
    .toBe('Color');
});

it('lets screen readers announce a field error when the field is focused', async () => {
  await renderForm();
  await fill({ 'Seat capacity': '1' });
  await save();

  expect(screen.getByLabelText('Seat capacity').props.accessibilityHint)
    .toBe('Seat capacity must be greater than 1');
  expect(screen.getByLabelText('Make').props.accessibilityHint).toBeUndefined();
});

// ------------------------------------------------------------------ when errors appear and clear

it('checks a field when the driver leaves it, but not fields they have not typed in', async () => {
  await renderForm();

  await fireEvent(screen.getByLabelText('Make'), 'blur');
  expect(screen.queryByTestId('error-make')).toBeNull();

  await fireEvent.changeText(screen.getByLabelText('Seat capacity'), '1');
  await fireEvent(screen.getByLabelText('Seat capacity'), 'blur');
  expect(screen.getByTestId('error-seatCapacity')).toHaveTextContent('Seat capacity must be greater than 1');

  await fireEvent.changeText(screen.getByLabelText('Make'), 'Kia');
  await fireEvent.changeText(screen.getByLabelText('Make'), '');
  await fireEvent(screen.getByLabelText('Make'), 'blur');
  expect(screen.getByTestId('error-make')).toHaveTextContent('Make is required');
});

it('clears a field error as soon as the driver edits that field', async () => {
  await renderForm();
  await save();
  expect(screen.getByTestId('error-make')).toBeTruthy();

  await fireEvent.changeText(screen.getByLabelText('Make'), 'K');
  expect(screen.queryByTestId('error-make')).toBeNull();
  expect(screen.getByTestId('error-model')).toBeTruthy();
});

it('removes the error when a corrected field is left', async () => {
  await renderForm();
  await fireEvent.changeText(screen.getByLabelText('Seat capacity'), '1');
  await fireEvent(screen.getByLabelText('Seat capacity'), 'blur');
  expect(screen.getByTestId('error-seatCapacity')).toBeTruthy();

  await fireEvent.changeText(screen.getByLabelText('Seat capacity'), '4');
  await fireEvent(screen.getByLabelText('Seat capacity'), 'blur');
  expect(screen.queryByTestId('error-seatCapacity')).toBeNull();
});

// ------------------------------------------------------------------ backend errors

it('shows backend field errors under the matching fields', async () => {
  respondWith(400, {
    message: 'Invalid Car Details',
    errors: { color: 'Color must be at most 30 characters', seatCapacity: 'Seat capacity must be greater than 1' },
  });
  await renderForm();
  await fill();
  await save();

  expect(await screen.findByTestId('server-error')).toHaveTextContent('Invalid Car Details');
  expect(screen.getByTestId('error-color')).toHaveTextContent('Color must be at most 30 characters');
  expect(screen.getByTestId('error-seatCapacity')).toHaveTextContent('Seat capacity must be greater than 1');
  expect(screen.getByLabelText('Make')).toHaveDisplayValue('Toyota');
});

it('shows a duplicate license plate under the license plate field', async () => {
  respondWith(409, { message: 'A car with this license plate is already registered' });
  await renderForm();
  await fill();
  await save();

  expect(await screen.findByTestId('error-licensePlate'))
    .toHaveTextContent('A car with this license plate is already registered');
  expect(screen.getByTestId('server-error'))
    .toHaveTextContent('A car with this license plate is already registered');
});

it.each([
  [409, 'A driver can only have one car'],
  [403, 'Only drivers are allowed to register a car'],
  [404, 'User not found'],
])('shows the HTTP %i message without marking a field', async (status, message) => {
  respondWith(status, { message });
  await renderForm();
  await fill();
  await save();

  expect(await screen.findByTestId('server-error')).toHaveTextContent(message);
  expect(screen.queryByTestId(/^error-/)).toBeNull();
  expect(screen.getByRole('button', { name: 'Save vehicle' })).toBeEnabled();
});

it('offers to sign in again when the session has expired', async () => {
  respondWith(401);
  const onSignIn = jest.fn();
  await render(<VehicleDetailsScreen submitVehicle={createVehicleSubmitter(token)} onSignIn={onSignIn} />);
  await fill();
  await save();

  expect(await screen.findByText('Your session has expired. Please sign in again.')).toBeTruthy();
  await fireEvent.press(screen.getByRole('button', { name: 'Sign in' }));
  expect(onSignIn).toHaveBeenCalledTimes(1);
});

it('keeps the entered details when the connection fails', async () => {
  globalThis.fetch = jest.fn().mockRejectedValue(new TypeError('offline'));
  await renderForm();
  await fill();
  await save();

  expect(await screen.findByTestId('server-error')).toHaveTextContent(/Could not confirm/);
  for (const [label, value] of Object.entries(VALID)) {
    expect(screen.getByLabelText(label)).toHaveDisplayValue(value);
  }
});

it('prevents duplicate submissions while a save is pending', async () => {
  let finish!: (response: { status: number }) => void;
  const fetchMock = jest.fn().mockImplementation(() => new Promise((resolve) => { finish = resolve; }));
  globalThis.fetch = fetchMock;
  await renderForm();
  await fill();
  const submission = save();
  await waitFor(() => expect(fetchMock).toHaveBeenCalledTimes(1));
  expect(screen.getByRole('button', { name: 'Save vehicle' })).toBeDisabled();
  await save();
  expect(fetchMock).toHaveBeenCalledTimes(1);
  finish({ status: 201 });
  await submission;
  expect(await screen.findByText('Your vehicle details were saved.')).toBeTruthy();
});

// ------------------------------------------------------------------ navigation

it('opens the vehicle form from the Vehicle details tab and saves through the API', async () => {
  const fetchMock = respondWith(201);
  await render(<App getAccessToken={token} />);
  await fireEvent.press(screen.getByRole('tab', { name: 'Vehicle details' }));
  expect(screen.getByRole('tab', { name: 'Vehicle details' })).toBeSelected();

  await save();
  expect(screen.getByText('Make is required')).toBeTruthy();
  expect(fetchMock).not.toHaveBeenCalled();

  await fill();
  await save();
  expect(await screen.findByText('Your vehicle details were saved.')).toBeTruthy();
  expect(fetchMock).toHaveBeenCalledWith(`${API_BASE_URL}/api/cars`, expect.anything());
});

it('asks the driver to sign in when there is no session', async () => {
  globalThis.fetch = jest.fn();
  await render(<App />);
  await fireEvent.press(screen.getByRole('tab', { name: 'Vehicle details' }));
  await fill();
  await save();

  expect(await screen.findByText('Please sign in before registering a vehicle.')).toBeTruthy();
  expect(globalThis.fetch).not.toHaveBeenCalled();
});
