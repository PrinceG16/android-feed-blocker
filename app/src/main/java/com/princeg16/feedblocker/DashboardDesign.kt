package com.princeg16.feedblocker

import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable

internal object DashboardColors {
    val canvas = 0xFFF6F5EE.toInt()
    val surface = 0xFFFFFEFA.toInt()
    val ink = 0xFF1B3125.toInt()
    val muted = 0xFF536156.toInt()
    val line = 0xFFE4E7DC.toInt()
    val green = 0xFF28563A.toInt()
    val greenWash = 0xFFE6EDE0.toInt()
    val hero = 0xFF1D3B2E.toInt()
    val heroEdge = 0xFF285039.toInt()
    val onHero = 0xFFF9FAF3.toInt()
    val onHeroMuted = 0xFFD7E6D6.toInt()
    val lime = 0xFFD3EFAB.toInt()
    val amber = 0xFFF5D689.toInt()
}

internal fun roundedSurface(color: Int, radius: Float, stroke: Int? = null): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
        if (stroke != null) setStroke(1, stroke)
    }

internal fun touchSurface(color: Int, radius: Float, ripple: Int): RippleDrawable =
    RippleDrawable(
        ColorStateList.valueOf(ripple),
        roundedSurface(color, radius),
        roundedSurface(Color.WHITE, radius),
    )

internal enum class DashboardSymbol(val foreground: Int, val background: Int) {
    INSTAGRAM(0xFF922D5C.toInt(), 0xFFF9E7EF.toInt()),
    FACEBOOK(0xFF234F9A.toInt(), 0xFFE6ECFA.toInt()),
    YOUTUBE(0xFFA82D31.toInt(), 0xFFF9E8E5.toInt()),
    SNAPCHAT(0xFF5E4B0D.toInt(), 0xFFF7ECC3.toInt()),
    TIKTOK(0xFFF8FAF5.toInt(), 0xFF253E3B.toInt()),
    WEB(0xFF2B6253.toInt(), 0xFFE3EFE7.toInt()),
    HELP(0xFF28563A.toInt(), 0xFFE6EDE0.toInt()),
    PRIVACY(0xFF536156.toInt(), Color.TRANSPARENT),
    ARROW(0xFF1B3125.toInt(), Color.TRANSPARENT),
}

internal class DashboardGlyph(private val symbol: DashboardSymbol) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = symbol.foreground
        strokeWidth = 1.7f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    override fun draw(canvas: Canvas) {
        val scale = minOf(bounds.width(), bounds.height()) / 24f
        canvas.save()
        canvas.translate(bounds.exactCenterX() - 12 * scale, bounds.exactCenterY() - 12 * scale)
        canvas.scale(scale, scale)
        paint.style = Paint.Style.STROKE
        paint.color = symbol.foreground
        path.reset()
        when (symbol) {
            DashboardSymbol.INSTAGRAM -> {
                canvas.drawRoundRect(3.5f, 3.5f, 20.5f, 20.5f, 5f, 5f, paint)
                canvas.drawCircle(12f, 12f, 4f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(17.1f, 6.95f, 1.1f, paint)
            }
            DashboardSymbol.FACEBOOK -> {
                paint.style = Paint.Style.FILL
                path.moveTo(10f, 22f)
                path.lineTo(10f, 13.1f)
                path.lineTo(7f, 13.1f)
                path.lineTo(7f, 9.6f)
                path.lineTo(10f, 9.6f)
                path.lineTo(10f, 7.1f)
                path.cubicTo(10f, 3.7f, 12f, 2f, 15.2f, 2f)
                path.cubicTo(16.3f, 2f, 17f, 2.1f, 17.7f, 2.3f)
                path.lineTo(17.7f, 5.5f)
                path.lineTo(15.7f, 5.5f)
                path.cubicTo(14.3f, 5.5f, 14f, 6.2f, 14f, 7.4f)
                path.lineTo(14f, 9.6f)
                path.lineTo(17.5f, 9.6f)
                path.lineTo(17f, 13.1f)
                path.lineTo(14f, 13.1f)
                path.lineTo(14f, 22f)
                path.close()
            }
            DashboardSymbol.YOUTUBE -> {
                paint.style = Paint.Style.FILL
                canvas.drawRoundRect(2f, 5f, 22f, 19f, 4f, 4f, paint)
                paint.color = symbol.background
                path.moveTo(10f, 8.7f)
                path.lineTo(16f, 12f)
                path.lineTo(10f, 15.3f)
                path.close()
            }
            DashboardSymbol.SNAPCHAT -> {
                path.moveTo(12f, 3.5f)
                path.cubicTo(8.2f, 3.5f, 6.5f, 6.2f, 6.6f, 9.2f)
                path.lineTo(6.7f, 12.2f)
                path.cubicTo(6.6f, 14.3f, 4.8f, 15.5f, 2.9f, 16.5f)
                path.cubicTo(2.6f, 17.8f, 5f, 18.3f, 6.4f, 18.5f)
                path.cubicTo(7.1f, 18.6f, 6.6f, 20.2f, 8.4f, 19.9f)
                path.cubicTo(10f, 19.5f, 10.4f, 21f, 12f, 21f)
                path.cubicTo(13.6f, 21f, 14f, 19.5f, 15.6f, 19.9f)
                path.cubicTo(17.4f, 20.2f, 16.9f, 18.6f, 17.6f, 18.5f)
                path.cubicTo(19f, 18.3f, 21.4f, 17.8f, 21.1f, 16.5f)
                path.cubicTo(19.2f, 15.5f, 17.4f, 14.3f, 17.3f, 12.2f)
                path.lineTo(17.4f, 9.2f)
                path.cubicTo(17.5f, 6.2f, 15.8f, 3.5f, 12f, 3.5f)
                path.close()
            }
            DashboardSymbol.TIKTOK -> {
                paint.strokeWidth = 2.5f
                path.moveTo(14.4f, 15.9f)
                path.lineTo(14.4f, 3.5f)
                path.cubicTo(15.1f, 6.7f, 17.2f, 8.9f, 20.4f, 9.1f)
                canvas.drawPath(path, paint)
                paint.strokeWidth = 1.7f
                paint.style = Paint.Style.FILL
                canvas.drawOval(5f, 13.2f, 15.7f, 20.4f, paint)
                path.reset()
            }
            DashboardSymbol.WEB -> {
                canvas.drawCircle(12f, 12f, 8.7f, paint)
                canvas.drawOval(8.1f, 3.3f, 15.9f, 20.7f, paint)
                canvas.drawLine(3.3f, 12f, 20.7f, 12f, paint)
            }
            DashboardSymbol.HELP -> {
                canvas.drawCircle(12f, 12f, 8.7f, paint)
                path.moveTo(9.8f, 9f)
                path.cubicTo(10.1f, 6.9f, 14.4f, 7f, 14.2f, 9.4f)
                path.cubicTo(14.1f, 11f, 12f, 11.1f, 12f, 13.1f)
                canvas.drawPath(path, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(12f, 16.4f, 0.95f, paint)
                path.reset()
            }
            DashboardSymbol.PRIVACY -> {
                path.moveTo(12f, 2.8f)
                path.lineTo(19.4f, 5.7f)
                path.lineTo(19.4f, 11.5f)
                path.cubicTo(19.4f, 15.7f, 16.4f, 18.9f, 12f, 21.2f)
                path.cubicTo(7.6f, 18.9f, 4.6f, 15.7f, 4.6f, 11.5f)
                path.lineTo(4.6f, 5.7f)
                path.close()
                path.moveTo(8.5f, 11.7f)
                path.lineTo(11f, 14.3f)
                path.lineTo(15.6f, 9.6f)
            }
            DashboardSymbol.ARROW -> {
                path.moveTo(5f, 12f)
                path.lineTo(19f, 12f)
                path.moveTo(13f, 6f)
                path.lineTo(19f, 12f)
                path.lineTo(13f, 18f)
            }
        }
        canvas.drawPath(path, paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Required by Drawable")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

internal class FocusOrbit : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val size = minOf(bounds.width(), bounds.height()).toFloat()
        canvas.save()
        canvas.translate(bounds.right - size * 0.41f, bounds.top + size * 0.51f)
        canvas.scale(size / 140f, size / 140f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.15f
        paint.strokeCap = Paint.Cap.ROUND
        for (radius in floatArrayOf(25f, 38f, 51f, 64f)) {
            paint.color = 0x26D3EFAB
            canvas.drawArc(-radius, -radius, radius, radius, 100f, 295f, false, paint)
        }
        paint.color = 0x74D3EFAB
        paint.style = Paint.Style.FILL
        canvas.drawCircle(0f, 0f, 3.6f, paint)
        canvas.drawCircle(-33f, -19f, 2.5f, paint)
        canvas.drawCircle(-50f, 39f, 2.2f, paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Required by Drawable")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
