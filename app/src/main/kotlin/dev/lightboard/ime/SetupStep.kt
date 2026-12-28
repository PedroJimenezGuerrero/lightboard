package dev.lightboard.ime

enum class SetupStep { ENABLE, SELECT, DONE }

/** Where the user stands: enable LightBoard, select it, or ready. IDs are full component names. */
fun setupStep(imeId: String, enabledIds: List<String>, selectedId: String?): SetupStep = when {
    imeId !in enabledIds -> SetupStep.ENABLE
    selectedId != imeId -> SetupStep.SELECT
    else -> SetupStep.DONE
}
