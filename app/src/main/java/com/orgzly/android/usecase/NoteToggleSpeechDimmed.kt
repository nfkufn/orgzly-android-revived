package com.orgzly.android.usecase

import com.orgzly.android.data.DataRepository

class NoteToggleSpeechDimmed(private val noteId: Long) : UseCase() {
    override fun run(dataRepository: DataRepository): UseCaseResult {
        val updated = dataRepository.toggleSpeechDimmed(noteId)
        return UseCaseResult(
            modifiesLocalData = updated,
            triggersSync = if (updated) SYNC_DATA_MODIFIED else SYNC_NOT_REQUIRED
        )
    }
}
