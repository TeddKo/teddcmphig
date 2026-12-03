import java.awt.AlphaComposite
import java.awt.Color
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.Area
import java.awt.geom.PathIterator
import java.awt.geom.Point2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Locale
import javax.imageio.ImageIO

/** build_icons.sh 에서 호출: VectorDrawable 생성 + 래스터 합성(마스크/평탄화/리사이즈) + ICO 작성. 인자: repoRoot rasterDir masterDir */
private const val S = 358.0
private const val R = 86.0
private const val D = 120.0
private const val K = 108.0 / 1024
private const val YB = 512 + D
private const val YM = 512.0
private const val YT = 512 - D
private lateinit var root: Path
private lateinit var ras: Path
private lateinit var master: Path

private fun tm(cy: Double) = AffineTransform(0.8660254, 0.5, -0.8660254, 0.5, 512.0, cy)

private fun tile(cy: Double): Shape =
    tm(cy).createTransformedShape(RoundRectangle2D.Double(-S / 2, -S / 2, S, S, 2 * R, 2 * R))

private fun gap(cy: Double): Shape {
    val g = 28.0
    val h = S + g
    return tm(cy).createTransformedShape(RoundRectangle2D.Double(-h / 2, -h / 2, h, h, 2 * (R + g / 2), 2 * (R + g / 2)))
}

private fun minus(a: Shape, b: Shape): Shape = Area(a).also { it.subtract(Area(b)) }

private fun n(v: Double): String {
    var s = String.format(Locale.ROOT, "%.2f", v)
    s = if (s.contains(".")) s.replace(Regex("0+$"), "").replace(Regex("\\.$"), "") else s
    return if (s == "-0") "0" else s
}

private fun pathData(sh: Shape): String {
    val b = StringBuilder()
    val c = DoubleArray(6)
    val it = sh.getPathIterator(AffineTransform.getScaleInstance(K, K))
    while (!it.isDone) {
        when (it.currentSegment(c)) {
            PathIterator.SEG_MOVETO -> b.append("M").append(n(c[0])).append(",").append(n(c[1]))
            PathIterator.SEG_LINETO -> b.append("L").append(n(c[0])).append(",").append(n(c[1]))
            PathIterator.SEG_QUADTO -> b.append("Q").append(n(c[0])).append(",").append(n(c[1])).append(" ").append(n(c[2])).append(",").append(n(c[3]))
            PathIterator.SEG_CUBICTO -> b.append("C").append(n(c[0])).append(",").append(n(c[1])).append(" ").append(n(c[2])).append(",").append(n(c[3])).append(" ").append(n(c[4])).append(",").append(n(c[5]))
            else -> b.append("Z")
        }
        it.next()
    }
    return b.toString()
}

/** 로컬 좌표(타일 변환 전)의 선형 그라디언트 -> 108 뷰포트 좌표 */
private fun grad(attr: String, t: AffineTransform?, x1: Double, y1: Double, x2: Double, y2: Double, stops: List<Pair<String, String>>): String {
    val p = Point2D.Double(x1, y1)
    val q = Point2D.Double(x2, y2)
    t?.transform(p, p)
    t?.transform(q, q)
    val b = StringBuilder(
        "    <aapt:attr name=\"android:$attr\">\n      <gradient android:type=\"linear\" android:startX=\"${n(p.x * K)}" +
            "\" android:startY=\"${n(p.y * K)}\" android:endX=\"${n(q.x * K)}\" android:endY=\"${n(q.y * K)}\">\n",
    )
    for ((offset, color) in stops) b.append("        <item android:offset=\"").append(offset).append("\" android:color=\"").append(color).append("\" />\n")
    return b.append("      </gradient>\n    </aapt:attr>\n").toString()
}

private fun path(sh: Shape, solid: String?, fillAlpha: Double, fillGrad: String?, strokeW: Double, strokeGrad: String?): String {
    val b = StringBuilder("  <path\n      android:pathData=\"${pathData(sh)}\"")
    if (solid != null) b.append("\n      android:fillColor=\"").append(solid).append("\"")
    if (fillAlpha < 1) b.append("\n      android:fillAlpha=\"").append(fillAlpha).append("\"")
    if (strokeW > 0) b.append("\n      android:strokeWidth=\"").append(n(strokeW * K)).append("\"")
    if (fillGrad == null && strokeGrad == null) return b.append(" />\n").toString()
    b.append(">\n")
    if (fillGrad != null) b.append(fillGrad)
    if (strokeGrad != null) b.append(strokeGrad)
    return b.append("  </path>\n").toString()
}

private fun vd(body: String) =
    "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n    xmlns:aapt=\"http://schemas.android.com/aapt\"\n" +
        "    android:width=\"108dp\"\n    android:height=\"108dp\"\n    android:viewportWidth=\"108\"\n    android:viewportHeight=\"108\">\n" + body + "</vector>\n"

private fun glass(cy: Double, op: Double): String =
    path(tile(cy + 18), "#FFFFFF", 0.12, null, 0.0, null) +
        path(
            tile(cy), "#FFFFFF", op, null, 7.0,
            grad("strokeColor", tm(cy), -180.0, -180.0, 180.0, 180.0, listOf("0" to "#F2FFFFFF", "0.5" to "#40FFFFFF", "1" to "#B3FFFFFF")),
        )

private fun fg(dark: Boolean): String {
    val hue = if (dark) {
        listOf("0" to "#0FA3B1", "0.35" to "#5DB83A", "0.65" to "#E09A1A", "1" to "#E03A66")
    } else {
        listOf("0" to "#14C8D8", "0.35" to "#7BE04A", "0.65" to "#FFB627", "1" to "#FF4F7B")
    }
    return path(tile(YB + 22), "#000000", 0.25, null, 0.0, null) +
        path(tile(YB), null, 1.0, grad("fillColor", tm(YB), -S / 2, S / 2, S / 2, -S / 2, hue), 0.0, null) +
        glass(YM, if (dark) 0.16 else 0.22) + glass(YT, if (dark) 0.22 else 0.30)
}

private fun bg(dark: Boolean): String {
    val st = if (dark) listOf("0" to "#0B1638", "1" to "#03050D") else listOf("0" to "#2A55D6", "1" to "#0C1A55")
    return path(Rectangle2D.Double(0.0, 0.0, 1024.0, 1024.0), null, 1.0, grad("fillColor", null, 204.8, 0.0, 819.2, 1024.0, st), 0.0, null)
}

private fun mono(): String {
    val a = Area(minus(tile(YB), gap(YM)))
    a.add(Area(minus(tile(YM), gap(YT))))
    a.add(Area(tile(YT)))
    return path(a, "#000000", 1.0, null, 0.0, null)
}

private fun write(p: Path, s: String) {
    Files.createDirectories(p.parent)
    Files.writeString(p, s)
}

private fun writeVectors() {
    val res = root.resolve("sample/androidApp/src/main/res")
    write(res.resolve("drawable/ic_launcher_background.xml"), vd(bg(false)))
    write(res.resolve("drawable/ic_launcher_foreground.xml"), vd(fg(false)))
    write(res.resolve("drawable/ic_launcher_monochrome.xml"), vd(mono()))
    write(res.resolve("drawable-night/ic_launcher_background.xml"), vd(bg(true)))
    write(res.resolve("drawable-night/ic_launcher_foreground.xml"), vd(fg(true)))
    val ad = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<adaptive-icon xmlns:android=\"http://schemas.android.com/apk/res/android\">\n" +
        "    <background android:drawable=\"@drawable/ic_launcher_background\" />\n    <foreground android:drawable=\"@drawable/ic_launcher_foreground\" />\n" +
        "    <monochrome android:drawable=\"@drawable/ic_launcher_monochrome\" />\n</adaptive-icon>\n"
    write(res.resolve("mipmap-anydpi-v26/ic_launcher.xml"), ad)
    write(res.resolve("mipmap-anydpi-v26/ic_launcher_round.xml"), ad)
}

// ---- raster ----
private fun load(name: String): BufferedImage = ImageIO.read(ras.resolve(name).toFile())

/** 검정/흰 배경 렌더 2장에서 투명 배경 이미지 복원 */
private fun alpha(name: String): BufferedImage {
    val k = load("$name-k.svg.png")
    val w = load("$name-w.svg.png")
    val o = BufferedImage(k.width, k.height, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until o.height) for (x in 0 until o.width) {
        val pk = k.getRGB(x, y)
        val pw = w.getRGB(x, y)
        var out = 0
        var diff = 0.0
        for (s in 0 until 24 step 8) diff += ((pw shr s) and 255) - ((pk shr s) and 255)
        val al = Math.max(0.0, Math.min(1.0, 1 - diff / 765))
        if (al > 0.002) {
            out = Math.round(al * 255).toInt() shl 24
            for (s in 0 until 24 step 8) out = out or (Math.min(255L, Math.round(((pk shr s) and 255) / al)).toInt() shl s)
        }
        o.setRGB(x, y, out)
    }
    return o
}

private fun scale(src: BufferedImage, size: Int): BufferedImage {
    var cur = src
    while (cur.width > size) {
        var w = Math.max(size, cur.width / 2)
        if (cur.width < size * 2) w = size
        cur = draw(cur, w)
    }
    return if (cur.width == size) cur else draw(cur, size)
}

private fun draw(s: BufferedImage, w: Int): BufferedImage {
    val o = BufferedImage(w, w, BufferedImage.TYPE_INT_ARGB)
    val g = o.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
    g.drawImage(s, 0, 0, w, w, null)
    g.dispose()
    return o
}

/** art 를 canvas 중앙에 content 크기로 두고 라운드 사각형(radiusFrac, 1.0 이면 원 수준) 마스크 적용. 바깥은 투명 */
private fun masked(art: BufferedImage, canvas: Int, contentFrac: Double, radiusFrac: Double): BufferedImage {
    val ss = 4
    val c = canvas * ss
    val ct = Math.round(c * contentFrac).toInt()
    val off = (c - ct) / 2
    val hi = BufferedImage(c, c, BufferedImage.TYPE_INT_ARGB)
    val g = hi.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.fill(RoundRectangle2D.Double(off.toDouble(), off.toDouble(), ct.toDouble(), ct.toDouble(), ct * radiusFrac * 2, ct * radiusFrac * 2))
    g.composite = AlphaComposite.SrcIn
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
    g.drawImage(art, off, off, ct, ct, null)
    g.dispose()
    return scale(hi, canvas)
}

private fun flat(a: BufferedImage): BufferedImage {
    val o = BufferedImage(a.width, a.height, BufferedImage.TYPE_INT_RGB)
    val g = o.createGraphics()
    g.color = Color.BLACK
    g.fillRect(0, 0, o.width, o.height)
    g.drawImage(a, 0, 0, null)
    g.dispose()
    return o
}

private fun png(i: BufferedImage, p: Path) {
    Files.createDirectories(p.parent)
    ImageIO.write(i, "png", p.toFile())
}

private fun tinted(mono: BufferedImage): BufferedImage {
    val o = BufferedImage(1024, 1024, BufferedImage.TYPE_INT_RGB)
    val g = o.createGraphics()
    g.paint = GradientPaint(0f, 0f, Color(0x30, 0x30, 0x30), 1024f, 1024f, Color(0x0C, 0x0C, 0x0C))
    g.fillRect(0, 0, 1024, 1024)
    val w = BufferedImage(1024, 1024, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until 1024) for (x in 0 until 1024) w.setRGB(x, y, (mono.getRGB(x, y) and 0xFF000000.toInt()) or 0xFFFFFF)
    g.drawImage(w, 0, 0, null)
    g.dispose()
    return o
}

private fun ico(p: Path, art: BufferedImage, vararg sizes: Int) {
    val imgs = sizes.map { s ->
        val b = ByteArrayOutputStream()
        ImageIO.write(scale(art, s), "png", b)
        b.toByteArray()
    }
    val h = ByteBuffer.allocate(6 + 16 * sizes.size).order(ByteOrder.LITTLE_ENDIAN)
    h.putShort(0).putShort(1).putShort(sizes.size.toShort())
    var off = 6 + 16 * sizes.size
    for (i in sizes.indices) {
        val s = sizes[i]
        val dim = (if (s >= 256) 0 else s).toByte()
        h.put(dim).put(dim).put(0).put(0).putShort(1).putShort(32).putInt(imgs[i].size).putInt(off)
        off += imgs[i].size
    }
    val o = ByteArrayOutputStream()
    o.write(h.array())
    for (b in imgs) o.write(b)
    Files.createDirectories(p.parent)
    Files.write(p, o.toByteArray())
}

private fun writeRasters() {
    val full = load("full-1024.svg.png")
    val fullDark = load("full-1024-dark.svg.png")
    val and = root.resolve("sample/androidApp/src/main")
    val res = and.resolve("res")
    // Android 레거시(API 23-25): 키라인 안쪽 라운드 사각형 / 원
    val dens = listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")
    val px = listOf(48, 72, 96, 144, 192)
    for (i in 0 until 5) {
        png(masked(full, px[i], 0.92, 0.22), res.resolve("mipmap-${dens[i]}/ic_launcher.png"))
        png(masked(full, px[i], 0.96, 0.5), res.resolve("mipmap-${dens[i]}/ic_launcher_round.png"))
    }
    png(flat(scale(full, 512)), and.resolve("ic_launcher-playstore.png"))

    // iOS
    val set = root.resolve("sample/iosApp/iosApp/Assets.xcassets/AppIcon.appiconset")
    png(flat(full), set.resolve("AppIcon-1024.png"))
    png(flat(fullDark), set.resolve("AppIcon-1024-dark.png"))
    png(tinted(alpha("mono-1024")), set.resolve("AppIcon-1024-tinted.png"))
    write(
        set.resolve("Contents.json"),
        """
        {
          "images" : [
            { "filename" : "AppIcon-1024.png", "idiom" : "universal", "platform" : "ios", "size" : "1024x1024" },
            { "appearances" : [ { "appearance" : "luminosity", "value" : "dark" } ], "filename" : "AppIcon-1024-dark.png", "idiom" : "universal", "platform" : "ios", "size" : "1024x1024" },
            { "appearances" : [ { "appearance" : "luminosity", "value" : "tinted" } ], "filename" : "AppIcon-1024-tinted.png", "idiom" : "universal", "platform" : "ios", "size" : "1024x1024" }
          ],
          "info" : { "author" : "xcode", "version" : 1 }
        }
        """.trimIndent() + "\n",
    )
    write(set.parent.resolve("Contents.json"), "{\n  \"info\" : { \"author\" : \"xcode\", \"version\" : 1 }\n}\n")
    val ic = root.resolve("sample/iosApp/IconComposer")
    for (s in listOf("bg-1024", "bg-1024-dark", "fg-1024-ios", "fg-1024-dark", "fg-1024")) {
        png(if (s.startsWith("bg")) flat(load("$s.svg.png")) else alpha(s), ic.resolve("$s.png"))
        Files.copy(master.resolve("$s.svg"), ic.resolve("$s.svg"), StandardCopyOption.REPLACE_EXISTING)
    }

    // Desktop: macOS 스타일(824/1024 + 라운드 사각형) iconset, Windows/Linux 는 캔버스 가득 라운드 사각형
    val iconset = ras.resolve("icon.iconset")
    val mac = masked(full, 1024, 824.0 / 1024, 0.2237)
    for ((base, mul) in listOf(16 to 1, 16 to 2, 32 to 1, 32 to 2, 128 to 1, 128 to 2, 256 to 1, 256 to 2, 512 to 1, 512 to 2)) {
        png(scale(mac, base * mul), iconset.resolve("icon_${base}x$base" + (if (mul == 2) "@2x" else "") + ".png"))
    }
    val rounded = masked(full, 1024, 1.0, 0.2237)
    val dk = root.resolve("sample/composeApp")
    png(scale(rounded, 512), dk.resolve("icons/icon.png"))
    ico(dk.resolve("icons/icon.ico"), rounded, 16, 24, 32, 48, 64, 128, 256)
    png(scale(rounded, 256), dk.resolve("src/desktopMain/resources/icon.png"))

    // Web
    val web = dk.resolve("src/wasmJsMain/resources")
    ico(web.resolve("favicon.ico"), rounded, 16, 32, 48)
    png(flat(scale(full, 180)), web.resolve("apple-touch-icon.png"))
    png(scale(rounded, 192), web.resolve("icon-192.png"))
    png(scale(rounded, 512), web.resolve("icon-512.png"))
    png(flat(scale(full, 512)), web.resolve("icon-maskable-512.png"))
    val svg = Files.readString(master.resolve("full-1024.svg"))
        .replace("<defs>", "<defs><clipPath id=\"m\"><rect width=\"1024\" height=\"1024\" rx=\"229\"/></clipPath>")
        .replace("</defs>", "</defs><g clip-path=\"url(#m)\">").replace("</svg>", "</g></svg>")
    write(web.resolve("favicon.svg"), svg)
    write(
        web.resolve("manifest.webmanifest"),
        """
        {
          "name": "teddcmphig",
          "short_name": "teddcmphig",
          "start_url": ".",
          "display": "standalone",
          "background_color": "#0C1A55",
          "theme_color": "#0C1A55",
          "icons": [
            { "src": "icon-192.png", "sizes": "192x192", "type": "image/png", "purpose": "any" },
            { "src": "icon-512.png", "sizes": "512x512", "type": "image/png", "purpose": "any" },
            { "src": "icon-maskable-512.png", "sizes": "512x512", "type": "image/png", "purpose": "maskable" }
          ]
        }
        """.trimIndent() + "\n",
    )
}

fun main(a: Array<String>) {
    System.setProperty("java.awt.headless", "true")
    root = Path.of(a[0])
    ras = Path.of(a[1])
    master = Path.of(a[2])
    writeVectors()
    writeRasters()
}
