package net.hyper.desktop;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class GameLauncherService {

    public static class LaunchRequest {
        public File versionJson;
        public File gameDir;
        public File librariesDir;
        public File clientJar;
        public File assetsDir;
        public File nativesDir;
        public File launcherBaseDir = new File(System.getProperty("user.home"), ".hyper-desktop-launcher");
        public int javaMajor = 21;
        public int maxMemoryMb = 2048;
        public String username = "Player";
        public boolean inheritIo = true;
    }

    public Process launch(LaunchRequest req) throws Exception {
        if (req.versionJson == null || !req.versionJson.exists()) {
            throw new IOException("No existe el archivo version.json: " + req.versionJson);
        }
        if (req.gameDir == null) {
            throw new IOException("gameDir no puede ser nulo");
        }

        File librariesDir = (req.librariesDir != null) ? req.librariesDir : new File(req.gameDir, "libraries");
        File assetsDir = (req.assetsDir != null) ? req.assetsDir : new File(req.gameDir, "assets");
        File nativesDir = (req.nativesDir != null) ? req.nativesDir : new File(req.gameDir, "natives");
        File clientJar = (req.clientJar != null) ? req.clientJar : new File(req.gameDir, "client.jar");

        if (!nativesDir.exists()) {
            nativesDir.mkdirs();
        }

        String jsonContent = new String(Files.readAllBytes(req.versionJson.toPath()), StandardCharsets.UTF_8);
        VersionManifestParser.ParsedVersion parsed = VersionManifestParser.parseJson(jsonContent);
        List<DependentLibrary> allowed = VersionManifestParser.filterAllowedLibraries(parsed.libraries);
        String classpath = VersionManifestParser.buildClasspath(librariesDir, clientJar, allowed);

        String javaBinPath = resolveJavaExecutable(req.launcherBaseDir, req.javaMajor);

        List<String> gameArgs = new ArrayList<>();
        if (req.username != null && !req.username.isEmpty()) {
            gameArgs.add("--username");
            gameArgs.add(req.username);
        }

        DesktopGameLauncher.LaunchConfig config = new DesktopGameLauncher.LaunchConfig();
        config.javaExecutable = javaBinPath;
        config.versionId = parsed.id;
        config.mainClass = parsed.mainClass;
        config.classpath = classpath;
        config.gameDirectory = req.gameDir;
        config.assetsDirectory = assetsDir;
        config.nativesDirectory = nativesDir;
        config.maxMemoryMb = req.maxMemoryMb;
        config.gameArgs = gameArgs;

        return DesktopGameLauncher.startProcess(config, req.inheritIo);
    }

    private String resolveJavaExecutable(File launcherBaseDir, int javaMajor) {
        JavaRuntimeManager runtimeManager = new JavaRuntimeManager(launcherBaseDir);
        JavaRuntimeManager.JavaMajorVersion version = JavaRuntimeManager.JavaMajorVersion.fromMajor(javaMajor);
        try {
            File installed = runtimeManager.install(version, new JavaRuntimeManager.InstallListener() {
                @Override
                public void onStatus(String message) {
                    System.out.println("[JavaRuntime] " + message);
                }

                @Override
                public void onProgress(long downloadedBytes, long totalBytes) {
                }
            });
            if (installed != null && installed.exists()) {
                return installed.getAbsolutePath();
            }
        } catch (Exception ex) {
            System.out.println("[JavaRuntime] Aviso: usando Java actual del entorno (" + ex.getMessage() + ")");
        }

        String javaHome = System.getProperty("java.home");
        String binName = System.getProperty("os.name", "").toLowerCase().contains("win") ? "java.exe" : "java";
        return new File(javaHome, "bin/" + binName).getAbsolutePath();
    }
}
