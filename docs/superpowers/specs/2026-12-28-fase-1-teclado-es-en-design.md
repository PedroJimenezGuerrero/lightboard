# LightBoard, fase 1: teclado en español e inglés

Fecha: 2026-12-28. Estado: aprobado el 2026-12-28.
Lo marcado con **(propuesta)** fue una decisión de quien redactó el diseño, aceptada al aprobarlo.

## Intención

Un teclado para Android que se use como Gboard (interfaz y funciones), sin telemetría y completamente local.

## El proyecto completo

| Fase | Contenido |
|---|---|
| **1 (este documento)** | Teclado en español e inglés |
| 2 | Japonés con Mozc (flick de 12 teclas y romaji) |
| 3 | Escritura deslizando en español e inglés |

Fuera del proyecto: dictado, traducción, escaneo de texto, escritura a mano y todo lo que necesite internet (GIF, stickers, búsqueda).

## Objetivos de la fase 1

Poder usar LightBoard como único teclado en el día a día, en español e inglés.

### Escritura
- Distribuciones QWERTY español (con ñ) e inglés.
- Pulsación larga para acentos, `ü`, `¿`, `¡` y símbolos.
- Páginas de números y símbolos; fila de números opcional.
- Mayúsculas, bloqueo de mayúsculas y mayúscula automática.
- Doble espacio para punto.
- Borrado repetido al mantener pulsado; deslizar desde borrar para eliminar palabras.
- Deslizar sobre el espacio para mover el cursor.
- Cambio de idioma con la tecla del globo.
- Tecla de acción según el campo (enviar, buscar, siguiente).
- Teclado adecuado para campos de número, teléfono, correo y URL.

### Sugerencias y corrección
- Barra con tres candidatos.
- Corrección de errores de pulsación y de acentos (`cancion` → `canción`).
- Autocorrección desactivable, que se deshace al borrar justo después.
- Predicción de la palabra siguiente.
- Aprendizaje local de palabras, con diccionario personal editable y opción de borrar todo lo aprendido.

### Emojis y portapapeles
- Panel de emojis por categorías, recientes, tonos de piel y búsqueda en español e inglés.
- Historial del portapapeles con elementos fijables; lo no fijado caduca en una hora.

### Apariencia y ajustes
- Aspecto de Material 3 cercano al de Gboard: tema claro, oscuro y colores dinámicos.
- Altura del teclado, vibración y sonido configurables.
- Pantalla inicial que guía para activar y seleccionar el teclado.
- Ajustes en español e inglés.

## Fuera de la fase 1 (propuesta)
- Escritura en dos idiomas a la vez: se usa el diccionario del idioma activo.
- Modo a una mano, teclado flotante, tabletas y plegables.
- Diseñador de temas y sincronización.

## Cosas que harían fracasar el proyecto
- Que algún dato escrito pueda salir del teléfono.
- Que el teclado se sienta lento o pierda pulsaciones.
- Que use el logotipo, los iconos propios o los recursos gráficos de Google.

## Privacidad
- El manifiesto no declara `INTERNET`. Una prueba automática revisa el manifiesto final, incluido lo que añadan las dependencias, y falla si aparece.
- Sin SDK de analítica, publicidad ni informes de errores.
- Copia de seguridad de Android y transferencia entre dispositivos desactivadas para los datos del teclado, para que las palabras aprendidas no acaben en la nube.
- En campos de contraseña, o cuando la app pide no aprender (`IME_FLAG_NO_PERSONALIZED_LEARNING`): sin sugerencias aprendidas, sin aprendizaje y sin guardar en el historial propio.
- El contenido marcado como sensible no entra en el historial del portapapeles.
- Los registros de depuración nunca contienen texto escrito.

## Restricciones
- Código propio en Kotlin, escrito desde cero.
- Sin Flutter ni React Native.
- Android 8.0 (API 26) como mínimo **(propuesta)**; compilar contra la última API estable.
- Todo diccionario, corpus o biblioteca debe tener una licencia que permita redistribuirlo, y quedar anotada en el repositorio.
- Licencia del proyecto: Apache 2.0, ya incluida en el repositorio.
- Nombre visible: LightBoard. Identificador de la app: `dev.lightboard.ime` **(propuesta)**; no puede cambiar después de publicar.

## Enfoques considerados

| Enfoque | Ventaja | Coste | Decisión |
|---|---|---|---|
| Fork de HeliBoard | Teclado funcional desde el primer día | GPL-3.0 y código heredado | Descartado |
| Fork de FlorisBoard | Kotlin y Compose | Sugerencias incompletas según las fuentes consultadas | Descartado |
| **Desde cero en Kotlin** | Control del diseño y la licencia | Hay que construir la autocorrección | **Elegido** |

Se descartó escribir el motor en Rust: el servicio de teclado seguiría en Kotlin y habría que mantener un puente. Se reconsiderará solo si las mediciones muestran que Kotlin no basta.

## Arquitectura

| Módulo | Qué hace | Depende de |
|---|---|---|
| `app` | `InputMethodService`, ajustes (Jetpack Compose), emojis, portapapeles | `keyboard`, `engine` |
| `keyboard` | Dibuja las teclas en Canvas y convierte toques en eventos | Android |
| `engine` | Sugerencias, corrección y aprendizaje; Kotlin puro | Nada de Android |
| `dictionary-tool` | Genera los diccionarios binarios a partir de las fuentes, al compilar | `engine` |

- Las distribuciones son archivos de datos, no código, para añadir idiomas sin tocar la vista.
- El recorrido de una pulsación: `keyboard` emite la tecla y las coordenadas del toque → `app` actualiza el texto en composición → `engine` devuelve candidatos → `app` los muestra y aplica la corrección al separar la palabra.
- El motor trabaja fuera del hilo de interfaz. Un resultado atrasado se descarta.
- La interfaz del motor admite texto en composición y lista de candidatos de longitud variable, para que Mozc encaje en la fase 2.
- El motor recibe las coordenadas de cada toque y la geometría de las teclas, lo que servirá también para el deslizado.

## Errores
- Si un diccionario falta o está dañado, se puede seguir escribiendo sin sugerencias.
- Si el motor falla, la pulsación se escribe igualmente.
- Si los datos aprendidos están dañados, se descartan y se avisa en los ajustes.
- Se tolera que la app de destino responda mal o que el cursor cambie sin aviso: se abandona la composición sin duplicar ni borrar texto.

## Pruebas y criterios de éxito
- `engine`: pruebas unitarias en JVM, con un conjunto fijo de errores de tecleo en cada idioma. La primera versión fija la línea base y los cambios posteriores no pueden empeorarla.
- Pruebas instrumentadas de escritura, borrado, composición y campos de contraseña.
- Prueba del permiso de internet en el manifiesto final.
- En un teléfono de gama media **(propuesta de umbrales)**: respuesta visual a la tecla en menos de 16 ms y sugerencias en menos de 50 ms, ambos en el percentil 95; APK de menos de 30 MB.
- Criterio final: una semana usándolo como único teclado sin tener que volver al anterior.

## Lo que decide quien implemente
- Formato binario del diccionario y algoritmo de búsqueda y puntuación.
- Fuentes de frecuencias y n-gramas, comprobando antes su licencia. Es el primer riesgo que conviene resolver.
- Detalles de interfaz no descritos: seguir el comportamiento habitual de Gboard.
