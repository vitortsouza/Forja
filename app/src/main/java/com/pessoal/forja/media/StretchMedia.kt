package com.pessoal.forja.media

import android.net.Uri
import com.pessoal.forja.data.StretchEntity

object StretchMedia {

    fun imageModel(stretch: StretchEntity): String? {
        val path = stretch.imageAsset?.takeIf { it.isNotBlank() } ?: return null
        return "file:///android_asset/$path"
    }

    fun videoUri(stretch: StretchEntity): Uri? {
        val path = stretch.videoAsset?.takeIf { it.isNotBlank() } ?: return null
        return Uri.parse("asset:///$path")
    }
}
