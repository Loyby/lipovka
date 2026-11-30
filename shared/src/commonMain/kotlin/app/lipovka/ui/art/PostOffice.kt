package app.lipovka.ui.art

import app.lipovka.compat.*

import app.lipovka.domain.Env
import app.lipovka.domain.Leaves
import app.lipovka.domain.Look
import app.lipovka.domain.Phase
import app.lipovka.domain.Season
import app.lipovka.domain.Sky
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lipovka.time.DayOfWeek
import app.lipovka.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The post office in the morning (or whenever it is): the window onto the village, the wall clock with
 * the cat face, the tear-off calendar, the pigeonholes, the desk with the kettle, the letters and the sleeping cat.
 */
class PostOffice(
    private val e: Env,
    /** Letters lying on the desk: 0 hides the pile. */
    private val letters: Int,
    private val dog: Boolean,
    torn: Boolean = true,
    /** Called when the calendar is tapped: with true once yesterday's sheet has been torn off, false after that. */
    private val onCalendar: (tore: Boolean) -> Unit = {},
) : Scene(170, 214) {
    /** Whether today's sheet is on top of the calendar; until then it still shows yesterday. */
    var torn by mutableStateOf(torn)

    override val key: Any get() = listOf(e.copy(minute = e.minute / 5), letters.coerceAtMost(6), dog, torn)

    private val wx = 12
    private val wy = 20
    private val ww = 56
    private val wh = 72

    /** Where the sky shows through the window, and where the view outside does, past the frame and the curtains. */
    private var skyShows = Mask(0, 0)
    private var outShows = Mask(0, 0)
    private val dark = e.phase.dark
    private val dim = when (e.phase) {
        Phase.NIGHT -> .72f
        Phase.EVENING -> .62f
        Phase.DUSK, Phase.DAWN -> .32f
        else -> if (e.sky.grey) .12f else 0f
    }
    private val sunny = !e.sky.grey && (e.phase == Phase.MORNING || e.phase == Phase.DAY)

    private fun inWindow(x: Int, y: Int) = x >= wx && y >= wy && x < wx + ww && y < wy + wh

    private fun inBeam(x: Int, y: Int): Boolean {
        for (t in 0..90) {
            val px = x - t * .95
            val py = y - t * .7
            if (px >= wx + 2 && px < wx + ww - 2 && py >= wy + 2 && py < wy + wh - 2) return true
            if (py < wy) return false
        }
        return false
    }

    override fun base(b: Buf) {
        wall(b)
        view(b)
        b.cover(skyShows, outShows) {
            curtains(b)
            sill(b)
            clock(b)
            calendar(b)
            pigeonholes(b)
            hooks(b)
            desk(b)
        }
        if (sunny) for (y in wy until 214) for (x in wx until 170) if (inBeam(x, y)) {
            val edge = !inBeam(x + 2, y) || !inBeam(x - 2, y)
            if (!edge || bay(x, y) > 7) b.scr(x, y, rgb(0xfff0c0), if (y in 138..151) .32f else .16f)
        }
        b.cover(skyShows, outShows) { props(b) }
        if (e.festive) dressed(b)
        // The room darkens with the hour; the lamp takes over.
        if (dim > 0f) {
            for (y in 0 until 214) for (x in 0 until 170) if (!inWindow(x, y)) b.mul(x, y, rgb(0x3a3050), dim)
        }
        if (e.phase.lamps) lamp(b)
        b.vignette(rgb(0x4a2a1a), if (dark) .4f else .55f)
    }

    private fun wall(b: Buf) {
        for (y in 0 until 116) for (x in 0 until 170) {
            var c = if (x % 14 < 3) rgb(0xdcc08e) else rgb(0xe6cd9c)
            if (hash(x, y) > .93) c = rgb(0xdfc592)
            b.p(x, y, c)
        }
        for (j in 0 until 9) for (i in 0 until 13) {
            val fx = i * 14 + 7
            val fy = j * 14 + (i % 2) * 7 + 5
            for ((a, c) in listOf(0 to -1, -1 to 0, 1 to 0, 0 to 1)) b.p(fx + a, fy + c, rgb(0xd08a6a))
            b.p(fx, fy, rgb(0xa8463a)); b.p(fx - 2, fy + 2, rgb(0x8a9a5a)); b.p(fx + 2, fy + 2, rgb(0x8a9a5a)); b.p(fx - 1, fy + 3, rgb(0x6a7a44))
        }
        b.vgrad(0, 0, 170, 5, intArrayOf(rgb(0x6e4426), rgb(0x9a683c), rgb(0x5a3820)))
        for (y in 112 until 140) for (x in 0 until 170) {
            val k = x % 10
            b.p(x, y, when (k) {
                0 -> rgb(0x3a2214)
                1 -> rp(R.wood, .78, x, y)
                else -> rp(R.wood, .55 + fbm(x * .1, y * .4) * .15, x, y)
            })
        }
        b.vgrad(0, 110, 170, 4, intArrayOf(rgb(0xc88e58), rgb(0x8e5a34), rgb(0x55331e)))
    }

    /** The village through the window: sky, hills, roofs, birches, the weather. */
    private fun view(b: Buf) {
        b.r(wx - 4, wy - 4, ww + 8, wh + 8, rgb(0x55331e))
        b.r(wx - 3, wy - 3, ww + 6, wh + 6, rgb(0x8e5a34))
        b.r(wx - 3, wy - 3, ww + 6, 1, rgb(0xc88e58))
        b.r(wx - 1, wy - 1, ww + 2, wh + 2, rgb(0x3a2214))
        b.vgrad(wx, wy, ww, wh - 16, Air.skyRamp(e))
        val sunX = wx + 8 + ((e.minute - 360).coerceIn(0, 720) / 720.0 * (ww - 16)).roundToInt()
        if (!e.sky.grey && !dark && e.phase != Phase.NIGHT) {
            val sy = wy + 26 - (sin((e.minute - 360) / 720.0 * PI) * 16).roundToInt()
            b.glow(sunX, sy, 20, rgb(0xfff6d0), .6f, 6)
            b.disc(sunX, sy, 4, rgb(0xfffbe8))
        }
        if (dark && !e.sky.grey) Air.moon(b, wx + 40, wy + 14, 4, e.date, rgb(0x151d34))
        skyShows = Mask(w, h).apply { open(wx, wy, ww, wh) }
        outShows = Mask(w, h).apply { open(wx, wy, ww, wh) }
        b.cover(skyShows) {
            // far hills
            for (x in wx until wx + ww) {
                val h1 = wy + 44 + (fbm(x * .15, 1.0) * 6).roundToInt()
                for (y in h1 until wy + 56) b.p(x, y, rp(if (e.snow) intArrayOf(rgb(0xa8b4c8), rgb(0xbac4d4), rgb(0xd0d8e2)) else intArrayOf(rgb(0x6a8a94), rgb(0x7c9aa0), rgb(0x90aaa8)), (y - h1) / 12.0, x, y))
            }
            val ground = when {
                e.snow -> R.snow
                e.season == Season.SUMMER -> R.grassSummer
                e.season == Season.SPRING -> R.grassSpring
                else -> R.grass
            }
            for (x in wx until wx + ww) {
                val h2 = wy + 54 + (sin(x * .12) * 2).roundToInt()
                for (y in h2 until wy + wh) b.p(x, y, rp(ground, .75 - (y - h2) / 24.0, x, y))
            }
            for ((x, y, c) in listOf(Triple(wx + 8, wy + 52, rgb(0xa83e28)), Triple(wx + 20, wy + 54, rgb(0x7c4e30)), Triple(wx + 34, wy + 51, rgb(0xa83e28)))) {
                for (j in 0 until 4) b.r(x - j, y + j, 2 + j * 2, 1, if (e.snow && j < 2) R.snow[4] else c)
                b.r(x - 3, y + 4, 8, 3, rgb(0xc4a272))
                b.p(x - 1, y + 5, if (e.phase.lamps) rgb(0xffd060) else rgb(0x6a8090))
            }
            Props.birch(b, wx + 44, wy + 36, 26, e.leaves)
            Props.birch(b, wx + 3, wy + 42, 20, e.leaves, alt = true)
            var x = wx
            while (x < wx + ww) { b.r(x, wy + 62, 1, 5, rgb(0x8a6a44)); x += 3 }
            b.r(wx, wy + 63, ww, 1, rgb(0x8a6a44))
            if (e.has(Look.CRANES) && !dark) for (i in 0 until 7) {
                val cx = wx + 14 + i * 3
                val cy = wy + 12 + kotlin.math.abs(i - 3) * 2
                b.p(cx, cy, rgb(0x2a2a30)); b.p(cx - 1, cy - 1, rgb(0x2a2a30)); b.p(cx + 1, cy - 1, rgb(0x2a2a30))
            }
        }
        Air.grade(b, e, wx, wy, ww, wh)
        if (e.phase.lamps) for ((xx, yy) in listOf(wx + 7 to wy + 57, wx + 33 to wy + 56)) b.glow(xx, yy, 4, rgb(0xffc860), .5f, 3)
        Air.frost(b, e, wx, wy, ww, wh)
        for (i in 0 until 10) b.line((wx + 8 + i).toDouble(), (wy + wh - 4).toDouble(), (wx + 20 + i).toDouble(), (wy + 8).toDouble(), rgb(0xffffff), .06f)
        b.cover(skyShows, outShows) {
            b.r(wx + ww / 2 - 1, wy, 2, wh, rgb(0x55331e))
            b.r(wx, wy + 30, ww, 2, rgb(0x55331e))
            b.r(wx + ww / 2 - 1, wy, 1, wh, rgb(0x8e5a34))
        }
    }

    private fun curtains(b: Buf) {
        for (x in wx - 6 until wx + ww + 6) for (y in wy - 6 until wy + 6) {
            if (y > wy + 3 + (kotlin.math.abs(sin(x * .4)) * 2).roundToInt()) continue
            b.p(x, y, if ((x + y) % 3 == 0) rgb(0xe8dcc4) else rgb(0xfbf6ea))
        }
        fun side(x0: Int, dir: Int) {
            for (y in wy + 4 until wy + wh + 8) {
                val tie = wy + 52
                val wd = if (y < tie) 10 - ((y - wy).toDouble() / (tie - wy) * 5).roundToInt() else 5 + ((y - tie) * .35).roundToInt()
                for (i in 0 until wd) {
                    val x = if (dir > 0) x0 + i else x0 - i
                    val f = sin(i * 1.4 + y * .05)
                    b.p(x, y, when {
                        f > .3 -> rgb(0xfbf6ea)
                        f > -.4 -> rgb(0xece2cc)
                        else -> rgb(0xd4c6aa)
                    })
                }
            }
            val tx = if (dir > 0) x0 + 3 else x0 - 4
            b.r(tx, wy + 51, 3, 3, rgb(0xb03030)); b.p(tx + 1, wy + 54, rgb(0xb03030))
        }
        side(wx - 5, 1)
        side(wx + ww + 4, -1)
    }

    private fun sill(b: Buf) {
        b.vgrad(wx - 6, wy + wh + 3, ww + 12, 4, intArrayOf(rgb(0xe0ac74), rgb(0xab7244), rgb(0x55331e)))
        // geranium
        b.vol(wx + 6, wy + wh - 6, 10, 9, { u, v -> kotlin.math.abs(u - 4.5) <= 4.5 - v * .15 }, { u, _ -> .6 - u * .05 }, R.brick, rgb(0x2a0e0a))
        b.r(wx + 5, wy + wh - 7, 12, 2, rgb(0x8e3a24))
        for (k in 0 until 26) {
            val x = wx + 5 + (hash(k, 3) * 12).roundToInt()
            val y = wy + wh - 18 + (hash(k, 9) * 11).roundToInt()
            b.p(x, y, rp(R.green, .4 + hash(k, 1) * .4, x, y)); b.p(x + 1, y, rp(R.green, .55, x, y))
        }
        for ((x, y) in listOf(wx + 7 to wy + wh - 18, wx + 13 to wy + wh - 20, wx + 16 to wy + wh - 15)) {
            b.disc(x, y, 2, rgb(0xd8303a)); b.p(x - 1, y - 1, rgb(0xff7a70)); b.p(x + 1, y + 1, rgb(0x8a1420))
        }
        // a glass with whatever the season puts in it
        b.vol(wx + 40, wy + wh - 8, 6, 11, { _, _ -> true }, { u, _ -> if (u == 1) .95 else .45 }, R.glass, rgb(0x2a4048))
        when {
            e.festive || e.has(Look.NEWYEAR) -> Props.spruce(b, wx + 38, wy + wh - 24, 16)
            e.has(Look.LILAC) -> for (k in 0 until 14) b.p(wx + 41 + (hash(k, 5) * 6).toInt(), wy + wh - 20 + (hash(k, 6) * 9).toInt(), if (k % 3 == 0) rgb(0x6a4a7a) else rgb(0xb494bc))
            e.has(Look.MUSHROOMS) || e.season == Season.AUTUMN -> {
                b.line(wx + 43, wy + wh - 8, wx + 46, wy + wh - 20, rgb(0x5a3a1e))
                for ((u, v) in listOf(46 to 21, 44 to 17, 45 to 14)) b.p(wx + u, wy + wh - v, if (e.leaves == Leaves.FALLING) rgb(0xc04a2a) else rgb(0xe8b443))
            }
            e.season == Season.SPRING -> { b.line(wx + 43, wy + wh - 8, wx + 44, wy + wh - 20, rgb(0x5a4a3a)); for (j in 0 until 4) b.p(wx + 44 + j % 2, wy + wh - 19 + j * 3, rgb(0xe8e4d8)) }
            else -> for (k in 0 until 8) b.p(wx + 42 + (hash(k, 2) * 4).toInt(), wy + wh - 16 + (hash(k, 4) * 7).toInt(), if (k % 2 == 0) rgb(0x4a7aca) else rgb(0x5c7e50))
        }
    }

    private fun clock(b: Buf) {
        val cx = 92
        for (j in 0 until 7) b.r((cx - 2 - j * 1.6).roundToInt(), 10 + j, (4 + j * 3.2).roundToInt(), 1, rp(R.wood, .7 - j * .04, cx, 10 + j))
        b.p(cx, 8, rgb(0xc8952e)); b.p(cx, 9, rgb(0xc8952e))
        b.vol(cx - 12, 17, 25, 26, { _, _ -> true }, { u, v -> .62 - u * .012 - if (v > 22) .15 else 0.0 }, R.wood, rgb(0x1e100a))
        b.ball(cx, 28, 8, intArrayOf(rgb(0xb4a282), rgb(0xd6c6a4), rgb(0xecdfc0), rgb(0xf8f0da)), rgb(0x2a1a10))
        for (a in 0 until 12) {
            val an = a / 12.0 * PI * 2
            b.p((cx + cos(an) * 7).roundToInt(), (28 + sin(an) * 7).roundToInt(), rgb(0x4a3a2a))
        }
        for ((x, y) in listOf(cx - 4 to 22, cx - 3 to 21, cx + 3 to 21, cx + 4 to 22)) b.p(x, y, rgb(0x3a2a1a))
        // the real time
        val m = e.minute % 60
        val h = (e.minute / 60) % 12 + m / 60.0
        val ma = m / 60.0 * 2 * PI - PI / 2
        val ha = h / 12.0 * 2 * PI - PI / 2
        b.line(cx.toDouble(), 28.0, cx + cos(ma) * 6, 28 + sin(ma) * 6, rgb(0x1e100a))
        b.line(cx.toDouble(), 28.0, cx + cos(ha) * 4, 28 + sin(ha) * 4, rgb(0x1e100a))
        b.r(cx - 10, 38, 20, 4, rgb(0x55331e))
        var i = 0
        while (i < 20) { b.p(cx - 10 + i, 39, rgb(0xc8952e)); i += 4 }
    }

    /**
     * The tear-off calendar: a red board on a string, the block of sheets as thick as the days left in
     * the year, and on top today's sheet, or yesterday's while it waits to be torn.
     */
    private fun calendar(b: Buf) {
        // the nail and the string
        b.line(112, 14, CAL_X + 1, CAL_Y - 6, rgb(0x8e857a)); b.line(112, 14, CAL_X + 12, CAL_Y - 6, rgb(0x8e857a))
        b.p(112, 13, rgb(0xc8952e)); b.p(112, 14, rgb(0x6a4614))
        // the board, with its gilt edge and the header the sheets are stapled under
        b.r(CAL_X - 1, CAL_Y - 7, 15, 34, rgb(0x2a1a10))
        b.r(CAL_X, CAL_Y - 6, 13, 32, rgb(0x8e2a22))
        b.r(CAL_X, CAL_Y - 6, 13, 1, rgb(0xb84a36))
        for (x in CAL_X + 1 until CAL_X + 12) if (x % 2 == 0) b.p(x, CAL_Y - 4, rgb(0xe8bf58))
        b.p(CAL_X + 6, CAL_Y - 3, rgb(0xe8bf58)); b.p(CAL_X + 5, CAL_Y - 2, rgb(0xc8952e)); b.p(CAL_X + 7, CAL_Y - 2, rgb(0xc8952e))
        // the block: a sheet's edge for every few months still to come
        val left = e.date.lengthOfYear() - e.date.dayOfYear
        val thick = 1 + left * 3 / 365
        for (i in 0 until thick) b.r(CAL_X + 1, CAL_Y + PAGE_H + i, 11, 1, if (i % 2 == 0) rgb(0xd8ccb0) else rgb(0xb8ab90))
        b.r(CAL_X + 1, CAL_Y + PAGE_H + thick, 11, 1, rgb(0x5a1a14))
        for (x in CAL_X + 2 until CAL_X + 11) if (x % 3 == 0) b.p(x, CAL_Y + 24, rgb(0xc8952e))
        page(CAL_X, CAL_Y, if (torn) e.date else e.date.minusDays(1)) { x, y, c -> b.p(x, y, c) }
        // scraps of the sheets torn before, left under the header
        for (x in CAL_X until CAL_X + 13) if (hash(x, 5) > .45) b.p(x, CAL_Y, rgb(0xe6dabd))
    }

    /** A calendar sheet for [date] with its top left corner at ([x], [y]), drawn pixel by pixel with [px]. */
    private fun page(x: Int, y: Int, date: LocalDate, px: (Int, Int, Int) -> Unit) {
        for (j in 0 until PAGE_H) for (i in 0 until 13) px(x + i, y + j, if (j == PAGE_H - 1) rgb(0xe8dcc0) else rgb(0xfbf3dc))
        // Sundays and Saturdays in red, as calendars print them; the rest in black
        val red = date.dayOfWeek == DayOfWeek.SUNDAY || date.dayOfWeek == DayOfWeek.SATURDAY
        val ink = if (red) rgb(0xa33a2c) else rgb(0x2a2420)
        // the month on top, the big day, the weekday under it, then the small print about sunrise
        for (i in 0 until 9) if (i != 4) px(x + 2 + i, y + 2, rgb(0xa33a2c))
        val d = date.dayOfMonth.toString()
        var cx = x + if (d.length == 1) 4 else 1
        for (ch in d) { bigDigit(ch, cx, y + 4, ink, px); cx += 6 }
        for (i in 0 until 7) px(x + 3 + i, y + 15, ink)
        for (i in 0 until 9) if (i % 4 != 3) px(x + 2 + i, y + 17, rgb(0xa8a090))
    }

    /** A 3×5 digit drawn tall: twice as high, its side strokes doubled and the middle one single. */
    private fun bigDigit(ch: Char, x: Int, y: Int, c: Int, px: (Int, Int, Int) -> Unit) {
        val g = BIG[ch] ?: return
        for (j in 0 until 5) for (i in 0 until 3) if (g[j * 3 + i] == '1') {
            val u = intArrayOf(0, 2, 3)[i]
            val w = if (i == 1) 1 else 2
            for (a in 0 until w) for (v in 0 until 2) px(x + u + a, y + j * 2 + v, c)
        }
    }

    /**
     * Yesterday's sheet coming off: it tears from the block, then flutters down past the clock, turning over and
     * over, and is gone by the desk. Painted over the finished room, so it takes the room's dimming itself.
     */
    private fun fallingSheet(b: Buf, age: Int) {
        val fade = ((TEAR_TICKS - age) / 4f).coerceIn(0f, 1f)
        val px = { x: Int, y: Int, c: Int ->
            b.p(x, y, c, fade)
            if (dim > 0f) b.mul(x, y, rgb(0x3a3050), dim * fade)
        }
        val yesterday = e.date.minusDays(1)
        if (age < 2) {
            // pulled a little away from the block as it tears
            page(CAL_X + age, CAL_Y + age, yesterday, px)
            return
        }
        val k = age - 2
        val top = CAL_Y + 1 + k * 6 + k * k / 6
        val left = CAL_X - k * 2 + (sin(k * .8) * 4).roundToInt()
        val turn = cos(k * .5)
        val w = (13 * kotlin.math.abs(turn)).roundToInt().coerceAtLeast(1)
        val h = PAGE_H - k % 3
        if (w >= 12 && turn > 0) { page(left, top, yesterday, px); return }
        // turned edge-on, or showing its back with the small print of a calendar's reverse side
        val x0 = left + (13 - w) / 2
        val tilt = if (turn > 0) 1 else -1
        for (j in 0 until h) for (i in 0 until w) {
            px(x0 + i, top + j + i * tilt * (13 - w) / 26, if (i == 0 || i == w - 1) rgb(0xd8ccb0) else rgb(0xf0e6cc))
        }
        if (turn < 0 && w > 6) for (j in 3 until h - 2 step 2) for (i in 1 until w - 1) {
            if (hash(i, j + k) > .3) px(x0 + i, top + j + i * tilt * (13 - w) / 26, rgb(0xb8ae9a))
        }
    }

    /** Today's sheet lifting its bottom corner a little when tapped, with nothing left to tear. */
    private fun peek(b: Buf, age: Int) = corner(b, minOf(age + 1, PEEK_TICKS - age, 3))

    /**
     * Yesterday's sheet, still waiting to be torn, stirring in a draught every few seconds: the corner lifts a
     * pixel or two and settles, a hint that it will come away in the hand.
     */
    private fun stir(b: Buf, t: Int) {
        val k = t % STIR_EVERY
        if (k < STIR_LIFTS.size) corner(b, STIR_LIFTS[k])
    }

    /** The calendar sheet's bottom right corner curled up by [lift] pixels: a dark fold, its pale back, the shadow under it. */
    private fun corner(b: Buf, lift: Int) {
        if (lift <= 0) return
        val x1 = CAL_X + 12
        val y1 = CAL_Y + PAGE_H - 1
        for (j in 0..lift) for (i in 0..lift) if (i + j <= lift) {
            b.p(x1 - i, y1 - j, if (i + j == lift) rgb(0x6e655a) else if (i + j == lift - 1) rgb(0xe8dcc0) else rgb(0xc4b494))
            if (dim > 0f) b.mul(x1 - i, y1 - j, rgb(0x3a3050), dim)
        }
    }

    override fun tear(): Boolean {
        if (torn) { onCalendar(false); return false }
        torn = true
        onCalendar(true)
        return true
    }

    private fun pigeonholes(b: Buf) {
        b.vol(120, 6, 50, 132, { _, _ -> true }, { u, _ -> .6 - (if (u > 46) .25 else 0.0) + (if (u < 2) .15 else 0.0) }, R.wood, rgb(0x1e100a))
        for (c in 0 until 4) for (r in 0 until 7) {
            val x = 122 + c * 12
            val y = 20 + r * 15
            b.r(x, y, 10, 12, rgb(0x1e120a)); b.r(x, y, 10, 2, rgb(0x120a06)); b.r(x, y, 1, 12, rgb(0x160c08))
            val k = hash(c, r)
            if (k > .25) {
                val ec = intArrayOf(rgb(0xf8eed4), rgb(0xdce8f0), rgb(0xf4dcd4), rgb(0xecdcb6))[(hash(r, c) * 4).toInt()]
                val lean = if (k > .6) 1 else 0
                b.r(x + 2 - lean, y + 4, 7, 7, rgb(0x3a2a1a)); b.r(x + 3 - lean, y + 5, 5, 5, ec); b.p(x + 5 - lean, y + 7, rgb(0xa33a2c))
                if (k > .75) { b.r(x + 5, y + 3, 4, 8, rgb(0x3a2a1a)); b.r(x + 6, y + 4, 2, 6, rgb(0xecdcb6)) }
            } else if (k > .12) {
                b.vol(x + 2, y + 6, 7, 5, { _, _ -> true }, { _, v -> .6 - v * .1 }, R.paper)
                b.line(x + 5, y + 6, x + 5, y + 10, rgb(0x7a4a2a))
            }
            b.r(x + 3, y + 12, 4, 1, rgb(0xe8bf58))
        }
        for ((x, y, w) in listOf(Triple(124, 0, 14), Triple(140, 1, 12), Triple(154, -1, 12))) {
            val h = 6
            b.vol(x, y, w, h, { _, _ -> true }, { u, v -> .7 - u.toDouble() / w * .3 - v * .05 }, R.paper, rgb(0x3a2a1a))
            b.line(x + w / 2, y, x + w / 2, y + h, rgb(0x7a4a2a)); b.line(x, y + h / 2, x + w, y + h / 2, rgb(0x7a4a2a))
        }
        if (e.has(Look.NEWYEAR) && !e.festive) for (x in 0 until 170) {
            val y = 6 + (sin(x * .12) * 3).roundToInt()
            b.p(x, y, rgb(0x3c6c44))
            if (x % 9 == 0) b.disc(x, y + 2, 1, intArrayOf(rgb(0xd83a3a), rgb(0xe8bf58), rgb(0x4a7aca))[(x / 9) % 3])
        }
    }

    /**
     * December in the post office: a fir garland with baubles over the window, paper snowflakes cut out and stuck on
     * the glass, and a string of lights along the top of the pigeonholes (they twinkle in [anim]).
     */
    private fun dressed(b: Buf) {
        // paper snowflakes on the panes, under the garland
        for ((sx, sy, r) in listOf(Triple(wx + 11, wy + 22, 4), Triple(wx + ww - 12, wy + 30, 3), Triple(wx + 19, wy + 46, 3))) {
            val c = rgb(0xfbf8ee)
            for (d in -r..r) { b.p(sx + d, sy, c); b.p(sx, sy + d, c) }
            for (d in -(r - 1)..(r - 1)) { b.p(sx + d, sy + d, c); b.p(sx + d, sy - d, c) }
            b.p(sx, sy, rgb(0xd8d0c0))
            for ((u, v) in listOf(r to 0, -r to 0, 0 to r, 0 to -r)) { b.p(sx + u + v.coerceIn(-1, 1), sy + v + u.coerceIn(-1, 1), c) }
        }
        // the garland sags in three swags over the curtains
        val x0 = wx - 7
        val x1 = wx + ww + 7
        val swag = (x1 - x0) / 3.0
        fun sag(x: Int) = wy + (sin(((x - x0) % swag) / swag * PI) * 4).roundToInt()
        for (x in x0..x1) {
            val y = sag(x)
            for (j in -2..2) {
                val k = hash(x, j + 7)
                if (k < .2 && kotlin.math.abs(j) == 2) continue
                b.p(x, y + j, when {
                    k > .7 -> rgb(0x5a8a4a)
                    k > .3 -> rgb(0x3c6c44)
                    else -> rgb(0x24442c)
                })
            }
        }
        for (i in 0..3) {
            val x = (x0 + i * swag).roundToInt()
            // a red bow where the swags meet
            b.r(x - 2, wy - 3, 2, 2, rgb(0xc83a30)); b.r(x + 1, wy - 3, 2, 2, rgb(0xc83a30)); b.p(x, wy - 2, rgb(0x8a1a1a))
            b.p(x - 1, wy - 1, rgb(0xc83a30)); b.p(x + 1, wy - 1, rgb(0xc83a30)); b.p(x - 1, wy, rgb(0x8a1a1a)); b.p(x + 1, wy, rgb(0x8a1a1a))
        }
        for (i in 0 until 3) {
            // a bauble hanging from the lowest point of each swag
            val x = (x0 + (i + .5) * swag).roundToInt()
            val y = sag(x) + 3
            b.p(x, y, rgb(0xc8b070))
            b.ball(x, y + 3, 2, arrayOf(R.apple, R.gold, R.blue)[i], rgb(0x2a1a10))
        }
        // the wire of the lights over the pigeonholes
        for (x in 118 until 170) b.p(x, light(x), rgb(0x2a3a2a))
    }

    /** Where the string of lights hangs over the pigeonholes. */
    private fun light(x: Int) = 27 + (kotlin.math.abs(sin((x - 118) / 26.0 * PI)) * 7).roundToInt()

    private fun twinkle(b: Buf, t: Int) {
        val colours = intArrayOf(rgb(0xff5050), rgb(0xffe060), rgb(0x60a0ff), rgb(0x70e070))
        var k = 0
        for (x in 120 until 170 step 5) {
            val on = Art.still || (t / 6 + k) % 3 != 0
            val c = colours[k % colours.size]
            val y = light(x) + 1
            b.r(x, y, 2, 2, if (on) c else rgb(0x4a3a2a))
            if (on) b.p(x, y, rgb(0xfff8e0), .6f)
            if (on && dim > .3f) b.glow(x, y, 5, c, .35f, 2)
            k++
        }
    }

    private fun hooks(b: Buf) {
        b.vgrad(76, 80, 40, 4, intArrayOf(rgb(0xc88e58), rgb(0x8e5a34), rgb(0x3a2214)))
        for (x in listOf(80, 94, 108)) b.ball(x, 84, 1, R.brass, rgb(0x2a170e))
        b.vol(73, 86, 16, 8, { u, v -> if (v < 5) ((u - 8) / 7.0).let { it * it } + ((v - 5) / 5.0).let { it * it } <= 1 else kotlin.math.abs(u - 8) < 7.6 },
            sph(6.0, 2.0, 9.0, 6.0, .2), R.coat, rgb(0x06080e))
        b.r(73, 92, 17, 2, rgb(0x08080c)); b.r(79, 88, 4, 2, rgb(0xe8bf58))
        // the bag is on its hook only when there's nothing to carry
        if (letters == 0) {
            b.line(94, 84, 102, 96, rgb(0x3e2416)); b.line(108, 84, 104, 96, rgb(0x3e2416))
            b.vol(90, 95, 24, 24, { u, v -> !(v > 20 && (u < 2 || u > 21)) }, { u, v -> .6 - u * .012 - v * .008 + (fbm(u * .5, v * .5) - .5) * .2 }, R.leather, rgb(0x140a06))
            b.vol(90, 95, 24, 12, { u, v -> v < 10 - if (kotlin.math.abs(u - 12) > 9) 2 else 0 }, { u, v -> .72 - u * .01 - v * .02 }, R.leather, rgb(0x140a06))
            b.r(100, 103, 4, 5, rgb(0xe8bf58)); b.r(101, 104, 2, 3, rgb(0x6a4614))
        }
    }

    private fun desk(b: Buf) {
        for (y in 138 until 152) for (x in 0 until 170) {
            val pl = (y - 138) / 5
            b.p(x, y, if ((y - 138) % 5 == 0) rgb(0x6e4426) else rp(R.wood, .78 - (y - 138) * .012 + (fbm(x * .08 + pl * 9, y * .6) - .5) * .25, x, y))
        }
        b.vgrad(0, 151, 170, 3, intArrayOf(rgb(0xe0ac74), rgb(0xab7244), rgb(0x714528)))
        for (y in 154 until 214) for (x in 0 until 170) b.p(x, y, rp(R.wood, .48 + (fbm(x * .05, y * .3) - .5) * .2 - (y - 154) * .003, x, y))
        for ((x, y, w, h) in listOf(listOf(8, 160, 72, 24), listOf(90, 160, 72, 24), listOf(8, 190, 154, 22))) {
            b.r(x, y, w, 1, rgb(0x3a2214)); b.r(x, y, 1, h, rgb(0x3a2214)); b.r(x, y + h - 1, w, 1, rgb(0xc88e58)); b.r(x + w - 1, y, 1, h, rgb(0xc88e58)); b.r(x + 1, y + 1, w - 2, 1, rgb(0x55331e))
        }
        b.ball(44, 171, 2, R.brass, rgb(0x2a170e)); b.ball(126, 171, 2, R.brass, rgb(0x2a170e))
        b.r(43, 175, 3, 3, rgb(0x2a170e)); b.r(125, 175, 3, 3, rgb(0x2a170e))
    }

    private fun props(b: Buf) {
        // hot plate and kettle
        b.vol(4, 128, 34, 12, { _, _ -> true }, { u, v -> .55 - u * .01 - v * .03 + if (v < 2) .25 else 0.0 }, R.iron, rgb(0x080606))
        b.r(8, 132, 26, 1, rgb(0x0a0808))
        for (i in 0 until 5) b.r(10 + i * 5, 134, 3, 3, rgb(0x3a1a0a))
        b.r(6, 140, 3, 2, rgb(0x100c0c)); b.r(34, 140, 3, 2, rgb(0x100c0c))
        Props.kettle(b, 5, 99)
        Props.cup(b, 44, 133)
        b.r(41, 145, 3, 2, rgb(0xfffbf0)); b.r(54, 145, 3, 2, rgb(0xf8f0da))
        Props.jar(b, 62, 134, R.jam)
        b.line(68, 131, 72, 126, rgb(0xb4b0a8)); b.p(72, 125, rgb(0xd6d2ca)); b.p(73, 125, rgb(0xd6d2ca))
        // the pile of today's letters, its height telling how many
        val pile = letters.coerceIn(0, 4)
        val colors = intArrayOf(rgb(0xf8eed4), rgb(0xdce8f0), rgb(0xf4dcd4), rgb(0xecdcb6), rgb(0xf8eed4), rgb(0xf6dc84))
        if (pile > 0) {
            for (i in 0 until pile) Props.envelope(b, 73 + (i % 2) * 2, 140 - i * 3, 40, 8, colors[i])
            // string tied round the stack, only as tall as the stack
            val top = pileTop()
            b.r(92, top, 2, 148 - top, rgb(0x8a5a2a))
            for (i in 0 until pile) b.r(73 + (i % 2) * 2, 140 - i * 3 + 4, 40, 1, rgb(0x8a5a2a))
        } else {
            Props.envelope(b, 76, 140, 36, 8, rgb(0xecdcb6))
        }
        if (e.has(Look.APPLES) || e.has(Look.HARVEST)) for ((x, y) in listOf(116 to 142, 120 to 140, 118 to 144)) b.ball(x, y, 2, R.apple, rgb(0x2a0808))
        if (e.has(Look.MASLENITSA)) { b.vol(112, 140, 14, 5, ell(7.0, 2.5, 7.0, 2.5), { _, v -> .7 - v * .1 }, R.honey, rgb(0x5a3006)) }
        // postal scale
        b.vol(124, 136, 24, 8, { _, _ -> true }, { u, v -> .7 - v * .06 - u * .008 }, R.wood, rgb(0x1e100a))
        b.r(134, 124, 4, 12, rgb(0x9a6a1c)); b.r(135, 124, 1, 12, rgb(0xe8bf58))
        b.ball(136, 128, 6, R.cream, rgb(0x3e270c))
        b.line(136, 128, 139, 124, rgb(0xa33a2c))
        b.vol(126, 116, 20, 3, { _, _ -> true }, { _, v -> .85 - v * .25 }, R.brass, rgb(0x3e270c))
        b.vol(130, 110, 12, 6, { _, _ -> true }, { u, _ -> .7 - u * .02 }, R.paper, rgb(0x3a2a1a))
        b.line(136, 110, 136, 116, rgb(0x7a4a2a))
        // ink pad and rubber stamp
        b.vol(150, 140, 18, 5, { _, _ -> true }, { _, v -> .6 - v * .1 }, R.coat, rgb(0x06080e))
        b.r(152, 141, 14, 2, rgb(0x141c34))
        b.r(156, 131, 6, 3, rgb(0x1e2a4a)); b.r(158, 126, 2, 5, rgb(0x8e5a34)); b.ball(159, 124, 3, R.wood, rgb(0x1e100a))
    }

    /** The y of the top envelope on the desk (one lies there even when the bag is empty). */
    private fun pileTop() = 140 - (letters.coerceIn(1, 4) - 1) * 3

    /** A wall lamp by the clock, lit at dusk. */
    private fun lamp(b: Buf) {
        b.r(70, 44, 2, 8, rgb(0x2a1a10))
        b.vol(64, 50, 14, 8, { u, v -> kotlin.math.abs(u - 6.5) <= 3 + v * .5 }, { u, _ -> .7 - u * .03 }, R.lampG, rgb(0x08140c))
        b.r(65, 57, 12, 1, rgb(0xfff0b0))
        b.glow(70, 64, 110, rgb(0xffc060), .42f, 7)
        b.glow(70, 60, 30, rgb(0xfff0b0), .3f, 5)
    }

    /** A note floating up beside the clock for each strike, left and right in turn. */
    private fun chimeNotes(b: Buf, striking: Int) {
        for (k in 0 until strikes) {
            val age = striking - k * STRIKE_TICKS
            if (age !in 0 until 16) continue
            val x = if (k % 2 == 0) 73 else 106
            val y = 24 - age
            val a = (1f - age / 16f).coerceIn(0f, 1f)
            val dx = (sin(age * .6 + k) * 1.2).roundToInt()
            // brass, with a dark edge underneath so it reads on the pale wall
            for ((u, v) in NOTE) { b.p(x + u + dx + 1, y + v + 1, rgb(0x3a2214), a * .6f); b.p(x + u + dx, y + v, rgb(0xc8952e), a) }
        }
    }

    override fun anim(b: Buf, t: Int) {
        val wait = Art.still
        spot(Toy.CALENDAR, CAL_X - 1, CAL_Y - 9, 15, 37)
        val calendar = age(Toy.CALENDAR, t)
        if (calendar >= 0 && !tearing) peek(b, calendar)
        else if (calendar < 0 && !torn && !wait) stir(b, t)
        // pendulum, and the clock cat's eyes swinging with it; striking the hour, both swing wide and quick
        spot(Toy.CLOCK, 80, 7, 25, 74)
        val striking = age(Toy.CLOCK, t)
        val swing = if (striking >= 0) .32 + .22 * minOf(striking / 4.0, left(Toy.CLOCK, t) / 6.0, 1.0) else .32
        // At rest it swings in step with the ticking heard (or its own time when silent): a beat at each end.
        val beat = if (striking >= 0 || Art.still) null else (app.lipovka.ui.Ambience.clockMs() ?: (System.nanoTime() / 1_000_000))
        val pace = if (striking >= 0) .9 else .5
        val phase = if (beat != null) cos(PI * (beat % (2L * app.lipovka.ui.Ambience.BEAT_MS)) / app.lipovka.ui.Ambience.BEAT_MS) else sin(t * pace)
        val an = phase * swing
        val ex = 92 + sin(an) * 28
        val ey = 42 + cos(an) * 28
        b.line(92.0, 42.0, ex, ey, rgb(0x9a6a1c))
        b.ball(ex.roundToInt(), ey.roundToInt(), 3, R.brass, rgb(0x3e270c))
        val eo = (phase * (if (striking >= 0) 1.4 else 1.0)).roundToInt()
        b.p(89 + eo, 25, rgb(0x1e100a)); b.p(95 + eo, 25, rgb(0x1e100a))
        if (striking >= 0) chimeNotes(b, striking)
        for ((x, y) in listOf(86 to 62, 98 to 70)) {
            b.line(x, 42, x, y, rgb(0x8e857a))
            b.vol(x - 2, y, 5, 9, ell(2.5, 4.5, 2.5, 4.5), { u, _ -> .6 - u * .08 }, R.brass, rgb(0x2a170e))
            var j = 1
            while (j < 8) { b.p(x - 1 + if (j % 4 != 0) 1 else 0, y + j, rgb(0x6a4614)); j += 2 }
        }
        // the hot plate glowing
        for (i in 0 until 5) {
            val f = .5 + .5 * sin(t * .9 + i * 1.7)
            b.r(10 + i * 5, 134, 3, 3, if (f > .6) rgb(0xf8c050) else if (f > .25) rgb(0xe07a28) else rgb(0xa03a14))
        }
        b.glow(22, 136, 16, rgb(0xff9a40), (.18 + .06 * sin(t * .7)).toFloat(), 4)
        kettleSteam(b, 5, 99, 1.0, t, 38, 108, 6, 20, .8f)
        Props.steam(b, 50, 130, t + 4, 4, 12, .55f)
        // weather in the window
        Air.clouds(b, wx, wy, ww, 30, t, e, if (e.sky == Sky.CLEAR) 1 else 3) { x, y -> skyShows(x, y) }
        Air.precip(b, e, t, wx, wy, ww, wh, .8, still = wait) { x, y -> outShows(x, y) }
        Air.glassDrops(b, e, t, wx, wy, ww, wh) { x, y -> outShows(x, y) }
        Air.fog(b, e, t, wx, wy + 20, ww, wh - 20, .45f) { x, y -> outShows(x, y) }
        if (e.phase.dark && !e.sky.grey) Air.stars(b, wx, wy, ww, 28, t, 10) { x, y -> skyShows(x, y) && !(x in wx + 36..wx + 44 && y in wy + 10..wy + 18) }
        // dust in the sunbeam
        if (sunny) for (i in 0 until 34) {
            val x = (wx + 10 + (rnd(i) * 120 + t * .18 * (.5 + rnd(i + 9))) % 120).roundToInt()
            val y = (wy + 10 + (rnd(i + 40) * 120 + sin(t * .08 + i) * 4 + t * .05) % 120).roundToInt()
            if (inBeam(x, y) && (t + i) % 9 > 1) b.p(x, y, rgb(0xfff8e0), .75f)
        }
        if (dog) dog(b, 16, 192, t)
        // the cat asleep on the letters (or on the desk when there are none)
        // the cat lies right on top of the stack: its belly (row 25 of the sprite) on the top envelope
        val catY = pileTop() - 24
        cat(b, 72, catY, t)
        if (dim > .3f) {
            b.glow(70, 64, 18, rgb(0xfff0b0), (.05 + .03 * sin(t * .6)).toFloat(), 3)
        }
        purrHearts(b, t)
        if (e.festive) twinkle(b, t)
        if (calendar >= 0 && tearing) fallingSheet(b, calendar)
    }
}

/** Ticks between the stirrings of yesterday's sheet (about four seconds), and how its corner lifts each time. */
private const val STIR_EVERY = 36
private val STIR_LIFTS = intArrayOf(1, 2, 2, 3, 2, 1, 1)

/** Where the calendar's sheet sits on the wall, and how tall it is. */
private const val CAL_X = 106
private const val CAL_Y = 24
private const val PAGE_H = 19

/** The 3×5 digits again, for the calendar's big day (here and in [CalendarScene]). */
internal val BIG = mapOf(
    '0' to "111101101101111", '1' to "010110010010111", '2' to "111001111100111", '3' to "111001111001111",
    '4' to "101101111001001", '5' to "111100111001111", '6' to "111100111101111", '7' to "111001010010010",
    '8' to "111101111101111", '9' to "111101111001111",
)

/** A little quaver: stem, flag and head. */
private val NOTE = listOf(2 to 0, 3 to 0, 2 to 1, 4 to 1, 2 to 2, 4 to 2, 2 to 3, 2 to 4, 0 to 4, 1 to 4, 0 to 5, 1 to 5, 2 to 5)
