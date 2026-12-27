import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

/// Draws the application icon of the Locale Explorer: a white globe on a blue rounded square, with
/// an amber "Aa" badge from 32 pixels on.
///
/// Run from the project root with `java tools/IconGenerator.java` (JDK 27). It overwrites the
/// window icons `app-<size>.png` and the jpackage icons for Windows (`.ico`), Linux (`.png`) and
/// macOS (`.icns`). Every size is drawn separately at its own resolution with Java2D.
///
/// The letters of the badge are drawn as geometric strokes, not with a font, so the output is the same on
/// every system.
public final class IconGenerator {

    private static final Path WINDOW_ICONS = Path.of("src/main/resources/name/ulbricht/locale/explorer/icons");
    private static final Path WINDOWS_ICON = Path.of("src/packaging/windows/locale-explorer.ico");
    private static final Path LINUX_ICON = Path.of("src/packaging/linux/locale-explorer.png");
    private static final Path MACOS_ICON = Path.of("src/packaging/macos/locale-explorer.icns");

    private static final Color BLUE = new Color(0x2F6FBF);
    private static final Color AMBER = new Color(0xF2A93B);
    private static final Color DARK = new Color(0x3D2600);

    private static final int[] WINDOW_SIZES = {16, 20, 24, 32, 40, 48, 64, 128, 256};
    private static final int[] ICO_SIZES = {16, 20, 24, 32, 40, 48, 64, 256};
    private static final int LINUX_SIZE = 256;
    private static final int[] ICNS_SIZES = {16, 32, 64, 128, 256, 512, 1024};
    private static final String[] ICNS_TYPES = {"icp4", "icp5", "icp6", "ic07", "ic08", "ic09", "ic10"};

    private IconGenerator() {
    }

    /// Writes all icon files.
    ///
    /// @param args not used
    /// @throws IOException if a file cannot be written
    public static void main(final String[] args) throws IOException {
        for (final var size : WINDOW_SIZES) {
            writePng(WINDOW_ICONS.resolve("app-" + size + ".png"), size);
        }
        writeIco(WINDOWS_ICON, ICO_SIZES);
        writePng(LINUX_ICON, LINUX_SIZE);
        writeIcns(MACOS_ICON, ICNS_SIZES, ICNS_TYPES);
    }

    /// Draws the motif onto a transparent square canvas.
    ///
    /// @param g the graphics of the canvas, with antialiasing on
    /// @param size the width and height of the canvas in pixels
    private static void draw(final Graphics2D g, final int size) {
        final var withBadge = size >= 32;
        drawBackground(g, size);
        drawGlobe(g, size, withBadge);
        if (withBadge) {
            drawBadge(g, size);
        }
    }

    private static void drawBackground(final Graphics2D g, final int size) {
        final var inset = size * 0.03;
        final var corner = size * 0.24;
        g.setColor(BLUE);
        g.fill(new RoundRectangle2D.Double(inset, inset, size - 2 * inset, size - 2 * inset, corner, corner));
    }

    /// Draws the globe: outline, meridian and equator. If there is a badge, the globe is smaller, off
    /// center and has two more parallels.
    private static void drawGlobe(final Graphics2D g, final int size, final boolean withBadge) {
        final var diameter = withBadge ? size * 0.60 : size * 0.70;
        final var x = withBadge ? size * 0.12 : (size - diameter) / 2;
        final var y = x;
        final var outline = new Ellipse2D.Double(x, y, diameter, diameter);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke((float) Math.max(1.0, size * 0.055), BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND));
        g.draw(outline);
        g.draw(new Ellipse2D.Double(x + diameter * 0.30, y, diameter * 0.40, diameter));
        g.draw(new Line2D.Double(x, y + diameter / 2, x + diameter, y + diameter / 2));
        if (withBadge) {
            final var clip = g.getClip();
            g.clip(outline);
            g.draw(new Line2D.Double(x, y + diameter * 0.25, x + diameter, y + diameter * 0.25));
            g.draw(new Line2D.Double(x, y + diameter * 0.75, x + diameter, y + diameter * 0.75));
            g.setClip(clip);
        }
    }

    /// Draws the badge: "Aa" on an amber rounded rectangle in the lower right corner.
    private static void drawBadge(final Graphics2D g, final int size) {
        final var width = size * 0.50;
        final var height = size * 0.36;
        final var left = size - width - size * 0.07;
        final var top = size - height - size * 0.07;
        final var badge = new RoundRectangle2D.Double(left, top, width, height, height * 0.5, height * 0.5);
        g.setColor(AMBER);
        g.fill(badge);
        g.setColor(BLUE);
        g.setStroke(new BasicStroke((float) Math.max(1.0, size * 0.025)));
        g.draw(badge);

        // centered; the letters are about 1.4 times as wide as high, plus the stroke
        final var capHeight = height * 0.56;
        final var stroke = capHeight * 0.17;
        final var textWidth = capHeight * 1.38 + stroke;
        g.setColor(DARK);
        g.setStroke(new BasicStroke((float) stroke, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        drawLetters(g, left + (width - textWidth) / 2 + stroke / 2, top + (height - capHeight) / 2, capHeight);
    }

    /// Draws "Aa" as strokes, without a font.
    ///
    /// @param g the graphics, with color and stroke set
    /// @param x the left end of the capital A
    /// @param y the top of the capital A
    /// @param capHeight the height of the capital A
    private static void drawLetters(final Graphics2D g, final double x, final double y, final double capHeight) {
        final var baseline = y + capHeight;

        // capital A: two legs and the crossbar
        final var capitalA = new Path2D.Double();
        capitalA.moveTo(x, baseline);
        capitalA.lineTo(x + capHeight * 0.31, y);
        capitalA.lineTo(x + capHeight * 0.62, baseline);
        capitalA.moveTo(x + capHeight * 0.14, y + capHeight * 0.64);
        capitalA.lineTo(x + capHeight * 0.48, y + capHeight * 0.64);
        g.draw(capitalA);

        // small a: round bowl with a stem on the right
        final var bowlWidth = capHeight * 0.50;
        final var bowlHeight = capHeight * 0.62;
        final var bowlLeft = x + capHeight * 0.80;
        g.draw(new Ellipse2D.Double(bowlLeft, baseline - bowlHeight, bowlWidth, bowlHeight));
        g.draw(new Line2D.Double(bowlLeft + bowlWidth, y + capHeight * 0.34, bowlLeft + bowlWidth, baseline));
    }

    /// Writes the icon in one size as a PNG file.
    ///
    /// @param file the file to write
    /// @param size the width and height in pixels
    /// @throws IOException if the file cannot be written
    private static void writePng(final Path file, final int size) throws IOException {
        write(file, png(size));
    }

    /// Writes a Windows ICO file whose entries are PNG images (supported since Windows Vista).
    ///
    /// @param file the file to write
    /// @param sizes the sizes of the entries in pixels, at most 256
    /// @throws IOException if the file cannot be written
    private static void writeIco(final Path file, final int[] sizes) throws IOException {
        final var pngs = new byte[sizes.length][];
        var total = 6 + 16 * sizes.length;
        for (var i = 0; i < sizes.length; i++) {
            pngs[i] = png(sizes[i]);
            total += pngs[i].length;
        }
        final var buffer = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putShort((short) 0).putShort((short) 1).putShort((short) sizes.length);
        var offset = 6 + 16 * sizes.length;
        for (var i = 0; i < sizes.length; i++) {
            // a width and height of 0 stand for 256 pixels
            final var dimension = (byte) (sizes[i] >= 256 ? 0 : sizes[i]);
            buffer.put(dimension).put(dimension).put((byte) 0).put((byte) 0);
            buffer.putShort((short) 1).putShort((short) 32);
            buffer.putInt(pngs[i].length).putInt(offset);
            offset += pngs[i].length;
        }
        for (final var png : pngs) {
            buffer.put(png);
        }
        write(file, buffer.array());
    }

    /// Writes a macOS ICNS file whose entries are PNG images.
    ///
    /// @param file the file to write
    /// @param sizes the sizes of the entries in pixels
    /// @param types the ICNS entry type of each size
    /// @throws IOException if the file cannot be written
    private static void writeIcns(final Path file, final int[] sizes, final String[] types) throws IOException {
        final var entries = new ByteArrayOutputStream();
        for (var i = 0; i < sizes.length; i++) {
            final var png = png(sizes[i]);
            entries.write(types[i].getBytes(StandardCharsets.US_ASCII));
            entries.write(ByteBuffer.allocate(4).putInt(8 + png.length).array());
            entries.write(png);
        }
        final var content = new ByteArrayOutputStream();
        content.write("icns".getBytes(StandardCharsets.US_ASCII));
        content.write(ByteBuffer.allocate(4).putInt(8 + entries.size()).array());
        entries.writeTo(content);
        write(file, content.toByteArray());
    }

    /// Draws the icon in one size and encodes it as PNG.
    ///
    /// @param size the width and height in pixels
    /// @return the PNG data
    private static byte[] png(final int size) {
        final var image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        final var g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            draw(g, size);
        } finally {
            g.dispose();
        }
        final var bytes = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", bytes);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private static void write(final Path file, final byte[] content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.write(file, content);
    }
}
