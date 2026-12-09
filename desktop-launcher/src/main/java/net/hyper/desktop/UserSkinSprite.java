package net.hyper.desktop;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;

public class UserSkinSprite {
    private final BufferedImage sheet;
    private final boolean classicLayout;

    public UserSkinSprite(BufferedImage sheet) {
        this.sheet = sheet;
        this.classicLayout = (sheet != null && sheet.getHeight() >= 64);
    }

    public boolean isValid() {
        return sheet != null && sheet.getWidth() >= 64;
    }

    public static BufferedImage loadSkinForUser(String username, File gameDir) {
        if (gameDir != null && username != null && !username.isBlank()) {
            File localSkin = new File(new File(gameDir, "skins"), username.trim() + ".png");
            if (localSkin.isFile()) {
                try {
                    BufferedImage img = ImageIO.read(localSkin);
                    if (img != null && img.getWidth() >= 64) {
                        return img;
                    }
                } catch (Exception ignored) {
                }
            }
        }

        if (username != null && !username.isBlank()) {
            try {
                String encoded = URLEncoder.encode(username.trim(), StandardCharsets.UTF_8);
                String url = "https://minotar.net/skin/" + encoded;
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("User-Agent", "HyperLauncher/2.9.4");
                if (conn.getResponseCode() == 200) {
                    try (InputStream in = conn.getInputStream()) {
                        BufferedImage img = ImageIO.read(in);
                        if (img != null && img.getWidth() >= 64) {
                            return img;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private void drawPart(Graphics2D g2, int sx, int sy, int sw, int sh,
                          int dx, int dy, int dw, int dh) {
        if (!isValid()) {
            return;
        }
        int scale = Math.max(1, sheet.getWidth() / 64);
        g2.drawImage(sheet,
                dx, dy, dx + dw, dy + dh,
                sx * scale, sy * scale, (sx + sw) * scale, (sy + sh) * scale,
                null);
    }

    public void drawHead(Graphics2D g2, int dx, int dy, int size) {
        if (!isValid()) {
            return;
        }
        drawPart(g2, 8, 8, 8, 8, dx, dy, size, size);
        drawPart(g2, 40, 8, 8, 8, dx, dy, size, size);
    }

    public void drawTorso(Graphics2D g2, int dx, int dy, int w, int h) {
        drawPart(g2, 20, 20, 8, 12, dx, dy, w, h);
        if (classicLayout) {
            drawPart(g2, 20, 36, 8, 12, dx, dy, w, h);
        }
    }

    public void drawRightArm(Graphics2D g2, int dx, int dy, int w, int h) {
        drawPart(g2, 44, 20, 4, 12, dx, dy, w, h);
        if (classicLayout) {
            drawPart(g2, 44, 36, 4, 12, dx, dy, w, h);
        }
    }

    public void drawLeftArm(Graphics2D g2, int dx, int dy, int w, int h) {
        if (classicLayout) {
            drawPart(g2, 36, 52, 4, 12, dx, dy, w, h);
            drawPart(g2, 48, 52, 4, 12, dx, dy, w, h);
        } else {
            drawPart(g2, 48, 20, -4, 12, dx, dy, w, h);
        }
    }

    public void drawRightLeg(Graphics2D g2, int dx, int dy, int w, int h) {
        drawPart(g2, 4, 20, 4, 12, dx, dy, w, h);
        if (classicLayout) {
            drawPart(g2, 4, 36, 4, 12, dx, dy, w, h);
        }
    }

    public void drawLeftLeg(Graphics2D g2, int dx, int dy, int w, int h) {
        if (classicLayout) {
            drawPart(g2, 20, 52, 4, 12, dx, dy, w, h);
            drawPart(g2, 4, 52, 4, 12, dx, dy, w, h);
        } else {
            drawPart(g2, 8, 20, -4, 12, dx, dy, w, h);
        }
    }
}
