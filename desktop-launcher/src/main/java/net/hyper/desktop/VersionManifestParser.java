package net.hyper.desktop;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VersionManifestParser {

    public static class ParsedVersion {
        public String id;
        public String mainClass;
        public List<DependentLibrary> libraries = new ArrayList<>();
    }

    public static ParsedVersion parseFile(File jsonFile) throws IOException {
        String content = new String(Files.readAllBytes(jsonFile.toPath()), StandardCharsets.UTF_8);
        return parseJson(content);
    }

    public static ParsedVersion parseJson(String json) {
        ParsedVersion version = new ParsedVersion();
        version.id = extractStringField(json, "id");
        version.mainClass = extractStringField(json, "mainClass");

        String librariesArray = extractArrayBlock(json, "libraries");
        if (librariesArray != null) {
            for (String obj : splitTopLevelObjects(librariesArray)) {
                DependentLibrary lib = parseLibraryObject(obj);
                if (lib != null) {
                    version.libraries.add(lib);
                }
            }
        }
        return version;
    }

    public static List<DependentLibrary> filterAllowedLibraries(List<DependentLibrary> libs) {
        List<DependentLibrary> allowed = new ArrayList<>();
        if (libs == null) return allowed;
        for (DependentLibrary lib : libs) {
            if (lib != null && lib.isAllowed()) {
                allowed.add(lib);
            }
        }
        return allowed;
    }

    public static String resolveMavenPath(String mavenCoords) {
        if (mavenCoords == null || mavenCoords.isEmpty()) return null;
        String[] parts = mavenCoords.split(":");
        if (parts.length < 3) return null;

        String groupPath = parts[0].replace('.', '/');
        String artifact = parts[1];
        String version = parts[2];
        String classifier = parts.length >= 4 ? "-" + parts[3] : "";
        String ext = "jar";

        if (version.contains("@")) {
            int atIndex = version.indexOf('@');
            ext = version.substring(atIndex + 1);
            version = version.substring(0, atIndex);
        }

        return groupPath + "/" + artifact + "/" + version + "/" + artifact + "-" + version + classifier + "." + ext;
    }

    public static String buildClasspath(File librariesDir, File clientJar, List<DependentLibrary> allowedLibs) {
        String separator = File.pathSeparator;
        List<String> entries = new ArrayList<>();

        for (DependentLibrary lib : allowedLibs) {
            String relPath = null;
            if (lib.downloads != null && lib.downloads.artifact != null && lib.downloads.artifact.path != null) {
                relPath = lib.downloads.artifact.path;
            } else if (lib.name != null) {
                relPath = resolveMavenPath(lib.name);
            }
            if (relPath != null) {
                entries.add(new File(librariesDir, relPath).getPath());
            }
        }

        if (clientJar != null) {
            entries.add(clientJar.getPath());
        }

        return String.join(separator, entries);
    }

    private static DependentLibrary parseLibraryObject(String obj) {
        DependentLibrary lib = new DependentLibrary();
        lib.name = extractStringField(obj, "name");
        lib.url = extractStringField(obj, "url");

        String artifactPath = extractNestedStringField(obj, "downloads", "artifact", "path");
        String artifactUrl = extractNestedStringField(obj, "downloads", "artifact", "url");
        if (artifactPath != null || artifactUrl != null) {
            DependentLibrary.MinecraftLibraryArtifact art = new DependentLibrary.MinecraftLibraryArtifact();
            art.path = artifactPath;
            art.url = artifactUrl;
            lib.downloads = new DependentLibrary.LibraryDownloads(art);
        }

        String rulesArray = extractArrayBlock(obj, "rules");
        if (rulesArray != null) {
            List<MoJsonRule> ruleList = new ArrayList<>();
            for (String rObj : splitTopLevelObjects(rulesArray)) {
                MoJsonRule rule = new MoJsonRule();
                rule.action = extractStringField(rObj, "action");
                String osBlock = extractObjectBlock(rObj, "os");
                if (osBlock != null) {
                    MoJsonRule.OSDescriptor os = new MoJsonRule.OSDescriptor();
                    os.name = extractStringField(osBlock, "name");
                    os.version = extractStringField(osBlock, "version");
                    os.arch = extractStringField(osBlock, "arch");
                    rule.os = os;
                }
                if (rule.action != null || rule.os != null) {
                    ruleList.add(rule);
                }
            }
            lib.rules = ruleList.toArray(new MoJsonRule[0]);
        }

        return lib;
    }

    private static String extractStringField(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static String extractNestedStringField(String json, String k1, String k2, String k3) {
        String b1 = extractObjectBlock(json, k1);
        if (b1 == null) return null;
        String b2 = extractObjectBlock(b1, k2);
        if (b2 == null) return null;
        return extractStringField(b2, k3);
    }

    private static String extractArrayBlock(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\\[").matcher(json);
        if (!m.find()) return null;
        int start = m.end() - 1;
        int depth = 0;
        boolean inString = false;
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '"' && (i == 0 || json.charAt(i - 1) != '\\')) inString = !inString;
            if (!inString) {
                if (c == '[') depth++;
                else if (c == ']') {
                    depth--;
                    if (depth == 0) return json.substring(start + 1, i);
                }
            }
        }
        return null;
    }

    private static String extractObjectBlock(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\\{").matcher(json);
        if (!m.find()) return null;
        int start = m.end() - 1;
        int depth = 0;
        boolean inString = false;
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '"' && (i == 0 || json.charAt(i - 1) != '\\')) inString = !inString;
            if (!inString) {
                if (c == '{') depth++;
                else if (c == '}') {
                    depth--;
                    if (depth == 0) return json.substring(start, i + 1);
                }
            }
        }
        return null;
    }

    private static List<String> splitTopLevelObjects(String arrayBody) {
        List<String> objects = new ArrayList<>();
        int depth = 0;
        int start = -1;
        boolean inString = false;
        for (int i = 0; i < arrayBody.length(); i++) {
            char c = arrayBody.charAt(i);
            if (c == '"' && (i == 0 || arrayBody.charAt(i - 1) != '\\')) inString = !inString;
            if (!inString) {
                if (c == '{') {
                    if (depth == 0) start = i;
                    depth++;
                } else if (c == '}') {
                    depth--;
                    if (depth == 0 && start != -1) {
                        objects.add(arrayBody.substring(start, i + 1));
                        start = -1;
                    }
                }
            }
        }
        return objects;
    }
}
