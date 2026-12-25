package com.example.domain.creative

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import com.example.domain.audio.AudioAndMidiExporter
import com.example.domain.audio.ExportArtifact
import com.example.domain.model.CoverDesign
import com.example.domain.model.CoverStyle
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Genuine offline vector SVG Cover Designer + high-resolution PNG exporter (up to 3000x3000 px).
 * Generates real editable SVG XML markup independent of the Internet.
 */
object SvgCoverGenerator {

    data class CoverPalette(
        val name: String,
        val bgStart: String,
        val bgEnd: String,
        val accent: String,
        val secondary: String,
        val text: String,
    )

    val palettes = listOf(
        CoverPalette("Obsidian Cyan", "#0B1020", "#13293D", "#00E5FF", "#FFB300", "#F4F7FC"),
        CoverPalette("Midnight Amber", "#140D09", "#2E1C11", "#FFB300", "#FF5C6C", "#FFF6EB"),
        CoverPalette("Emerald Pulse", "#071712", "#0F3326", "#00E676", "#00E5FF", "#EEFFF6"),
        CoverPalette("Ultraviolet", "#120B24", "#2B1454", "#B388FF", "#00E5FF", "#F5EEFF"),
        CoverPalette("Neon Synthwave", "#160726", "#390B4A", "#FF2E93", "#00F5D4", "#FFF0FB"),
        CoverPalette("Desert Terracotta", "#1D100C", "#4A2318", "#FF7F50", "#FFD166", "#FFF5EE"),
        CoverPalette("Deep Forest Gold", "#081410", "#1B3B2B", "#D4AF37", "#52B788", "#F4FAF5"),
        CoverPalette("Minimal Paper", "#F2F5FA", "#DCE4F0", "#006D7E", "#8C5A00", "#111622"),
    )

    fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    fun generateSvg(design: CoverDesign): String {
        val rng = Random(design.seed)
        val size = 1000
        val margin = (size * (design.marginPercent.coerceIn(4, 18) / 100.0)).toInt()
        val safeTitle = escapeXml(design.title.ifBlank { "UNTITLED" })
        val safeSubtitle = escapeXml(design.subtitle)
        val safeArtist = escapeXml(design.artist.ifBlank { "MELODY LAB ARTIST" })
        val safeAlbum = escapeXml(design.album)

        val artLayer = StringBuilder()
        when (design.style) {
            CoverStyle.HARMONIC_WAVES -> {
                for (w in 0 until 7) {
                    val yBase = 360.0 + w * 48.0
                    val amp = 44.0 + rng.nextInt(46)
                    val freq = 0.008 + w * 0.0014
                    val phase = rng.nextDouble() * PI * 2.0
                    val d = StringBuilder("M 0 $yBase")
                    var x = 0
                    while (x <= size) {
                        val y = yBase + sin(x * freq + phase) * amp
                        d.append(" L $x ${"%.1f".format(y)}")
                        x += 25
                    }
                    val color = if (w % 2 == 0) design.accentHex else design.secondaryHex
                    val opacity = 0.25 + (w * 0.08)
                    artLayer.appendLine("""  <path d="$d" fill="none" stroke="$color" stroke-width="${3 + w}" stroke-opacity="${"%.2f".format(opacity)}" stroke-linecap="round" />""")
                }
            }
            CoverStyle.GEOMETRIC_PRISM -> {
                for (i in 0 until 8) {
                    val cx = 220 + rng.nextInt(560)
                    val cy = 220 + rng.nextInt(440)
                    val r = 90 + rng.nextInt(180)
                    val col = if (i % 2 == 0) design.accentHex else design.secondaryHex
                    artLayer.appendLine("""  <polygon points="$cx,${cy - r} ${cx + r},${cy + r / 2} ${cx - r},${cy + r / 2}" fill="$col" fill-opacity="0.16" stroke="$col" stroke-width="2" />""")
                }
            }
            CoverStyle.ORBITAL_VINYL -> {
                for (ring in 1..14) {
                    val r = 80 + ring * 26
                    val col = if (ring % 4 == 0) design.secondaryHex else design.accentHex
                    artLayer.appendLine("""  <circle cx="500" cy="480" r="$r" fill="none" stroke="$col" stroke-width="${if (ring % 3 == 0) 3 else 1}" stroke-opacity="${"%.2f".format(0.18 + ring * 0.04)}" />""")
                }
                artLayer.appendLine("""  <circle cx="500" cy="480" r="64" fill="${design.accentHex}" fill-opacity="0.85" />""")
                artLayer.appendLine("""  <circle cx="500" cy="480" r="14" fill="${design.bgStartHex}" />""")
            }
            CoverStyle.MINIMAL_GRID -> {
                val step = 100
                for (i in 1 until 10) {
                    val pos = i * step
                    artLayer.appendLine("""  <line x1="$pos" y1="0" x2="$pos" y2="$size" stroke="${design.accentHex}" stroke-opacity="0.16" stroke-width="1" />""")
                    artLayer.appendLine("""  <line x1="0" y1="$pos" x2="$size" y2="$pos" stroke="${design.accentHex}" stroke-opacity="0.16" stroke-width="1" />""")
                }
                for (b in 0 until 12) {
                    val x = 140 + b * 60
                    val h = 120 + rng.nextInt(380)
                    val col = if (b % 3 == 0) design.secondaryHex else design.accentHex
                    artLayer.appendLine("""  <rect x="$x" y="${620 - h}" width="32" height="$h" rx="6" fill="$col" fill-opacity="0.72" />""")
                }
            }
            CoverStyle.AURORA_RINGS -> {
                for (c in 0 until 6) {
                    val r = 120 + c * 68
                    val cx = 360 + rng.nextInt(280)
                    val cy = 320 + rng.nextInt(280)
                    val col = if (c % 2 == 0) design.accentHex else design.secondaryHex
                    artLayer.appendLine("""  <circle cx="$cx" cy="$cy" r="$r" fill="$col" fill-opacity="0.12" />""")
                }
            }
        }

        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $size $size" width="$size" height="$size">""")
            appendLine("""  <defs>""")
            appendLine("""    <linearGradient id="bg" x1="0%" y1="0%" x2="100%" y2="100%">""")
            appendLine("""      <stop offset="0%" stop-color="${design.bgStartHex}" />""")
            appendLine("""      <stop offset="100%" stop-color="${design.bgEndHex}" />""")
            appendLine("""    </linearGradient>""")
            appendLine("""  </defs>""")
            appendLine("""  <rect width="$size" height="$size" fill="url(#bg)" />""")
            append(artLayer)
            appendLine("""  <rect x="$margin" y="$margin" width="${size - margin * 2}" height="${size - margin * 2}" fill="none" stroke="${design.textHex}" stroke-opacity="0.22" stroke-width="2" />""")
            appendLine("""  <text x="${margin + 36}" y="${margin + 68}" fill="${design.accentHex}" font-family="sans-serif" font-size="24" font-weight="700" letter-spacing="6">$safeArtist</text>""")
            if (safeAlbum.isNotBlank()) {
                appendLine("""  <text x="${size - margin - 36}" y="${margin + 68}" text-anchor="end" fill="${design.textHex}" fill-opacity="0.7" font-family="monospace" font-size="20" letter-spacing="3">$safeAlbum</text>""")
            }
            appendLine("""  <text x="${margin + 36}" y="${size - margin - 112}" fill="${design.textHex}" font-family="sans-serif" font-size="68" font-weight="800">$safeTitle</text>""")
            if (safeSubtitle.isNotBlank()) {
                appendLine("""  <text x="${margin + 36}" y="${size - margin - 52}" fill="${design.textHex}" fill-opacity="0.78" font-family="sans-serif" font-size="28">$safeSubtitle</text>""")
            }
            appendLine("""</svg>""")
        }
    }

    fun exportSvgFile(context: Context, design: CoverDesign): ExportArtifact {
        val svg = design.svgMarkup.ifBlank { generateSvg(design) }
        val bytes = svg.toByteArray(Charsets.UTF_8)
        val dir = File(context.filesDir, "covers").apply { mkdirs() }
        val safeName = design.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "cover" }
        val out = File(dir, "${safeName}_${design.seed}.svg")
        out.writeBytes(bytes)
        return ExportArtifact("SVG Vector", out.name, out.absolutePath, out.length(), AudioAndMidiExporter.sha256Hex(bytes))
    }

    /**
     * Exports a real high-resolution square PNG (default 3000x3000 px for release artwork,
     * configurable to lower size for quick preview/low-RAM devices).
     */
    fun exportPngFile(context: Context, design: CoverDesign, sizePx: Int = 3000): ExportArtifact {
        val clamped = sizePx.coerceIn(512, 3000)
        val bmp = Bitmap.createBitmap(clamped, clamped, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val scale = clamped / 1000f
        val rng = Random(design.seed)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, clamped.toFloat(), clamped.toFloat(),
                parseHex(design.bgStartHex, Color.BLACK),
                parseHex(design.bgEndHex, Color.DKGRAY),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, clamped.toFloat(), clamped.toFloat(), bgPaint)

        // Optional user-selected background photo (zero-permission PickVisualMedia URI)
        design.backgroundPhotoUri?.let { uriStr ->
            runCatching {
                val uri = Uri.parse(uriStr)
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                val sampleSize = computeInSampleSize(opts.outWidth, opts.outHeight, clamped)
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)?.let { photo ->
                        val srcRect = centerCropSquareRect(photo.width, photo.height)
                        val dstRect = Rect(0, 0, clamped, clamped)
                        val photoPaint = Paint(Paint.FILTER_BITMAP_FLAG)
                        canvas.drawBitmap(photo, srcRect, dstRect, photoPaint)
                        // Subtle dark scrim so vector lines & typography remain crisp
                        val scrim = Paint().apply { color = Color.argb(128, 8, 12, 22) }
                        canvas.drawRect(0f, 0f, clamped.toFloat(), clamped.toFloat(), scrim)
                        photo.recycle()
                    }
                }
            }
        }

        val accentColor = parseHex(design.accentHex, Color.CYAN)
        val secondColor = parseHex(design.secondaryHex, Color.YELLOW)
        val textColor = parseHex(design.textHex, Color.WHITE)
        val margin = clamped * (design.marginPercent.coerceIn(4, 18) / 100f)

        val artPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (design.style) {
            CoverStyle.HARMONIC_WAVES -> {
                artPaint.style = Paint.Style.STROKE
                artPaint.strokeCap = Paint.Cap.ROUND
                for (w in 0 until 7) {
                    val path = Path()
                    val yBase = (360f + w * 48f) * scale
                    val amp = (44f + rng.nextInt(46)) * scale
                    val freq = 0.008 + w * 0.0014
                    val phase = rng.nextDouble() * PI * 2.0
                    var x = 0
                    while (x <= 1000) {
                        val px = x * scale
                        val py = (yBase + sin(x * freq + phase) * amp).toFloat()
                        if (x == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        x += 20
                    }
                    artPaint.color = if (w % 2 == 0) accentColor else secondColor
                    artPaint.alpha = (65 + w * 22).coerceAtMost(230)
                    artPaint.strokeWidth = (3f + w) * scale
                    canvas.drawPath(path, artPaint)
                }
            }
            CoverStyle.ORBITAL_VINYL -> {
                artPaint.style = Paint.Style.STROKE
                for (ring in 1..14) {
                    artPaint.color = if (ring % 4 == 0) secondColor else accentColor
                    artPaint.alpha = (50 + ring * 12).coerceAtMost(220)
                    artPaint.strokeWidth = (if (ring % 3 == 0) 3f else 1.2f) * scale
                    canvas.drawCircle(500f * scale, 480f * scale, (80f + ring * 26f) * scale, artPaint)
                }
                artPaint.style = Paint.Style.FILL
                artPaint.color = accentColor
                artPaint.alpha = 220
                canvas.drawCircle(500f * scale, 480f * scale, 64f * scale, artPaint)
            }
            CoverStyle.MINIMAL_GRID -> {
                val step = 100f * scale
                artPaint.style = Paint.Style.STROKE
                artPaint.strokeWidth = 1.2f * scale
                artPaint.color = accentColor
                artPaint.alpha = 42
                for (i in 1 until 10) {
                    val pos = i * step
                    canvas.drawLine(pos, 0f, pos, clamped.toFloat(), artPaint)
                    canvas.drawLine(0f, pos, clamped.toFloat(), pos, artPaint)
                }
                artPaint.style = Paint.Style.FILL
                for (b in 0 until 12) {
                    val x = (140f + b * 60f) * scale
                    val h = (120f + rng.nextInt(380)) * scale
                    artPaint.color = if (b % 3 == 0) secondColor else accentColor
                    artPaint.alpha = 185
                    canvas.drawRoundRect(x, 620f * scale - h, x + 32f * scale, 620f * scale, 6f * scale, 6f * scale, artPaint)
                }
            }
            CoverStyle.AURORA_RINGS -> {
                artPaint.style = Paint.Style.FILL
                for (c in 0 until 6) {
                    val r = (120f + c * 68f) * scale
                    val cx = (360f + rng.nextInt(280)) * scale
                    val cy = (320f + rng.nextInt(280)) * scale
                    artPaint.color = if (c % 2 == 0) accentColor else secondColor
                    artPaint.alpha = 36
                    canvas.drawCircle(cx, cy, r, artPaint)
                }
            }
            CoverStyle.GEOMETRIC_PRISM -> {
                artPaint.style = Paint.Style.FILL_AND_STROKE
                artPaint.strokeWidth = 2.2f * scale
                for (i in 0 until 8) {
                    val cx = (220f + rng.nextInt(560)) * scale
                    val cy = (220f + rng.nextInt(440)) * scale
                    val r = (90f + rng.nextInt(180)) * scale
                    val col = if (i % 2 == 0) accentColor else secondColor
                    val poly = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy + r / 2f)
                        lineTo(cx - r, cy + r / 2f)
                        close()
                    }
                    artPaint.style = Paint.Style.FILL
                    artPaint.color = col
                    artPaint.alpha = 42
                    canvas.drawPath(poly, artPaint)
                    artPaint.style = Paint.Style.STROKE
                    artPaint.alpha = 200
                    canvas.drawPath(poly, artPaint)
                }
            }
        }

        // Border frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = textColor
            alpha = 56
            strokeWidth = 2f * scale
        }
        canvas.drawRect(margin, margin, clamped - margin, clamped - margin, framePaint)

        // Typography
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 26f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.2f
        }
        canvas.drawText(design.artist.ifBlank { "MELODY LAB ARTIST" }.uppercase(), margin + 36f * scale, margin + 68f * scale, artistPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 64f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(design.title.ifBlank { "Untitled" }, margin + 36f * scale, clamped - margin - 108f * scale, titlePaint)

        if (design.subtitle.isNotBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                alpha = 195
                textSize = 28f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText(design.subtitle, margin + 36f * scale, clamped - margin - 50f * scale, subPaint)
        }

        val dir = File(context.filesDir, "covers").apply { mkdirs() }
        val safeName = design.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "cover" }
        val out = File(dir, "${safeName}_${clamped}x${clamped}.png")
        FileOutputStream(out).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bmp.recycle()
        val bytes = out.readBytes()
        return ExportArtifact("PNG (${clamped}×${clamped})", out.name, out.absolutePath, out.length(), AudioAndMidiExporter.sha256Hex(bytes))
    }

    private fun parseHex(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(fallback)

    private fun computeInSampleSize(width: Int, height: Int, target: Int): Int {
        var sample = 1
        while (width / sample > target * 2 && height / sample > target * 2) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun centerCropSquareRect(w: Int, h: Int): Rect {
        val side = minOf(w, h)
        val left = (w - side) / 2
        val top = (h - side) / 2
        return Rect(left, top, left + side, top + side)
    }
}
