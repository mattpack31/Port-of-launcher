package net.hyper.desktop;

import java.io.File;
import java.util.List;

public class LauncherSmokeTest {
    public static void main(String[] args) {
        String sampleFabric12111Json = "{\n"
            + "  \"id\": \"fabric-loader-1.21.11\",\n"
            + "  \"mainClass\": \"net.fabricmc.loader.impl.launch.knot.KnotClient\",\n"
            + "  \"libraries\": [\n"
            + "    {\n"
            + "      \"name\": \"net.fabricmc:fabric-loader:0.16.9\",\n"
            + "      \"url\": \"https://maven.fabricmc.net/\"\n"
            + "    },\n"
            + "    {\n"
            + "      \"name\": \"org.lwjgl:lwjgl-glfw:3.3.3\",\n"
            + "      \"rules\": [\n"
            + "        { \"action\": \"allow\" },\n"
            + "        { \"action\": \"disallow\", \"os\": { \"name\": \"osx\", \"arch\": \"arm64\" } }\n"
            + "      ],\n"
            + "      \"downloads\": {\n"
            + "        \"artifact\": {\n"
            + "          \"path\": \"org/lwjgl/lwjgl-glfw/3.3.3/lwjgl-glfw-3.3.3.jar\"\n"
            + "        }\n"
            + "      }\n"
            + "    }\n"
            + "  ]\n"
            + "}";

        VersionManifestParser.ParsedVersion parsed = VersionManifestParser.parseJson(sampleFabric12111Json);
        List<DependentLibrary> allowed = VersionManifestParser.filterAllowedLibraries(parsed.libraries);
        String cp = VersionManifestParser.buildClasspath(
            new File("/minecraft/libraries"),
            new File("/minecraft/versions/1.21.11/1.21.11.jar"),
            allowed
        );

        DesktopGameLauncher.LaunchConfig config = new DesktopGameLauncher.LaunchConfig();
        config.versionId = parsed.id;
        config.mainClass = parsed.mainClass;
        config.classpath = cp;
        config.gameDirectory = new File("/minecraft");
        config.assetsDirectory = new File("/minecraft/assets");
        config.nativesDirectory = new File("/minecraft/natives");

        List<String> command = DesktopGameLauncher.buildCommand(config);

        System.out.println("Version: " + parsed.id);
        System.out.println("MainClass: " + parsed.mainClass);
        System.out.println("Allowed libs: " + allowed.size() + " / " + parsed.libraries.size());
        System.out.println("Command args (" + command.size() + "): " + String.join(" ", command));
    }
}
