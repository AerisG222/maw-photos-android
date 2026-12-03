package us.mikeandwan.photos.ui.components.metadata

import kotlinx.serialization.json.JsonElement

class ExifState(
    val exifDisplay: JsonElement? = null,
    val fetchExif: () -> Unit = {},
)
