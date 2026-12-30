# UniPilot: Especificación Técnica y Arquitectura

Documento maestro de arquitectura de software, modelo de datos y protocolos operativos de **UniPilot**.

## 1. Identidad del Proyecto

* **Nombre de la Aplicación:** UniPilot
* **Repositorio GitHub:** [github.com/arocutipaluis/UniPilot](https://github.com/arocutipaluis/UniPilot)
* **Carpeta de Seguimiento en Google Drive:** `DEV/UniPilot`
* **Propósito:** Aplicación móvil Android nativa open-source orientada a la autogestión, ejecución de rutinas matutinas disciplinadas, concentración en aula y seguimiento integral del rendimiento académico (asistencias, entregables y evaluaciones) bajo mecánicas gamificadas.
* **Principio Clave:** Cero tokens de IA en entorno de producción (0 AI Tokens). Funcionamiento 100% offline y autónomo basado exclusivamente en lógica determinista, máquinas de estado y persistencia reactiva local. Su propósito funcional es estructurar la autonomía progresiva del estudiante evitando enfoques punitivos carcelarios.

## 2. Stack Tecnológico y Arquitectura Limpia

### Pila Tecnológica

* **Lenguaje:** Kotlin (100% Kotlin DSL para Gradle Scripts).
* **Framework de Interfaz de Usuario:** Jetpack Compose, Material Design 3 con un tema visual adaptativo estilo HUD gamer (paleta oscura, acentos de alto contraste y retroalimentación visual reactiva).
* **Persistencia Local:** Room Database sobre SQLite con migraciones estrictas y Preferences DataStore (almacenamiento de configuraciones globales y PIN hasheado con SHA-256 + salt local).
* **Concurrencia y Reactividad:** Kotlin Coroutines, StateFlow y SharedFlow.
* **Serialización:** Kotlinx Serialization para la deserialización y carga del archivo maestro `demo_schedule.json`.
* **Navegación:** Navigation Compose acoplado a un sistema desacoplado de rutas mediante Sealed Classes.

### Estructura de Capas de la Solución

```mermaid
flowchart TD
    UI["ui/ (Jetpack Compose HUD, Navigation, ViewModels)"] --> DOMAIN["domain/ (XP/Rank Rules, HP Evaluator, 3-Shield State Machine, UseCases)"]
    UI --> DATA["data/ (Room DB, DAOs, DataStore SHA-256, ScheduleImporter)"]
    SERVICE["service/ (AlarmManager, BootReceiver, FocusSessionService, NotificationListener, UnlockMonitor)"] --> DOMAIN
    SERVICE --> DATA
```

* `data/`: Modelado e implementación de persistencia local. Entidades Room, Data Access Objects (DAOs), instancia `AppDatabase`, repositorio `ScheduleImporter` para deserialización de JSON y gestores de `DataStore`.
* `domain/`: Núcleo de lógica determinista independiente de Android. Casos de uso (`UseCases`), algoritmo de distribución de experiencia (XP), cálculo de rangos competitivos (E a S), evaluador de puntos de impacto (HP) de asistencia y la máquina de estados del Escudo de Concentración.
* `service/`: Coordinación con el sistema operativo mediante componentes de background. Implementación de `MorningAlarmReceiver`, `BootCompletedReceiver`, `FocusSessionService` (Foreground Service), `DistractionNotificationListener` (`NotificationListenerService`) y `UnlockMonitorReceiver`.
* `ui/`: Vistas reactivas modulares en Jetpack Compose compuestas por: `Onboarding`, `MorningRoutineHUD`, `FocusRaidScreen`, `CoursesHpTab`, `MissionsTab`, `WeeklySummaryTab` y `PermissionsGuide`.

### Restricciones de Calidad y Seguridad del Sistema

* **Prohibición de Kiosk Mode:** Queda explícitamente prohibido el uso de APIs administrativas como `DevicePolicyManager` o fijación de pantalla forzada (`Lock Task Mode`). La arquitectura descarta cualquier mecanismo que comprometa la propiedad del hardware del dispositivo.
* **Mecanismo de Escudo Roto (Shield Break):** La contención tras el agotamiento de escudos opera mediante un `ForegroundService` que despliega una pantalla flotante utilizando el permiso `SYSTEM_ALERT_WINDOW` o relanzamiento controlado de la Activity de bloqueo. Se garantiza en todo momento el acceso transparente e incondicional a la aplicación nativa del teléfono (llamadas de emergencia), activación de cámara para el Modo Foto y el gatillo de escape "Abandonar Raid", el cual requiere presionar sostenidamente por 10 segundos continuos (conllevando la pérdida de la racha diaria y penalización severa de XP).
* **Integridad del Código:** Prohibida la existencia de bloques o funciones vacías marcadas con comentarios `TODO` o excepciones `NotImplementedError` en componentes críticos como DAOs de Room, llamadas de `AlarmManager` o métodos interceptores de `NotificationListenerService`.
* **Regla de Compilación:** Todo ciclo de trabajo debe validar compilación limpia local ejecutando `./gradlew assembleDebug` previo a cualquier commit o registro de avance operativo.

## 3. Esquema de Base de Datos (Room / SQLite)

| Entidad | Campos Clave | Tipos de Datos y Restricciones | Propósito Funcional |
| :--- | :--- | :--- | :--- |
| `courses` | `id`, `code`, `name`, `credits`, `modality`, `totalSessions`, `maxAbsencesAllowed`, `currentAbsences` | `id` (PK, TEXT), `credits` (INT), `totalSessions` (INT), `maxAbsencesAllowed` (INT), `currentAbsences` (INT) | Almacén maestro de asignaturas inscritas y umbrales límite de inasistencia permitida. |
| `class_sessions` | `id`, `courseId`, `dayOfWeek`, `startTime`, `endTime` | `id` (PK, AUTO), `courseId` (FK), `dayOfWeek` (INT 1-7), `startTime` (TEXT "HH:mm"), `endTime` (TEXT "HH:mm") | Cronograma semanal recurrente de bloques lectivos por asignatura. |
| `assessments` | `id`, `courseId`, `title`, `type`, `weightPct`, `dueDateEpoch`, `status`, `evidenceNote`, `score` | `id` (PK), `type` (DELIVERABLE / EXAM), `weightPct` (INT 0-100), `status` (PENDING / IN_PROGRESS / SUBMITTED), `score` (REAL) | Registro de entregables (Side Quests) y exámenes parciales/finales (Boss Fights). |
| `attendance_logs` | `id`, `courseId`, `sessionDateEpoch`, `status`, `verifiedByFocusSession` | `id` (PK, AUTO), `sessionDateEpoch` (INTEGER), `status` (PRESENT / ABSENT / EXCUSED), `verifiedByFocusSession` (BOOLEAN) | Trazabilidad histórica de asistencias vinculadas a la ejecución exitosa de un Raid. |
| `focus_sessions` | `id`, `courseId`, `startedAt`, `endsAt`, `initialShields`, `remainingShields`, `tacticalPausesUsed`, `shieldBreakTriggered`, `xpEarned` | `id` (PK, AUTO), `startedAt` (LONG), `endsAt` (LONG), `remainingShields` (INT), `tacticalPausesUsed` (INT), `xpEarned` (INT) | Telemetría interna de cada sesión de concentración ejecutada durante clases. |
| `blocked_notifications` | `id`, `focusSessionId`, `packageName`, `appName`, `title`, `text`, `receivedAt` | `id` (PK, AUTO), `focusSessionId` (FK), `packageName` (TEXT), `receivedAt` (LONG) | Registro de notificaciones de apps distractoras suprimidas para su entrega post-sesión. |
| `player_profile` | `id`, `totalXp`, `currentRank`, `dailyStreak`, `supervisorPinHash`, `wakeUpLeadMinutes` | `id` (PK, INT=1), `totalXp` (INT), `currentRank` (ENUM E..S), `supervisorPinHash` (TEXT), `wakeUpLeadMinutes` (INT=75) | Perfil del usuario, estado de gamificación y configuración de supervisión física. |

## 4. Módulos Funcionales y Reglas de Negocio

### Módulo 1: Onboarding e Importador JSON
* **Configuración del Supervisor:** Creación y verificación de un PIN de supervisor de 4 dígitos guardado exclusivamente en `Preferences DataStore` utilizando hashing criptográfico SHA-256 con salt local.
* **Filtro de Distracciones:** Configuración de lista negra de aplicaciones instaladas. Viene precargada por defecto con: Discord, YouTube, Instagram, TikTok y Twitch.
* **Procesamiento de Horarios:** Mapeo inicial e inserción transaccional desde el archivo empaquetado `assets/demo_schedule.json` hacia la base de datos local Room.

### Módulo 2: Alarma Matutina Anti-Flojera (MorningRoutine)
* **Programación Exacta:** Encolamiento mediante `AlarmManager.setAlarmClock()` con `FullScreenIntent`, asegurando persistencia entre reinicios del sistema mediante un receptor `BootCompletedReceiver`.
* **Tiempo de Anticipación:** La alarma se dispara automáticamente `wakeUpLeadMinutes` antes de la primera sesión lectiva del día (por defecto configurado en 75 minutos).
* **Secuencia de Rutina HUD:** Despliegue en pantalla completa con temporizadores en cascada: `DESPIERTA` -> `BÁÑATE` -> `ALÍSTATE` -> `VE A LA SALA`.
* **Mecanismo de Desactivación:** Para cancelar el audio y el ciclo de vibración es obligatorio ingresar en el dispositivo el PIN del supervisor físico en la sala de estar. La validación exitosa incrementa la racha diaria en el perfil y otorga un bono inmediato de `+50 XP`.

### Módulo 3: Modo Clase con Escudo Sano y Shield Break
* **Supresión de Distracciones:** Durante la ventana temporal de la clase, el componente `DistractionNotificationListener` intercepta y cancela inmediatamente los avisos emitidos por las aplicaciones de la lista negra, persistiendo los datos de los mensajes en la tabla `blocked_notifications`.
* **Gestión de Escudos:** La sesión inicia con un balance de 3 escudos protectores.
* **Detección de Interrupciones:** El receptor `UnlockMonitorReceiver` evalúa eventos del sistema (`ACTION_USER_PRESENT` y `ACTION_SCREEN_OFF`). Si el dispositivo se mantiene desbloqueado por más de 15 segundos sin una pausa autorizada activa, se descuenta 1 escudo y se restan `15 XP`, ejecutando una alerta visual con retroalimentación háptica.
* **Pausas Tácticas:** Se autoriza un máximo de 2 pausas por sesión con duración de 5 minutos cada una, congelando el motor de penalizaciones.
* **Modo Foto (Evidencia):** Ventana de suspensión de detección de 3 minutos para permitir al estudiante abrir la cámara del dispositivo y capturar apuntes o pizarras académicas.
* **Shield Break:** Al agotarse los escudos (0 escudos restantes), se despliega una interfaz de bloqueo persistente hasta alcanzar la hora de finalización del bloque lectivo (`00:00`), permitiendo únicamente llamadas telefónicas, cámara o la activación del botón "Abandonar Raid" tras mantenerlo pulsado durante 10 segundos ininterrumpidos.
* **Consolidación del Raid:** Al concluir el bloque horario (`00:00`), el sistema libera las notificaciones almacenadas en el Buzón Post-Clase, acredita `+100 XP` si la sesión finalizó con 1 o más escudos intactos y genera automáticamente el registro de asistencia `PRESENT` en la base de datos.

### Módulo 4: Radar Académico y Vista Familia
* **Tab Cursos (Gestión de HP):** Representación visual del estado de regularidad de la materia:
  $$\text{HP} = \frac{\text{maxAbsencesAllowed} - \text{currentAbsences}}{\text{maxAbsencesAllowed}}$$
  La barra de estado cambia dinámicamente: Verde (> 50%), Amarillo (25% - 50%) y Rojo (< 25%).
* **Tab Misiones:** Listado cronológico de tareas (`Side Quests`, otorgan `+80 XP`) y evaluaciones mayores (`Boss Fights`, otorgan `+150 XP`), ordenadas por urgencia temporal, ponderación académica relativa y notificaciones automáticas programadas 48 y 24 horas antes de la entrega.
* **Tab Resumen Semanal:** Panel consolidado que presenta el Rango del estudiante (E, D, C, B, A y S según experiencia acumulada), total de XP, racha de días activos, porcentaje de asistencia acumulada y resumen de entregables concluidos.
* **Guía de Permisos Integrada:** Asistente interactivo de onboarding para la habilitación de: alarmas exactas (`SCHEDULE_EXACT_ALARM`), escucha de notificaciones (`NotificationListenerService`), superposición sobre la pantalla (`SYSTEM_ALERT_WINDOW`) e instrucciones de configuración para eludir el ahorro de batería agresivo e inicio automático en capas OEM (MIUI/HyperOS de Xiaomi y One UI de Samsung).

## 5. Plantilla JSON Inicial (Opción 1 - Verano 2027)

Ubicada en `app/src/main/assets/demo_schedule.json`. Contiene las 4 asignaturas del periodo `2027-Verano` (`mat-1`, `alg-1`, `ivu-1`, `crt-1`) con `wakeUpLeadMinutes = 75`.

## 6. Roadmap por Sprints

* **Sprint 1:** MVP Standalone Compilable (`app-debug.apk`).
* **Sprint 2:** Validación en Hardware Real (MIUI/HyperOS, One UI) y carga de evaluaciones curriculares reales.
* **Sprint 3:** Documentación comunitaria bilingüe, Modo Demo y publicación `v1.0.0`.
