package local.kinetra.app

/** The centre control only navigates. Starting belongs exclusively to the labelled setup button. */
internal enum class RecordButtonAction { OPEN_SETUP, OPEN_CURRENT, IGNORE }
internal fun recordButtonAction(onSetup: Boolean, hasCurrent: Boolean): RecordButtonAction = when {
    hasCurrent -> RecordButtonAction.OPEN_CURRENT
    onSetup -> RecordButtonAction.IGNORE
    else -> RecordButtonAction.OPEN_SETUP
}
