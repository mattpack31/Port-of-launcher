package net.hyper.desktop;

import java.io.File;

public class RealLaunchTest {

    public static void main(String[] args) throws Exception {
        if (args.length < 4) {
            System.out.println("Uso: RealLaunchTest <version.json> <gameDir> <librariesDir> <clientJar> [javaMajor] [username]");
            return;
        }

        GameLauncherService.LaunchRequest req = new GameLauncherService.LaunchRequest();
        req.versionJson = new File(args[0]);
        req.gameDir = new File(args[1]);
        req.librariesDir = new File(args[2]);
        req.clientJar = new File(args[3]);
        req.javaMajor = (args.length >= 5) ? Integer.parseInt(args[4]) : 21;
        req.username = (args.length >= 6) ? args[5] : "Player";

        GameLauncherService service = new GameLauncherService();
        Process process = service.launch(req);
        System.out.println("Proceso iniciado con PID: " + process.pid());
        int exitCode = process.waitFor();
        System.out.println("Proceso finalizado con código: " + exitCode);
    }
}
