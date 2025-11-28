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

export type { ProximityData };
