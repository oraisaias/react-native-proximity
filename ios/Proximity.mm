#import "Proximity.h"
#import <React/RCTLog.h>
#import <UIKit/UIKit.h>

@implementation Proximity {
  BOOL _observing;
}

+ (NSString *)moduleName
{
  return @"Proximity";
}

// TurboModule / JSI
- (std::shared_ptr<facebook::react::TurboModule>)getTurboModule:
    (const facebook::react::ObjCTurboModule::InitParams &)params
{
  return std::make_shared<facebook::react::NativeProximitySpecJSI>(params);
}

#pragma mark - Métodos del Spec (JS -> nativo)

- (void)isAvailable:(RCTPromiseResolveBlock)resolve
             reject:(RCTPromiseRejectBlock)reject
{
  resolve(@(YES)); // asumimos sensor en iPhone estándar
}

- (void)start
{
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

- (void)stop
{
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

#pragma mark - EventEmitter (requerido por TurboModule)

- (void)addListener:(NSString *)eventName
{
  // no-op: el control real lo hace start()/stop() desde JS
}

- (void)removeListeners:(double)count
{
  // no-op: el usuario debe llamar stop() explícitamente
}

- (NSArray<NSString *> *)supportedEvents
{
  return @[@"proximityDidChange"];
}

#pragma mark - Notificación de iOS

- (void)handleProximityChange:(NSNotification *)notification
{
  [self sendProximityEvent];
}

#pragma mark - Emitir evento a JS

- (void)sendProximityEvent
{
  UIDevice *device = [UIDevice currentDevice];
  BOOL near = device.proximityState;

  [self sendEventWithName:@"proximityDidChange"
                     body:@{
                       @"near": @(near),
                       @"distance": [NSNull null] // iOS no da distancia
                     }];
}

@end
