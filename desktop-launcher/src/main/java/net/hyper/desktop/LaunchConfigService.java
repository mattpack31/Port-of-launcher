package net.hyper.desktop;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;

public class LaunchConfigService {

    private final File configFile;

    public LaunchConfigService(File baseDir) {
        File dir = (baseDir != null) ? baseDir : new File(System.getProperty("user.home"), ".hyper-desktop-launcher");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        this.configFile = new File(dir, "launcher-settings.properties");
    }

    public static class ConfigData {
        public int minRamMb = 1024;
        public int maxRamMb = 4096;
        public int width = 1280;
        public int height = 720;
        public boolean fullscreen = false;
        public boolean g1gcOptimization = true;
        public String extraJvmArgs = "";
        public String fsrMode = "NONE";
    }

    public ConfigData load() {
        ConfigData cfg = new ConfigData();
        if (!configFile.exists()) {
            return cfg;
        }
        Properties props = new Properties();
        try (FileInputStream in = new FileInputStream(configFile)) {
            props.load(in);
            cfg.minRamMb = parseInt(props.getProperty("minRamMb"), cfg.minRamMb);
            cfg.maxRamMb = parseInt(props.getProperty("maxRamMb"), cfg.maxRamMb);
            cfg.width = parseInt(props.getProperty("width"), cfg.width);
            cfg.height = parseInt(props.getProperty("height"), cfg.height);
            cfg.fullscreen = Boolean.parseBoolean(props.getProperty("fullscreen", String.valueOf(cfg.fullscreen)));
            cfg.g1gcOptimization = Boolean.parseBoolean(props.getProperty("g1gcOptimization", String.valueOf(cfg.g1gcOptimization)));
            cfg.extraJvmArgs = props.getProperty("extraJvmArgs", cfg.extraJvmArgs);
            cfg.fsrMode = props.getProperty("fsrMode", cfg.fsrMode);
        } catch (Exception ignored) {
        }
        return cfg;
    }

    public void save(ConfigData cfg) {
        Properties props = new Properties();
        props.setProperty("minRamMb", String.valueOf(cfg.minRamMb));
        props.setProperty("maxRamMb", String.valueOf(cfg.maxRamMb));
        props.setProperty("width", String.valueOf(cfg.width));
        props.setProperty("height", String.valueOf(cfg.height));
        props.setProperty("fullscreen", String.valueOf(cfg.fullscreen));
        props.setProperty("g1gcOptimization", String.valueOf(cfg.g1gcOptimization));
        props.setProperty("extraJvmArgs", cfg.extraJvmArgs != null ? cfg.extraJvmArgs : "");
        props.setProperty("fsrMode", cfg.fsrMode != null ? cfg.fsrMode : "NONE");

        try (FileOutputStream out = new FileOutputStream(configFile)) {
            props.store(out, "Hyper Desktop Launcher Settings");
        } catch (Exception ignored) {
        }
    }

    private int parseInt(String val, int fallback) {
        if (val == null) return fallback;
        try {
            return Integer.parseInt(val.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
