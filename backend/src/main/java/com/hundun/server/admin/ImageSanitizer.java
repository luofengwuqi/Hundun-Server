package com.hundun.server.admin;

import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;
import com.twelvemonkeys.imageio.metadata.jpeg.JPEG;
import com.twelvemonkeys.imageio.metadata.jpeg.JPEGSegment;
import com.twelvemonkeys.imageio.metadata.jpeg.JPEGSegmentUtil;
import com.twelvemonkeys.imageio.metadata.tiff.TIFF;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Locale;
import java.util.zip.CRC32;

final class ImageSanitizer {

    private static final int MAX_DIMENSION = 8192;
    private static final long MAX_PIXELS = 16_000_000;

    private ImageSanitizer() {
    }

    static SanitizedImage sanitize(MultipartFile file, String expectedFormat, long maxBytes) {
        byte[] contents = readContents(file, maxBytes);
        if ("webp".equals(expectedFormat)) {
            validateWebp(contents);
        } else if ("png".equals(expectedFormat)) {
            validatePng(contents);
        }

        BufferedImage image = decode(contents, expectedFormat);
        try {
            String outputFormat = "jpeg".equals(expectedFormat) ? "jpeg" : "png";
            return new SanitizedImage(encode(image, outputFormat, maxBytes),
                    "jpeg".equals(outputFormat) ? "jpg" : "png");
        } finally {
            image.flush();
        }
    }

    private static byte[] readContents(MultipartFile file, long maxBytes) {
        try (InputStream input = file.getInputStream()) {
            LimitedOutputStream output = new LimitedOutputStream(maxBytes);
            input.transferTo(output);
            return output.toByteArray();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "读取上传文件失败");
        }
    }

    private static BufferedImage decode(byte[] contents, String expectedFormat) {
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(contents))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalidImage();
            }
            ImageReader reader = readers.next();
            try {
                if (!expectedFormat.equals(reader.getFormatName().toLowerCase(Locale.ROOT))) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "图片实际格式与声明类型不符");
                }
                reader.setInput(input, true, true);
                reader.addIIOReadWarningListener((source, warning) -> {
                    throw invalidImage();
                });
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                validateDimensions(width, height);
                int orientation = "jpeg".equals(expectedFormat) ? jpegOrientation(contents) : 1;
                int outputWidth = orientation >= 5 ? height : width;
                int outputHeight = orientation >= 5 ? width : height;
                validateDimensions(outputWidth, outputHeight);
                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw invalidImage();
                }
                try {
                    if (decoded.getWidth() != width || decoded.getHeight() != height) {
                        throw invalidImage();
                    }
                    int imageType = decoded.getColorModel().hasAlpha()
                            ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
                    BufferedImage normalized = new BufferedImage(outputWidth, outputHeight, imageType);
                    Graphics2D graphics = normalized.createGraphics();
                    try {
                        graphics.transform(orientationTransform(orientation, width, height));
                        graphics.drawImage(decoded, 0, 0, null);
                    } finally {
                        graphics.dispose();
                    }
                    return normalized;
                } finally {
                    decoded.flush();
                }
            } finally {
                reader.dispose();
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw invalidImage();
        }
    }

    private static int jpegOrientation(byte[] contents) {
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(contents))) {
            for (JPEGSegment segment : JPEGSegmentUtil.readSegments(input, JPEGSegmentUtil.APP_SEGMENTS)) {
                if (segment.marker() == JPEG.APP1) {
                    Integer orientation = exifOrientation(segment.segmentData().readAllBytes());
                    if (orientation != null) {
                        return orientation;
                    }
                }
            }
        } catch (IOException | RuntimeException ignored) {
            return 1;
        }
        return 1;
    }

    private static Integer exifOrientation(byte[] data) {
        if (data.length < 14 || data[0] != 'E' || data[1] != 'x' || data[2] != 'i' || data[3] != 'f'
                || data[4] != 0 || data[5] != 0) {
            return null;
        }
        ByteOrder order;
        if (data[6] == 'I' && data[7] == 'I') {
            order = ByteOrder.LITTLE_ENDIAN;
        } else if (data[6] == 'M' && data[7] == 'M') {
            order = ByteOrder.BIG_ENDIAN;
        } else {
            return null;
        }

        ByteBuffer buffer = ByteBuffer.wrap(data).order(order);
        if (Short.toUnsignedInt(buffer.getShort(8)) != TIFF.TIFF_MAGIC) {
            return null;
        }
        long ifdOffset = Integer.toUnsignedLong(buffer.getInt(10));
        if (ifdOffset < 8 || ifdOffset > data.length - 8L) {
            return null;
        }
        int directory = 6 + (int) ifdOffset;
        int entries = Short.toUnsignedInt(buffer.getShort(directory));
        if (directory + 2L + entries * 12L + 4L > data.length) {
            return null;
        }
        for (int index = 0; index < entries; index++) {
            int entry = directory + 2 + index * 12;
            if (Short.toUnsignedInt(buffer.getShort(entry)) == TIFF.TAG_ORIENTATION
                    && Short.toUnsignedInt(buffer.getShort(entry + 2)) == TIFF.TYPE_SHORT
                    && Integer.toUnsignedLong(buffer.getInt(entry + 4)) == 1) {
                int orientation = Short.toUnsignedInt(buffer.getShort(entry + 8));
                if (orientation >= 1 && orientation <= 8) {
                    return orientation;
                }
            }
        }
        return null;
    }

    private static AffineTransform orientationTransform(int orientation, int width, int height) {
        return switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, width, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, width, height);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, height);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, height, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, height, width);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, width);
            default -> new AffineTransform();
        };
    }

    private static byte[] encode(BufferedImage image, String format, long maxBytes) {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName(format);
        if (!writers.hasNext()) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "图片编码器不可用");
        }
        ImageWriter writer = writers.next();
        LimitedOutputStream output = new LimitedOutputStream(maxBytes);
        try (MemoryCacheImageOutputStream imageOutput = new MemoryCacheImageOutputStream(output)) {
            writer.setOutput(imageOutput);
            writer.write(null, new IIOImage(image, null, null), null);
            imageOutput.flush();
            return output.toByteArray();
        } catch (BusinessException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            if (output.limitExceeded) {
                throw imageTooLarge();
            }
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "图片编码失败");
        } finally {
            writer.dispose();
        }
    }

    private static void validateDimensions(int width, int height) {
        if (width < 1 || height < 1) {
            throw invalidImage();
        }
        if (width > MAX_DIMENSION || height > MAX_DIMENSION || (long) width * height > MAX_PIXELS) {
            throw new BusinessException(ErrorCode.PAYLOAD_TOO_LARGE,
                    "图片宽高不能超过 8192，总像素不能超过 1600 万");
        }
    }

    private static void validatePng(byte[] contents) {
        ByteBuffer buffer = ByteBuffer.wrap(contents);
        if (contents.length < 8 || buffer.getLong(0) != 0x89504e470d0a1a0aL) {
            throw invalidImage();
        }
        int position = 8;
        while (position <= contents.length - 12) {
            long length = Integer.toUnsignedLong(buffer.getInt(position));
            long next = position + 12L + length;
            if (next > contents.length) {
                throw invalidImage();
            }
            CRC32 crc = new CRC32();
            crc.update(contents, position + 4, (int) length + 4);
            if ((int) crc.getValue() != buffer.getInt((int) next - 4)) {
                throw invalidImage();
            }
            if (buffer.getInt(position + 4) == 0x49454e44) {
                if (length != 0) {
                    throw invalidImage();
                }
                return;
            }
            position = (int) next;
        }
        throw invalidImage();
    }

    private static void validateWebp(byte[] contents) {
        if (contents.length < 20
                || !"RIFF".equals(new String(contents, 0, 4, StandardCharsets.US_ASCII))
                || !"WEBP".equals(new String(contents, 8, 4, StandardCharsets.US_ASCII))) {
            throw invalidImage();
        }
        ByteBuffer buffer = ByteBuffer.wrap(contents).order(ByteOrder.LITTLE_ENDIAN);
        long end = Integer.toUnsignedLong(buffer.getInt(4)) + 8;
        if (end < 20 || end > contents.length) {
            throw invalidImage();
        }
        validateWebpChunks(buffer, 12, (int) end, false);
    }

    private static void validateWebpChunks(ByteBuffer buffer, int start, int end, boolean frame) {
        int position = start;
        while (position < end) {
            if (end - position < 8) {
                throw invalidImage();
            }
            String type = new String(buffer.array(), position, 4, StandardCharsets.US_ASCII);
            long length = Integer.toUnsignedLong(buffer.getInt(position + 4));
            int data = position + 8;
            long next = data + length + (length & 1);
            if (next > end) {
                throw invalidImage();
            }
            switch (type) {
                case "VP8X" -> {
                    if (length != 10 || frame) {
                        throw invalidImage();
                    }
                    validateDimensions(1 + unsigned24(buffer, data + 4),
                            1 + unsigned24(buffer, data + 7));
                }
                case "VP8 " -> {
                    if (length < 10 || (buffer.get(data) & 1) != 0
                            || unsigned24(buffer, data + 3) != 0x2a019d) {
                        throw invalidImage();
                    }
                    validateDimensions(buffer.getShort(data + 6) & 0x3fff,
                            buffer.getShort(data + 8) & 0x3fff);
                }
                case "VP8L" -> {
                    if (length < 5 || buffer.get(data) != 0x2f) {
                        throw invalidImage();
                    }
                    int bits = buffer.getInt(data + 1);
                    validateDimensions(1 + (bits & 0x3fff), 1 + ((bits >>> 14) & 0x3fff));
                }
                case "ANMF" -> {
                    if (length < 16 || frame) {
                        throw invalidImage();
                    }
                    validateDimensions(1 + unsigned24(buffer, data + 6),
                            1 + unsigned24(buffer, data + 9));
                    validateWebpChunks(buffer, data + 16, data + (int) length, true);
                }
                default -> {
                }
            }
            position = (int) next;
        }
    }

    private static int unsigned24(ByteBuffer buffer, int position) {
        return (buffer.get(position) & 0xff)
                | ((buffer.get(position + 1) & 0xff) << 8)
                | ((buffer.get(position + 2) & 0xff) << 16);
    }

    private static BusinessException invalidImage() {
        return new BusinessException(ErrorCode.BAD_REQUEST, "图片格式无效或数据损坏");
    }

    private static BusinessException imageTooLarge() {
        return new BusinessException(ErrorCode.PAYLOAD_TOO_LARGE, "图片文件或编码结果超过上传大小限制");
    }

    record SanitizedImage(byte[] contents, String extension) {
    }

    private static final class LimitedOutputStream extends ByteArrayOutputStream {

        private final long maxBytes;
        private boolean limitExceeded;

        private LimitedOutputStream(long maxBytes) {
            this.maxBytes = maxBytes;
        }

        @Override
        public synchronized void write(int value) {
            ensureCapacityWithinLimit(1);
            super.write(value);
        }

        @Override
        public synchronized void write(byte[] bytes, int offset, int length) {
            ensureCapacityWithinLimit(length);
            super.write(bytes, offset, length);
        }

        private void ensureCapacityWithinLimit(int length) {
            if ((long) count + length > maxBytes) {
                limitExceeded = true;
                throw imageTooLarge();
            }
        }
    }
}
