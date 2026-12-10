from dataclasses import dataclass, field, asdict
from typing import Dict, List, Optional
import json


@dataclass
class VersionMetadata:
    mc_version: str
    loader: str
    java_major: int
    loader_version: str = "latest"
    main_class: str = ""
    mojang_version_manifest_url: str = ""
    loader_profile_url: str = ""
    asset_index_id: Optional[str] = None
    asset_index_url: Optional[str] = None
    client_jar_url: Optional[str] = None
    client_jar_sha1: Optional[str] = None
    libraries: List[Dict[str, str]] = field(default_factory=list)
    jvm_args: List[str] = field(default_factory=list)
    game_args: List[str] = field(default_factory=list)
    extra_env: Dict[str, str] = field(default_factory=dict)

    def to_dict(self) -> Dict:
        return asdict(self)


def build_fabric_legacy_catalog() -> Dict[str, VersionMetadata]:
    entries = [
        ("1.19.4", 17),
        ("1.19.2", 17),
        ("1.18.2", 17),
        ("1.17.1", 16),
        ("1.16.5", 8),
        ("1.15.2", 8),
        ("1.14.4", 8),
    ]

    catalog: Dict[str, VersionMetadata] = {}
    for mc_ver, java_ver in entries:
        jvm_args = [
            f"-Xmx{{memory_mb}}m",
            f"-Xms{{min_memory_mb}}m",
        ]
        if java_ver >= 17:
            jvm_args.append("-XX:+UnlockExperimentalVMOptions")
        elif java_ver == 8:
            jvm_args.extend([
                "-XX:+UseG1GC",
                "-XX:+UnlockExperimentalVMOptions",
                "-XX:G1NewSizePercent=20",
            ])

        catalog[mc_ver] = VersionMetadata(
            mc_version=mc_ver,
            loader="fabric",
            java_major=java_ver,
            loader_version="latest",
            main_class="net.fabricmc.loader.impl.launch.knot.KnotClient",
            mojang_version_manifest_url="https://piston-meta.mojang.com/mc/game/version_manifest_v2.json",
            loader_profile_url=f"https://meta.fabricmc.net/v2/versions/loader/{mc_ver}/latest/profile/json",
            asset_index_id=mc_ver if mc_ver.count(".") == 1 else mc_ver.rsplit(".", 1)[0],
            jvm_args=jvm_args,
            game_args=[
                "--username", "{username}",
                "--version", f"fabric-loader-{{loader_version}}-{mc_ver}",
                "--gameDir", "{game_dir}",
                "--assetsDir", "{assets_dir}",
                "--assetIndex", "{asset_index}",
                "--uuid", "{uuid}",
                "--accessToken", "{access_token}",
                "--userType", "{user_type}",
            ],
        )
    return catalog


if __name__ == "__main__":
    data = {k: v.to_dict() for k, v in build_fabric_legacy_catalog().items()}
    print(json.dumps(data, indent=2, ensure_ascii=False))
