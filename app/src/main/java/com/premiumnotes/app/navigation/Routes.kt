package com.premiumnotes.app.navigation

/** Navigation destinations. Templates with {args} are used in NavHost; build helpers fill them. */
object Route {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val ARCHIVE = "archive"
    const val TRASH = "trash"
    const val REMINDERS = "reminders"
    const val CALENDAR = "calendar"
    const val CATEGORIES = "categories"
    const val SETTINGS = "settings"

    const val EDITOR_TEMPLATE = "editor?noteId={noteId}"
    const val CATEGORY_TEMPLATE = "category/{categoryId}"
    const val NOTE_TEMPLATE = "note/{noteId}"

    fun editor(noteId: Long? = null): String = if (noteId == null) "editor?noteId=-1" else "editor?noteId=$noteId"
    fun category(categoryId: Long): String = "category/$categoryId"
    fun note(noteId: Long): String = "note/$noteId"
}
