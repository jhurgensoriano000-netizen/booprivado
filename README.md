# Bolirana Smart — Fase 1

App nativa Android (Kotlin + Jetpack Compose) para Android TV Box, 100 % horizontal, inmersiva y con botón Atrás bloqueado.

## Abrir y compilar
1. Android Studio (Koala o más nuevo) → *Open* → carpeta `BoliranaSmart`.
2. Si pide Gradle, usar 8.7 (ya indicado en `gradle/wrapper`). Sync.
3. *Build > Build APK(s)*  →  `app/build/outputs/apk/debug/app-debug.apk`.
4. JitPack ya está en `settings.gradle.kts` (necesario para `usb-serial-for-android`).

## Probar SIN Arduino (teclado USB o control remoto)
| Tecla | Equivale a |
|---|---|
| Tab / ← / → / ↓ | Botón `N` (mantener 3 s = deshacer) |
| Enter / OK | Botón `E` (mantener 2 s = forzar turno / cambio rápido en config) |
| Letras `A C D F G H I J K L B R U` | Huecos (Shift+R = `r`, ranas pequeñas) |
| `0` | Blanco |
| `M` | Moneda (se usa desde la Fase 3) |

Flujo: Espera → Enter → Configuración (`N` baja, `E` cambia) → "EMPEZAR EL JUEGO" → tirar.
Para desactivar el teclado en producción: `Constants.ENABLE_KEYBOARD_DEBUG = false`.

## Instalación en el TV Box (kiosco)
- Aceptar el permiso USB la primera vez marcando **"Usar de forma predeterminada"**.
- Primera vez que se presiona Inicio, elegir esta app como launcher → **Siempre**.
- Ajustes > Apps > Bolirana Smart > *Mostrar sobre otras apps* = ON (permite el auto-arranque en Android 10+).

## Arduino
`arduino/BoliranaSmart/BoliranaSmart.ino` — requiere la librería **Adafruit NeoPixel**.
**Importante:** 14 huecos + blanco + moneda + 2 botones = 18 entradas, más 1 pin para la cinta = 19.
Un Uno solo tiene 18 pines usables, así que el sketch trae el mapeo para **Mega 2560** o **Nano**.

## Qué incluye la Fase 1
Serial USB con reconexión + antirrebote, medición de pulsaciones largas, motor de juego (Clásica, Moñona,
Blanqueada, Gallo Tapado, deshacer, forzar turno, meta exacta), pantallas Espera / Config / Juego / Cambio de turno /
Ganador, marco neón sincronizado con la cinta, fondo animado, tablero en perspectiva, dígitos LED, gráficos por código.

## Pendiente
Fase 2 multimedia y voces · Fase 3 cobro + menú admin + auditoría + monitor serial · Fase 4 modos extra, torneo, nombres/avatares/webcam.
Las fuentes condensadas (Bebas Neue) se agregan en `res/font` y se asignan en `ui/Theme.kt`; por ahora usa la fuente del sistema.

---
# Fase 2 — Multimedia y voces

## Carpeta `/BoliranaMedia/`
La app la crea sola (con todas las subcarpetas) la primera vez que corre. Si Android no da el permiso
"Acceso a todos los archivos", usa `Android/data/com.bolirana.smart/files/BoliranaMedia/` (la ruta activa se ve en la
pantalla de configuración, abajo a la derecha). Al volver a abrir la app o entrar a la configuración se re-escanea todo.

```
BoliranaMedia/
├─ Fondos/            video .mp4 (mudo, en bucle)  >  GIF/.jpg/.png (Ken Burns)  >  fondo espacial por código
├─ Publicidad/        .png .jpg .gif .mp4  → carrusel en la pantalla de espera
├─ Musica/            .mp3 .ogg  → bucle continuo, baja de volumen cuando hay voz
├─ Efectos/           hueco.wav  moneda.wav  blanco.wav  (SoundPool, instantáneos)
├─ Animaciones/       rana_grande  rana_pequena  botella  ruleta  puntaje_alto  monona
│                     blanqueada  cambio_turno  ganador  premio_cerveza   (.gif .json Lottie .mp4 .png)
└─ Voces/<Paquete>/   un paquete por carpeta; se elige en "TIPO DE VOZ"
```

## Nombres de archivo en `Voces/<Paquete>/`
`rana_grande` `rana_pequena` `botella` `ruleta` `fanfarria` · `30pts` `40pts` `50pts` `100pts` `150pts` `200pts` `250pts`…
(el valor configurado de cada hueco) · `bienvenida` `moneda_insertada` `inserte_moneda` `fallaste` `blanco` `blanqueada`
`game_over` `tiempo_agotado` `alerta_tiempo` `cambio_turno` `monona` `ganador` `premio_cerveza`.
Varios archivos por evento = uno al azar: `fallaste.mp3`, `fallaste_2.mp3`, `fallaste3.mp3`…
Si falta un archivo, canta con TextToSpeech en español (si el TV Box tiene motor TTS) y/o tonos arcade.

## Notas
- Las voces se encolan y suenan completas; si los tiros son muy rápidos se descartan las de puntaje normal atrasadas, no las de Rana/Botella/Moñona/Ganador.
- Los videos de publicidad y de animaciones van sin sonido (`Constants.PUBLICITY_VIDEO_AUDIO` / `ANIMATION_VIDEO_AUDIO`).
- Use videos H.264 a 1080p como máximo; los TV Box económicos se traban con 4K.

---
# Fase 3 — Cobro, administrador, auditoría y monitor

## Menú oculto
Mantener **N + E juntos 5 s** (en cualquier pantalla) → pide el **PIN** (por defecto `1234`, 3 intentos).
En el PIN: `N` cambia el número, `E` lo acepta. En el menú: `N` baja, `E` cambia/entra, `E` 2 s = cambio grande o valor anterior, `N` 3 s = salir.
Con teclado de pruebas: mantener Tab y Enter a la vez 5 s.
La partida en curso se conserva mientras se está en el menú (y el reloj del modo por tiempo se congela).

## Modos de cobro
| Modo | Funcionamiento |
|---|---|
| Libre | Sin cobro; las monedas se ignoran. |
| Créditos | Cada `M` = 1 crédito. Para jugar se necesita el costo por partida; **se descuenta al terminar la partida**. |
| Tiempo | Cada `M` suma minutos a una cuenta regresiva visible. Banner parpadeante + voz `alerta_tiempo` al llegar al tiempo de aviso (por defecto 2:30). Al llegar a 00:00 suena `game_over`, el marcador se congela y una moneda nueva lo reanuda sin perder progreso. |

Créditos, tiempo restante, contabilidad y ajustes se guardan en el almacenamiento y sobreviven a cortes de luz (la partida en curso, no).

## Opciones del menú
Cobro (modo, valor de la moneda, minutos por moneda, aviso, costo por partida, sorteo cada X partidas 1–13) · tabla de puntajes
(Rana Grande, Ranas Pequeñas, Botella, Ruleta, los 10 huecos A–L, descuento por blanqueada, puntaje exacto/devolución, puntaje alto) ·
luces neón (reactivo o color fijo) · habilitar/deshabilitar Moñona, Blanqueada, Gallo Tapado y pantalla de nombres · volúmenes ·
escanear multimedia · texto de la marquesina (editor con N/E) · cambiar PIN · auditoría (monedas, dinero, partidas, premios) ·
reinicio de contabilidad (pide el PIN otra vez) · **Monitor Serial / Test de los 14 huecos**.

## Sorteo de premio
Cada ciclo de X partidas se sortea cuál gana el premio (X=1: todas). El ganador ve "¡PREMIO: UNA CERVEZA!" y suena `premio_cerveza`
(animación opcional en `Animaciones/premio_cerveza/`).

## Monitor serial
Muestra los 14 huecos, blanco, moneda y botones; cada uno se ilumina al recibir su carácter y cuenta cuántas veces. Con `E` prueba
las luces de la cinta (todos los comandos `LED:`). Sirve para verificar el cableado del Mega sin jugar.

---
# Fase 4 — Modalidades, campeonato, nombres/avatares/webcam

Se elige en **MODO DE JUEGO** (configuración). Las opciones que no aplican a una modalidad muestran "NO APLICA". El administrador puede
habilitar/deshabilitar cada modalidad en su menú.

| Modalidad | Cómo funciona aquí |
|---|---|
| **21** | Meta exacta 21 (escala 21 / 210 / 2100). Valores reducidos: huecos = puntos÷50 (mín. 1), Rana Grande 5, Ranas Pequeñas 3, Botella 4, Ruleta 2 (× escala). Pasarse = "¡Estallaste!" y vuelve a 0 (o a 15 si el admin lo activa). |
| **Bolitejo** | Meta 21 o 27. Mano 1 (huecos de ≤50 pts), Mecha 3 (Botella, Ranas Peq., Ruleta y huecos >50), Embocinada 6 (Rana Grande). Rana Grande + Botella en la misma ronda = **Moñona** (6+3 = 9). |
| **Bolibolos** | 10 entradas. Cada entrada = hasta 2 intentos de 3 esferas. Cada hueco tumba pinos (Rana y hueco central = 10, Botella 7, Ruleta 5, el resto puntos÷30). **Moñona** = strike, **media moñona** = spare; puntaje de boliche estándar con bonos y 10.ª entrada extendida. |
| **Ranasos** | Solo suman Rana Grande y Ranas Pequeñas (Botella opcional en el menú admin); cualquier otro hueco es tiro fallido. |
| **Guerra** | 3–9 vidas (5 por defecto). Al terminar la ronda pierde una vida el de menor puntaje (si todos empatan, nadie) y quien blanqueó. Gana el último en pie. |
| **Escalera** | 12 escalones: los 10 huecos de menor a mayor valor, luego Botella y cierra con Rana Grande. El tablero marca el objetivo; solo avanza al embocarlo. Dentro del turno puede subir varios. |
| **Campeonato** | 4, 8 o 16 jugadores. Cuadro de eliminación directa; cada duelo es una partida clásica corta (puntos por duelo configurables). `E` inicia el siguiente duelo. |

## Nombres, avatares y webcam
Activar en el menú admin: **PANTALLA NOMBRES/AVATARES** (y **FOTO CON WEBCAM**). Al empezar, por cada jugador: nombre (editor N/E),
avatar (8 dibujados por código) o foto. `E` 2 s en la elección de avatar = el resto por defecto y empezar.
La webcam usa **CameraX con cámara externa USB**: depende de que el TV Box exponga la cámara como UVC en Android 10+. Si no aparece,
la pantalla dice "SIN CÁMARA DISPONIBLE" y se sigue con avatares. Las fotos quedan en el almacenamiento privado de la app.

---
# Fase 4b — Equipos y marcos por jugador

## Equipos (parejas, tríos, equipos)
En configuración, la fila **TIPO DE JUEGO** cicla: INDIVIDUALES · PAREJAS · TRÍOS · EQUIPOS DE 4 · EQUIPOS DE 6.
**NUMERO DE JUGADORES** avanza de a un equipo completo (hasta 48 personas). Funciona en todas las modalidades.
- Cada equipo compite como una unidad (un puntaje); **los integrantes se turnan** para lanzar y la pantalla muestra quién tira.
- Los equipos se forman con jugadores consecutivos (1-2, 3-4, …). Con la pantalla de nombres activa, el nombre del equipo es "Ana+Luis"; si no, "EQUIPO n".
- Gallo Tapado solo con INDIVIDUALES (ya es una pareja secreta).
- **Campeonato**: 4, 8 o 16 participantes, que pueden ser jugadores o equipos (con parejas: 8, 16 o 32 personas).

## Marcos por jugador
Al hacer **rana**, **moñona** o **blanquear**, la foto/avatar del jugador (en su fila, en el panel activo y en el centro) recibe un marco animado:
verde con ranita (rana), dorado con corona (moñona), rojo con lágrimas (blanqueada).
Para personalizarlos pon PNG con transparencia en `BoliranaMedia/Marcos/`: `rana.png`, `monona.png`, `blanqueada.png`.
