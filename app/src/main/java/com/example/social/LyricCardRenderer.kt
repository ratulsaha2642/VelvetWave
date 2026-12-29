package com.example.social

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.withTranslation
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.model.LyricCardStyle
import com.example.domain.AlbumPaletteExtractor
import com.example.domain.DevicePerformanceManager
import java.io.File
import java.io.FileOutputStream

object LyricCardRenderer {

    private val safeFilenameRegex = Regex("[^a-z0-9]+")

    fun buildCardShareIntent(
        context: Context,
        track: TrackEntity,
        lyricExcerpt: String,
        style: LyricCardStyle,
        accentColorInt: Int,
        note: String = ""
    ): Intent {
        val bitmap = renderCardBitmap(context, track, lyricExcerpt, style, accentColorInt, note)
        val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
        pruneOldSharedFiles(sharedDir)
        val file = File(sharedDir, "velvet_lyric_card_${System.currentTimeMillis()}.png")
        try {
            FileOutputStream(file).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)) {
                    throw IllegalStateException("Could not encode lyric card PNG")
                }
            }
        } catch (err: Throwable) {
            runCatching { file.delete() }
            throw err
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val cleanNote = note.trim()
        val caption = buildString {
            append("\"$lyricExcerpt\" — ${track.title} by ${track.artist}")
            if (cleanNote.isNotEmpty()) append(" • $cleanNote")
            append(" • Shared from VelvetWave (${track.formatSummary})")
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, "Share VelvetWave Lyric Card").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun renderAndShareCard(
        context: Context,
        track: TrackEntity,
        lyricExcerpt: String,
        style: LyricCardStyle,
        accentColorInt: Int,
        note: String = ""
    ) {
        val chooser = buildCardShareIntent(context, track, lyricExcerpt, style, accentColorInt, note)
        context.startActivity(chooser)
    }

    fun buildMixtapeShareIntent(
        context: Context,
        title: String,
        jsonPayload: String
    ): Intent? {
        val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
        pruneOldSharedFiles(sharedDir)
        val safeName = title.lowercase().replace(safeFilenameRegex, "_").trim('_')
            .ifBlank { "mixtape" }
            .take(64)
        val file = File(sharedDir, "$safeName.velvetmix.json")
        val baseCanonical = sharedDir.canonicalPath + File.separator
        if (!file.canonicalPath.startsWith(baseCanonical)) {
            return null
        }
        try {
            file.writeText(jsonPayload, Charsets.UTF_8)
        } catch (err: Throwable) {
            runCatching { file.delete() }
            throw err
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "VelvetWave Mixtape: $title")
            putExtra(Intent.EXTRA_TEXT, "Import this .velvetmix.json mixtape into VelvetWave!")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, "Share Mixtape Bundle").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun shareMixtapeJson(
        context: Context,
        title: String,
        jsonPayload: String
    ) {
        val chooser = buildMixtapeShareIntent(context, title, jsonPayload) ?: return
        context.startActivity(chooser)
    }

    private fun pruneOldSharedFiles(sharedDir: File, keepMax: Int = 5) {
        runCatching {
            val files = sharedDir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
            if (files.size > keepMax) {
                files.drop(keepMax).forEach { runCatching { it.delete() } }
            }
        }
    }

    private fun renderCardBitmap(
        context: Context,
        track: TrackEntity,
        lyricExcerpt: String,
        style: LyricCardStyle,
        accentColorInt: Int,
        note: String = ""
    ): Bitmap {
        val profile = DevicePerformanceManager.detect(context)
        val logicalWidth = 1080
        val logicalHeight = 1350
        var outWidth = profile.lyricCardWidthPx.coerceAtLeast(360)
        var outHeight = profile.lyricCardHeightPx.coerceAtLeast(450)
        val bmp = try {
            createBitmap(outWidth, outHeight, profile.lyricCardBitmapConfig)
        } catch (_: OutOfMemoryError) {
            outWidth = 540
            outHeight = 675
            createBitmap(outWidth, outHeight, Bitmap.Config.RGB_565)
        }
        val scale = outWidth / logicalWidth.toFloat()
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        val width = logicalWidth
        val height = logicalHeight

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (style) {
            LyricCardStyle.OBSIDIAN_VINYL -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(0xFF0A0A0D.toInt(), 0xFF16161C.toInt(), 0xFF0A0A0D.toInt()),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            LyricCardStyle.ALBUM_AURA -> {
                val darkAccent = blendWithBlack(accentColorInt, 0.58f)
                bgPaint.shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(darkAccent, 0xFF131318.toInt(), blendWithBlack(accentColorInt, 0.72f)),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            LyricCardStyle.EDITORIAL_MONO -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(0xFF17171D.toInt(), 0xFF0E0E12.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Subtle outer card border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(38, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(44f, 44f, width - 44f, height - 44f), 40f, 40f, borderPaint)

        // Album artwork
        val artBmp = AlbumPaletteExtractor.loadBitmapForCard(
            context = context,
            artworkKey = track.artworkKey,
            sampleSize = if (profile.isLowEnd) 2 else 1,
            preferRgb565 = profile.preferRgb565,
            maxTargetPx = 240
        )
        val artRect = RectF(100f, 110f, 340f, 350f)
        if (artBmp != null && !artBmp.isRecycled && artBmp.width > 0 && artBmp.height > 0) {
            val scaled = runCatching { artBmp.scale(240, 240) }.getOrNull()
            try {
                if (scaled != null && !scaled.isRecycled) {
                    val artPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                            val m = android.graphics.Matrix()
                            m.setTranslate(artRect.left, artRect.top)
                            setLocalMatrix(m)
                        }
                    }
                    canvas.drawRoundRect(artRect, 28f, 28f, artPaint)
                } else {
                    val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1D1D24.toInt() }
                    canvas.drawRoundRect(artRect, 28f, 28f, placeholderPaint)
                }
            } finally {
                if (scaled != null && scaled !== artBmp && !scaled.isRecycled) scaled.recycle()
                if (!artBmp.isRecycled) artBmp.recycle()
            }
        } else {
            if (artBmp != null && !artBmp.isRecycled) artBmp.recycle()
            val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1D1D24.toInt()
            }
            canvas.drawRoundRect(artRect, 28f, 28f, placeholderPaint)
        }

        val displayFace = runCatching {
            ResourcesCompat.getFont(context, R.font.outfit)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val bodyFace = runCatching {
            ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
        }.getOrNull() ?: Typeface.SANS_SERIF
        val monoFace = runCatching {
            ResourcesCompat.getFont(context, R.font.roboto_mono)
        }.getOrNull() ?: bodyFace

        // Track Title & Artist next to art
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF4F4F7.toInt()
            textSize = 44f
            typeface = Typeface.create(displayFace, Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFA1A1B0.toInt()
            textSize = 32f
            typeface = bodyFace
        }
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE5B869.toInt()
            textSize = 24f
            typeface = monoFace
        }

        canvas.drawText(track.title.take(26), 376f, 188f, titlePaint)
        canvas.drawText(track.artist.take(30), 376f, 242f, artistPaint)
        canvas.drawText(track.formatSummary.take(36), 376f, 304f, badgePaint)

        // Divider
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(35, 255, 255, 255)
            strokeWidth = 2f
        }
        canvas.drawLine(100f, 415f, width - 100f, 415f, dividerPaint)

        // Lyric Quote Text
        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 56f
            typeface = Typeface.create(displayFace, Typeface.BOLD)
        }
        val safeQuote = lyricExcerpt.ifBlank { track.title }
        val lyricLayout = StaticLayout.Builder
            .obtain(safeQuote, 0, safeQuote.length, lyricPaint, width - 200)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(18f, 1.15f)
            .build()

        canvas.withTranslation(100f, 500f) {
            lyricLayout.draw(this)
        }

        val cleanNote = note.trim()
        if (cleanNote.isNotEmpty()) {
            val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFB8B8C6.toInt()
                textSize = 30f
                typeface = bodyFace
            }
            val noteY = (500f + lyricLayout.height + 44f).coerceAtMost(height - 190f)
            val noteLayout = StaticLayout.Builder
                .obtain(cleanNote, 0, cleanNote.length, notePaint, width - 200)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            canvas.withTranslation(100f, noteY) {
                noteLayout.draw(this)
            }
        }

        // Footer watermark
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF4F4F7.toInt()
            textSize = 26f
            typeface = Typeface.create(displayFace, Typeface.BOLD)
        }
        val footMetaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF8A8A9A.toInt()
            textSize = 24f
            typeface = monoFace
        }
        canvas.drawText("VELVETWAVE", 100f, height - 115f, brandPaint)
        canvas.drawText(track.album, 100f, height - 78f, footMetaPaint)

        return bmp
    }

    private fun blendWithBlack(color: Int, blackRatio: Float): Int {
        val inv = 1f - blackRatio
        val r = (Color.red(color) * inv).toInt()
        val g = (Color.green(color) * inv).toInt()
        val b = (Color.blue(color) * inv).toInt()
        return Color.rgb(r, g, b)
    }
}
