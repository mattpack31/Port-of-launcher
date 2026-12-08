package net.hyper.desktop;

import java.util.regex.Pattern;

public class MoJsonRule {
    public String action;
    public OSDescriptor os;

    public int getPrecedenceLevel() {
        if (os == null) return 1;
        return 1 + os.getPrecedenceLevel();
    }

    public boolean matches() {
        if (os == null) return true;
        return os.matches();
    }

    public static String ruleSetCheck(MoJsonRule[] rules) {
        if (rules == null || rules.length == 0) {
            return "allow";
        }
        int precedenceLevel = 0;
        String action = "disallow";
        for (MoJsonRule rule : rules) {
            if (rule == null || rule.action == null) continue;
            int ruleLevel = rule.getPrecedenceLevel();
            if (ruleLevel <= precedenceLevel) {
                continue;
            }
            if (rule.matches()) {
                action = rule.action;
                precedenceLevel = ruleLevel;
            }
        }
        return action;
    }

    public static class OSDescriptor {
        public String name;
        public String version;
        public String arch;

        public int getPrecedenceLevel() {
            int precedence = 0;
            if (name != null) precedence += 1;
            if (version != null) precedence += 2;
            if (arch != null) precedence += 3;
            return precedence;
        }

        public boolean matches() {
            if (name != null && !propertyMatches(currentOsName(), name)) {
                return false;
            }
            if (arch != null && !propertyMatches(currentArch(), arch)) {
                return false;
            }
            if (version != null && !matchesVersion(version)) {
                return false;
            }
            return true;
        }

        private static boolean propertyMatches(String actual, String expected) {
            if (actual == null || expected == null) return false;
            return normalizeValue(actual).equals(normalizeValue(expected));
        }

        private static String normalizeValue(String value) {
            String v = value.trim().toLowerCase();
            if (v.equals("aarch64") || v.equals("arm64")) return "arm64";
            if (v.equals("amd64") || v.equals("x86_64") || v.equals("x64")) return "x86_64";
            if (v.startsWith("mac") || v.equals("darwin") || v.equals("osx")) return "osx";
            if (v.startsWith("win")) return "windows";
            return v;
        }

        private static String currentOsName() {
            return System.getProperty("os.name", "");
        }

        private static String currentArch() {
            return System.getProperty("os.arch", "");
        }

        private static boolean matchesVersion(String regex) {
            String osVersion = System.getProperty("os.version", "");
            return Pattern.compile(regex).matcher(osVersion).find();
        }
    }
}
