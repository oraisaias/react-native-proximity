#import "Proximity.h"
#import <UIKit/UIKit.h>
@implementation Proximity {
  BOOL _observing;
  NSInteger _listenerCount;
}
+ (NSString *)moduleName {
  return @"Proximity";
}
+ (BOOL)requiresMainQueueSetup {
  return YES;
}
- (std::shared_ptr<facebook::react::TurboModule>)getTurboModule:
    (const facebook::react::ObjCTurboModule::InitParams &)params {
  return std::make_shared<facebook::react::NativeProximitySpecJSI>(params);
}
#pragma mark - Spec Methods

- (void)isAvailable:(RCTPromiseResolveBlock)resolve
             reject:(RCTPromiseRejectBlock)reject {
  resolve(@(YES));
}
- (void)validateSensor:(double)timeoutMs
               resolve:(RCTPromiseResolveBlock)resolve
                reject:(RCTPromiseRejectBlock)reject
{
  if (![NSThread isMainThread]) {
    dispatch_async(dispatch_get_main_queue(), ^{
      [self validateSensor:timeoutMs resolve:resolve reject:reject];
    });
    return;
  }
  UIDevice *device = [UIDevice currentDevice];
  BOOL previousState = device.proximityMonitoringEnabled;

  device.proximityMonitoringEnabled = YES;

  BOOL sensorAvailable = device.proximityMonitoringEnabled;
  device.proximityMonitoringEnabled = previousState;
  if (sensorAvailable) {
    resolve(@{
      @"ok": @YES,
      @"reason": @"SENSOR_AVAILABLE",
      @"samples": @1
    });
  } else {
    resolve(@{
      @"ok": @NO,
      @"reason": @"SENSOR_NOT_AVAILABLE",
      @"samples": @0
    });
  }
}
#pragma mark - Event Emitter Lifecycle
- (void)startObserving {
  if (_observing) return;
  _observing = YES;
  dispatch_async(dispatch_get_main_queue(), ^{
    UIDevice *device = [UIDevice currentDevice];
    [[NSNotificationCenter defaultCenter] addObserver:self
                                             selector:@selector(handleProximityChange:)
                                                 name:UIDeviceProximityStateDidChangeNotification
                                               object:device];
    device.proximityMonitoringEnabled = YES;
  });
}
- (void)stopObserving {
  if (!_observing) return;
  _observing = NO;
  dispatch_async(dispatch_get_main_queue(), ^{
    UIDevice *device = [UIDevice currentDevice];
    device.proximityMonitoringEnabled = NO;
    [[NSNotificationCenter defaultCenter] removeObserver:self
                                                    name:UIDeviceProximityStateDidChangeNotification
                                                  object:device];
  });
}
#pragma mark - RCTEventEmitter
- (void)addListener:(NSString *)eventName {
  [super addListener:eventName];
  _listenerCount++;
  if (_listenerCount == 1) {
    [self startObserving];
  }
}
- (void)removeListeners:(double)count {
  [super removeListeners:count];
  _listenerCount -= (NSInteger)count;

  if (_listenerCount <= 0) {
    _listenerCount = 0;
    [self stopObserving];
  }
}
- (NSArray<NSString *> *)supportedEvents {
  return @[@"proximityDidChange"];
}
#pragma mark - Proximity Sensor Handler
- (void)handleProximityChange:(NSNotification *)notification {
  UIDevice *device = [UIDevice currentDevice];
  if (_observing && _listenerCount > 0) {
    [self sendEventWithName:@"proximityDidChange"
                       body:@{
                         @"near": @(device.proximityState),
                         @"distance": [NSNull null]
                       }];
  }
}
#pragma mark - Cleanup
- (void)dealloc {
  if (_observing) {
    if ([NSThread isMainThread]) {
      UIDevice *device = [UIDevice currentDevice];
      device.proximityMonitoringEnabled = NO;
      [[NSNotificationCenter defaultCenter] removeObserver:self
                                                      name:UIDeviceProximityStateDidChangeNotification
                                                    object:device];
    } else {
      dispatch_sync(dispatch_get_main_queue(), ^{
        UIDevice *device = [UIDevice currentDevice];
        device.proximityMonitoringEnabled = NO;
        [[NSNotificationCenter defaultCenter] removeObserver:self
                                                        name:UIDeviceProximityStateDidChangeNotification
                                                      object:device];
      });
    }
  }
}

@end
