package net.hyper.desktop;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public class CharacterOverlayPanel extends JPanel {

    public enum PoseState {
        HIDDEN,
        SPAWN_WALK_GREET,
        SIT_CROSS_LEGGED,
        CHECK_WATCH,
        WAVE_AND_EXIT
    }

    private PoseState state = PoseState.HIDDEN;
    private long stateStartNano = System.nanoTime();
    private long stateDurationMs = 1400L;
    private int idleCyclesSinceWatch = 0;
    private Runnable onExitComplete;
    private UserSkinSprite skinSprite;

    // --- Animaciones exageradas (Squash & Stretch + Hype) ---
    private float scaleX = 1.0f;
    private float scaleY = 1.0f;
    private float velScaleX = 0.0f;
    private float velScaleY = 0.0f;
    private float clickHopOffset = 0.0f;
    private float velClickHop = 0.0f;
    private boolean hypeMode = false;
    private long lastTickNano = System.nanoTime();

    public CharacterOverlayPanel() {
        setOpaque(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (state != PoseState.HIDDEN) {
                    triggerExaggeratedClick();
                }
            }
        });
        Timer loop = new Timer(16, e -> tickAnimation());
        loop.start();
    }

    public void triggerExaggeratedClick() {
        this.scaleX = 1.45f;
        this.scaleY = 0.56f;
        this.velScaleX = 0.0f;
        this.velScaleY = 0.0f;
        this.velClickHop = -195f;
        repaint();
    }

    public void setHypeMode(boolean hype) {
        this.hypeMode = hype;
        if (hype && state != PoseState.HIDDEN) {
            this.scaleX = 1.22f;
            this.scaleY = 0.78f;
        }
        repaint();
    }

    public void setUserSkin(BufferedImage skinImage) {
        this.skinSprite = (skinImage != null && skinImage.getWidth() >= 64)
                ? new UserSkinSprite(skinImage)
                : null;
        repaint();
    }

    public void loadSkinAsync(String username, File gameDir) {
        new Thread(() -> {
            BufferedImage loaded = UserSkinSprite.loadSkinForUser(username, gameDir);
            SwingUtilities.invokeLater(() -> setUserSkin(loaded));
        }, "Hyper-Skin-Loader").start();
    }

    public void enterStoreGreeting() {
        idleCyclesSinceWatch = 0;
        setState(PoseState.SPAWN_WALK_GREET, 1500L,
                () -> setState(PoseState.SIT_CROSS_LEGGED, 1800L, null));
    }

    public void leaveStoreFarewell(Runnable afterExit) {
        setState(PoseState.WAVE_AND_EXIT, 1150L, () -> {
            setState(PoseState.HIDDEN, 100L, null);
            if (afterExit != null) {
                afterExit.run();
            }
        });
    }

    private void setState(PoseState next, long durationMs, Runnable after) {
        this.state = next;
        this.stateStartNano = System.nanoTime();
        this.stateDurationMs = Math.max(100L, durationMs);
        this.onExitComplete = after;
        repaint();
    }

    private float getProgress() {
        float elapsedMs = (System.nanoTime() - stateStartNano) / 1_000_000f;
        return Math.min(1f, Math.max(0f, elapsedMs / stateDurationMs));
    }

    private void updateExaggeratedPhysics(float dt, float timeSec) {
        float stiffness = hypeMode ? 260f : 185f;
        float damping = hypeMode ? 9.5f : 11.5f;
        float idleAmp = hypeMode ? 0.14f : 0.06f;
        float freq = hypeMode ? 14.0f : 5.0f;

        float targetScaleX = 1.0f + (float) Math.sin(timeSec * freq) * idleAmp;
        float targetScaleY = 1.0f - (float) Math.sin(timeSec * freq) * idleAmp;

        float forceX = (targetScaleX - scaleX) * stiffness - velScaleX * damping;
        float forceY = (targetScaleY - scaleY) * stiffness - velScaleY * damping;

        velScaleX += forceX * dt;
        velScaleY += forceY * dt;
        scaleX = Math.max(0.45f, Math.min(1.65f, scaleX + velScaleX * dt));
        scaleY = Math.max(0.45f, Math.min(1.65f, scaleY + velScaleY * dt));

        // Rebote vertical del clic
        float hopSpring = 240f;
        float hopDamping = 12f;
        float hopForce = (0f - clickHopOffset) * hopSpring - velClickHop * hopDamping;
        velClickHop += hopForce * dt;
        clickHopOffset += velClickHop * dt;
    }

    private void tickAnimation() {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastTickNano) / 1_000_000_000f));
        lastTickNano = now;

        if (state == PoseState.HIDDEN) {
            return;
        }

        updateExaggeratedPhysics(dt, now / 1_000_000_000f);

        float t = getProgress();
        if (t >= 1f) {
            if (state == PoseState.SIT_CROSS_LEGGED) {
                idleCyclesSinceWatch++;
                if (idleCyclesSinceWatch >= 2) {
                    idleCyclesSinceWatch = 0;
                    setState(PoseState.CHECK_WATCH, 1500L,
                            () -> setState(PoseState.SIT_CROSS_LEGGED, 1800L, null));
                    return;
                }
                stateStartNano = System.nanoTime();
                stateDurationMs = 1800L;
            } else if (onExitComplete != null) {
                Runnable cb = onExitComplete;
                onExitComplete = null;
                cb.run();
                return;
            }
        }
        repaint();
    }

    private float lerp(float a, float b, float t) {
        return a + (b - a) * Math.min(1f, Math.max(0f, t));
    }

    private float easeOut(float t) {
        float clamped = Math.min(1f, Math.max(0f, t));
        float inv = 1f - clamped;
        return 1f - inv * inv;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (state == PoseState.HIDDEN) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        float t = getProgress();
        float alpha = 1f;
        float posX = 28f;
        float baseFloorY = Math.max(120f, getHeight() - 125f);
        float posY = baseFloorY;
        float waveAngle = 0f;
        float watchArmLift = 0f;
        float headTilt = 0f;
        boolean sittingCrossed = false;
        float stepSpeed = hypeMode ? 9.0f : 5.0f;
        float stepPhase = (float) Math.sin(t * Math.PI * stepSpeed);

        switch (state) {
            case SPAWN_WALK_GREET -> {
                float e = easeOut(t);
                alpha = lerp(0f, 1f, Math.min(1f, t / 0.35f));
                posX = lerp(-64f, 28f, e);
                posY = baseFloorY - Math.abs(stepPhase) * (hypeMode ? 9f : 4f);
                waveAngle = (t > 0.2f) ? (float) Math.sin(t * Math.PI * 7.0) * (hypeMode ? 0.72f : 0.45f) : 0f;
            }
            case SIT_CROSS_LEGGED -> {
                sittingCrossed = true;
                float sitDrop = easeOut(Math.min(1f, t * 2.5f)) * 22f;
                float breathe = (float) Math.sin(t * Math.PI * (hypeMode ? 6.0 : 2.0)) * (hypeMode ? 6.0f : 2.2f);
                posY = baseFloorY + sitDrop + breathe;
            }
            case CHECK_WATCH -> {
                sittingCrossed = true;
                posY = baseFloorY + 22f;
                float curve = (t < 0.35f) ? easeOut(t / 0.35f)
                        : (t < 0.7f) ? 1f
                        : 1f - easeOut((t - 0.7f) / 0.3f);
                watchArmLift = curve * 24f;
                headTilt = curve * (hypeMode ? 0.36f : 0.22f);
            }
            case WAVE_AND_EXIT -> {
                float e = easeOut(t);
                posX = lerp(28f, -68f, e);
                posY = baseFloorY;
                alpha = lerp(1f, 0f, Math.max(0f, (t - 0.45f) / 0.55f));
                waveAngle = (float) Math.sin(t * Math.PI * 8.0) * 0.55f;
            }
            default -> {
            }
        }

        posY += clickHopOffset;

        g2.setComposite(AlphaComposite.getInstance(
                AlphaComposite.SRC_OVER, Math.min(1f, Math.max(0f, alpha))));

        // Aplica Squash & Stretch anclado en los pies del personaje
        AffineTransform rigTransform = g2.getTransform();
        float pivotX = posX + 26f;
        float pivotY = posY + 90f;
        g2.translate(pivotX, pivotY);
        g2.scale(scaleX, scaleY);
        g2.translate(-pivotX, -pivotY);

        drawCharacterRig(g2, posX, posY, stepPhase, waveAngle, watchArmLift, headTilt, sittingCrossed);

        g2.setTransform(rigTransform);
        g2.dispose();
    }

    private void drawCharacterRig(Graphics2D g2, float x, float y,
                                  float stepPhase, float waveAngle, float watchArmLift,
                                  float headTilt, boolean sittingCrossed) {
        boolean hasSkin = (skinSprite != null && skinSprite.isValid());
        int ix = Math.round(x);
        int iy = Math.round(y);

        // Torso
        if (hasSkin) {
            skinSprite.drawTorso(g2, ix + 14, iy + 32, 24, 34);
        } else {
            g2.setColor(new Color(70, 130, 220));
            g2.fillRoundRect(ix + 14, iy + 32, 24, 34, 8, 8);
        }

        // Cabeza
        AffineTransform old = g2.getTransform();
        g2.translate(x + 26, y + 16);
        g2.rotate(headTilt);
        if (hasSkin) {
            skinSprite.drawHead(g2, -16, -32, 32);
        } else {
            g2.setColor(new Color(240, 195, 150));
            g2.fillRoundRect(-14, -28, 28, 28, 6, 6);
        }
        g2.setTransform(old);

        // Brazo derecho (saluda / se despide)
        old = g2.getTransform();
        g2.translate(x + 38, y + 36);
        g2.rotate(-0.55f + waveAngle);
        if (hasSkin) {
            skinSprite.drawRightArm(g2, 0, -4, 12, 32);
        } else {
            g2.setColor(new Color(240, 195, 150));
            g2.fillRoundRect(0, -4, 12, 30, 5, 5);
        }
        g2.setTransform(old);

        // Brazo izquierdo (mira el reloj)
        float watchY = y + 36 - watchArmLift;
        old = g2.getTransform();
        g2.translate(x + 14, watchY);
        g2.rotate(watchArmLift > 1f ? -0.65f : 0.08f);
        if (hasSkin) {
            skinSprite.drawLeftArm(g2, -12, 0, 12, 30);
        } else {
            g2.setColor(new Color(220, 220, 230));
            g2.fillRoundRect(-12, 0, 12, 30, 5, 5);
        }
        g2.setColor(new Color(255, 205, 55));
        g2.fillOval(-14, 18, 8, 8);
        g2.setTransform(old);

        // Piernas (caminando vs piernas cruzadas sentado)
        if (!sittingCrossed) {
            int legSwing = Math.round(stepPhase * (hypeMode ? 13f : 8f));
            if (hasSkin) {
                skinSprite.drawRightLeg(g2, ix + 14, iy + 66 + legSwing, 12, 26);
                skinSprite.drawLeftLeg(g2, ix + 26, iy + 66 - legSwing, 12, 26);
            } else {
                g2.setColor(new Color(45, 55, 75));
                g2.fillRoundRect(ix + 14, iy + 66 + legSwing, 12, 26, 4, 4);
                g2.fillRoundRect(ix + 26, iy + 66 - legSwing, 12, 26, 4, 4);
            }
        } else {
            if (hasSkin) {
                skinSprite.drawRightLeg(g2, ix + 8, iy + 64, 20, 10);
                skinSprite.drawLeftLeg(g2, ix + 18, iy + 69, 22, 10);
            } else {
                g2.setColor(new Color(45, 55, 75));
                g2.fillRoundRect(ix + 8, iy + 64, 20, 10, 4, 4);
                g2.fillRoundRect(ix + 18, iy + 69, 22, 10, 4, 4);
            }
        }
    }
}
