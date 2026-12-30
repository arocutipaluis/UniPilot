package com.unipilot.app.domain.model

enum class PlayerRank(
    val minXp: Int,
    val title: String
) {
    E(minXp = 0, title = "Recluta"),
    D(minXp = 300, title = "Cadete"),
    C(minXp = 800, title = "Operador"),
    B(minXp = 1600, title = "Estratega"),
    A(minXp = 2800, title = "Comandante"),
    S(minXp = 4500, title = "Leyenda Académica");

    fun nextRank(): PlayerRank? {
        val all = entries
        val idx = all.indexOf(this)
        return if (idx in 0 until all.lastIndex) all[idx + 1] else null
    }
}

enum class AssessmentType(val label: String, val xpReward: Int) {
    DELIVERABLE(label = "Side Quest", xpReward = 80),
    EXAM(label = "Boss Fight", xpReward = 150)
}

enum class AssessmentStatus(val label: String) {
    PENDING("Pendiente"),
    IN_PROGRESS("En progreso"),
    SUBMITTED("Entregado")
}

enum class AttendanceStatus(val label: String) {
    PRESENT("Presente"),
    ABSENT("Falta"),
    EXCUSED("Justificada")
}

enum class CourseModality(val label: String) {
    LIVE("En vivo"),
    ASYNC_24_7("Asíncrono 24/7")
}

enum class HpStatus {
    HEALTHY,
    WARNING,
    CRITICAL,
    UNLIMITED
}

data class CourseHpReport(
    val courseId: String,
    val hpFraction: Float,
    val hpPercent: Int,
    val remainingAbsences: Int,
    val status: HpStatus
)

enum class MorningRoutineStep(
    val order: Int,
    val title: String,
    val subtitle: String,
    val durationMinutes: Int
) {
    DESPIERTA(
        order = 0,
        title = "DESPIERTA",
        subtitle = "Ponte de pie de inmediato y enciende la luz",
        durationMinutes = 5
    ),
    BANATE(
        order = 1,
        title = "BÁÑATE",
        subtitle = "Ducha rápida para activar energía al 100%",
        durationMinutes = 15
    ),
    ALISTATE(
        order = 2,
        title = "ALÍSTATE",
        subtitle = "Ropa lista, cuadernos y cargador en orden",
        durationMinutes = 15
    ),
    VE_A_LA_SALA(
        order = 3,
        title = "VE A LA SALA",
        subtitle = "Preséntate ante tu supervisor para ingresar el PIN",
        durationMinutes = 10
    );

    fun next(): MorningRoutineStep? {
        val all = entries
        return if (order < all.lastIndex) all[order + 1] else null
    }
}
