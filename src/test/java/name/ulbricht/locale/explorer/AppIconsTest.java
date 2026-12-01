package name.ulbricht.locale.explorer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// Checks the icons written by `tools/IconGenerator.java` and the icon list the windows get.
class AppIconsTest {

    private static final Path PACKAGING = Path.of("src/packaging");
    private static final List<Integer> WINDOW_SIZES = List.of(16, 20, 24, 32, 40, 48, 64, 128, 256);

    /// The application module does not read `java.desktop`, which the tests need for `ImageIO`.
    @BeforeAll
    static void readImageIo() {
        AppIconsTest.class.getModule().addReads(ModuleLayer.boot().findModule("java.desktop").orElseThrow());
    }

    @Test
    void windowsGetEverySize() {
        assertEquals(WINDOW_SIZES, AppIcons.SIZES);
        final var resources = AppIcons.resources();
        assertEquals(WINDOW_SIZES.size(), resources.size());
        for (var i = 0; i < WINDOW_SIZES.size(); i++) {
            assertTrue(resources.get(i).getPath().endsWith("/icons/app-" + WINDOW_SIZES.get(i) + ".png"),
                    resources.get(i).toString());
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {16, 20, 24, 32, 40, 48, 64, 128, 256})
    void windowIconDecodesWithItsSize(final int size) throws IOException {
        final var resource = AppIcons.class.getResource("icons/app-" + size + ".png");
        assertNotNull(resource, "app-" + size + ".png");
        final var image = ImageIO.read(resource);
        assertNotNull(image, "app-" + size + ".png");
        assertEquals(size, image.getWidth());
        assertEquals(size, image.getHeight());
    }

    @Test
    void windowsIconContainsItsSizes() throws IOException {
        final var buffer = ByteBuffer.wrap(Files.readAllBytes(PACKAGING.resolve("windows/locale-explorer.ico")))
                .order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(0, buffer.getShort(0));
        assertEquals(1, buffer.getShort(2));
        final var count = buffer.getShort(4);
        final var sizes = new int[count];
        for (var i = 0; i < count; i++) {
            final var entry = 6 + 16 * i;
            final var width = Byte.toUnsignedInt(buffer.get(entry));
            final var height = Byte.toUnsignedInt(buffer.get(entry + 1));
            assertEquals(width, height);
            sizes[i] = width == 0 ? 256 : width;
            assertEquals(sizes[i], pngSize(buffer, buffer.getInt(entry + 12)));
        }
        assertArrayEquals(new int[] {16, 20, 24, 32, 40, 48, 64, 256}, sizes);
    }

    @Test
    void linuxIconIs256Pixels() throws IOException {
        final var image = ImageIO.read(PACKAGING.resolve("linux/locale-explorer.png").toFile());
        assertNotNull(image);
        assertEquals(256, image.getWidth());
        assertEquals(256, image.getHeight());
    }

    @Test
    void macosIconContainsItsSizes() throws IOException {
        final var bytes = Files.readAllBytes(PACKAGING.resolve("macos/locale-explorer.icns"));
        final var buffer = ByteBuffer.wrap(bytes);
        assertEquals("icns", new String(bytes, 0, 4, StandardCharsets.US_ASCII));
        assertEquals(bytes.length, buffer.getInt(4));
        final var types = new ArrayList<String>();
        final var sizes = new ArrayList<Integer>();
        var offset = 8;
        while (offset < bytes.length) {
            types.add(new String(bytes, offset, 4, StandardCharsets.US_ASCII));
            sizes.add(pngSize(buffer, offset + 8));
            offset += buffer.getInt(offset + 4);
        }
        assertEquals(bytes.length, offset);
        assertEquals(List.of("icp4", "icp5", "icp6", "ic07", "ic08", "ic09", "ic10"), types);
        assertEquals(List.of(16, 32, 64, 128, 256, 512, 1024), sizes);
    }

    /// Reads the size of a square PNG image from its header.
    private static int pngSize(final ByteBuffer buffer, final int offset) {
        final var signature = new byte[8];
        buffer.get(offset, signature);
        assertArrayEquals(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'}, signature,
                Arrays.toString(signature));
        final var header = buffer.duplicate().order(ByteOrder.BIG_ENDIAN);
        final var width = header.getInt(offset + 16);
        final var height = header.getInt(offset + 20);
        assertEquals(width, height);
        return width;
    }
}
