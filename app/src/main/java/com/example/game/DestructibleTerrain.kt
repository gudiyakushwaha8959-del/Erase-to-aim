package com.example.game

import android.graphics.Bitmap
import com.example.ui.theme.BlueprintColorInts
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class TerrainCollision(
    val normalX: Float,
    val normalY: Float,
    val depth: Float
)

/**
 * 1:1 grid-and-bitmap destructible terrain system.
 * Each cell corresponds to 2x2 world units (360x640 = 720x1280 world space).
 * Solid interior pixels render with slate blue + diagonal hatching;
 * boundary pixels automatically render with crisp charcoal outlines.
 */
class DestructibleTerrain {
    companion object {
        const val GRID_W = 360
        const val GRID_H = 640
        const val CELL_SIZE = 2f
        private const val OUTLINE_THICKNESS = 2
    }

    private val solid = ByteArray(GRID_W * GRID_H)
    private val pixels = IntArray(GRID_W * GRID_H)
    val bitmap: Bitmap = Bitmap.createBitmap(GRID_W, GRID_H, Bitmap.Config.ARGB_8888)

    fun load(rects: List<TerrainRect>) {
        solid.fill(0)
        pixels.fill(BlueprintColorInts.TRANSPARENT)

        for (rect in rects) {
            val minX = clampX(floor(rect.x / CELL_SIZE).toInt())
            val maxX = clampX(ceil((rect.x + rect.width) / CELL_SIZE).toInt() - 1)
            val minY = clampY(floor(rect.y / CELL_SIZE).toInt())
            val maxY = clampY(ceil((rect.y + rect.height) / CELL_SIZE).toInt() - 1)
            for (y in minY..maxY) {
                val row = y * GRID_W
                for (x in minX..maxX) {
                    solid[row + x] = 1
                }
            }
        }

        refreshPixels(0, 0, GRID_W - 1, GRID_H - 1)
    }

    fun isSolidWorld(wx: Float, wy: Float): Boolean {
        val gx = (wx / CELL_SIZE).toInt()
        val gy = (wy / CELL_SIZE).toInt()
        if (gx < 0 || gx >= GRID_W || gy < 0 || gy >= GRID_H) return false
        return solid[gy * GRID_W + gx].toInt() != 0
    }

    /**
     * Erases a smooth circular stamp in world space.
     * Returns the count of newly erased solid cells.
     */
    fun eraseCircle(wx: Float, wy: Float, radiusWorld: Float): Int {
        val cx = wx / CELL_SIZE
        val cy = wy / CELL_SIZE
        val r = radiusWorld / CELL_SIZE
        val rSq = r * r

        val minX = clampX(floor(cx - r).toInt())
        val maxX = clampX(ceil(cx + r).toInt())
        val minY = clampY(floor(cy - r).toInt())
        val maxY = clampY(ceil(cy + r).toInt())

        var erased = 0
        for (y in minY..maxY) {
            val dy = (y + 0.5f) - cy
            val dySq = dy * dy
            val row = y * GRID_W
            for (x in minX..maxX) {
                val dx = (x + 0.5f) - cx
                if (dx * dx + dySq <= rSq) {
                    val idx = row + x
                    if (solid[idx].toInt() != 0) {
                        solid[idx] = 0
                        erased++
                    }
                }
            }
        }

        if (erased > 0) {
            val pad = OUTLINE_THICKNESS + 1
            refreshPixels(
                clampX(minX - pad),
                clampY(minY - pad),
                clampX(maxX + pad),
                clampY(maxY + pad)
            )
        }
        return erased
    }

    /**
     * Smoothly interpolates circle erasing along a drag segment so fast swipes never leave gaps.
     */
    fun eraseLine(
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        radiusWorld: Float,
        onStampErased: (Float, Float, Int) -> Unit = { _, _, _ -> }
    ): Int {
        val dx = x1 - x0
        val dy = y1 - y0
        val dist = sqrt(dx * dx + dy * dy)
        val stepSize = max(4f, radiusWorld * 0.22f)
        val steps = max(1, ceil(dist / stepSize).toInt())

        var total = 0
        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val px = x0 + dx * t
            val py = y0 + dy * t
            val count = eraseCircle(px, py, radiusWorld)
            if (count > 0) {
                total += count
                onStampErased(px, py, count)
            }
        }
        return total
    }

    /**
     * Computes a smooth penetration-weighted collision normal for a circle against solid cells.
     */
    fun collideCircle(cx: Float, cy: Float, radius: Float): TerrainCollision? {
        val minX = clampX(floor((cx - radius) / CELL_SIZE).toInt())
        val maxX = clampX(ceil((cx + radius) / CELL_SIZE).toInt())
        val minY = clampY(floor((cy - radius) / CELL_SIZE).toInt())
        val maxY = clampY(ceil((cy + radius) / CELL_SIZE).toInt())

        var sumNx = 0f
        var sumNy = 0f
        var maxPen = 0f
        var hitCount = 0
        val rSq = radius * radius

        for (gy in minY..maxY) {
            val cellCenterY = (gy + 0.5f) * CELL_SIZE
            val dy = cy - cellCenterY
            val dySq = dy * dy
            val row = gy * GRID_W
            for (gx in minX..maxX) {
                if (solid[row + gx].toInt() == 0) continue
                val cellCenterX = (gx + 0.5f) * CELL_SIZE
                val dx = cx - cellCenterX
                val distSq = dx * dx + dySq
                if (distSq < rSq) {
                    val dist = sqrt(distSq)
                    val pen = radius - dist
                    if (pen > maxPen) maxPen = pen
                    if (dist > 0.001f) {
                        val inv = pen / dist
                        sumNx += dx * inv
                        sumNy += dy * inv
                    } else {
                        sumNy -= 1f
                    }
                    hitCount++
                }
            }
        }

        if (hitCount == 0) return null
        val len = sqrt(sumNx * sumNx + sumNy * sumNy)
        if (len < 0.0001f) {
            return TerrainCollision(0f, -1f, min(maxPen, radius * 0.5f))
        }
        return TerrainCollision(sumNx / len, sumNy / len, min(maxPen, radius * 0.55f))
    }

    /**
     * Returns distance along normalized ray (dx, dy) to the first solid cell, or maxDist.
     */
    fun raycast(x0: Float, y0: Float, dx: Float, dy: Float, maxDist: Float): Float {
        val step = CELL_SIZE
        var d = 0f
        while (d < maxDist) {
            val px = x0 + dx * d
            val py = y0 + dy * d
            if (px < 0f || px >= WORLD_WIDTH || py < 0f || py >= WORLD_HEIGHT) {
                return d
            }
            if (isSolidWorld(px, py)) {
                return d
            }
            d += step
        }
        return maxDist
    }

    private fun refreshPixels(minX: Int, minY: Int, maxX: Int, maxY: Int) {
        for (y in minY..maxY) {
            val row = y * GRID_W
            for (x in minX..maxX) {
                val idx = row + x
                if (solid[idx].toInt() == 0) {
                    pixels[idx] = BlueprintColorInts.TRANSPARENT
                } else if (isBorderCell(x, y)) {
                    pixels[idx] = BlueprintColorInts.OUTLINE
                } else {
                    // Crisp diagonal architectural hatch pattern
                    val hatch = ((x + y) % 14) in 0..1
                    pixels[idx] = if (hatch) {
                        BlueprintColorInts.SLATE_HATCH
                    } else {
                        BlueprintColorInts.SLATE_BASE
                    }
                }
            }
        }

        val w = maxX - minX + 1
        val h = maxY - minY + 1
        if (w > 0 && h > 0) {
            bitmap.setPixels(pixels, minY * GRID_W + minX, GRID_W, minX, minY, w, h)
        }
    }

    private fun isBorderCell(x: Int, y: Int): Boolean {
        val t = OUTLINE_THICKNESS
        if (x < t || x >= GRID_W - t || y < t || y >= GRID_H - t) return true
        // Check 8 directions at radius 1 and 4 cardinal directions at radius 2
        if (solid[y * GRID_W + (x - 1)].toInt() == 0) return true
        if (solid[y * GRID_W + (x + 1)].toInt() == 0) return true
        if (solid[(y - 1) * GRID_W + x].toInt() == 0) return true
        if (solid[(y + 1) * GRID_W + x].toInt() == 0) return true
        if (solid[y * GRID_W + (x - t)].toInt() == 0) return true
        if (solid[y * GRID_W + (x + t)].toInt() == 0) return true
        if (solid[(y - t) * GRID_W + x].toInt() == 0) return true
        if (solid[(y + t) * GRID_W + x].toInt() == 0) return true
        if (solid[(y - 1) * GRID_W + (x - 1)].toInt() == 0) return true
        if (solid[(y - 1) * GRID_W + (x + 1)].toInt() == 0) return true
        if (solid[(y + 1) * GRID_W + (x - 1)].toInt() == 0) return true
        if (solid[(y + 1) * GRID_W + (x + 1)].toInt() == 0) return true
        return false
    }

    private fun clampX(x: Int): Int = min(GRID_W - 1, max(0, x))
    private fun clampY(y: Int): Int = min(GRID_H - 1, max(0, y))
}
