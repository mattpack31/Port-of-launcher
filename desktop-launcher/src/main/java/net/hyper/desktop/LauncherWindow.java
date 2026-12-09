package net.hyper.desktop;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.io.OutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

public class LauncherWindow extends JFrame {

    private final VersionSelectionService selectionService = new VersionSelectionService();
    private final List<VersionSelectionService.VersionEntry> catalog = new ArrayList<>();

    private final JComboBox<VersionSelectionService.SelectionMode> modeCombo =
            new JComboBox<>(VersionSelectionService.SelectionMode.values());
    private final JComboBox<String> versionCombo = new JComboBox<>();
    private final JLabel resolvedLabel = new JLabel("Version resuelta: -");
    private final JTextField usernameField = new JTextField("JugadorOffline", 16);
    private final JComboBox<Integer> javaVersionCombo = new JComboBox<>(new Integer[]{21, 17, 25, 8});
    private final JTextField gameDirField = new JTextField(
            new File(System.getProperty("user.home"), "mc-test/game").getAbsolutePath(), 26);
    private final JTextField versionJsonField = new JTextField(
            new File(System.getProperty("user.home"), "mc-test/fabric-1.21.11-full.json").getAbsolutePath(), 26);
    private final JTextArea logArea = new JTextArea(12, 54);
    private final JButton launchButton = new JButton("Lanzar Minecraft");

    public LauncherWindow() {
        super("Hyper Desktop Launcher");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        catalog.addAll(selectionService.loadVersions());
        for (VersionSelectionService.VersionEntry entry : catalog) {
            versionCombo.addItem(entry.id);
        }

        JPanel topPanel = new JPanel(new GridLayout(0, 2, 6, 6));
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 4, 10));

        topPanel.add(new JLabel("Modo de seleccion:"));
        topPanel.add(modeCombo);

        topPanel.add(new JLabel("Version disponible:"));
        topPanel.add(versionCombo);

        topPanel.add(new JLabel("Resolucion automatica:"));
        topPanel.add(resolvedLabel);

        topPanel.add(new JLabel("Usuario (modo offline):"));
        topPanel.add(usernameField);

        topPanel.add(new JLabel("Java Major:"));
        topPanel.add(javaVersionCombo);

        topPanel.add(new JLabel("Carpeta del juego (gameDir):"));
        topPanel.add(gameDirField);

        topPanel.add(new JLabel("Version JSON:"));
        topPanel.add(versionJsonField);

        add(topPanel, BorderLayout.NORTH);

        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        add(new JScrollPane(logArea), BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
        bottomPanel.add(launchButton);
        add(bottomPanel, BorderLayout.SOUTH);

        modeCombo.addActionListener(e -> updateResolutionPreview());
        versionCombo.addActionListener(e -> updateResolutionPreview());
        launchButton.addActionListener(e -> triggerLaunch());

        updateResolutionPreview();
        redirectSystemOutput();
        pack();
        setLocationRelativeTo(null);
    }

    private void updateResolutionPreview() {
        VersionSelectionService.SelectionMode mode =
                (VersionSelectionService.SelectionMode) modeCombo.getSelectedItem();
        boolean isSpecific = mode == VersionSelectionService.SelectionMode.SPECIFIC;
        versionCombo.setEnabled(isSpecific);

        String chosen = (String) versionCombo.getSelectedItem();
        VersionSelectionService.VersionEntry resolved =
                selectionService.resolveVersion(catalog, mode, chosen);
        resolvedLabel.setText("Version resuelta: " + resolved.id + " (" + resolved.type + ")");
        File autoJson = resolveVersionJsonFile(resolved);
        if (autoJson.exists()) {
            versionJsonField.setText(autoJson.getAbsolutePath());
        }
    }

    private void triggerLaunch() {
        launchButton.setEnabled(false);
        updateResolutionPreview();

        VersionSelectionService.SelectionMode mode =
                (VersionSelectionService.SelectionMode) modeCombo.getSelectedItem();
        String chosen = (String) versionCombo.getSelectedItem();
        VersionSelectionService.VersionEntry resolved =
                selectionService.resolveVersion(catalog, mode, chosen);

        new Thread(() -> {
            try {
                appendLog("Seleccionado modo: " + mode.getLabel() + " -> " + resolved.id);
                File gameDir = new File(gameDirField.getText().trim());
                File versionJson = selectionService.ensureVersionFiles(gameDir, resolved, this::appendLog);
                SwingUtilities.invokeLater(() -> versionJsonField.setText(versionJson.getAbsolutePath()));
                File librariesDir = new File(gameDir, "libraries");
                String mcVer = "fabric-release".equals(resolved.type) ? resolved.releaseTime : resolved.id;
                File clientJar = new File(gameDir, "versions/" + mcVer + "/" + mcVer + ".jar");

                GameLauncherService.LaunchRequest req = new GameLauncherService.LaunchRequest();
                req.versionJson = versionJson;
                req.gameDir = gameDir;
                req.librariesDir = librariesDir;
                req.clientJar = clientJar;
                req.javaMajor = (Integer) javaVersionCombo.getSelectedItem();
                req.username = usernameField.getText().trim();
                req.inheritIo = false;

                GameLauncherService service = new GameLauncherService();
                Process process = service.launch(req);
                appendLog("Proceso iniciado (PID: " + process.pid() + ")");
                int exitCode = process.waitFor();
                appendLog("Proceso finalizado con codigo: " + exitCode);
            } catch (Exception ex) {
                appendLog("Error al lanzar: " + ex.getMessage());
            } finally {
                SwingUtilities.invokeLater(() -> launchButton.setEnabled(true));
            }
        }).start();
    }

    private void redirectSystemOutput() {
        PrintStream ps = new PrintStream(new OutputStream() {
            private final StringBuilder lineBuffer = new StringBuilder();

            @Override
            public void write(int b) {
                char c = (char) b;
                if (c == '\n') {
                    String line = lineBuffer.toString();
                    lineBuffer.setLength(0);
                    appendLog(line);
                } else {
                    lineBuffer.append(c);
                }
            }
        }, true);
        System.setOut(ps);
        System.setErr(ps);
    }

    private void appendLog(String msg) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(msg + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LauncherWindow().setVisible(true));
    }

    private File resolveVersionJsonFile(VersionSelectionService.VersionEntry resolved) {
        File gameDir = new File(gameDirField.getText().trim());
        File versionsDir = new File(gameDir, "versions");

        File directJson = new File(versionsDir, resolved.id + "/" + resolved.id + ".json");
        if (directJson.exists()) {
            return directJson;
        }

        if (resolved.releaseTime != null && resolved.releaseTime.matches("\\d+\\.\\d+(\\.\\d+)?")) {
            File mcJson = new File(versionsDir, resolved.releaseTime + "/" + resolved.releaseTime + ".json");
            if (mcJson.exists()) {
                return mcJson;
            }
        }

        return new File(versionJsonField.getText().trim());
    }


    private java.util.List<String> buildDesktopJvmArgs(LaunchConfigService.ConfigData cfg) {
        java.util.List<String> args = new java.util.ArrayList<>();
        args.add("-Xms" + cfg.minRamMb + "m");
        args.add("-Xmx" + cfg.maxRamMb + "m");
        if (cfg.g1gcOptimization) {
            args.add("-XX:+UseG1GC");
            args.add("-XX:+ParallelRefProcEnabled");
            args.add("-XX:MaxGCPauseMillis=50");
        }
        String osName = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        if (osName.contains("mac")) {
            args.add("-XstartOnFirstThread");
        }
        if (cfg.extraJvmArgs != null && !cfg.extraJvmArgs.trim().isEmpty()) {
            for (String token : cfg.extraJvmArgs.trim().split("\\s+")) {
                if (!token.isEmpty()) {
                    args.add(token);
                }
            }
        }
        return args;
    }


    private static class MotivationalQuoteEngine {
        private static final String[] OPENERS = {
            "¡Vamos con todo, %s!",
            "¡Qué nivel, %s!",
            "¡A romperla hoy, %s!",
            "¡Dale sin miedo, %s!",
            "¡Modo builder activado, %s!"
        };

        private static final String[] CORES = {
            "ese modpack va a quedar épico.",
            "cada ajuste acerca el launcher a su mejor versión.",
            "hoy se arma rendimiento fino y cero lag.",
            "la constancia siempre gana en cada build.",
            "tu setup está tomando forma de obra maestra."
        };

        private final java.util.Random rng = new java.util.Random();
        private String lastPhrase = "";

        String nextPhrase(String username) {
            String user = (username != null && !username.trim().isEmpty()) ? username.trim() : "mattpack31";
            String candidate = lastPhrase;
            for (int i = 0; i < 5 && candidate.equals(lastPhrase); i++) {
                String op = String.format(OPENERS[rng.nextInt(OPENERS.length)], user);
                String core = CORES[rng.nextInt(CORES.length)];
                candidate = op + " " + core;
            }
            lastPhrase = candidate;
            return candidate;
        }
    }


    private static class LightweightLocalQuoteServer {
        private com.sun.net.httpserver.HttpServer server;
        private final MotivationalQuoteEngine engine;
        private int port = -1;

        LightweightLocalQuoteServer(MotivationalQuoteEngine engine) {
            this.engine = engine;
        }

        void start(String username) {
            if (server != null) {
                return;
            }
            try {
                com.sun.net.httpserver.HttpServer srv = com.sun.net.httpserver.HttpServer.create(
                        new java.net.InetSocketAddress("127.0.0.1", 0), 0);
                this.port = srv.getAddress().getPort();
                srv.createContext("/quote", exchange -> {
                    String user = (username != null && !username.trim().isEmpty()) ? username.trim() : "mattpack31";
                    String phrase = engine.nextPhrase(user);
                    byte[] bytes = phrase.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().add("Content-Type", "text/plain; charset=UTF-8");
                    exchange.sendResponseHeaders(200, bytes.length);
                    try (java.io.OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                });
                srv.setExecutor(java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                    Thread t = new Thread(r, "hyper-tiny-quote-srv");
                    t.setDaemon(true);
                    return t;
                }));
                srv.start();
                this.server = srv;
            } catch (Exception ignored) {
                this.server = null;
                this.port = -1;
            }
        }

        String fetchQuote(String username) {
            if (server != null && port > 0) {
                try {
                    java.net.URL url = new java.net.URL("http://127.0.0.1:" + port + "/quote");
                    java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(150);
                    conn.setReadTimeout(200);
                    if (conn.getResponseCode() == 200) {
                        try (java.io.BufferedReader br = new java.io.BufferedReader(
                                new java.io.InputStreamReader(conn.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
                            String line = br.readLine();
                            if (line != null && !line.trim().isEmpty()) {
                                return line.trim();
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }
            return engine.nextPhrase(username);
        }

        void stop() {
            if (server != null) {
                try {
                    server.stop(0);
                } catch (Exception ignored) {
                }
                server = null;
                port = -1;
            }
        }
    }


    private static class ModStoreMusicPlayer {
        private volatile boolean running = false;
        private Thread worker;

        void start() {
            if (running) {
                return;
            }
            running = true;
            worker = new Thread(() -> {
                final float sampleRate = 22050f;
                final int[] notesHz = {262, 330, 392, 440, 392, 330, 294, 349};
                int step = 0;
                javax.sound.sampled.SourceDataLine line = null;
                try {
                    javax.sound.sampled.AudioFormat fmt = new javax.sound.sampled.AudioFormat(sampleRate, 8, 1, true, false);
                    line = javax.sound.sampled.AudioSystem.getSourceDataLine(fmt);
                    line.open(fmt, 4096);
                    line.start();

                    int noteSamples = (int) (sampleRate * 0.28);
                    byte[] buf = new byte[noteSamples];
                    while (running) {
                        double freq = notesHz[step % notesHz.length];
                        for (int i = 0; i < noteSamples && running; i++) {
                            double env = Math.sin(Math.PI * i / noteSamples);
                            double wave = Math.sin(2.0 * Math.PI * freq * i / sampleRate);
                            buf[i] = (byte) (wave * env * 22.0);
                        }
                        if (running) {
                            line.write(buf, 0, noteSamples);
                        }
                        step++;
                    }
                } catch (Exception ignored) {
                } finally {
                    if (line != null) {
                        try {
                            line.stop();
                            line.close();
                        } catch (Exception ignored) {
                        }
                    }
                    running = false;
                }
            }, "hyper-modstore-music");
            worker.setDaemon(true);
            worker.start();
        }

        void stop() {
            running = false;
            if (worker != null) {
                worker.interrupt();
                worker = null;
            }
        }
    }


    private void launchWithArgs(java.util.List<String> args, java.io.File workDir) {
        if (args == null || args.isEmpty()) {
            return;
        }
        Thread launcherThread = new Thread(() -> {
            try {
                ProcessBuilder pb = new ProcessBuilder(args);
                if (workDir != null && workDir.isDirectory()) {
                    pb.directory(workDir);
                }
                pb.redirectErrorStream(true);
                Process proc = pb.start();
                try (java.io.BufferedReader reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(proc.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        final String logLine = line;
                        javax.swing.SwingUtilities.invokeLater(() -> appendLaunchLog(logLine));
                    }
                }
                int exitCode = proc.waitFor();
                javax.swing.SwingUtilities.invokeLater(() ->
                        appendLaunchLog("Proceso finalizado con código: " + exitCode));
            } catch (Exception ex) {
                javax.swing.SwingUtilities.invokeLater(() ->
                        appendLaunchLog("Error al lanzar con ProcessBuilder: " + ex.getMessage()));
            }
        }, "hyper-game-launcher");
        launcherThread.setDaemon(true);
        launcherThread.start();
    }

    private void appendLaunchLog(String message) {
        System.out.println("[HyperLauncher] " + message);
    }

    private java.util.List<String> buildDefaultLaunchArgs() {
        String javaBin = System.getProperty("java.home") + java.io.File.separator + "bin" + java.io.File.separator + "java";
        java.util.List<String> cmd = new java.util.ArrayList<>();
        cmd.add(javaBin);
        cmd.add("-XX:+UseG1GC");
        cmd.add("-XX:+DisableExplicitGC");
        cmd.add("-version");
        return cmd;
    }

    private void triggerLaunchFromButton() {
        java.io.File gameDir = new java.io.File(System.getProperty("user.home"), ".hyper-launcher");
        quickPreLaunchCheck(gameDir, "Forge", "1.21.1");
        launchWithArgs(applyLoaderJvmFlags(buildDefaultLaunchArgs(), "Forge"), gameDir);
    }


    private java.util.List<String> getAvailableVersionsForLoader(String loader) {
        java.util.List<String> fabricVersions = new java.util.ArrayList<>();
        javax.swing.JComboBox<?> foundCombo = findVersionComboBox(this.getContentPane());
        if (foundCombo != null) {
            for (int i = 0; i < foundCombo.getItemCount(); i++) {
                Object item = foundCombo.getItemAt(i);
                if (item != null) {
                    String s = item.toString().trim();
                    if (!s.isEmpty() && !s.equalsIgnoreCase("Forge") && !s.equalsIgnoreCase("Vanilla")) {
                        fabricVersions.add(s);
                    }
                }
            }
        }
        if (fabricVersions.isEmpty()) {
            fabricVersions.add("1.21.4");
            fabricVersions.add("1.21.1");
            fabricVersions.add("1.20.1");
        }
        String mode = (loader == null) ? "Vanilla" : loader.trim();
        java.util.List<String> result = new java.util.ArrayList<>();
        for (String v : fabricVersions) {
            if ("Forge".equalsIgnoreCase(mode)) {
                result.add(v + " (Forge)");
            } else if ("Vanilla".equalsIgnoreCase(mode)) {
                result.add(v + " (Vanilla)");
            } else {
                result.add(v);
            }
        }
        return result;
    }

    private javax.swing.JComboBox<?> findVersionComboBox(java.awt.Component comp) {
        if (comp instanceof javax.swing.JComboBox<?>) {
            javax.swing.JComboBox<?> cb = (javax.swing.JComboBox<?>) comp;
            if (cb.getItemCount() > 0) {
                return cb;
            }
        }
        if (comp instanceof java.awt.Container) {
            for (java.awt.Component child : ((java.awt.Container) comp).getComponents()) {
                javax.swing.JComboBox<?> found = findVersionComboBox(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private java.util.List<String> applyLoaderJvmFlags(java.util.List<String> baseArgs, String selectedLoader) {
        java.util.List<String> args = new java.util.ArrayList<>(baseArgs);
        if ("Forge".equalsIgnoreCase(selectedLoader)) {
            args.add("-XX:+UseG1GC");
            args.add("-XX:+ParallelRefProcEnabled");
            args.add("-XX:MaxGCPauseMillis=40");
            args.add("-XX:+UnlockExperimentalVMOptions");
            args.add("-XX:+DisableExplicitGC");
            args.add("-Dfml.ignoreInvalidMinecraftCertificates=true");
            args.add("-Dfml.ignorePendingTextures=true");
        } else {
            args.add("-XX:+UseG1GC");
            args.add("-XX:+DisableExplicitGC");
        }
        return args;
    }


    private void handleCrashAndRecoverMod(String recentLog, java.io.File gameDir, String loader, String mcVersion) {
        String query = extractCrashModQuery(recentLog, gameDir);
        if (query == null || query.isBlank()) {
            appendLaunchLog("El juego cerro con error, pero no se detecto un mod o dependencia identificable.");
            return;
        }
        java.io.File modsDir = new java.io.File(gameDir, "mods");
        if (!modsDir.exists()) {
            modsDir.mkdirs();
        }
        appendLaunchLog("Crash detectado. Buscando '" + query + "' en ModStoreService para " + loader + " (" + mcVersion + ")...");
        Thread worker = new Thread(() -> {
            boolean saved = attemptDownloadToMods(query, loader, mcVersion, modsDir);
            javax.swing.SwingUtilities.invokeLater(() -> appendLaunchLog(
                    saved
                            ? "Mod/dependencia guardado en mods/ para '" + query + "'."
                            : "No se encontro un archivo automatico para '" + query + "'."
            ));
        }, "hyper-crash-mod-recovery");
        worker.setDaemon(true);
        worker.start();
    }

    private String extractCrashModQuery(String recentLog, java.io.File gameDir) {
        String source = (recentLog == null) ? "" : recentLog;
        java.io.File crashDir = new java.io.File(gameDir, "crash-reports");
        if (crashDir.isDirectory()) {
            java.io.File[] reports = crashDir.listFiles((d, name) -> name.endsWith(".txt"));
            if (reports != null && reports.length > 0) {
                java.util.Arrays.sort(reports, java.util.Comparator.comparingLong(java.io.File::lastModified).reversed());
                try {
                    String content = java.nio.file.Files.readString(reports[0].toPath(), java.nio.charset.StandardCharsets.UTF_8);
                    source = source + "\n" + content;
                } catch (Exception ignored) {
                }
            }
        }
        String lower = source.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("missing mandatory dependencies") || lower.contains("mod resolution failed") || lower.contains("noclassdeffounderror")) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("([a-zA-Z0-9_\\-]{3,35})").matcher(source);
            while (m.find()) {
                String token = m.group(1).toLowerCase(java.util.Locale.ROOT);
                if (!token.equals("missing") && !token.equals("mandatory") && !token.equals("dependencies")
                        && !token.equals("resolution") && !token.equals("failed") && !token.equals("error")
                        && !token.equals("minecraft") && !token.equals("forge") && !token.equals("fabric")) {
                    return token;
                }
            }
        }
        return null;
    }

    private boolean attemptDownloadToMods(String query, String loader, String mcVersion, java.io.File modsDir) {
        if (query == null || query.isBlank() || modsDir == null) {
            return false;
        }
        if (!modsDir.exists() && !modsDir.mkdirs()) {
            return false;
        }

        // 1) Intentar usar ModStoreService si existe en el classpath/paquete
        try {
            String[] candidateClasses = {
                "net.hyper.desktop.ModStoreService",
                "net.hyper.ModStoreService",
                "net.hyper.service.ModStoreService"
            };
            for (String clsName : candidateClasses) {
                try {
                    Class<?> svcClass = Class.forName(clsName);
                    Object instance = null;
                    try {
                        java.lang.reflect.Method getInstance = svcClass.getMethod("getInstance");
                        instance = getInstance.invoke(null);
                    } catch (NoSuchMethodException ignored) {
                        java.lang.reflect.Constructor<?> ctor = svcClass.getDeclaredConstructor();
                        ctor.setAccessible(true);
                        instance = ctor.newInstance();
                    }
                    if (instance != null) {
                        for (java.lang.reflect.Method m : svcClass.getMethods()) {
                            String mName = m.getName().toLowerCase(java.util.Locale.ROOT);
                            if ((mName.contains("download") || mName.contains("install")) && m.getParameterCount() >= 2) {
                                Object res = m.invoke(instance, query, loader, mcVersion, modsDir);
                                if (res instanceof Boolean && (Boolean) res) {
                                    return true;
                                }
                                if (res != null && !(res instanceof Boolean)) {
                                    return true;
                                }
                            }
                        }
                    }
                } catch (ClassNotFoundException ignored) {
                }
            }
        } catch (Throwable ignored) {
        }

        // 2) Respaldo directo via Modrinth API (query + loader + mcVersion)
        try {
            String cleanQuery = java.net.URLEncoder.encode(query.trim(), java.nio.charset.StandardCharsets.UTF_8);
            String cleanLoader = (loader == null || loader.isBlank()) ? "forge" : loader.trim().toLowerCase(java.util.Locale.ROOT);
            String facets = "[[\"categories:" + cleanLoader + "\"]";
            if (mcVersion != null && !mcVersion.isBlank()) {
                facets += ",[\"versions:" + mcVersion.trim() + "\"]";
            }
            facets += "]";
            String encodedFacets = java.net.URLEncoder.encode(facets, java.nio.charset.StandardCharsets.UTF_8);
            String searchUrl = "https://api.modrinth.com/v2/search?query=" + cleanQuery + "&limit=1&facets=" + encodedFacets;

            String searchJson = httpGetString(searchUrl);
            if (searchJson == null || searchJson.isBlank()) {
                return false;
            }

            java.util.regex.Matcher slugMatcher = java.util.regex.Pattern
                    .compile("\"slug\"\\s*:\\s*\"([^\"]+)\"")
                    .matcher(searchJson);
            if (!slugMatcher.find()) {
                return false;
            }
            String slug = slugMatcher.group(1);

            String verUrl = "https://api.modrinth.com/v2/project/" + slug + "/version";
            String verJson = httpGetString(verUrl);
            if (verJson == null || verJson.isBlank()) {
                return false;
            }

            java.util.regex.Matcher urlMatcher = java.util.regex.Pattern
                    .compile("\"url\"\\s*:\\s*\"(https://cdn\\.modrinth\\.com/[^\"]+\\.jar)\"")
                    .matcher(verJson);
            java.util.regex.Matcher fileMatcher = java.util.regex.Pattern
                    .compile("\"filename\"\\s*:\\s*\"([^\"]+\\.jar)\"")
                    .matcher(verJson);

            if (urlMatcher.find()) {
                String jarUrl = urlMatcher.group(1);
                String fileName = fileMatcher.find() ? fileMatcher.group(1) : (slug + ".jar");
                java.io.File outFile = new java.io.File(modsDir, fileName);
                if (outFile.exists() && outFile.length() > 0) {
                    return true;
                }
                return downloadBinaryFile(jarUrl, outFile);
            }
        } catch (Exception ex) {
            appendLaunchLog("Error consultando Modrinth para '" + query + "': " + ex.getMessage());
        }
        return false;
    }

    private String httpGetString(String urlStr) throws Exception {
        java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(10000);
        conn.setRequestProperty("User-Agent", "HyperLauncher/2.9.4 (contact@hyper.local)");
        if (conn.getResponseCode() != 200) {
            return null;
        }
        try (java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(conn.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }

    private boolean downloadBinaryFile(String urlStr, java.io.File dest) throws Exception {
        java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("User-Agent", "HyperLauncher/2.9.4 (contact@hyper.local)");
        if (conn.getResponseCode() != 200) {
            return false;
        }
        java.io.File temp = new java.io.File(dest.getParentFile(), dest.getName() + ".part");
        try (java.io.InputStream in = conn.getInputStream();
             java.io.FileOutputStream out = new java.io.FileOutputStream(temp)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
        }
        if (temp.length() <= 0) {
            temp.delete();
            return false;
        }
        if (dest.exists()) {
            dest.delete();
        }
        return temp.renameTo(dest);
    }


    private void quickPreLaunchCheck(java.io.File gameDir, String loader, String mcVersion) {
        if (gameDir == null) {
            return;
        }
        java.io.File modsDir = new java.io.File(gameDir, "mods");
        if (!modsDir.exists()) {
            modsDir.mkdirs();
            appendLaunchLog("[Chequeo rápido] Carpeta mods/ creada en " + modsDir.getAbsolutePath());
            return;
        }
        java.io.File[] jars = modsDir.listFiles((d, name) -> name.toLowerCase(java.util.Locale.ROOT).endsWith(".jar"));
        int jarCount = (jars == null) ? 0 : jars.length;
        appendLaunchLog("[Chequeo rápido] " + jarCount + " archivo(s) .jar detectado(s) en mods/ para " + loader + " (" + mcVersion + ").");

        if (jarCount > 0) {
            java.util.Set<String> existingNames = new java.util.HashSet<>();
            for (java.io.File jf : jars) {
                existingNames.add(jf.getName().toLowerCase(java.util.Locale.ROOT));
            }
            java.util.Map<String, String> commonDeps = new java.util.LinkedHashMap<>();
            commonDeps.put("geckolib", "geckolib");
            commonDeps.put("architectury", "architectury-api");
            commonDeps.put("cloth-config", "cloth-config");

            for (java.util.Map.Entry<String, String> entry : commonDeps.entrySet()) {
                boolean referenced = existingNames.stream().anyMatch(n -> n.contains(entry.getKey()));
                boolean present = existingNames.stream().anyMatch(n -> n.contains(entry.getValue()));
                if (referenced && !present) {
                    appendLaunchLog("[Chequeo rápido] Posible dependencia faltante: " + entry.getValue());
                    Thread worker = new Thread(() -> {
                        boolean ok = attemptDownloadToMods(entry.getValue(), loader, mcVersion, modsDir);
                        javax.swing.SwingUtilities.invokeLater(() -> appendLaunchLog(
                                ok
                                        ? "[Chequeo rápido] Instalada dependencia: " + entry.getValue()
                                        : "[Chequeo rápido] Revisar dependencia manualmente si falla: " + entry.getValue()
                        ));
                    }, "hyper-quick-dep-check");
                    worker.setDaemon(true);
                    worker.start();
                }
            }
        }
    }


    private CharacterOverlayPanel modStoreCharacterOverlay;
    private boolean storeTransitionInProgress = false;

    private javax.swing.JPanel wrapModStoreWithCharacterOverlay(javax.swing.JPanel modStorePanel,
                                                                String username,
                                                                java.io.File gameDir) {
        if (modStorePanel == null) {
            return new javax.swing.JPanel(new java.awt.BorderLayout());
        }
        if (modStoreCharacterOverlay == null) {
            modStoreCharacterOverlay = new CharacterOverlayPanel();
        }
        javax.swing.JLayeredPane layered = new javax.swing.JLayeredPane();
        layered.setLayout(null);
        layered.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                int w = Math.max(1, layered.getWidth());
                int h = Math.max(1, layered.getHeight());
                modStorePanel.setBounds(0, 0, w, h);
                modStoreCharacterOverlay.setBounds(0, 0, w, h);
            }
        });
        layered.add(modStorePanel, javax.swing.JLayeredPane.DEFAULT_LAYER);
        layered.add(modStoreCharacterOverlay, javax.swing.JLayeredPane.PALETTE_LAYER);

        javax.swing.JPanel host = new javax.swing.JPanel(new java.awt.BorderLayout());
        host.add(layered, java.awt.BorderLayout.CENTER);
        modStoreCharacterOverlay.loadSkinAsync(username, gameDir);
        return host;
    }

    private void animateStoreTransition(javax.swing.JPanel container,
                                        javax.swing.JComponent fromView,
                                        javax.swing.JComponent toView,
                                        boolean enteringStore) {
        if (container == null || fromView == null || toView == null || fromView == toView || storeTransitionInProgress) {
            return;
        }
        storeTransitionInProgress = true;
        int width = Math.max(1, container.getWidth());
        int height = Math.max(1, container.getHeight());
        int direction = enteringStore ? 1 : -1;

        toView.setBounds(direction * width, 0, width, height);
        toView.setVisible(true);
        if (toView.getParent() != container) {
            container.add(toView);
        }
        container.setComponentZOrder(toView, 0);

        if (enteringStore && modStoreCharacterOverlay != null) {
            modStoreCharacterOverlay.enterStoreGreeting();
        }

        final long durationMs = 250L;
        final long startNano = System.nanoTime();
        javax.swing.Timer timer = new javax.swing.Timer(16, null);
        timer.addActionListener(e -> {
            float elapsedMs = (System.nanoTime() - startNano) / 1_000_000f;
            float rawT = Math.min(1f, Math.max(0f, elapsedMs / durationMs));
            float eased = 1f - (1f - rawT) * (1f - rawT);

            int offset = Math.round(width * eased);
            fromView.setBounds(-direction * offset, 0, width, height);
            toView.setBounds(direction * (width - offset), 0, width, height);
            container.revalidate();
            container.repaint();

            if (rawT >= 1f) {
                timer.stop();
                fromView.setVisible(false);
                toView.setBounds(0, 0, width, height);
                container.revalidate();
                container.repaint();
                storeTransitionInProgress = false;
            }
        });
        timer.start();
    }

    private void exitModStoreWithFarewell(Runnable afterFarewell) {
        if (modStoreCharacterOverlay != null) {
            modStoreCharacterOverlay.leaveStoreFarewell(() -> {
                if (afterFarewell != null) {
                    afterFarewell.run();
                }
            });
        } else if (afterFarewell != null) {
            afterFarewell.run();
        }
    }
}
