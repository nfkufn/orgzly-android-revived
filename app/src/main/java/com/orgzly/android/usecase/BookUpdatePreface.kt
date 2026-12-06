package com.orgzly.android.usecase

import com.orgzly.android.data.DataRepository

/**
 * Both from editing preface and saving the changes and from toggling checkboxes etc.
 */
class BookUpdatePreface(
    val bookId: Long,
    val preface: String,
    private val isAfterword: Boolean = false
) : UseCase() {
    override fun run(dataRepository: DataRepository): UseCaseResult {
        if (isAfterword) dataRepository.setBookAfterword(bookId, preface)
        else dataRepository.setBookPreface(bookId, preface)

        return UseCaseResult(
                modifiesLocalData = true,
                triggersSync = SYNC_DATA_MODIFIED
        )
    }
}