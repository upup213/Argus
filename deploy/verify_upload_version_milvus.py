"""Run the versioned upload probe against a fresh, port-free Milvus container."""
import hashlib
import json
import pathlib
import subprocess
import sys
import tempfile
import time
import uuid
import zipfile


def run(*args, **kwargs):
    return subprocess.run(["docker", *args], check=True, text=True, capture_output=True, **kwargs).stdout


def verify(jar, probe, image):
    prefix = "argus-upload-uat-" + uuid.uuid4().hex[:12]
    db = prefix + "-milvus"
    with tempfile.TemporaryDirectory(prefix=prefix) as tmp:
        root = pathlib.Path(tmp)
        with zipfile.ZipFile(jar) as archive:
            archive.extractall(root, [x for x in archive.namelist() if x.startswith(("BOOT-INF/classes/", "BOOT-INF/lib/"))])
        with zipfile.ZipFile(probe) as archive:
            archive.extractall(root / "probe")
        config = root / "embedEtcd.yaml"
        config.write_text("listen-client-urls: http://0.0.0.0:2379\nadvertise-client-urls: http://127.0.0.1:2379\nquota-backend-bytes: 4294967296\n")
        run("network", "create", prefix)
        started = False
        try:
            run("run", "--pull=never", "-d", "--name", db, "--network", prefix, "--network-alias", "milvus",
                "--memory", "5g", "-v", f"{config}:/milvus/configs/embedEtcd.yaml:ro",
                "-e", "ETCD_USE_EMBED=true", "-e", "ETCD_DATA_DIR=/var/lib/milvus/etcd",
                "-e", "ETCD_CONFIG_PATH=/milvus/configs/embedEtcd.yaml", "-e", "COMMON_STORAGETYPE=local",
                image, "milvus", "run", "standalone")
            started = True
            for _ in range(45):
                try:
                    run("exec", db, "curl", "--max-time", "2", "-fsS", "http://127.0.0.1:9091/healthz")
                    break
                except subprocess.CalledProcessError:
                    time.sleep(2)
            else:
                raise RuntimeError("Milvus failed to become healthy")
            try:
                result = run("run", "--pull=never", "--rm", "--name", prefix + "-probe", "--network", prefix,
                             "--memory", "1g", "-v", f"{root}:/work", "eclipse-temurin:17-jre", "java", "-Xmx640m",
                             "-cp", "/work/probe:/work/BOOT-INF/classes:/work/BOOT-INF/lib/*",
                             "org.example.service.UploadVersionMilvusProbe", "http://milvus:19530", "/work/state", timeout=180)
            except subprocess.CalledProcessError as error:
                raise RuntimeError("Milvus probe failed\n" + error.stdout[-5000:] + error.stderr[-3500:]) from None
            if "UPLOAD_VERSION_PROBE_PASSED" not in result:
                raise RuntimeError("Probe did not finish")
        finally:
            subprocess.run(["docker", "rm", "-f", "-v", prefix + "-probe"], capture_output=True)
            if started:
                run("rm", "-f", "-v", db)
            run("network", "rm", prefix)
    print(json.dumps({"sha256": hashlib.sha256(jar.read_bytes()).hexdigest(), "milvusImage": image,
                      "cases": ["initial publication", "old results after each new batch", "new results after publication",
                                "same new results after reopening state"], "embedding": "deterministic fixture", "cleaned": True}, indent=2))


if __name__ == "__main__":
    verify(pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), sys.argv[3])
