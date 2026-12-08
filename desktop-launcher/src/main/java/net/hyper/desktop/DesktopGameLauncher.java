package net.hyper.desktop;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class DesktopGameLauncher {

    public static class LaunchConfig {
        public String javaExecutable = resolveDefaultJava();
        public File gameDirectory;
        public File assetsDirectory;
        public File nativesDirectory;
        public String versionId;
        public String mainClass;
        public String classpath;
        public int maxMemoryMb = 2048;
        public List<String> extraJvmArgs = new ArrayList<>();
        public List<String> gameArgs = new ArrayList<>();
    }

    public static String resolveDefaultJava() {
        String javaHome = System.getProperty("java.home");
        if (javaHome == null || javaHome.isEmpty()) {
            return "java";
        }
        boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
        File binJava = new File(javaHome, isWindows ? "bin/java.exe" : "bin/java");
        return binJava.exists() ? binJava.getAbsolutePath() : "java";
    }

    public static List<String> buildCommand(LaunchConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("LaunchConfig no puede ser nulo");
        }
        if (config.mainClass == null || config.mainClass.isEmpty()) {
            throw new IllegalArgumentException("mainClass es obligatorio");
        }
        if (config.classpath == null || config.classpath.isEmpty()) {
            throw new IllegalArgumentException("classpath es obligatorio");
        }

        List<String> cmd = new ArrayList<>();
        cmd.add(config.javaExecutable != null ? config.javaExecutable : "java");

        String osName = System.getProperty("os.name", "").toLowerCase();
        if (osName.contains("mac") || osName.contains("darwin")) {
            cmd.add("-XstartOnFirstThread");
        }

        if (config.maxMemoryMb > 0) {
            cmd.add("-Xmx" + config.maxMemoryMb + "M");
        }

        if (config.nativesDirectory != null) {
            cmd.add("-Djava.library.path=" + config.nativesDirectory.getAbsolutePath());
        }

        if (config.extraJvmArgs != null) {
            cmd.addAll(config.extraJvmArgs);
        }

        cmd.add("-cp");
        cmd.add(config.classpath);
        cmd.add(config.mainClass);

        if (config.versionId != null && !config.versionId.isEmpty()) {
            cmd.add("--version");
            cmd.add(config.versionId);
        }
        if (config.gameDirectory != null) {
            cmd.add("--gameDir");
            cmd.add(config.gameDirectory.getAbsolutePath());
        }
        if (config.assetsDirectory != null) {
            cmd.add("--assetsDir");
            cmd.add(config.assetsDirectory.getAbsolutePath());
        }
        if (config.gameArgs != null) {
            cmd.addAll(config.gameArgs);
        }

        return cmd;
    }

    public static Process startProcess(LaunchConfig config, boolean inheritIo) throws IOException {
        List<String> command = buildCommand(config);
        ProcessBuilder pb = new ProcessBuilder(command);
        if (config.gameDirectory != null) {
            if (!config.gameDirectory.exists()) {
                config.gameDirectory.mkdirs();
            }
            pb.directory(config.gameDirectory);
        }
        if (inheritIo) {
            pb.inheritIO();
        }
        return pb.start();
    }
}
