package com.quillshelf.reader.ui.reader

/**
 * Bridges hardware volume key presses from MainActivity to the active ReaderScreen
 * when the per-book "volumeButtonsFlip" setting is enabled.
 */
object VolumeKeyPageTurnDispatcher {
    var onVolumePageTurn: ((delta: Int) -> Boolean)? = null
}
