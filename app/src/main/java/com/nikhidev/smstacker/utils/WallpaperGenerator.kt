package com.nikhidev.smstacker.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream

object WallpaperGenerator {

    fun generateAndSave(
        context: Context,
        message: String,
        outputFile: File
    ): Result<File> = runCatching {
        val metrics = context.resources.displayMetrics
        val width = metrics.widthPixels.coerceAtLeast(720)
        val height = metrics.heightPixels.coerceAtLeast(1280)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#121212"))

        val horizontalPadding = (width * 0.1f).toInt()
        val textWidth = (width - horizontalPadding * 2).coerceAtLeast(100)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = width * 0.055f
        }

        val layout = StaticLayout.Builder
            .obtain(message, 0, message.length, textPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(12f, 1.15f)
            .build()

        canvas.save()
        val yOffset = ((height - layout.height) / 2f).coerceAtLeast(0f)
        canvas.translate(horizontalPadding.toFloat(), yOffset)
        layout.draw(canvas)
        canvas.restore()

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)
        }
        bitmap.recycle()
        outputFile
    }
}
