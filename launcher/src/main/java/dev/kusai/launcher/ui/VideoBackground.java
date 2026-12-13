package dev.kusai.launcher.ui;

import org.jcodec.api.FrameGrab;
import org.jcodec.common.DemuxerTrack;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.io.SeekableByteChannel;
import org.jcodec.common.model.Picture;
import org.jcodec.containers.mp4.demuxer.MP4Demuxer;
import org.jcodec.scale.AWTUtil;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.function.DoubleConsumer;

/**
 * Short video backgrounds (MP4 / MOV, up to 2 minutes). The video is turned once into small pictures,
 * 12 per second, so it plays smoothly behind the launcher without any extra programs.
 */
public final class VideoBackground {
    public static final int MAX_SECONDS = 120;
    public static final int FPS = 12;
    private static final int MAX_W = 960, MAX_H = 540;

    private VideoBackground() {}

    public static boolean isVideo(File f) {
        String n = f.getName().toLowerCase();
        return n.endsWith(".mp4") || n.endsWith(".mov") || n.endsWith(".m4v");
    }

    /** Length and size of a video file. */
    public record Info(double seconds, int width, int height) {}

    public static Info probe(File f) throws IOException {
        try (SeekableByteChannel ch = NIOUtils.readableChannel(f)) {
            MP4Demuxer d = MP4Demuxer.createMP4Demuxer(ch);
            DemuxerTrack t = d.getVideoTrack();
            if (t == null) throw new IOException("This file has no video in it.");
            var meta = t.getMeta();
            var size = meta.getVideoCodecMeta() == null ? null : meta.getVideoCodecMeta().getSize();
            return new Info(meta.getTotalDuration(), size == null ? 0 : size.getWidth(), size == null ? 0 : size.getHeight());
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("KusaiClient can't read this video. Use an MP4 (H.264) or MOV file.", e);
        }
    }

    /** The first picture of the video, for the preview. */
    public static BufferedImage firstFrame(File f) throws IOException {
        try (SeekableByteChannel ch = NIOUtils.readableChannel(f)) {
            Picture p = FrameGrab.createFrameGrab(ch).getNativeFrame();
            if (p == null) throw new IOException("The video has no pictures.");
            return AWTUtil.toBufferedImage(p);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("KusaiClient can't play this video. Use an MP4 (H.264) or MOV file.", e);
        }
    }

    /** Turns the video into a folder of pictures that {@link Player} plays. */
    public static void convert(File src, Path dir, Info info, DoubleConsumer progress) throws IOException {
        Files.createDirectories(dir);
        int count = 0;
        double next = 0;
        int ow = 0, oh = 0;
        try (SeekableByteChannel ch = NIOUtils.readableChannel(src)) {
            FrameGrab grab = FrameGrab.createFrameGrab(ch);
            ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(0.82f);
            // The decoder hands pictures out in storage order, not playing order, so keep a few
            // and always take the earliest.
            java.util.PriorityQueue<Timed> queue = new java.util.PriorityQueue<>(java.util.Comparator.comparingDouble(Timed::ts));
            int frameNo = 0;
            boolean end = false;
            while (!end || !queue.isEmpty()) {
                if (!end) {
                    var pm = grab.getNativeFrameWithMetadata();
                    if (pm == null) {
                        end = true;
                    } else {
                        double ts = pm.getTimestamp();
                        if (ts <= 0 && frameNo > 0) ts = frameNo / 30.0; // some files have no times: assume 30 per second
                        frameNo++;
                        if (ts <= MAX_SECONDS + 0.5) queue.add(new Timed(ts, shrink(AWTUtil.toBufferedImage(pm.getPicture()))));
                        else end = true;
                    }
                    if (!end && queue.size() < 12) continue;
                }
                Timed f = queue.poll();
                if (f == null) break;
                if (f.ts() + 1e-6 < next) continue;
                next += 1.0 / FPS;
                while (next <= f.ts()) next += 1.0 / FPS;
                ow = f.img().getWidth();
                oh = f.img().getHeight();
                File out = dir.resolve(String.format("%05d.jpg", count++)).toFile();
                try (ImageOutputStream os = ImageIO.createImageOutputStream(out)) {
                    writer.setOutput(os);
                    writer.write(null, new IIOImage(f.img(), null, null), param);
                }
                if (info.seconds() > 0) progress.accept(Math.min(1, f.ts() / info.seconds()));
            }
            writer.dispose();
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("KusaiClient can't play this video. Use an MP4 (H.264) or MOV file.", e);
        }
        if (count == 0) throw new IOException("KusaiClient could not read any pictures from this video.");
        Properties p = new Properties();
        p.setProperty("fps", String.valueOf(FPS));
        p.setProperty("frames", String.valueOf(count));
        p.setProperty("width", String.valueOf(info.width() > 0 ? info.width() : ow));
        p.setProperty("height", String.valueOf(info.height() > 0 ? info.height() : oh));
        p.setProperty("seconds", String.valueOf(info.seconds()));
        p.setProperty("source", src.getName());
        p.setProperty("bytes", String.valueOf(src.length()));
        try (Writer w = Files.newBufferedWriter(dir.resolve("video.properties"))) { p.store(w, "KusaiClient video background"); }
    }

    private record Timed(double ts, BufferedImage img) {}

    private static BufferedImage shrink(BufferedImage img) {
        double s = Math.min(1.0, Math.min((double) MAX_W / img.getWidth(), (double) MAX_H / img.getHeight()));
        int w = Math.max(1, (int) Math.round(img.getWidth() * s)), h = Math.max(1, (int) Math.round(img.getHeight() * s));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(img, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    /** Reads video.properties of a converted video folder, or null if it isn't one. */
    public static Properties info(Path dir) {
        Path f = dir.resolve("video.properties");
        if (!Files.isRegularFile(f)) return null;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(f)) { p.load(r); return p; } catch (IOException e) { return null; }
    }

    /** Plays a converted video folder, loading each picture on a helper thread. */
    private static final java.util.concurrent.ExecutorService LOADER = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "kusai-video");
        t.setDaemon(true);
        return t;
    });

    public static final class Player {
        private final Path dir;
        private final int fps, frames;
        private final long start = System.nanoTime();
        private volatile BufferedImage current;
        private volatile int loaded = -1;
        private volatile boolean loading;

        public Player(Path dir, Properties p) {
            this.dir = dir;
            this.fps = Math.max(1, Integer.parseInt(p.getProperty("fps", "12")));
            this.frames = Math.max(1, Integer.parseInt(p.getProperty("frames", "1")));
        }

        /** The picture to show now (the newest one ready), or null at the very start. */
        public BufferedImage frame(Runnable ready) {
            int want = (int) (((System.nanoTime() - start) / 1_000_000_000.0 * fps) % frames);
            if (want != loaded && !loading) {
                loading = true;
                LOADER.submit(() -> {
                    try {
                        BufferedImage img = ImageIO.read(dir.resolve(String.format("%05d.jpg", want)).toFile());
                        if (img != null) { current = img; loaded = want; }
                    } catch (IOException ignored) {
                    } finally {
                        loading = false;
                    }
                    if (ready != null) ready.run();
                });
            }
            return current;
        }
    }
}
