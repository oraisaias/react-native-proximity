import type { TurboModule } from 'react-native';
import { TurboModuleRegistry } from 'react-native';

export type ProximityData = {
  near: boolean;
  distance?: number | null; // en cm si Android lo soporta
};

export interface Spec extends TurboModule {
  // Saber si el dispositivo tiene sensor de proximidad
  isAvailable(): Promise<boolean>;

  start(): void;
  stop(): void;

  // Estos dos son el patrón recomendado para eventos en TurboModules
  addListener(eventName: 'proximityDidChange'): void;
  removeListeners(count: number): void;
}

export default TurboModuleRegistry.getEnforcing<Spec>('Proximity');
