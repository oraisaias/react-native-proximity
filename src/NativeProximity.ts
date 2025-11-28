import type { TurboModule } from 'react-native';
import { TurboModuleRegistry } from 'react-native';

export type ProximityData = {
  near: boolean;
  distance?: number | null;
};

export interface Spec extends TurboModule {
  isAvailable(): Promise<boolean>;
  validateSensor(
    timeoutMs: number
  ): Promise<{ ok: boolean; reason?: string; samples?: number }>;
  addListener(eventName: 'proximityDidChange'): void;
  removeListeners(count: number): void;
}

export default TurboModuleRegistry.getEnforcing<Spec>('Proximity');
