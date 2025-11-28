#import "Proximity.h"
#import <UIKit/UIKit.h>

@implementation Proximity {
  BOOL _observing;
}

+ (NSString *)moduleName {
  return @"Proximity";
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
  dispatch_async(dispatch_get_main_queue(), ^{
    UIDevice *device = [UIDevice currentDevice];
    device.proximityMonitoringEnabled = YES;

    if (!self->_observing) {
      self->_observing = YES;
      [[NSNotificationCenter defaultCenter] addObserver:self
        selector:@selector(handleProximityChange:)
        name:UIDeviceProximityStateDidChangeNotification
        object:device];
    }
  });
}

- (void)stopObserving {
  dispatch_async(dispatch_get_main_queue(), ^{
    UIDevice *device = [UIDevice currentDevice];
    device.proximityMonitoringEnabled = NO;

    if (self->_observing) {
      self->_observing = NO;
      [[NSNotificationCenter defaultCenter] removeObserver:self
        name:UIDeviceProximityStateDidChangeNotification
        object:device];
    }
  });
}

#pragma mark - EventEmitter required

- (void)addListener:(NSString *)eventName {
  [self startObserving];
}

- (void)removeListeners:(double)count {
  if (count == 0) {
    [self stopObserving];
  }
}

- (NSArray<NSString *> *)supportedEvents {
  return @[@"proximityDidChange"];
}

#pragma mark - Notification

- (void)handleProximityChange:(NSNotification *)notification {
  UIDevice *device = [UIDevice currentDevice];
  [self sendEventWithName:@"proximityDidChange"
                     body:@{
                       @"near": @(device.proximityState),
                       @"distance": [NSNull null]
                     }];
}

@end
