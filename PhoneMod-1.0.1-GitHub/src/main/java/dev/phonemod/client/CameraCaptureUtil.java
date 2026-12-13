package dev.phonemod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Identifier;

import javax.imageio.IIOImage;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriter;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class CameraCaptureUtil {

    /**
     * Erfasst den aktuellen Framebuffer asynchron (1.21.5+ API) und komprimiert ihn als JPEG.
     */
    public static CompletableFuture<byte[]> captureJpegAsync(int targetWidth, int targetHeight, float quality) {
        MinecraftClient client = MinecraftClient.getInstance();
        CompletableFuture<byte[]> future = new CompletableFuture<>();

        ScreenshotRecorder.takeScreenshot(client.getFramebuffer(), raw -> {
            CompletableFuture.runAsync(() -> {
                try {
                    int srcW = raw.getWidth();
                    int srcH = raw.getHeight();
                    BufferedImage bi = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);

                    for (int y = 0; y < targetHeight; y++) {
                        int sy = (y * srcH) / targetHeight;
                        for (int x = 0; x < targetWidth; x++) {
                            int sx = (x * srcW) / targetWidth;
                            int argb = raw.getColorArgb(sx, sy);
                            bi.setRGB(x, y, argb & 0x00FFFFFF);
                        }
                    }

                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
                    ImageWriteParam param = writer.getDefaultWriteParam();
                    param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    param.setCompressionQuality(quality);

                    try (MemoryCacheImageOutputStream mos = new MemoryCacheImageOutputStream(baos)) {
                        writer.setOutput(mos);
                        writer.write(null, new IIOImage(bi, null, null), param);
                    } finally {
                        writer.dispose();
                    }
                    future.complete(baos.toByteArray());
                } catch (Exception e) {
                    future.complete(new byte[0]);
                } finally {
                    raw.close();
                }
            });
        });

        return future;
    }

    /**
     * Wandelt empfangene JPEG-Bytes in eine Minecraft-Textur um (1.21.11 API).
     */
    public static void registerJpegTexture(byte[] jpegBytes, String textureName, Consumer<Identifier> onReady) {
        long connection = PhoneState.connection;
        CompletableFuture.supplyAsync(() -> {
            try {
                BufferedImage bi;
                try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(jpegBytes))) {
                    ImageReader reader = ImageIO.getImageReadersByFormatName("jpeg").next();
                    try {
                        reader.setInput(stream, true, true);
                        if (reader.getWidth(0) > 320 || reader.getHeight(0) > 180) return null;
                        bi = reader.read(0);
                    } finally {
                        reader.dispose();
                    }
                }
                if (bi == null) return null;
                NativeImage img = new NativeImage(bi.getWidth(), bi.getHeight(), false);
                for (int y = 0; y < bi.getHeight(); y++) {
                    for (int x = 0; x < bi.getWidth(); x++) {
                        int rgb = bi.getRGB(x, y);
                        img.setColorArgb(x, y, 0xFF000000 | (rgb & 0x00FFFFFF));
                    }
                }
                return img;
            } catch (Exception e) {
                return null;
            }
        }).thenAccept(nativeImage -> {
            if (nativeImage == null) return;
            MinecraftClient client = MinecraftClient.getInstance();
            client.execute(() -> {
                if (connection != PhoneState.connection) {
                    nativeImage.close();
                    return;
                }
                Identifier id = Identifier.of("phonemod", "dynamic/" + textureName);
                client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> textureName, nativeImage));
                onReady.accept(id);
            });
        });
    }
}
