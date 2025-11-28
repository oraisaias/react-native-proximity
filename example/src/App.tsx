import { useEffect, useState } from 'react';
import { Button, Text, View } from 'react-native';
import {
  validateSensor,
  isProximityAvailable,
  addProximityListener,
  removeProximityListener,
} from 'react-native-proximity';

export default function App() {
  const [reason, setReason] = useState('');
  const [isOk, setIsOk] = useState(false);
  const [samples, setSamples] = useState(0);
  const [sensorAvailable, setSensorAvailable] = useState(false);

  useEffect(() => {
    isProximityAvailable().then((available) => {
      setSensorAvailable(available);
    });
    const subscription = addProximityListener((data) => {
      console.log('data', data);
    });

    return () => {
      subscription.remove();
    };
  }, []);
  const validate = () => {
    validateSensor(10000).then((result) => {
      setReason(result.reason || '');
      setSamples(result.samples || 0);
      setIsOk(result.ok);
    });
  };
  const remove = () => {
    removeProximityListener();
  };
  return (
    <View
      style={{
        flex: 1,
        justifyContent: 'center',
        alignItems: 'center',
        backgroundColor: 'blue',
      }}
    >
      <Text style={{ fontSize: 24 }}>
        Sensor available: {sensorAvailable ? 'YES' : 'NO'}
      </Text>
      <Text> Is Ok? {isOk ? 'YES' : 'NO'} </Text>
      <Text style={{ fontSize: 24 }}>Samples: {samples}</Text>
      <Text style={{ fontSize: 24 }}>Reason: {reason}</Text>
      <Button title="Remove listener" onPress={remove} />
      <Button title="Validate" onPress={validate} />
    </View>
  );
}
