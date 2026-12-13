package com.example.myapplication.events.properties

/**
 * The kinds of file an event can have: the EPF (the event proposal form) and other attachments.
 */
enum class FileKind { EPF, ATTACHMENT }

/**
 * A poster of an event, ready to be saved.
 *
 * @property image The picture as base64 text, or a link if it was uploaded before.
 * @property alternativeText Text that describes the poster for people who can not see it.
 */
data class PosterUpload(val image: String, val alternativeText: String = "")


/**
 * A file of an event, ready to be saved.
 *
 * @property kind Whether the file is the EPF or an attachment.
 * @property name File name shown to the user.
 * @property mimeType Type of the file, for example application/pdf.
 * @property data The contents of the file as base64 text.
 */
data class FileUpload(
    val kind: FileKind,
    val name: String,
    val mimeType: String,
    val data: String
)

/**
 * The result of reading a file: the file, or the reason it can not be used.
 *
 * @property file The file, or null if it can not be used.
 * @property error The message to show, or null if the file can be used.
 */
data class FileResult(val file: FileUpload?, val error: String?)

/**
 * The result of reading a poster: the poster, or the reason it can not be used.
 *
 * @property poster The poster, or null if it can not be used.
 * @property error The message to show, or null if the poster can be used.
 */
data class PosterResult(val poster: PosterUpload?, val error: String?)
