import os
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor

from build import filename
from environment import BUILD, DIST, ROOT, VERSIONS

LOGS = BUILD / "checks"
LANES = 5


def call(name, *command):
    log = LOGS / (name + ".log")
    with log.open("wb") as out:
        rc = subprocess.call([sys.executable, "-X", "utf8", *map(str, command)], cwd=ROOT, stdout=out,
                             stderr=subprocess.STDOUT, env={**os.environ, "LOADWEAVE_OFFLINE": "1"})
    return log.read_text(encoding="utf-8", errors="replace"), rc


def suite(section, version):
    name = f"{version}-{section}"
    ok = call(name, "tools/suite.py", section, "--game", version)[1] == 0
    print("OK  " if ok else "FAIL", name, flush=True)
    return ok


def local():
    base = f"-loadweave,{DIST / filename('26.2')},+opt:particles~2"
    cases = {
        "switch": "+D:-Dprobe.switch=true,+D:-Dprobe.ambient=true",
        "opengl": '+D:-Dprobe.fight=true,+opt:preferredGraphicsBackend~"opengl"',
        "nopolydium": "+D:-Dprobe.fight=true,-polydium",
    }
    passed = True
    for name, flags in cases.items():
        flags += ",+D:-Dprobe.scene=geared"
        text, _ = call("local-" + name, "tools/pacing/java_run.py", 1, f"{name}={base},{flags}")
        ok = "PROBE done" in text and f"== {name} r0 rc=0 " in text
        print("OK  " if ok else "FAIL", "local", name, flush=True)
        passed &= ok
    return passed


if __name__ == "__main__":
    if sys.argv[1:] == ["local"]:
        sys.exit(0 if local() else 1)
    LOGS.mkdir(parents=True, exist_ok=True)
    with ThreadPoolExecutor(LANES) as pool:
        jobs = [pool.submit(local), *(pool.submit(suite, s, v) for s in ("core", "compat") for v in VERSIONS)]
        results = [job.result() for job in jobs]
    sys.exit(0 if all(results) else 1)
