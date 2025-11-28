import { useEffect, useState } from 'react';
import { Text, View } from 'react-native';
import {
  isProximityAvailable,
  addProximityListener,
} from 'react-native-proximity';

export default function App() {
  const [near, setNear] = useState(false);

  useEffect(() => {
    isProximityAvailable().then((available) => {
      console.log('Proximity available:', available);
    });

    const sub = addProximityListener((data) => {
      setNear(data.near);
      console.log('Proximity changed:', data);
    });

    return () => {
      sub.remove(); // esto hará que RN llame stopObserving → stop()
    };
  }, []);

  return (
    <View
      style={{
        flex: 1,
        justifyContent: 'center',
        alignItems: 'center',
        backgroundColor: 'blue',
      }}
    >
      <Text style={{ fontSize: 24 }}>Near? {near ? 'YES' : 'NO'}</Text>
    </View>
  );
}
