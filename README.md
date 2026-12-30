# UniPilot

Aplicación móvil Android nativa **100% offline y determinista** (0 llamadas a APIs de IA en runtime) diseñada para rutinas matutinas disciplinadas, concentración en aula sin Kiosk Mode y seguimiento académico gamificado.

## Stack Técnico

- **Kotlin** + **Gradle Kotlin DSL**
- **Jetpack Compose** + **Material 3** (Tema oscuro HUD)
- **Room Database** + **Preferences DataStore** (PIN supervisor hasheado con SHA-256 + salt local)
- **Kotlin Coroutines / Flow** + **Kotlinx Serialization**
- **Navigation Compose** con rutas desacopladas (`Sealed Classes`)

## Compilación Local

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Consulta la especificación completa en [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
