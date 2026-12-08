package net.hyper.desktop;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class JavaRuntimeManager {

    public enum JavaMajorVersion {
        JAVA_8(8, "Java 8 (Minecraft 1.16.5 y anteriores)"),
        JAVA_17(17, "Java 17 (Minecraft 1.17 - 1.20.4)"),
        JAVA_21(21, "Java 21 (Minecraft 1.20.5 - 1.21.x / Fabric)"),
        JAVA_25(25, "Java 25 (Experimental / Futuras versiones)");

        public final int major;
        public final String label;

        JavaMajorVersion(int major, String label) {
            this.major = major;
            this.label = label;
        }

        public static JavaMajorVersion fromMajor(int major) {
            for (JavaMajorVersion v : values()) {
                if (v.major == major) return v;
            }
            throw new IllegalArgumentException("Version de Java no soportada: " + major);
        }
    }

    public interface InstallListener {
        void onStatus(String message);
        void onProgress(long downloadedBytes, long totalBytes);
    }

    private final File runtimesRootDir;

    public JavaRuntimeManager(File launcherBaseDir) {
        File base = (launcherBaseDir != null) ? launcherBaseDir : new File(".");
        this.runtimesRootDir = new File(base, "runtimes");
    }

    public List<JavaMajorVersion> getSupportedVersions() {
        return Arrays.asList(
            JavaMajorVersion.JAVA_8,
            JavaMajorVersion.JAVA_17,
            JavaMajorVersion.JAVA_21,
            JavaMajorVersion.JAVA_25
        );
    }

    public File getRuntimeDirectory(JavaMajorVersion version) {
        return new File(runtimesRootDir, "java-" + version.major);
    }

    public boolean isInstalled(JavaMajorVersion version) {
        return findJavaExecutable(getRuntimeDirectory(version)) != null;
    }

    public File getInstalledExecutable(JavaMajorVersion version) {
        return findJavaExecutable(getRuntimeDirectory(version));
    }

    public String resolveAdoptiumOs() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) return "windows";
        if (os.contains("mac") || os.contains("darwin")) return "mac";
        return "linux";
    }

    public String resolveAdoptiumArch() {
        String arch = System.getProperty("os.arch", "").toLowerCase();
        if (arch.contains("aarch64") || arch.contains("arm64")) return "aarch64";
        if (arch.contains("x86_64") || arch.contains("amd64") || arch.equals("x64")) return "x64";
        return arch;
    }

    public String fetchDownloadUrl(JavaMajorVersion version) throws IOException {
        String os = resolveAdoptiumOs();
        String arch = resolveAdoptiumArch();
        String endpoint = String.format(
            "https://api.adoptium.net/v3/assets/latest/%d/hotspot?architecture=%s&image_type=jre&os=%s&vendor=eclipse",
            version.major, arch, os
        );

        HttpURLConnection conn = openConnection(endpoint);
        try (InputStream in = new BufferedInputStream(conn.getInputStream())) {
            byte[] data = readAllBytes(in);
            String json = new String(data, StandardCharsets.UTF_8);
            Matcher m = Pattern.compile("\"link\"\\s*:\\s*\"(https://[^\"]+\\.zip)\"").matcher(json);
            if (m.find()) {
                return m.group(1);
            }
            throw new IOException("No se encontro paquete .zip JRE para Java " + version.major + " (" + os + "/" + arch + ")");
        } finally {
            conn.disconnect();
        }
    }

    public File install(JavaMajorVersion version, InstallListener listener) throws IOException {
        File existing = getInstalledExecutable(version);
        if (existing != null) {
            if (listener != null) listener.onStatus("Java " + version.major + " ya esta instalado.");
            return existing;
        }

        if (!runtimesRootDir.exists()) {
            runtimesRootDir.mkdirs();
        }

        if (listener != null) {
            listener.onStatus("Buscando paquete de Java " + version.major + " (" + resolveAdoptiumOs() + "/" + resolveAdoptiumArch() + ")...");
        }

        String downloadUrl = fetchDownloadUrl(version);
        File tempZip = new File(runtimesRootDir, "java-" + version.major + "-download.zip");
        File targetDir = getRuntimeDirectory(version);

        if (listener != null) {
            listener.onStatus("Descargando Java " + version.major + "...");
        }
        downloadFile(downloadUrl, tempZip, listener);

        if (listener != null) {
            listener.onStatus("Extrayendo runtime en " + targetDir.getAbsolutePath() + "...");
        }
        unzip(tempZip, targetDir);
        Files.deleteIfExists(tempZip.toPath());

        File javaBin = findJavaExecutable(targetDir);
        if (javaBin == null) {
            throw new IOException("No se encontro bin/java tras extraer Java " + version.major);
        }
        javaBin.setExecutable(true, false);

        if (listener != null) {
            listener.onStatus("Java " + version.major + " listo: " + javaBin.getAbsolutePath());
        }
        return javaBin;
    }

    public static File findJavaExecutable(File root) {
        if (root == null || !root.exists()) return null;
        boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
        String targetName = isWindows ? "java.exe" : "java";

        File direct = new File(root, "bin/" + targetName);
        if (direct.exists() && direct.isFile()) return direct;

        File macContentsHome = new File(root, "Contents/Home/bin/" + targetName);
        if (macContentsHome.exists() && macContentsHome.isFile()) return macContentsHome;

        File[] children = root.listFiles();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory()) {
                    File found = findJavaExecutable(child);
                    if (found != null) return found;
                }
            }
        }
        return null;
    }

    private void downloadFile(String urlStr, File dest, InstallListener listener) throws IOException {
        HttpURLConnection conn = openConnection(urlStr);
        long total = conn.getContentLengthLong();
        long downloaded = 0;

        try (InputStream in = new BufferedInputStream(conn.getInputStream());
             FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buffer = new byte[8192];
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
                downloaded += len;
                if (listener != null) {
                    listener.onProgress(downloaded, total);
                }
            }
        } finally {
            conn.disconnect();
        }
    }

    private void unzip(File zipFile, File targetDir) throws IOException {
        if (!targetDir.exists()) {
            targetDir.mkdirs();
        }
        String canonicalTarget = targetDir.getCanonicalPath();

        try (ZipInputStream zis = new ZipInputStream(new BufferedInputStream(Files.newInputStream(zipFile.toPath())))) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zis.getNextEntry()) != null) {
                File outFile = new File(targetDir, entry.getName());
                String canonicalOut = outFile.getCanonicalPath();
                if (!canonicalOut.startsWith(canonicalTarget + File.separator) && !canonicalOut.equals(canonicalTarget)) {
                    throw new IOException("Entrada ZIP invalida (Zip Slip): " + entry.getName());
                }

                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    File parent = outFile.getParentFile();
                    if (parent != null && !parent.exists()) {
                        parent.mkdirs();
                    }
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        int len;
                        while ((len = zis.read(buffer)) != -1) {
                            fos.write(buffer, 0, len);
                        }
                    }
                }
                zis.closeEntry();
            }
        }
    }

    private HttpURLConnection openConnection(String urlStr) throws IOException {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestProperty("User-Agent", "HyperDesktopLauncher/1.0");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        int code = conn.getResponseCode();
        if (code >= 300 && code < 400) {
            String location = conn.getHeaderField("Location");
            conn.disconnect();
            if (location != null) {
                return openConnection(location);
            }
        }
        if (code != HttpURLConnection.HTTP_OK) {
            throw new IOException("Error HTTP " + code + " al conectar con " + urlStr);
        }
        return conn;
    }

    private static byte[] readAllBytes(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int len;
        while ((len = in.read(buffer)) != -1) {
            baos.write(buffer, 0, len);
        }
        return baos.toByteArray();
    }
}
