import { NativeEventEmitter } from 'react-native';
import ProximityNative from './NativeProximity';
import type { ProximityData } from './NativeProximity';

const emitter = new NativeEventEmitter(ProximityNative);

export function isProximityAvailable() {
  return ProximityNative.isAvailable();
}

export function addProximityListener(listener: (data: ProximityData) => void) {
  return emitter.addListener('proximityDidChange', (event) => {
    listener(event as ProximityData);
  });
}

export function validateSensor(timeoutMs: number) {
  if (!isProximityAvailable()) {
    throw new Error('Proximity sensor not available');
  }
  return ProximityNative.validateSensor(timeoutMs);
}

export function removeProximityListener() {
  return ProximityNative.removeListeners(1);
}
export type { ProximityData };
