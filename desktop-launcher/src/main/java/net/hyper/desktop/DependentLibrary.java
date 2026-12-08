package net.hyper.desktop;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DependentLibrary {
    public MoJsonRule[] rules;
    public String name;
    public LibraryDownloads downloads;
    public String url;
    public transient boolean replaced = false;
    public Map<String, String> natives;
    public ExtractSettings extract;

    public boolean isAllowed() {
        return "allow".equalsIgnoreCase(MoJsonRule.ruleSetCheck(rules));
    }

    public static class LibraryDownloads {
        public MinecraftLibraryArtifact artifact;
        public LibraryClassifierMap classifiers;

        public LibraryDownloads() {
        }

        public LibraryDownloads(MinecraftLibraryArtifact artifact) {
            this.artifact = artifact;
        }
    }

    public static class LibraryClassifierMap extends HashMap<String, MinecraftLibraryArtifact> {
    }

    public static class MinecraftLibraryArtifact {
        public String path;
        public String sha1;
        public long size;
        public String url;
    }

    public static class ExtractSettings {
        public List<String> exclude;
    }
}
