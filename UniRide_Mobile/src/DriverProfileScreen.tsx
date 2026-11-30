// TID101
import { useCallback, useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import type { AccessTokenProvider } from './rideApi';
import { describeDriverRating, fetchDriverRating, formatAverage, type DriverRating } from './ratingApi';

export interface DriverSummary {
  id: number;
  name: string;
  email?: string;
}

interface DriverProfileScreenProps {
  driver?: DriverSummary | null;
  getAccessToken: AccessTokenProvider;
  onSignIn?: () => void;
  /** Change it (e.g. after a new rating) to load the average again. */
  refreshKey?: number;
}

type LoadState =
  | { kind: 'loading' }
  | { kind: 'loaded'; rating: DriverRating }
  | { kind: 'error'; message: string; authenticationRequired?: boolean };

/** Five stars, filled up to the average rounded to the nearest star. */
function starsFor(average: number): string {
  const full = Math.min(5, Math.max(0, Math.round(average)));
  return '★'.repeat(full) + '☆'.repeat(5 - full);
}

export default function DriverProfileScreen({ driver, getAccessToken, onSignIn, refreshKey = 0 }: DriverProfileScreenProps) {
  const [state, setState] = useState<LoadState>({ kind: 'loading' });
  const latest = useRef(0);
  const driverId = driver?.id;

  const load = useCallback(async () => {
    if (driverId === undefined) return;
    const call = ++latest.current;
    setState({ kind: 'loading' });
    const result = await fetchDriverRating(driverId, getAccessToken);
    if (call !== latest.current) return; // a newer load started meanwhile
    setState(result.ok
      ? { kind: 'loaded', rating: result.driverRating }
      : { kind: 'error', message: result.message, authenticationRequired: result.authenticationRequired });
  }, [driverId, getAccessToken]);

  useEffect(() => {
    load();
  }, [load, refreshKey]);

  if (!driver) {
    return (
      <View style={styles.container}>
        <Text style={styles.title}>Driver profile</Text>
        <Text style={styles.muted} testID="no-driver">No driver selected.</Text>
      </View>
    );
  }

  return (
    <ScrollView contentContainerStyle={styles.container}>
      <Text style={styles.title}>Driver profile</Text>
      <Text style={styles.name}>{driver.name}</Text>
      {driver.email ? <Text style={styles.muted}>{driver.email}</Text> : null}

      <View style={styles.card}>
        <Text style={styles.label}>Average rating</Text>
        {state.kind === 'loading' ? (
          <ActivityIndicator accessibilityLabel="Loading rating" testID="rating-loading" />
        ) : null}
        {state.kind === 'loaded' ? (
          state.rating.averageRating === null || state.rating.ratingCount === 0 ? (
            <Text style={styles.muted} testID="driver-average-rating">No ratings yet</Text>
          ) : (
            <View accessible accessibilityLabel={`Average rating ${describeDriverRating(state.rating)}`}>
              <Text style={styles.stars}>{starsFor(state.rating.averageRating)}</Text>
              <Text style={styles.average} testID="driver-average-rating">
                {formatAverage(state.rating.averageRating)} / 5
              </Text>
              <Text style={styles.muted} testID="driver-rating-count">
                {state.rating.ratingCount} {state.rating.ratingCount === 1 ? 'rating' : 'ratings'}
              </Text>
            </View>
          )
        ) : null}
        {state.kind === 'error' ? (
          <View>
            <Text accessibilityRole="alert" style={styles.error} testID="driver-rating-error">{state.message}</Text>
            {state.authenticationRequired && onSignIn ? (
              <Pressable accessibilityRole="button" onPress={onSignIn}>
                <Text style={styles.link}>Sign in</Text>
              </Pressable>
            ) : (
              <Pressable accessibilityRole="button" onPress={load}>
                <Text style={styles.link}>Try again</Text>
              </Pressable>
            )}
          </View>
        ) : null}
      </View>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 20, paddingTop: 32 },
  title: { fontSize: 22, fontWeight: '700', marginBottom: 12 },
  name: { fontSize: 18, fontWeight: '700' },
  muted: { color: '#555', marginTop: 4 },
  card: { borderWidth: 1, borderColor: '#bbb', borderRadius: 8, padding: 16, marginTop: 20 },
  label: { fontWeight: '600', marginBottom: 8 },
  stars: { fontSize: 28, color: '#f9a825' },
  average: { fontSize: 20, fontWeight: '700', marginTop: 4 },
  error: { color: '#c62828' },
  link: { color: '#1565c0', marginTop: 8, fontWeight: '600' },
});
