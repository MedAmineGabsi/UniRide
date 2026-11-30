import { StatusBar } from 'expo-status-bar';
import { useMemo, useState } from 'react';
import { Pressable, SafeAreaView, ScrollView, Text, View } from 'react-native';
import RegistrationScreen from './src/RegistrationScreen';
import CreateRideScreen from './src/CreateRideScreen';
import VehicleDetailsScreen from './src/VehicleDetailsScreen';
import type { AccessTokenProvider } from './src/rideApi';
import { createVehicleSubmitter } from './src/vehicleApi';
import type { VehicleSubmitter } from './src/vehicleForm';
import SeatRequestResponseScreen, { type SeatRequestSummary } from './src/SeatRequestResponseScreen';
import RateDriverScreen, { type CompletedTrip } from './src/RateDriverScreen';
import DriverProfileScreen from './src/DriverProfileScreen';

const noSession: AccessTokenProvider = async () => null;

type Page = 'register' | 'ride' | 'vehicle' | 'seatRequests' | 'rateDriver' | 'driverProfile';

const tabs: { page: Page; label: string }[] = [
  { page: 'register', label: 'Register' },
  { page: 'ride', label: 'Create a ride' },
  { page: 'vehicle', label: 'Vehicle details' },
  { page: 'seatRequests', label: 'Seat requests' },
  { page: 'rateDriver', label: 'Rate driver' },
  { page: 'driverProfile', label: 'Driver profile' },
];

/** Future authentication can supply a provider without changing the forms. */
interface AppProps {
  getAccessToken?: AccessTokenProvider;
  submitVehicle?: VehicleSubmitter;
  seatRequests?: SeatRequestSummary[];
  /** The completed trip the passenger can rate the driver of. */
  tripToRate?: CompletedTrip | null;
  onSignIn?: () => void;
}

export default function App({
  getAccessToken = noSession,
  submitVehicle,
  seatRequests = [],
  tripToRate = null,
  onSignIn,
}: AppProps) {
  const [page, setPage] = useState<Page>('register');
  const vehicleSubmitter = useMemo(
    () => submitVehicle ?? createVehicleSubmitter(getAccessToken),
    [submitVehicle, getAccessToken],
  );
  const driver = tripToRate ? { id: tripToRate.driverId, name: tripToRate.driverName } : null;
  const show = (target: Page) => ({ flex: 1, display: page === target ? 'flex' : 'none' } as const);

  return (
    <SafeAreaView style={{ flex: 1 }}>
      <ScrollView horizontal style={{ flexGrow: 0 }}
        contentContainerStyle={{ flexDirection: 'row', padding: 12, gap: 24 }}>
        {tabs.map((tab) => (
          <Pressable key={tab.page} accessibilityRole="tab" accessibilityState={{ selected: page === tab.page }}
            onPress={() => setPage(tab.page)}><Text>{tab.label}</Text></Pressable>
        ))}
      </ScrollView>
      <View style={show('register')}>
        <RegistrationScreen />
      </View>
      <View style={show('ride')}>
        <CreateRideScreen getAccessToken={getAccessToken} />
      </View>
      <View style={show('vehicle')}>
        <VehicleDetailsScreen submitVehicle={vehicleSubmitter} onSignIn={onSignIn} />
      </View>
      <View style={show('seatRequests')}>
        <SeatRequestResponseScreen requests={seatRequests} getAccessToken={getAccessToken} onSignIn={onSignIn} />
      </View>
      <View style={show('rateDriver')}>
        <RateDriverScreen trip={tripToRate} getAccessToken={getAccessToken} onSignIn={onSignIn} />
      </View>
      <View style={show('driverProfile')}>
        {/* Mounted only while open, so the average is loaded fresh on each visit. */}
        {page === 'driverProfile' ? (
          <DriverProfileScreen driver={driver} getAccessToken={getAccessToken} onSignIn={onSignIn} />
        ) : null}
      </View>
      <StatusBar style="auto" />
    </SafeAreaView>
  );
}
