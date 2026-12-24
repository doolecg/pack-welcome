package dev.packwelcome;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

public record PngFile(String name, byte[] bytes, int width, int height) {
    private static final long MAX_BYTES = 8 * 1024 * 1024;
    private static final int MAX_SIDE = 4096;
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_][A-Za-z0-9_.-]{0,63}\\.png", Pattern.CASE_INSENSITIVE);
    private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    static boolean validName(String name) {
        return NAME.matcher(name).matches() && !name.contains("..");
    }

    public static PngFile read(Path folder, String name) {
        Path file = folder.resolve(name);

        try {
            if (!Files.isRegularFile(file)) {
                PackWelcome.LOGGER.warn("Image {} is not in {}, so it is not shown", name, folder);
                return null;
            }
            if (Files.size(file) > MAX_BYTES) {
                PackWelcome.LOGGER.warn("Image {} is over 8 MB, so it is not shown", name);
                return null;
            }
            byte[] bytes = Files.readAllBytes(file);
            // A PNG file starts with its signature and an IHDR chunk, which holds the size.
            if (bytes.length < 24
                    || !startsWithSignature(bytes)
                    || bytes[12] != 'I'
                    || bytes[13] != 'H'
                    || bytes[14] != 'D'
                    || bytes[15] != 'R') {
                PackWelcome.LOGGER.warn("Image {} is not a PNG file, so it is not shown", name);
                return null;
            }
            int width = bigEndian(bytes, 16);
            int height = bigEndian(bytes, 20);
            if (width < 1 || height < 1 || width > MAX_SIDE || height > MAX_SIDE) {
                PackWelcome.LOGGER.warn("Image {} is {}x{}; images can be at most {}x{}, so it is not shown", name, width, height, MAX_SIDE, MAX_SIDE);
                return null;
            }
            return new PngFile(name, bytes, width, height);
        } catch (IOException | RuntimeException e) {
            PackWelcome.LOGGER.warn("Could not read image {}: {}", name, e.toString());
            return null;
        }
    }

    private static boolean startsWithSignature(byte[] bytes) {
        for (int i = 0; i < SIGNATURE.length; i++) {
            if (bytes[i] != SIGNATURE[i]) {
                return false;
            }
        }
        return true;
    }

    private static int bigEndian(byte[] bytes, int at) {
        return (bytes[at] & 0xFF) << 24 | (bytes[at + 1] & 0xFF) << 16 | (bytes[at + 2] & 0xFF) << 8 | bytes[at + 3] & 0xFF;
    }
}
