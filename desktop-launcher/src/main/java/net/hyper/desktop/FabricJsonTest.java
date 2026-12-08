package net.hyper.desktop;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

public class FabricJsonTest {

    public static void main(String[] args) throws Exception {
        File jsonFile = new File(System.getProperty("user.home"), "mc-test/fabric-1.21.11.json");
        String content = new String(Files.readAllBytes(jsonFile.toPath()), StandardCharsets.UTF_8);

        VersionManifestParser.ParsedVersion parsed = VersionManifestParser.parseJson(content);
        List<DependentLibrary> allowed = VersionManifestParser.filterAllowedLibraries(parsed.libraries);

        File gameDir = new File(System.getProperty("user.home"), "mc-test/game");
        File librariesDir = new File(gameDir, "libraries");
        File clientJar = new File(gameDir, "versions/1.21.11/1.21.11.jar");
        String cp = VersionManifestParser.buildClasspath(librariesDir, clientJar, allowed);

        DesktopGameLauncher.LaunchConfig config = new DesktopGameLauncher.LaunchConfig();
        config.versionId = parsed.id;
        config.mainClass = parsed.mainClass;
        config.classpath = cp;
        config.gameDirectory = gameDir;
        config.assetsDirectory = new File(gameDir, "assets");
        config.nativesDirectory = new File(gameDir, "natives");

        List<String> command = DesktopGameLauncher.buildCommand(config);

        System.out.println("Version ID: " + parsed.id);
        System.out.println("MainClass: " + parsed.mainClass);
        System.out.println("Total libs: " + parsed.libraries.size() + " | Allowed libs: " + allowed.size());
        System.out.println("Command (" + command.size() + " args): " + String.join(" ", command));
    }
}
