# LightBoard

Teclado libre para Android con la experiencia de Gboard, sin telemetría y sin permiso de internet.

**Estado: 0.2.** Se puede escribir en español e inglés, con gestos, vibración y ajustes. Todavía no hay sugerencias, autocorrección ni emojis. El camino hasta la 1.0 está en [docs/ROADMAP.md](docs/ROADMAP.md).

## Qué hace

- QWERTY español (con ñ) e inglés; la tecla del globo alterna entre ambos.
- Mantener pulsado: acentos, `¿`, `¡`, números y otros signos.
- Mantener pulsado el globo: elegir otro teclado.
- Símbolos y teclados para números, teléfono, correo y direcciones web.
- Deslizar desde borrar hacia la izquierda: borrar palabras enteras. Volver atrás antes de soltar lo cancela.
- Deslizar sobre el espacio: mover el cursor.
- Mayúscula automática, y doble espacio para escribir un punto.
- Vibración, sonido y ampliación de la tecla pulsada (nunca en contraseñas).
- Tema claro, oscuro o el del sistema, con los colores del fondo de pantalla en Android 12 o posterior.
- Altura ajustable, fila de números y teclas con o sin bordes.
- Preparado para TalkBack: cada tecla tiene nombre y los acentos son acciones.

## Privacidad comprobable

La app no declara `android.permission.INTERNET`, así que Android le impide conectarse. Para comprobarlo en un APK (`aapt2` viene en `build-tools` del SDK):

```sh
aapt2 dump permissions app-debug.apk
```

La compilación falla si el permiso aparece, aunque lo añada una dependencia (`./gradlew checkReleaseNoInternet`). La copia de seguridad de Android también está desactivada.

## Compilar

Requiere JDK 17 y el SDK de Android con la plataforma 37.0.

```sh
./gradlew check assembleDebug       # pruebas, lint y APK

# pruebas en un teléfono desbloqueado
./gradlew assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w dev.lightboard.ime.test/androidx.test.runner.AndroidJUnitRunner
```

No uses `connectedDebugAndroidTest` en tu teléfono habitual: desinstala LightBoard al terminar.

El APK queda en `app/build/outputs/apk/debug/`. Las pruebas en teléfono cambian de teclado unos segundos y luego restauran el tuyo.

## Licencia

[Apache 2.0](LICENSE). Material de terceros en [THIRD_PARTY.md](THIRD_PARTY.md).
