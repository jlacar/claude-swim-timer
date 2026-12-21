// Swim Timer remote: two buttons that act as a Bluetooth (BLE) keyboard.
//   Button 1 -> F1  (Start / Stop / Resume)
//   Button 2 -> F2  (Swim / Rest)
//
// Wiring: each button between its GPIO and GND (internal pull-ups are used).
//
// Library: a BLE keyboard library with the BleKeyboard API that supports the
// ESP32-S3 (it only has BLE, no Classic Bluetooth). For example the NimBLE-based
// fork of ESP32-BLE-Keyboard, installed with NimBLE-Arduino. Check the library's
// README for S3 support.
//
// Pair once: Android Settings > Bluetooth > "Swim Timer". Not tested on hardware.

#include <BleKeyboard.h>

const uint8_t PIN_START_STOP = 4;   // change to the GPIOs you wired
const uint8_t PIN_SWIM_REST  = 5;
const unsigned long DEBOUNCE_MS = 40;

BleKeyboard bleKeyboard("Swim Timer", "DIY", 100);

struct Button {
  uint8_t pin;
  uint8_t key;
  bool lastReading;      // last raw reading
  bool stable;           // debounced state (HIGH = released)
  unsigned long changedAt;
};

Button buttons[] = {
  {PIN_START_STOP, KEY_F1, HIGH, HIGH, 0},
  {PIN_SWIM_REST,  KEY_F2, HIGH, HIGH, 0},
};

void setup() {
  for (auto &b : buttons) pinMode(b.pin, INPUT_PULLUP);
  bleKeyboard.begin();
}

void loop() {
  unsigned long now = millis();
  for (auto &b : buttons) {
    bool reading = digitalRead(b.pin);
    if (reading != b.lastReading) {
      b.lastReading = reading;
      b.changedAt = now;
    }
    if (now - b.changedAt > DEBOUNCE_MS && reading != b.stable) {
      b.stable = reading;
      // Send one F-key tap on press (LOW); nothing on release.
      if (b.stable == LOW && bleKeyboard.isConnected()) {
        bleKeyboard.write(b.key);
      }
    }
  }
  delay(2);
}
