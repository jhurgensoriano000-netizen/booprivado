/*
 * Bolirana Smart - Firmware Arduino  (9600 baudios, líneas terminadas en '\n')
 *
 * Arduino -> Android:  R r B U A C D F G H I J K L (14 huecos) | M moneda | 0 blanco | N / E botones
 * Android -> Arduino:  LED:NORMAL | LED:ACIERTO | LED:MONONA | LED:BLANQUEADA |
 *                      LED:COLOR_AZUL/VERDE/ROJO/MORADO | LED:APAGADO
 *
 * Botones N/E: mientras estén presionados se reenvía el carácter cada 150 ms.
 * Android mide la duración de esa ráfaga (3 s = deshacer, 2 s = forzar turno, N+E 5 s = admin).
 *
 * Librería requerida: Adafruit NeoPixel (Administrar bibliotecas).
 *
 * !! UNA PLACA UNO NO ALCANZA: se necesitan 18 entradas + 1 salida LED = 19 pines y la Uno
 *    tiene 18 utilizables (D2-D13 + A0-A5; D0/D1 son del USB). Elija UNA placa abajo.
 */
#include <Adafruit_NeoPixel.h>

// ====== ELIJA LA PLACA (descomente una) ======
#define BOARD_MEGA   // Arduino Mega 2560 (recomendado: sobran pines, mismo cable USB)
//#define BOARD_NANO // Arduino Nano (A6/A7 son solo analógicos: requieren resistencia pull-up externa de 10k a 5V)

#define NUM_LEDS   120     // cantidad de píxeles de la cinta WS2812B
#define BRIGHTNESS 150     // 0-255. Alimente la cinta con fuente 5V propia y una GND común con el Arduino.

#if defined(BOARD_MEGA)
  const uint8_t HOLE_PINS[14] = {22,23,24,25,26,27,28,29,30,31,32,33,34,35};
  const uint8_t PIN_N = 36, PIN_E = 37, PIN_COIN = 38, PIN_BLANK = 39;
  const bool COIN_ANALOG = false, BLANK_ANALOG = false;
  #define LED_PIN 6
#elif defined(BOARD_NANO)
  const uint8_t HOLE_PINS[14] = {2,3,4,5,7,8,9,10,11,12,A0,A1,A2,A3};
  const uint8_t PIN_N = A4, PIN_E = A5, PIN_COIN = A6, PIN_BLANK = A7;
  const bool COIN_ANALOG = true, BLANK_ANALOG = true;
  #define LED_PIN 6
#else
  #error "Defina BOARD_MEGA o BOARD_NANO"
#endif

// Orden = huecos 1..14
const char HOLE_CHARS[14] = {'R','r','B','U','A','C','D','F','G','H','I','J','K','L'};

const unsigned long DEBOUNCE_MS = 30;
const unsigned long REPEAT_MS   = 150;

struct Input {
  uint8_t pin; char code; bool analog; bool repeat;
  bool pressed; unsigned long lastEdge; unsigned long lastSent;
};
Input inputs[18];
uint8_t inputCount = 0;

Adafruit_NeoPixel strip(NUM_LEDS, LED_PIN, NEO_GRB + NEO_KHZ800);

enum Mode { M_NORMAL, M_ACIERTO, M_MONONA, M_BLANQ, M_FIXED, M_OFF };
Mode mode = M_NORMAL;
uint32_t fixedColor = 0;
unsigned long modeStart = 0;
String line;

void addInput(uint8_t pin, char code, bool analog, bool repeat) {
  Input &in = inputs[inputCount++];
  in.pin = pin; in.code = code; in.analog = analog; in.repeat = repeat;
  in.pressed = false; in.lastEdge = 0; in.lastSent = 0;
  if (!analog) pinMode(pin, INPUT_PULLUP);
}

void sendChar(char c) { Serial.write(c); Serial.write('\n'); }

uint32_t wheel(uint8_t pos) {
  pos = 255 - pos;
  if (pos < 85)  return strip.Color(255 - pos * 3, 0, pos * 3);
  if (pos < 170) { pos -= 85; return strip.Color(0, pos * 3, 255 - pos * 3); }
  pos -= 170;    return strip.Color(pos * 3, 255 - pos * 3, 0);
}

void setMode(Mode m, uint32_t color = 0) {
  mode = m; fixedColor = color; modeStart = millis();
}

void handleCommand(String c) {
  c.trim();
  if (!c.startsWith("LED:")) return;
  String m = c.substring(4);
  if      (m == "NORMAL")       setMode(M_NORMAL);
  else if (m == "ACIERTO")      setMode(M_ACIERTO);
  else if (m == "MONONA")       setMode(M_MONONA);
  else if (m == "BLANQUEADA")   setMode(M_BLANQ);
  else if (m == "COLOR_AZUL")   setMode(M_FIXED, strip.Color(0, 60, 255));
  else if (m == "COLOR_VERDE")  setMode(M_FIXED, strip.Color(0, 255, 60));
  else if (m == "COLOR_ROJO")   setMode(M_FIXED, strip.Color(255, 0, 0));
  else if (m == "COLOR_MORADO") setMode(M_FIXED, strip.Color(170, 0, 255));
  else if (m == "APAGADO")      setMode(M_OFF);
}

void updateLeds() {
  static unsigned long last = 0;
  unsigned long now = millis();
  if (now - last < 20) return;
  last = now;

  // Auto-retorno a NORMAL
  if (mode == M_ACIERTO && now - modeStart > 1600) setMode(M_NORMAL);
  if (mode == M_BLANQ   && now - modeStart > 6000) setMode(M_NORMAL);   // seguridad

  for (int i = 0; i < NUM_LEDS; i++) {
    uint32_t col = 0;
    switch (mode) {
      case M_NORMAL:  col = wheel((uint8_t)((i * 256 / NUM_LEDS) + now / 12)); break;
      case M_ACIERTO: col = (((i + now / 40) % 8) < 4) ? strip.Color(0, 255, 60) : strip.Color(255, 190, 0); break;
      case M_MONONA:  col = wheel((uint8_t)((i * 256 / NUM_LEDS) + now / 3)); break;
      case M_BLANQ:   col = ((now / 150) % 2 == 0) ? strip.Color(255, 0, 0) : 0; break;
      case M_FIXED:   col = fixedColor; break;
      case M_OFF:     col = 0; break;
    }
    strip.setPixelColor(i, col);
  }
  strip.show();
}

void setup() {
  Serial.begin(9600);
  for (int i = 0; i < 14; i++) addInput(HOLE_PINS[i], HOLE_CHARS[i], false, false);
  addInput(PIN_COIN,  'M', COIN_ANALOG,  false);   // salida del optoacoplador PC817 (activa en LOW)
  addInput(PIN_BLANK, '0', BLANK_ANALOG, false);
  addInput(PIN_N,     'N', false,        true);
  addInput(PIN_E,     'E', false,        true);
  strip.begin();
  strip.setBrightness(BRIGHTNESS);
  strip.show();
  Serial.println("READY");   // Android ignora líneas de más de 1 carácter
}

void loop() {
  unsigned long now = millis();
  for (uint8_t k = 0; k < inputCount; k++) {
    Input &in = inputs[k];
    bool raw = in.analog ? (analogRead(in.pin) < 300) : (digitalRead(in.pin) == LOW);
    if (raw != in.pressed) {
      if (now - in.lastEdge >= DEBOUNCE_MS) {
        in.lastEdge = now;
        in.pressed = raw;
        if (raw) { sendChar(in.code); in.lastSent = now; }
      }
    } else if (raw && in.repeat && now - in.lastSent >= REPEAT_MS) {
      sendChar(in.code); in.lastSent = now;
    }
  }

  while (Serial.available()) {
    char c = Serial.read();
    if (c == '\n') { handleCommand(line); line = ""; }
    else if (c != '\r' && line.length() < 32) line += c;
  }
  updateLeds();
}
