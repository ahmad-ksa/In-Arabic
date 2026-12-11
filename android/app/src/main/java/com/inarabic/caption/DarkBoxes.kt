package com.inarabic.caption

/**
 * The game's dark boxes (a place or a task on the map: «Janjak's Garage», «Speak with Tyrone»; a Tip), in pixels
 * only (no Android), so it is tested on real pictures of the game.
 *
 * The picture in cells of 8 px: a cell is dark if most of it is (letters are thin: a cell with a word in it stays
 * dark). A box is a block of dark cells of one colour that fills its own rectangle and touches no side of the picture
 * (the band of tabs at the top does; the sea, not square, does not fill its rectangle).
 *
 * A box is see-through: on the night map, the dark sea or a dark shadow next to it is nearly its colour, and the
 * colour alone joined them into one shape that was no box (nothing was translated at night). What tells them apart
 * is the box's straight side: a long line along which the dark changes (not letters: short, and bright). Cells on
 * such a line join nothing; a line across a box (a divider: «SECURITY», «TAKE VALUE») cuts it into pieces one over
 * the other with the same sides, put back together.
 */
object DarkBoxes
{
	private const val CELL = 8
	/** a line: this long (px), at least 3/4 of it a change of the dark */
	private const val LINE = 32

	/** [px] the picture (ARGB, [width] wide, [height] high; only its rows above [bottom] are read). Each box: left,
	 * top, right, bottom, 0..1 of the picture */
	fun find(px: IntArray, width: Int, height: Int, bottom: Int): List<FloatArray>
	{
		val cw = width / CELL; val ch = minOf(bottom, height) / CELL
		if(cw < 8 || ch < 4) return emptyList()
		val w = cw * CELL; val h = ch * CELL
		val lum = IntArray(w * h)
		for(y in 0 until h) for(x in 0 until w)
		{
			val c = px[y * width + x]
			lum[y * w + x] = (299 * ((c shr 16) and 255) + 587 * ((c shr 8) and 255) + 114 * (c and 255)) / 1000
		}
		val wall = walls(lum, w, h)
		val wallCell = BooleanArray(cw * ch)
		for(y in 0 until h) for(x in 0 until w) if(wall[y * w + x]) wallCell[(y / CELL) * cw + x / CELL] = true

		// 4 × 4 points of each cell; a cell's colour: its dark points' average
		val count = IntArray(cw * ch)
		val rs = IntArray(cw * ch); val gs = IntArray(cw * ch); val bs = IntArray(cw * ch)
		for(cy in 0 until ch) for(sy in 0 until 4) for(cx in 0 until cw) for(sx in 0 until 4)
		{
			val y = cy * CELL + sy * 2 + 1; val x = cx * CELL + sx * 2 + 1
			if(lum[y * w + x] >= 110) continue
			val c = px[y * width + x]
			val i = cy * cw + cx
			count[i]++; rs[i] += (c shr 16) and 255; gs[i] += (c shr 8) and 255; bs[i] += c and 255
		}
		val dark0 = BooleanArray(cw * ch) { count[it] >= 7 }
		val dark = BooleanArray(cw * ch) { dark0[it] && !wallCell[it] }
		// next cells join only when their colours are close (a tip over a dark painting stays apart from it)
		fun near(i: Int, j: Int): Boolean
		{
			val ni = count[i]; val nj = count[j]
			return kotlin.math.abs(rs[i] / ni - rs[j] / nj) < 20 && kotlin.math.abs(gs[i] / ni - gs[j] / nj) < 20 && kotlin.math.abs(bs[i] / ni - bs[j] / nj) < 20
		}

		// the blocks of dark cells (x0, y0, x1, y1 in cells, and how many cells)
		val seen = BooleanArray(cw * ch)
		val stack = IntArray(cw * ch)
		val pieces = ArrayList<IntArray>()
		for(start in dark.indices)
		{
			if(!dark[start] || seen[start]) continue
			var top = 0; var n = 0
			var x0 = cw; var x1 = -1; var y0 = ch; var y1 = -1
			stack[top++] = start; seen[start] = true
			while(top > 0)
			{
				val i = stack[--top]; n++
				val x = i % cw; val y = i / cw
				x0 = minOf(x0, x); x1 = maxOf(x1, x); y0 = minOf(y0, y); y1 = maxOf(y1, y)
				fun push(j: Int) { if(dark[j] && !seen[j] && near(i, j)) { seen[j] = true; stack[top++] = j } }
				if(x > 0) push(i - 1); if(x < cw - 1) push(i + 1); if(y > 0) push(i - cw); if(y < ch - 1) push(i + cw)
			}
			val bw = x1 - x0 + 1
			if(x0 == 0 || x1 == cw - 1 || y0 == 0) continue
			if(bw < cw * 0.08f || bw > cw * 0.9f) continue
			pieces += intArrayOf(x0, y0, x1, y1, n)
		}
		// pieces of one box (a divider across it): one under the other, with the same sides
		val boxes = ArrayList<IntArray>()
		for(p in pieces.sortedBy { it[1] })
		{
			val o = boxes.firstOrNull { o -> kotlin.math.abs(o[0] - p[0]) <= 2 && kotlin.math.abs(o[2] - p[2]) <= 2 && p[1] - o[3] <= 3 }
			if(o == null) { boxes += p.copyOf(); continue }
			o[0] = minOf(o[0], p[0]); o[2] = maxOf(o[2], p[2]); o[3] = maxOf(o[3], p[3]); o[4] += p[4]
		}
		val out = ArrayList<FloatArray>()
		for(b in boxes)
		{
			val (x0, y0, x1, y1) = b
			val bw = x1 - x0 + 1; val bh = y1 - y0 + 1
			if(bh < 4) continue
			// it fills its rectangle (the cells on its lines aside)
			var lines = 0
			for(y in y0..y1) for(x in x0..x1) if(wallCell[y * cw + x] && dark0[y * cw + x]) lines++
			if(b[4] * 5 < (bw * bh - lines) * 4) continue
			out += floatArrayOf(x0 * CELL / width.toFloat(), y0 * CELL / height.toFloat(), (x1 + 1) * CELL / width.toFloat(), (y1 + 1) * CELL / height.toFloat())
		}
		return out
	}

	/** the pixels on a straight line along which the dark changes (a box's side): across it, 4 px apart, a change of
	 * 8..35 between two dark points, and so for at least 3/4 of [LINE] px along it */
	private fun walls(lum: IntArray, w: Int, h: Int): BooleanArray
	{
		fun change(a: Int, b: Int): Boolean { val d = kotlin.math.abs(a - b); return d in 8..35 && maxOf(a, b) < 100 }
		val out = BooleanArray(w * h)
		// the changes along one line (n points; at(k): its k-th pixel's index; across(k): whether it changes there)
		val m = BooleanArray(maxOf(w, h)); val p = IntArray(maxOf(w, h) + 1); val q = IntArray(maxOf(w, h) + 1)
		fun line(n: Int, at: (Int) -> Int, across: (Int) -> Boolean)
		{
			for(k in 0 until n) { m[k] = across(k); p[k + 1] = p[k] + (if(m[k]) 1 else 0) }
			for(k in 0 until n)
			{
				val lo = (k - LINE / 2).coerceIn(0, n); val hi = (k + LINE / 2).coerceIn(0, n)
				q[k + 1] = q[k] + (if((p[hi] - p[lo]) * 4 >= LINE * 3) 1 else 0)
			}
			for(k in 0 until n)
			{
				if(!m[k]) continue
				val lo = (k - LINE / 2).coerceIn(0, n); val hi = (k + LINE / 2).coerceIn(0, n)
				if(q[hi] - q[lo] > 0) out[at(k)] = true
			}
		}
		// up and down (a box's left and right sides)
		for(x in 2 until w - 2) line(h, { y -> y * w + x }) { y -> change(lum[y * w + x + 2], lum[y * w + x - 2]) }
		// across (its top and bottom)
		for(y in 2 until h - 2) line(w, { x -> y * w + x }) { x -> change(lum[(y + 2) * w + x], lum[(y - 2) * w + x]) }
		return out
	}
}
