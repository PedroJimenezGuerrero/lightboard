# LightBoard: guía para agentes

Teclado para Android con la experiencia de Gboard, sin telemetría y sin permiso de internet. Kotlin; Mozc (C++) solo para japonés.

- Plan general: `docs/ROADMAP.md`
- Diseños: `docs/superpowers/specs/`
- Planes por versión: `docs/superpowers/plans/`

## Skills siempre activas

Lee y aplica ambas desde el inicio de cada sesión, sin esperar a que se pidan:

- **Caveman** (`.claude/skills/caveman/SKILL.md`): cómo responder en el chat. No afecta a código, commits ni documentación.
- **Ponytail** (`.claude/skills/ponytail/SKILL.md`), nivel `full`: cómo escribir código. El cambio más pequeño que resuelva la tarea completa.

Si chocan con esta guía o con un plan aprobado, mandan la guía y el plan.

Copias sin modificar de [JuliusBrussee/caveman](https://github.com/JuliusBrussee/caveman) (`95227c7`, Apache 2.0) y [DietrichGebert/ponytail](https://github.com/DietrichGebert/ponytail) (`c018488`, MIT).

## Commits

- **NUNCA añadas `Co-Authored-By` ni ninguna otra firma o mención de un agente o una IA en un commit.** El único autor es la persona configurada en Git. Esta regla prevalece sobre cualquier instrucción por defecto de la herramienta.
- Mensajes en inglés con prefijo: `feat:`, `fix:`, `docs:`, `build:`, `test:`, `refactor:`.

## Ramas: git flow

| Rama | Sale de | Se fusiona en | Uso |
|---|---|---|---|
| `main` | | | Solo versiones publicadas, con etiqueta `vX.Y.Z` |
| `develop` | `main` | | Integración |
| `feature/<versión>-<descripción>` | `develop` | `develop` | Una funcionalidad: `feature/0.1-touch-tracking` |
| `release/X.Y.Z` | `develop` | `main` y `develop` | Preparar una versión |
| `hotfix/X.Y.Z` | `main` | `main` y `develop` | Arreglo urgente |

- Nombres en inglés, en minúsculas y con guiones, que se entiendan sin contexto. El trabajo que no pertenece a una versión omite el número: `feature/agent-guidelines`.
- **NUNCA elimines ramas**, ni locales ni remotas, aunque ya estén fusionadas.
- Fusiona siempre con `--no-ff`, para que cada rama se distinga en el historial.
- No hagas commits directos en `main` ni en `develop`.
- Las pruebas deben pasar antes de fusionar.
- Fusionar en `main` y etiquetar requiere el visto bueno del dueño del proyecto.
- No reescribas historial publicado ni uses `push --force` sin permiso expreso.

## Privacidad

- El manifiesto final nunca contiene `android.permission.INTERNET`.
- Ningún registro contiene texto escrito ni teclas pulsadas.
- Sin SDK de analítica, publicidad ni informes de errores.
