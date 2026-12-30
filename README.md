# UniPilot

Aplicación móvil Android nativa **100% offline y determinista** (0 llamadas a APIs de IA en runtime) diseñada para rutinas matutinas disciplinadas, concentración en aula sin Kiosk Mode y seguimiento académico gamificado.

## Estado Actual — Sprint 1 (`v0.1.0-sprint1`)

- **Persistencia local (`data/`):** Base de datos Room con 7 entidades (`courses`, `class_sessions`, `assessments`, `attendance_logs`, `focus_sessions`, `blocked_notifications`, `player_profile`), Preferences DataStore con PIN de supervisor hasheado mediante **SHA-256 + salt local** y cargador transaccional `ScheduleImporter` sobre `app/src/main/assets/demo_schedule.json`.
- **Núcleo determinista (`domain/`):** Reglas de XP y rangos competitivos `E`–`S`, evaluador de HP de asistencia con bandas cromáticas (Verde `>50%`, Amarillo `25%-50%`, Rojo `<25%`), máquina de estados de 3 Escudos y casos de uso con pruebas unitarias JVM.
- **Servicios Android (`service/`):**
  - `MorningRoutine`: `AlarmManager.setAlarmClock()`, `FullScreenIntent`, `BootCompletedReceiver` y desactivación obligatoria por PIN de supervisor (`+50 XP` + racha diaria).
  - `FocusSessionService`: `ForegroundService` + `DistractionNotificationListener` (Buzón Post-Clase) + `UnlockMonitorReceiver` (>15s descuenta 1 escudo y `-15 XP`) + 2 Pausas Tácticas de 5 min + Modo Foto de 3 min + `ShieldBreak` mediante `SYSTEM_ALERT_WINDOW` / Activity fallback (siempre con acceso libre a llamadas, cámara y escape sostenido de 10s). **Sin `DevicePolicyManager` ni Lock Task Mode.**
- **Interfaz Jetpack Compose (`ui/`):** Tema oscuro HUD Material 3 con Onboarding, Guía de Permisos y OEM (MIUI/HyperOS y One UI), HUD Matutino, HUD Modo Clase, Cursos HP, Misiones (Side Quests `+80 XP` / Boss Fights `+150 XP` con alertas 48h/24h) y Resumen Semanal.

## Compilación y Pruebas Locales

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

El APK debug compilado se genera en `app/build/outputs/apk/debug/app-debug.apk`.

Consulta la especificación completa en [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
