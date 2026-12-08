import json
import os
import sys

def build_cmd(version_json_path, game_dir, username="JugadorOffline", min_mb=1024, max_mb=4096, width=1280, height=720, fullscreen=False, is_mac=False):
    with open(version_json_path, "r", encoding="utf-8") as f:
        data = json.load(f)

    main_class = data.get("mainClass", "net.minecraft.client.main.Main")
    version_id = data.get("id", "custom-version")
    asset_index = (data.get("assetIndex") or {}).get("id", "5")

    sep = ":" if is_mac else ";"
    libs_dir = os.path.join(game_dir, "libraries")
    client_jar = os.path.join(game_dir, "versions", version_id, f"{version_id}.jar")
    natives_dir = os.path.join(game_dir, "natives", version_id)
    assets_dir = os.path.join(game_dir, "assets")

    cmd = [
        "java",
        f"-Xms{min_mb}m",
        f"-Xmx{max_mb}m",
        "-XX:+UseG1GC",
        "-XX:+ParallelRefProcEnabled",
        "-XX:MaxGCPauseMillis=50",
    ]
    if is_mac:
        cmd.append("-XstartOnFirstThread")

    cmd.extend([
        f'-Djava.library.path="{natives_dir}"',
        "-cp",
        f'"{os.path.join(libs_dir, "*")} "{sep.join([])}{sep}"{client_jar}"'.replace('" ', '"').replace('""', '"'),
        main_class,
        "--username", username,
        "--version", version_id,
        "--gameDir", f'"{game_dir}"',
        "--assetsDir", f'"{assets_dir}"',
        "--assetIndex", asset_index,
        "--uuid", "00000000-0000-0000-0000-000000000000",
        "--accessToken", "0",
        "--width", str(width),
        "--height", str(height),
    ])
    if fullscreen:
        cmd.append("--fullscreen")

    return " ".join(cmd)

if __name__ == "__main__":
    if len(sys.argv) < 3:
        print("Uso: python3 tools/build_pc_launch_cmd.py <ruta_version.json> <ruta_gameDir> [--mac] [--fullscreen]")
        sys.exit(1)
    v_json = sys.argv[1]
    g_dir = sys.argv[2]
    mac_flag = "--mac" in sys.argv
    fs_flag = "--fullscreen" in sys.argv
    print(build_cmd(v_json, g_dir, fullscreen=fs_flag, is_mac=mac_flag))
