# LightBoard: plan de desarrollo

Fecha: 2026-12-28. Estado: aprobado el 2026-12-28.

## Meta

Un teclado para Android con la interfaz, la facilidad de uso y las funciones de Gboard, en español, inglés y japonés, sin telemetría y sin permiso de internet.

**Fuera del proyecto**
- Excluido por decisión: dictado, traducción, escaneo de texto y escritura a mano.
- Necesita internet: búsqueda de GIF y stickers, búsqueda web, sincronización en la nube.
- Pertenece a Google: Emoji Kitchen (sus dibujos), logotipo, iconos y temas propios.
- Funciones de redacción con IA.

## Cómo se trabaja

- Cada versión es un APK instalable que se puede usar a diario y añade algo visible.
- Antes de cada versión se escribe su plan detallado en `docs/superpowers/plans/`. No se detallan todas ahora porque cada una depende de lo aprendido en la anterior.
- Una versión se cierra cuando cumple su criterio de «hecho», pasan todas las pruebas y se ha usado unos días en un teléfono real. Los fallos encontrados se corrigen antes de seguir.
- Cada versión cerrada lleva etiqueta (`v0.1.0`) y notas de cambios.

**Se cumple en todas las versiones**
- El manifiesto final no contiene `INTERNET`; lo comprueba una prueba automática.
- Nada de lo escrito aparece en registros ni en copias de seguridad en la nube.
- Los campos de contraseña no generan aprendizaje, sugerencias aprendidas ni historial.
- La respuesta a la tecla se mantiene por debajo de 16 ms (percentil 95).
- Cada dato o biblioteca de terceros queda anotado con su licencia.

## Resumen

Tamaño relativo: S < M < L < XL.

| Versión | Qué aporta | Tamaño |
|---|---|---|
| **Fase 1: español e inglés** | | |
| 0.1 | Se puede escribir | L |
| 0.2 | Se siente como Gboard | M |
| 0.3 | Sugerencias y autocorrección | XL |
| 0.4 | Predicción y aprendizaje | L |
| 0.5 | Emojis, portapapeles y barra de herramientas | L |
| 0.6 | Dos idiomas a la vez y corrector | M |
| **Fase 2: japonés** | | |
| 0.7 | Japonés con romaji | XL |
| 0.8 | Japonés con flick de 12 teclas | M |
| **Fase 3: deslizado** | | |
| 0.9 | Deslizar en inglés y español | XL |
| **Fase 4: paridad y publicación** | | |
| 0.10 | Modos de teclado y edición | L |
| 0.11 | Personalización | M |
| 1.0 | Calidad y publicación | M |

---

## Fase 1: español e inglés

Diseño: [fase 1](superpowers/specs/2026-12-28-fase-1-teclado-es-en-design.md). Las versiones 0.1 a 0.5 lo cubren entero.

### 0.1: Se puede escribir

Estado: implementada y probada por el dueño, pendiente de publicar.

- Proyecto Android con los módulos `app` y `keyboard`, y compilación y pruebas automáticas.
- Prueba de que no hay permiso de internet; copia de seguridad desactivada.
- Teclas dibujadas en Canvas, con varios dedos a la vez para no perder pulsaciones al escribir rápido.
- QWERTY español e inglés definidos como datos; páginas de símbolos.
- Mayúsculas y bloqueo, borrado repetido, pulsación larga para acentos y signos, tecla del globo.
- Tecla de acción y teclados de número, teléfono, correo y URL.
- Tema claro y oscuro. Pantalla inicial para activar el teclado.

**Hecho cuando:** se escribe un mensaje en español y otro en inglés en varias apps sin perder pulsaciones.

### 0.2: Se siente como Gboard

Estado: implementada, pendiente de la prueba manual y de publicar.

- Ampliación de la tecla al pulsarla, vibración y sonido.
- Mover el cursor deslizando sobre el espacio; borrar palabras deslizando desde borrar.
- Mayúscula automática y doble espacio para punto.
- Altura ajustable, fila de números, bordes de teclas y colores dinámicos.
- Pantalla de ajustes en español e inglés.
- Uso con TalkBack: las teclas dibujadas en Canvas no son accesibles por sí solas.

**Hecho cuando:** comparado con Gboard en el mismo teléfono, no se echa en falta ningún gesto básico.

### 0.3: Sugerencias y autocorrección
- **Primero:** elegir los diccionarios (véase Riesgos).
- Módulo `engine` (Kotlin puro) y `dictionary-tool`, formato binario compacto y carga sin bloquear la interfaz.
- Búsqueda tolerante a errores según la posición de cada toque y la geometría de las teclas.
- Corrección de acentos en español; barra de tres candidatos; deshacer la corrección al borrar.
- Conjunto fijo de errores de tecleo por idioma para medir la calidad.

**Hecho cuando:** hay línea base de aciertos por idioma y las sugerencias tardan menos de 50 ms (percentil 95).

### 0.4: Predicción y aprendizaje
- Predicción de la palabra siguiente.
- Aprendizaje local, diccionario personal, atajos de texto (`tqm` → `te quiero mucho`).
- Mantener pulsada una sugerencia para no volver a verla; borrar todo lo aprendido.
- Exportar e importar los datos en un archivo local, ya que la copia en la nube está desactivada.

**Hecho cuando:** una palabra nueva se sugiere tras usarla varias veces y desaparece al borrar los datos.

### 0.5: Emojis, portapapeles y barra de herramientas
- Panel de emojis: categorías, recientes, tonos de piel, búsqueda en español e inglés, y emoticonos de texto.
- Historial del portapapeles con texto e imágenes, elementos fijados y caducidad de una hora.
- Barra de herramientas sobre el teclado con accesos reordenables.
- Sugerencias de autocompletado de los gestores de contraseñas (Android 11 o superior).

**Hecho cuando:** se usa LightBoard una semana como único teclado. **Fin del diseño de la fase 1.**

### 0.6: Dos idiomas a la vez y corrector
- Sugerencias en español e inglés simultáneas, sin cambiar de idioma.
- Corrector ortográfico del sistema, para subrayar errores en otras apps.

**Hecho cuando:** un texto que mezcla ambos idiomas no sufre correcciones erróneas entre ellos, medido con un conjunto de pruebas mixto.

---

## Fase 2: japonés

Requiere su propio diseño antes de la 0.7.

### 0.7: Japonés con romaji
- **Primero:** compilar Mozc como librería para Android y medir cuánto pesa con su diccionario.
- Puente JNI detrás de la misma interfaz de motor que usan español e inglés.
- Romaji a kana, conversión a kanji, selección de segmentos y lista ampliable de candidatos.
- Historial de conversión local, con las mismas reglas de privacidad.

**Hecho cuando:** se escribe un párrafo con kanji, kana y katakana en varias apps.

### 0.8: Japonés con flick de 12 teclas
- Teclado de 12 teclas con flick y pulsación repetida, dakuten y kana pequeños.
- Guía visual de direcciones, predicción y búsqueda de emojis en japonés.

**Hecho cuando:** una persona habituada al flick escribe sin tropiezos.

---

## Fase 3: deslizado

Requiere su propio diseño antes de la 0.9.

### 0.9: Deslizar en inglés y español
- **Primero:** una prueba desechable que compare dos caminos: FUTO Swipe y un algoritmo propio que compare el trazo con las palabras del diccionario.
- Trazo visible, vista previa de la palabra, candidatos alternativos y espacio automático.
- Convivencia con los demás gestos (espacio, borrar, pulsación larga).
- Palabras aprendidas y dos idiomas a la vez también al deslizar.

**Hecho cuando:** en un conjunto de trazos propio, la palabra correcta está entre las tres primeras con la frecuencia que fije el diseño, en ambos idiomas.

---

## Fase 4: paridad y publicación

### 0.10: Modos de teclado y edición
- Modo a una mano, teclado flotante y redimensionable.
- Teclado dividido y adaptación a tabletas, plegables y horizontal.
- Panel de edición: flechas, seleccionar, copiar, cortar y pegar.

**Hecho cuando:** los modos se conservan al girar, plegar o cambiar de app.

### 0.11: Personalización
- Temas de color propios y foto de fondo.
- Ajustes finos: duración de la pulsación larga, símbolos en las teclas, tamaño de letra.

**Hecho cuando:** los textos son legibles con cualquier tema elegido.

### 1.0: Calidad y publicación
- Repaso función por función frente a Gboard; lo que falte se corrige o se documenta.
- Revisión de rendimiento, memoria, batería, accesibilidad y seguridad.
- Disponible antes del primer desbloqueo tras reiniciar (Direct Boot).
- Compilación firmada y reproducible, política de privacidad y ficha de la app.
- Canal de publicación (GitHub, F-Droid o Play) y verificación de desarrolladores de Google, según su estado entonces.

**Hecho cuando:** dos semanas de uso por varias personas sin fallos graves.

---

## Riesgos

| Riesgo | Versión | Qué se hará |
|---|---|---|
| **Diccionarios.** Los de [AOSP](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/refs/heads/main/dictionaries/) son Apache 2.0, pero su aviso menciona contenido de terceros «usado con permiso». Los [experimentales de Helium314](https://codeberg.org/Helium314/aosp-dictionaries) citan fuentes CC BY 4.0. | 0.3 | Leer las licencias completas y comprobar que el español trae datos de palabra siguiente |
| **wordfreq descartado.** Su autor [no autoriza su uso](https://github.com/rspeer/wordfreq) en proyectos desarrollados con IA generativa. | 0.3 | No usarlo |
| **Calidad de la autocorrección.** Es lo que más separa a un teclado nuevo de Gboard. | 0.3 a 0.6 | Medir en cada cambio; es la versión con más margen de tiempo |
| **Tamaño de Mozc.** Puede superar el límite de 30 MB, fijado para la fase 1. | 0.7 | Medir primero; si pesa mucho, japonés como paquete aparte |
| **FUTO Swipe.** Licencia propia y decodificador solo en inglés. | 0.9 | Prueba previa; alternativa propia o la librería de HeliBoard si ya existe |
| **Repositorio en SHA-256.** Algunas herramientas de Git aún pueden no admitirlo. | 0.1 | Comprobar GitHub Actions y Android Studio en la primera tarea |

## Entorno

- Android Gradle Plugin 9.5, Gradle 9.6 y JDK 17; compilar contra API 37, mínimo API 26.
- El `.gitignore` actual excluye todos los `.jar`; hay que exceptuar `gradle-wrapper.jar`.
- Hace falta un teléfono con depuración USB o una imagen de emulador. Para medir la respuesta de las teclas, un teléfono real.
