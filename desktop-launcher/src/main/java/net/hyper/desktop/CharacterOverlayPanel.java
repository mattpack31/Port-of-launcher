package net.hyper.desktop;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public class CharacterOverlayPanel extends JPanel {

    private static class PixelParticle {
        float x, y, vx, vy, size, life, maxLife;
        Color color;

        PixelParticle(float x, float y, float vx, float vy, float size, float maxLife, Color color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.size = size;
            this.life = maxLife;
            this.maxLife = maxLife;
            this.color = color;
        }
    }

    private BufferedImage userSkin;
    private final List<PixelParticle> particles = new ArrayList<>();
    private final Random random = new Random();

    private float scaleX = 1.0f;
    private float scaleY = 1.0f;
    private float velScaleX = 0.0f;
    private float velScaleY = 0.0f;
    private float baseOffsetX = 28.0f;
    private float baseOffsetY = 24.0f;
    private float headTilt = 0.0f;
    private float targetHeadTilt = 0.0f;
    private boolean hypeMode = false;
    private Runnable onFarewellDone;
    private long farewellStartNano = 0L;

    private static final Color[] PALETTE = {
        new Color(88, 214, 141),
        new Color(52, 152, 219),
        new Color(241, 196, 15),
        new Color(231, 76, 60),
        new Color(155, 89, 182)
    };

    public CharacterOverlayPanel() {
        setOpaque(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                triggerSquash(e.getX(), e.getY());
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateCursorTilt(e.getPoint());
            }
        });
        new Timer(16, e -> tickAnimation()).start();
    }

    public void setUserSkin(BufferedImage skin) {
        this.userSkin = skin;
        repaint();
    }

    public void loadSkinAsync(String username, File gameDir) {
        new Thread(() -> {
            try {
                if (gameDir != null) {
                    File localSkin = new File(gameDir, "skins/" + username + ".png");
                    if (localSkin.exists()) {
                        BufferedImage img = ImageIO.read(localSkin);
                        if (img != null) {
                            SwingUtilities.invokeLater(() -> setUserSkin(img));
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }, "Hyper-Skin-Loader").start();
    }

    public void enterStoreGreeting() {
        this.hypeMode = true;
        this.velScaleX = 0.35f;
        this.velScaleY = -0.35f;
        spawnParticles(getCharacterAnchorX(), getCharacterAnchorY() - 40f, 18);
    }

    public void leaveStoreFarewell(Runnable afterDone) {
        this.hypeMode = false;
        this.onFarewellDone = afterDone;
        this.farewellStartNano = System.nanoTime();
        this.velScaleX = -0.22f;
        this.velScaleY = 0.25f;
    }

    private float getCharacterAnchorX() {
        return baseOffsetX + 48f;
    }

    private float getCharacterAnchorY() {
        return Math.max(120f, getHeight() - baseOffsetY);
    }

    private void updateCursorTilt(Point p) {
        float cx = getCharacterAnchorX();
        float cy = getCharacterAnchorY() - 75f;
        float dx = p.x - cx;
        float dy = Math.max(20f, Math.abs(p.y - cy));
        float angle = (float) Math.atan2(dx, dy) * 0.35f;
        targetHeadTilt = Math.max(-0.28f, Math.min(0.28f, angle));
    }

    private void triggerSquash(int mx, int my) {
        scaleX = 1.38f;
        scaleY = 0.66f;
        velScaleX = -0.08f;
        velScaleY = 0.12f;
        spawnParticles(mx, my, 14);
    }

    private void spawnParticles(float x, float y, int count) {
        for (int i = 0; i < count; i++) {
            float angle = random.nextFloat() * (float) Math.PI * 2f;
            float speed = 1.2f + random.nextFloat() * 3.8f;
            float vx = (float) Math.cos(angle) * speed;
            float vy = (float) Math.sin(angle) * speed - 2.0f;
            float size = 5f + random.nextFloat() * 6f;
            float life = 0.45f + random.nextFloat() * 0.35f;
            Color c = PALETTE[random.nextInt(PALETTE.length)];
            particles.add(new PixelParticle(x, y, vx, vy, size, life, c));
        }
    }

    private void tickAnimation() {
        float stiffness = 0.16f;
        float damping = 0.78f;

        velScaleX = (velScaleX + (1.0f - scaleX) * stiffness) * damping;
        velScaleY = (velScaleY + (1.0f - scaleY) * stiffness) * damping;
        scaleX += velScaleX;
        scaleY += velScaleY;

        headTilt += (targetHeadTilt - headTilt) * 0.15f;

        if (hypeMode && random.nextFloat() < 0.03f) {
            velScaleY -= 0.09f;
        }

        Iterator<PixelParticle> it = particles.iterator();
        while (it.hasNext()) {
            PixelParticle p = it.next();
            p.x += p.vx;
            p.y += p.vy;
            p.vy += 0.18f;
            p.life -= 0.016f;
            if (p.life <= 0f) {
                it.remove();
            }
        }

        if (onFarewellDone != null) {
            long elapsedMs = (System.nanoTime() - farewellStartNano) / 1_000_000L;
            if (elapsedMs >= 260L) {
                Runnable cb = onFarewellDone;
                onFarewellDone = null;
                SwingUtilities.invokeLater(cb);
            }
        }

        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        float anchorX = getCharacterAnchorX();
        float anchorY = getCharacterAnchorY();

        AffineTransform oldTx = g2.getTransform();
        g2.translate(anchorX, anchorY);
        g2.scale(scaleX, scaleY);
        g2.rotate(headTilt * 0.25f);

        int bodyW = 44;
        int bodyH = 54;
        int headSize = 42;

        if (userSkin != null && userSkin.getWidth() >= 64 && userSkin.getHeight() >= 32) {
            BufferedImage headImg = userSkin.getSubimage(8, 8, 8, 8);
            BufferedImage torsoImg = userSkin.getSubimage(20, 20, 8, 12);
            g2.drawImage(torsoImg, -bodyW / 2, -bodyH, bodyW, bodyH, null);
            g2.drawImage(headImg, -headSize / 2, -bodyH - headSize + 2, headSize, headSize, null);
        } else {
            g2.setColor(new Color(46, 204, 113));
            g2.fillRect(-bodyW / 2, -bodyH, bodyW, bodyH);
            g2.setColor(new Color(235, 185, 145));
            g2.fillRect(-headSize / 2, -bodyH - headSize + 2, headSize, headSize);
            g2.setColor(Color.BLACK);
            g2.fillRect(-10, -bodyH - headSize + 16, 5, 6);
            g2.fillRect(6, -bodyH - headSize + 16, 5, 6);
        }

        g2.setTransform(oldTx);

        for (PixelParticle p : particles) {
            float alpha = Math.max(0f, Math.min(1f, p.life / p.maxLife));
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            g2.setColor(p.color);
            g2.fillRect(Math.round(p.x), Math.round(p.y), Math.round(p.size), Math.round(p.size));
        }

        g2.dispose();
    }
}
