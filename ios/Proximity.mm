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

#pragma mark - Spec

- (void)isAvailable:(RCTPromiseResolveBlock)resolve
             reject:(RCTPromiseRejectBlock)reject {
  resolve(@(YES));
}

#pragma mark - EventEmitter lifecycle

- (void)startObserving {
  if (_observing) return;

  _observing = YES;
  dispatch_async(dispatch_get_main_queue(), ^{
    UIDevice *device = [UIDevice currentDevice];

    // Primero registrar el observer
    [[NSNotificationCenter defaultCenter] addObserver:self
      selector:@selector(handleProximityChange:)
      name:UIDeviceProximityStateDidChangeNotification
      object:device];

    // Luego habilitar el monitoreo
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

#pragma mark - EventEmitter required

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

#pragma mark - Notification

- (void)handleProximityChange:(NSNotification *)notification {
  // Solo enviar eventos si hay listeners activos
  if (_listenerCount > 0) {
    UIDevice *device = [UIDevice currentDevice];
    [self sendEventWithName:@"proximityDidChange"
                       body:@{
                         @"near": @(device.proximityState),
                         @"distance": [NSNull null]
                       }];
  }
}

@end
