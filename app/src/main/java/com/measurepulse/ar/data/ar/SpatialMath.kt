package com.measurepulse.ar.data.ar

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sqrt

/** Immutable 3D vector in meters. World axes depend on the engine; see [EngineFrame.up]. */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Double) = Vec3(x * s, y * s, z * s)
    operator fun unaryMinus() = Vec3(-x, -y, -z)
    infix fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val length: Double get() = sqrt(this dot this)
    fun normalized(): Vec3 = length.let { if (it < 1e-12) ZERO else this * (1.0 / it) }
    fun distanceTo(o: Vec3) = (this - o).length

    companion object {
        val ZERO = Vec3(0.0, 0.0, 0.0)
    }
}

/** A point on screen, in pixels of the camera view. */
data class ScreenPoint(val x: Float, val y: Float)

/** Maps a world point to screen pixels, or null when the point is behind the camera. */
fun interface ScreenProjector {
    fun project(world: Vec3): ScreenPoint?
}

object SpatialMath {

    /** Removes the vertical component, leaving the direction along the floor. */
    fun horizontal(v: Vec3, up: Vec3): Vec3 = v - up * (v dot up)

    /** Angle ABC at vertex [b], in degrees (0–180). */
    fun angleDeg(a: Vec3, b: Vec3, c: Vec3): Double? {
        val u = (a - b).normalized()
        val v = (c - b).normalized()
        if (u == Vec3.ZERO || v == Vec3.ZERO) return null
        return Math.toDegrees(acos((u dot v).coerceIn(-1.0, 1.0)))
    }

    /** Area of a (closed) polygon projected onto the plane with normal [up]. */
    fun polygonArea(points: List<Vec3>, up: Vec3): Double {
        if (points.size < 3) return 0.0
        val n = up.normalized()
        var sum = Vec3.ZERO
        for (i in points.indices) sum += points[i] cross points[(i + 1) % points.size]
        return abs(sum dot n) / 2.0
    }

    fun pathLength(points: List<Vec3>, closed: Boolean): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 0 until points.size - 1) total += points[i].distanceTo(points[i + 1])
        if (closed && points.size > 2) total += points.last().distanceTo(points.first())
        return total
    }

    /** Intersection of a ray with a plane, or null if parallel / behind the origin. */
    fun rayPlane(origin: Vec3, dir: Vec3, planePoint: Vec3, normal: Vec3): Vec3? {
        val denom = dir dot normal
        if (abs(denom) < 1e-9) return null
        val t = ((planePoint - origin) dot normal) / denom
        return if (t <= 0) null else origin + dir * t
    }

    /**
     * Where the aim ray meets the upright line standing on [base]: used to measure heights without needing
     * a surface at the top. The ray is crossed with the vertical plane through [base] that faces the camera,
     * so aiming slightly to the side does not change the height.
     * Null when standing almost on top of the base, aiming away from it, or aiming nearly straight up.
     */
    fun uprightPoint(base: Vec3, up: Vec3, camera: Vec3, forward: Vec3): Vec3? {
        val n = up.normalized()
        val toBase = horizontal(base - camera, n)
        val distance = toBase.length
        if (distance < MIN_UPRIGHT_DISTANCE_M) return null
        val facing = toBase.normalized()
        val dir = forward.normalized()
        val along = dir dot facing
        if (along < MIN_UPRIGHT_COS) return null
        val hit = camera + dir * (distance / along)
        return base + n * ((hit - base) dot n)
    }

    /** 1-sigma error of an [uprightPoint] height: a small aiming error grows with distance and steepness. */
    fun uprightAccuracy(base: MeasurePoint, top: Vec3, up: Vec3, camera: Vec3): Double {
        val distance = horizontal(base.position - camera, up.normalized()).length.coerceAtLeast(MIN_UPRIGHT_DISTANCE_M)
        val ray = top.distanceTo(camera)
        val steepness = abs((top - camera) dot up.normalized()) / distance
        val aim = ray * ray / distance * AIM_ERROR_RAD
        val stand = base.accuracyM * steepness
        return sqrt(aim * aim + stand * stand)
    }

    /** Area of any flat polygon in space (floor, wall or table top), whatever way it faces. */
    fun flatArea(points: List<Vec3>): Double {
        if (points.size < 3) return 0.0
        val o = points.first()
        var sum = Vec3.ZERO
        for (i in 1 until points.size - 1) sum += (points[i] - o) cross (points[i + 1] - o)
        return sum.length / 2.0
    }

    private const val MIN_UPRIGHT_DISTANCE_M = 0.25
    /** cos 78 degrees: steeper than that, one degree of hand shake moves the top by far too much. */
    private const val MIN_UPRIGHT_COS = 0.208
    private const val AIM_ERROR_RAD = 0.0061

    /**
     * Flattens a floor polygon into 2D meters for blueprints: origin at the first point,
     * x along the first wall, y perpendicular on the floor.
     */
    fun toFloorPlan(points: List<Vec3>, up: Vec3): List<Pair<Double, Double>> {
        if (points.isEmpty()) return emptyList()
        val origin = points.first()
        val u = horizontal((points.getOrNull(1) ?: (origin + Vec3(1.0, 0.0, 0.0))) - origin, up).normalized()
            .takeIf { it != Vec3.ZERO } ?: Vec3(1.0, 0.0, 0.0)
        val v = (up.normalized() cross u).normalized()
        return points.map { p -> val d = p - origin; (d dot u) to (d dot v) }
    }
}
