package id.multipoll.field

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal object FieldLanguage {
    var english by mutableStateOf(false)
}

internal fun bilingual(id: String, en: String): String = if (FieldLanguage.english) en else id
