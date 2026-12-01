package com.pessoal.meuhomegym.media

import android.content.Context
import android.net.Uri
import com.pessoal.meuhomegym.data.ExerciseEntity
import com.pessoal.meuhomegym.ui.ExerciseImages
import java.io.File

object ExerciseMedia {

    fun mediaDir(context: Context): File {
        val dir = File(context.filesDir, "exercise_media")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun imageModel(context: Context, exercise: ExerciseEntity): Any? {
        val localName = exercise.localImageName ?: exercise.name
        ExerciseImages.drawableFor(localName)?.let { return it }
        val file = exercise.imageFile?.let { File(mediaDir(context), it) }
        if (file != null && file.exists() && file.length() > 0) return file
        return exercise.imageUrl
    }

    fun localVideo(context: Context, exercise: ExerciseEntity): File? {
        val file = exercise.videoFile?.let { File(mediaDir(context), it) } ?: return null
        return file.takeIf { it.exists() && it.length() > 0 }
    }

    fun videoUri(context: Context, exercise: ExerciseEntity): Uri? {
        localVideo(context, exercise)?.let { return Uri.fromFile(it) }
        return exercise.videoUrl?.let { Uri.parse(it) }
    }

    fun hasLocalVideo(context: Context, exercise: ExerciseEntity): Boolean =
        localVideo(context, exercise) != null
}
