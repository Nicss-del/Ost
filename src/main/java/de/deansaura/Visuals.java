package de.deansaura;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/** Flügel, Kreise und Himmel als feste farbige Flächen (keine Partikel). Nur du siehst sie. */
public final class Visuals {
    public static final String[] SKIES = {"Galaxie", "Lila Wolken", "Cleane Wolken", "Polarhimmel",
        "Sonnenuntergang", "Eigener Himmel"};
    /** -1 = normaler Minecraft-Himmel */
    public static int sky = -1;
    /** Fehlertext für die Testzeile, leer = alles gut */
    public static String error = "";

    private static final int AZ = 64, EL = 28;
    private static int[][] skyColors;
    private static int skyLoaded = -1;

    public static Path ownSky() {
        return FabricLoader.getInstance().getConfigDir().resolve("osterutils").resolve("himmel.png");
    }

    /** Eigenes Bild neu einlesen. */
    public static void reload() {
        skyLoaded = -1;
        try {
            Files.createDirectories(ownSky().getParent()); // Ordner für das eigene Bild anlegen
        } catch (java.io.IOException ignored) {
        }
    }

    /** Wird jedes Bild aufgerufen. */
    public static void draw(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;
        if (sky < 0 && Cosmetics.wing < 0 && Cosmetics.ring < 0) return;
        float delta = mc.getRenderTickCounter().getTickProgress(true);
        double time = (System.currentTimeMillis() % 1_000_000L) / 50.0;
        try (var scope = mc.worldRenderer.startDrawingGizmos()) {
            if (sky >= 0) sky(mc, p.getCameraPosVec(delta), time);
            if (!p.isInvisible()) {
                Vec3d pos = p.getLerpedPos(delta);
                if (Cosmetics.wing >= 0) wings(pos, MathHelper.lerpAngleDegrees(delta, p.lastBodyYaw, p.bodyYaw), time);
                if (Cosmetics.ring >= 0) ring(pos, time);
            }
            error = "";
        } catch (Exception e) {
            error = e.getClass().getSimpleName();
        }
    }

    /** Fläche von beiden Seiten sichtbar. */
    private static void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
        DrawStyle style = DrawStyle.filled(0xFF000000 | color);
        GizmoDrawing.quad(a, b, c, d, style);
        GizmoDrawing.quad(d, c, b, a, style);
    }

    private static void wings(Vec3d pos, float bodyYaw, double time) {
        double yaw = Math.toRadians(bodyYaw);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        String[] shape = Art.WINGS[Cosmetics.wing];
        double size = 0.072;
        double beat = Math.sin(time * 0.2);
        double fold = 0.5 + 0.35 * beat;
        for (int side = -1; side <= 1; side += 2) {
            // Richtung von der Schulter nach außen
            double ox = fz * Math.cos(fold) * side - fx * Math.sin(fold);
            double oz = -fx * Math.cos(fold) * side - fz * Math.sin(fold);
            double sx = pos.x - fx * 0.2 + fz * 0.06 * side, sz = pos.z - fz * 0.2 - fx * 0.06 * side;
            for (int row = 0; row < shape.length; row++) {
                for (int col = 0; col < 20; col++) {
                    char pixel = shape[row].charAt(col);
                    if (pixel == '.') continue;
                    double o = col * size, y = pos.y + 1.15 + (7 - row) * size;
                    quad(new Vec3d(sx + ox * o, y, sz + oz * o),
                        new Vec3d(sx + ox * (o + size), y, sz + oz * (o + size)),
                        new Vec3d(sx + ox * (o + size), y + size, sz + oz * (o + size)),
                        new Vec3d(sx + ox * o, y + size, sz + oz * o),
                        Cosmetics.wingColor(Cosmetics.wing, pixel, col / 22.0));
                }
            }
        }
    }

    private static int hsv(double hue) {
        return java.awt.Color.HSBtoRGB((float) (hue - Math.floor(hue)), 0.75f, 1f) & 0xFFFFFF;
    }

    /** Ein Band rund um den Spieler. color < 0 = Regenbogen, gaps = gestrichelt. */
    private static void band(Vec3d p, double r, double y, double spin, int color, double wave, double tilt, boolean gaps) {
        int n = 32;
        for (int i = 0; i < n; i++) {
            if (gaps && i % 4 == 3) continue;
            double a = spin + i * Math.PI * 2 / n, b = spin + (i + 1) * Math.PI * 2 / n;
            double ya = p.y + y + Math.sin(a * 4) * wave + Math.sin(a - spin) * tilt;
            double yb = p.y + y + Math.sin(b * 4) * wave + Math.sin(b - spin) * tilt;
            int c = color < 0 ? hsv(i / (double) n + spin * 0.2) : color;
            double xa = p.x + Math.cos(a) * r, za = p.z + Math.sin(a) * r;
            double xb = p.x + Math.cos(b) * r, zb = p.z + Math.sin(b) * r;
            quad(new Vec3d(xa, ya, za), new Vec3d(xb, yb, zb),
                new Vec3d(xb, yb + 0.07, zb), new Vec3d(xa, ya + 0.07, za), c);
        }
    }

    private static void cube(double x, double y, double z, double s, int color) {
        quad(new Vec3d(x - s, y - s, z), new Vec3d(x + s, y - s, z), new Vec3d(x + s, y + s, z), new Vec3d(x - s, y + s, z), color);
        quad(new Vec3d(x, y - s, z - s), new Vec3d(x, y - s, z + s), new Vec3d(x, y + s, z + s), new Vec3d(x, y + s, z - s), color);
        quad(new Vec3d(x - s, y, z - s), new Vec3d(x + s, y, z - s), new Vec3d(x + s, y, z + s), new Vec3d(x - s, y, z + s), color);
    }

    private static void ring(Vec3d p, double time) {
        double s = time * 0.12;
        switch (Cosmetics.ring) {
            case 0 -> band(p, 0.38, 2.15, s, 0xFFE14D, 0, 0, false);
            case 1 -> band(p, 0.9, 0.05, s, 0x6FF0C0, 0, 0, true);
            case 2 -> {
                band(p, 0.8, 0.3, s, 0xFF8FC7, 0, 0, true);
                band(p, 0.8, 1.5, -s, 0x55BFFF, 0, 0, true);
            }
            case 3 -> {
                for (int i = 0; i < 40; i++) {
                    double a = s * 2 + i * 0.45;
                    cube(p.x + Math.cos(a) * 0.75, p.y + i * 0.052, p.z + Math.sin(a) * 0.75, 0.04, 0xB48CFF);
                }
            }
            case 4 -> {
                band(p, 0.85, 1.0, s * 2, 0x55BFFF, 0, 0.7, false);
                band(p, 0.85, 1.0, -s * 2, 0xFF4A1C, 0, 0.7, false);
            }
            case 5 -> band(p, 0.9, 1.0, s, 0x55BFFF, 0.2, 0, false);
            case 6 -> {
                double grow = (time % 24) / 24.0;
                band(p, 0.4 + grow, 0.08, 0, 0xFF4A8D, 0, 0, false);
            }
            case 7 -> {
                int[] eggs = {0xFF8FC7, 0x6FF0C0, 0xFFE14D, 0xB48CFF, 0x55BFFF, 0xFFA050};
                for (int i = 0; i < 6; i++) {
                    double a = s + i * Math.PI / 3, y = p.y + 1.0 + Math.sin(s * 2 + i) * 0.15;
                    double x = p.x + Math.cos(a), z = p.z + Math.sin(a);
                    cube(x, y, z, 0.1, eggs[i]);
                    cube(x, y + 0.13, z, 0.06, eggs[i]);
                }
            }
            case 8 -> {
                for (int k = 0; k < 5; k++) band(p, 0.3 + k * 0.17, k * 0.45, s * (2 + k * 0.2), 0xDDE6F5, 0, 0, true);
            }
            case 9 -> band(p, 1.15, 1.0, s, 0xFFB300, 0, 0.35, false);
            case 10 -> {
                for (int i = 0; i < 9; i++) {
                    double a = s * 0.6 + i * Math.PI * 2 / 9;
                    cube(p.x + Math.cos(a) * 0.95, p.y + 1.1 + Math.sin(a * 3 + s) * 0.6,
                        p.z + Math.sin(a) * 0.95, 0.07, 0xFFF6B0);
                }
            }
            default -> band(p, 0.95, 0.9, s, -1, 0, 0, false);
        }
    }

    private static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) ((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
        int g = (int) ((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    private static double noise(double x, double y, double z) {
        return 0.5 + 0.25 * (Math.sin(x * 3.1 + Math.sin(z * 2.3)) + Math.sin(y * 4.7 + x * 1.9)) * 0.7
            + 0.15 * Math.sin(x * 7.3 + z * 6.1 + y * 5.3);
    }

    /** Farben der Himmelskuppel einmal berechnen. */
    private static void build() {
        skyLoaded = sky;
        skyColors = new int[AZ][EL];
        NativeImage image = null;
        if (sky == 5 && Files.exists(ownSky())) {
            try (InputStream in = Files.newInputStream(ownSky())) {
                image = NativeImage.read(in);
            } catch (Exception e) {
                error = "himmel.png nicht lesbar";
            }
        }
        for (int i = 0; i < AZ; i++) {
            for (int j = 0; j < EL; j++) {
                double az = i * Math.PI * 2 / AZ, el = -0.25 + (j + 0.5) / EL * (Math.PI / 2 + 0.25);
                double x = Math.cos(el) * Math.cos(az), y = Math.sin(el), z = Math.cos(el) * Math.sin(az);
                double up = Math.max(0, y), n = noise(x * 2, y * 2, z * 2);
                int color;
                if (sky == 0) {
                    double belt = Math.exp(-Math.pow((y - 0.45 - 0.3 * x) * 3.2, 2));
                    color = mix(0x1A0D33, 0x05030F, up);
                    color = mix(color, 0x6A35B8, belt * n * 1.3);
                    color = mix(color, 0x57B0FF, belt * (noise(x * 5, y * 5, z * 5) - 0.55) * 2);
                } else if (sky == 1) {
                    color = mix(0xC070D0, 0x2A105A, up);
                    color = mix(color, 0x9650D7, (n - 0.45) * 3);
                    color = mix(color, 0xEBAAFF, (n - 0.66) * 4);
                } else if (sky == 2) {
                    color = mix(0xB4DAFF, 0x468CF0, up);
                    if (y > 0.08 && y < 0.8 && noise(x * 3, y * 6, z * 3) > 0.68) color = 0xFFFFFF;
                } else if (sky == 3) {
                    color = mix(0x0A2D41, 0x030A1E, up);
                    double a1 = y - 0.45 - 0.12 * Math.sin(az * 3), a2 = y - 0.7 - 0.1 * Math.sin(az * 5 + 2);
                    double stripes = 0.65 + 0.35 * Math.sin(az * 23);
                    if (a1 > -0.04) color = mix(color, 0x3CFFA0, Math.exp(-a1 * 7) * stripes);
                    if (a2 > -0.04) color = mix(color, 0x9A5AFF, Math.exp(-a2 * 8) * stripes * 0.9);
                } else if (sky == 4) {
                    color = mix(0xFFA05A, 0x3C2878, up * 1.5);
                    color = mix(color, 0xFF6E96, (noise(x * 2, y * 9, z * 2) - 0.55) * 2.5);
                } else if (image != null) {
                    int px = Math.min(image.getWidth() - 1, i * image.getWidth() / AZ);
                    int py = (int) Math.max(0, Math.min(image.getHeight() - 1,
                        (1 - up / 1.0) * (image.getHeight() - 1)));
                    color = image.getColorArgb(px, py) & 0xFFFFFF;
                } else {
                    color = mix(0x555566, 0x222233, up);
                }
                skyColors[i][j] = color;
            }
        }
        if (image != null) image.close();
    }

    private static Vec3d point(Vec3d c, double r, double az, double el) {
        return new Vec3d(c.x + r * Math.cos(el) * Math.cos(az), c.y + r * Math.sin(el), c.z + r * Math.cos(el) * Math.sin(az));
    }

    private static void sky(MinecraftClient mc, Vec3d camera, double time) {
        if (skyLoaded != sky) build();
        double r = Math.max(96, mc.options.getViewDistance().getValue() * 16.0);
        for (int i = 0; i < AZ; i++) {
            double a = i * Math.PI * 2 / AZ, b = (i + 1) * Math.PI * 2 / AZ;
            for (int j = 0; j < EL; j++) {
                double low = -0.25 + j * (Math.PI / 2 + 0.25) / EL, high = -0.25 + (j + 1) * (Math.PI / 2 + 0.25) / EL;
                GizmoDrawing.quad(point(camera, r, a, low), point(camera, r, b, low), point(camera, r, b, high),
                    point(camera, r, a, high), DrawStyle.filled(0xFF000000 | skyColors[i][j]));
            }
        }
        // Sterne
        if (sky == 0 || sky == 1 || sky == 3) {
            Random random = new Random(7);
            int count = sky == 0 ? 260 : 110;
            for (int k = 0; k < count; k++) {
                double az = random.nextDouble() * Math.PI * 2, el = 0.08 + random.nextDouble() * 1.4;
                double size = (0.0016 + random.nextDouble() * 0.0028) * (0.8 + 0.2 * Math.sin(time * 0.15 + k));
                Vec3d p1 = point(camera, r * 0.97, az - size, el), p2 = point(camera, r * 0.97, az, el - size);
                Vec3d p3 = point(camera, r * 0.97, az + size, el), p4 = point(camera, r * 0.97, az, el + size);
                quad(p1, p2, p3, p4, 0xFFFFFF);
            }
        }
    }
}
