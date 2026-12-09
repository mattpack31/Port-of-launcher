package net.hyper.desktop.store;

import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.Timer;
import net.hyper.desktop.CharacterOverlayPanel;

public class ModStoreTransitionPanel extends JLayeredPane {

    private enum Phase {
        IDLE_HOME,
        SLIDE_OUT_RIGHT,
        BLACKOUT_IN,
        BLACKOUT_OUT_STORE,
        IDLE_STORE,
        EXIT_STORE
    }

    private final JComponent homeContent;
    private final JComponent storeContent;
    private final JPanel screenLayer;
    private final CharacterOverlayPanel characterOverlay;
    private final StoreMusicPlayer musicPlayer;

    private File externalMusicFile = null;
    private String musicClasspathResource = "assets/store-music.wav";

    private Phase phase = Phase.IDLE_HOME;
    private long phaseStartNano = System.nanoTime();
    private long phaseDurationMs = 360L;
    private float phaseProgress = 0f;
    private float blackAlpha = 0f;
    private float slideOffsetX = 0f;
    private float storeRevealOffsetX = 0f;
    private float storeAlpha = 0f;
    private float homeAlpha = 1f;

    public ModStoreTransitionPanel(JComponent homeContent, JComponent storeContent) {
        this.homeContent = homeContent;
        this.storeContent = storeContent;
        this.musicPlayer = new StoreMusicPlayer();

        this.screenLayer = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setComposite(AlphaComposite.getInstance(
                        AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, getCurrentLayerAlpha()))));
                g2.translate(Math.round(getCurrentLayerOffsetX()), 0);
                super.paintComponent(g2);
                g2.dispose();
            }

            @Override
            public void paintChildren(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setComposite(AlphaComposite.getInstance(
                        AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, getCurrentLayerAlpha()))));
                g2.translate(Math.round(getCurrentLayerOffsetX()), 0);
                super.paintChildren(g2);
                g2.dispose();
            }
        };
        this.screenLayer.setOpaque(false);
        this.screenLayer.add(this.homeContent, BorderLayout.CENTER);

        this.characterOverlay = new CharacterOverlayPanel();

        JComponent blackCurtain = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                if (blackAlpha <= 0.005f) {
                    return;
                }
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(new Color(0, 0, 0, Math.min(255, Math.round(blackAlpha * 255f))));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        blackCurtain.setOpaque(false);

        add(screenLayer, JLayeredPane.DEFAULT_LAYER);
        add(blackCurtain, JLayeredPane.PALETTE_LAYER);
        add(characterOverlay, JLayeredPane.MODAL_LAYER);

        Timer animTimer = new Timer(16, e -> stepTransition());
        animTimer.start();
    }

    @Override
    public void doLayout() {
        super.doLayout();
        int w = getWidth();
        int h = getHeight();
        screenLayer.setBounds(0, 0, w, h);
        for (java.awt.Component c : getComponentsInLayer(JLayeredPane.PALETTE_LAYER)) {
            c.setBounds(0, 0, w, h);
        }
        characterOverlay.setBounds(0, 0, w, h);
    }

    public void setStoreMusicSource(File externalFile, String classpathResource) {
        this.externalMusicFile = externalFile;
        this.musicClasspathResource = classpathResource;
    }

    public StoreMusicPlayer getMusicPlayer() {
        return musicPlayer;
    }

    public void setUserSkin(BufferedImage skin) {
        characterOverlay.setUserSkin(skin);
    }

    public void loadSkinAsync(String username, File gameDir) {
        characterOverlay.loadSkinAsync(username, gameDir);
    }

    public CharacterOverlayPanel getCharacterOverlay() {
        return characterOverlay;
    }

    public void openModStore() {
        if (phase == Phase.IDLE_STORE || phase == Phase.BLACKOUT_OUT_STORE) {
            return;
        }
        enterPhase(Phase.SLIDE_OUT_RIGHT, 340L);
    }

    public void closeModStore() {
        if (phase == Phase.IDLE_HOME || phase == Phase.EXIT_STORE) {
            return;
        }
        musicPlayer.stopStoreMusic();
        characterOverlay.leaveStoreFarewell(() -> enterPhase(Phase.EXIT_STORE, 340L));
    }

    private void enterPhase(Phase next, long durationMs) {
        this.phase = next;
        this.phaseStartNano = System.nanoTime();
        this.phaseDurationMs = Math.max(60L, durationMs);
        this.phaseProgress = 0f;

        if (next == Phase.BLACKOUT_IN) {
            screenLayer.removeAll();
            screenLayer.add(storeContent, BorderLayout.CENTER);
            screenLayer.revalidate();
            storeRevealOffsetX = -Math.max(120f, getWidth() * 0.14f);
            storeAlpha = 0f;
        } else if (next == Phase.BLACKOUT_OUT_STORE) {
            characterOverlay.enterStoreGreeting();
            musicPlayer.playStoreMusic(externalMusicFile, musicClasspathResource);
        } else if (next == Phase.IDLE_HOME) {
            screenLayer.removeAll();
            screenLayer.add(homeContent, BorderLayout.CENTER);
            screenLayer.revalidate();
            slideOffsetX = 0f;
            storeRevealOffsetX = 0f;
            blackAlpha = 0f;
            homeAlpha = 1f;
        }
        repaint();
    }

    private float easeInOutCubic(float t) {
        float x = Math.max(0f, Math.min(1f, t));
        return x < 0.5f ? 4f * x * x * x : 1f - (float) Math.pow(-2f * x + 2f, 3f) / 2f;
    }

    private float easeOutCubic(float t) {
        float x = Math.max(0f, Math.min(1f, t));
        return 1f - (float) Math.pow(1f - x, 3f);
    }

    private void stepTransition() {
        if (phase == Phase.IDLE_HOME || phase == Phase.IDLE_STORE) {
            return;
        }

        long elapsedMs = (System.nanoTime() - phaseStartNano) / 1_000_000f;
        phaseProgress = Math.min(1f, Math.max(0f, elapsedMs / phaseDurationMs));
        float eInOut = easeInOutCubic(phaseProgress);
        float eOut = easeOutCubic(phaseProgress);
        float w = Math.max(400f, (float) getWidth());

        switch (phase) {
            case SLIDE_OUT_RIGHT -> {
                slideOffsetX = w * eInOut;
                homeAlpha = 1f - (eInOut * 0.65f);
                blackAlpha = eInOut * 0.75f;
                if (phaseProgress >= 1f) {
                    enterPhase(Phase.BLACKOUT_IN, 160L);
                }
            }
            case BLACKOUT_IN -> {
                slideOffsetX = 0f;
                blackAlpha = lerp(0.75f, 1.0f, phaseProgress);
                storeAlpha = 0f;
                if (phaseProgress >= 1f) {
                    enterPhase(Phase.BLACKOUT_OUT_STORE, 380L);
                }
            }
            case BLACKOUT_OUT_STORE -> {
                blackAlpha = 1.0f - eOut;
                storeAlpha = eOut;
                storeRevealOffsetX = lerp(-48f, 0f, eOut);
                if (phaseProgress >= 1f) {
                    blackAlpha = 0f;
                    storeAlpha = 1f;
                    storeRevealOffsetX = 0f;
                    enterPhase(Phase.IDLE_STORE, 100L);
                }
            }
            case EXIT_STORE -> {
                storeAlpha = 1f - eInOut;
                slideOffsetX = -w * 0.35f * eInOut;
                blackAlpha = eInOut;
                if (phaseProgress >= 1f) {
                    enterPhase(Phase.IDLE_HOME, 100L);
                }
            }
            default -> {
            }
        }
        repaint();
    }

    private float getCurrentLayerOffsetX() {
        return switch (phase) {
            case SLIDE_OUT_RIGHT, EXIT_STORE -> slideOffsetX;
            case BLACKOUT_OUT_STORE -> storeRevealOffsetX;
            default -> 0f;
        };
    }

    private float getCurrentLayerAlpha() {
        return switch (phase) {
            case SLIDE_OUT_RIGHT -> homeAlpha;
            case BLACKOUT_IN -> 0f;
            case BLACKOUT_OUT_STORE, IDLE_STORE -> storeAlpha;
            case EXIT_STORE -> storeAlpha;
            default -> 1f;
        };
    }

    private float lerp(float a, float b, float t) {
        return a + (b - a) * Math.max(0f, Math.min(1f, t));
    }
}
