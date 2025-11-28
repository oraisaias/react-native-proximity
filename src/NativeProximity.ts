import type { TurboModule } from 'react-native';
import { TurboModuleRegistry } from 'react-native';

export type ProximityData = {
  near: boolean;
  distance?: number | null; // en cm si Android lo soporta
};

export interface Spec extends TurboModule {
  isAvailable(): Promise<boolean>;

  addListener(eventName: 'proximityDidChange'): void;
  removeListeners(count: number): void;
}

export default TurboModuleRegistry.getEnforcing<Spec>('Proximity');
