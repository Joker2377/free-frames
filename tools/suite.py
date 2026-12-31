"""Run release checks serially. Each game is isolated. Test runs do not install anything."""
import argparse
import subprocess
import sys

from environment import ROOT, VERSIONS


def steps(versions, section):
    if section in ("all", "core"):
        yield ["audit", *versions]
        yield ["gametest", *versions]
        yield ["verify", *versions, "--heavy", "--compare", "all"]
        yield ["packs", *versions, "--disable", "zipDirectory"]
        yield ["sidebar", *versions]
        yield ["vulkan", *versions]
        yield ["world", *versions, "--disable", "worldTransitions"]
        yield ["transit", *versions, "--disable", "all"]
        yield ["transit", *versions, "--backend", "vulkan"]
    if section in ("all", "compat"):
        yield ["audit", *versions, "--stack", "extended"]
        yield ["transit", *versions, "--compat"]
        yield ["world", *versions, "--compat", "--screenshots"]
        yield ["packs", *versions, "--stack", "extended"]
        yield ["vulkan", *versions, "--stack", "extended"]
        if newer := [v for v in versions if v != "26.2"]:
            for mode in ("transit", "world", "vulkan"):
                yield [mode, *newer, "--stack", "polydium"]
            for mode in ("transit", "world", "packs"):
                yield [mode, *newer, "--stack", "modern", "--backend", "vulkan"]
        if "26.2" in versions:
            for mode in ("world", "packs"):
                yield [mode, "26.2", "--stack", "modern"]
    if section in ("all", "speed"):
        for i, version in enumerate(versions):
            for j, size in enumerate((["--heavy"], [])):
                for baseline in ([[], ["--baseline"]] if (i+j) % 2 else [["--baseline"], []]):
                    yield ["bench", version, *size, *baseline]


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("section", nargs="?", choices=["all", "core", "compat", "speed"], default="all")
    cli.add_argument("--game", action="append", choices=list(VERSIONS))
    cli.add_argument("--list", action="store_true")
    args = cli.parse_args()
    errors = []
    for job in steps(args.game or list(VERSIONS), args.section):
        print(">>> " + " ".join(job), flush=True)
        if not args.list:
            rc = subprocess.call([sys.executable, "-X", "utf8", str(ROOT / "tools/check.py"), *job], cwd=ROOT)
            if rc:
                errors.append(job)
    if errors:
        print(f"Failed checks: {errors}")
    return int(bool(errors))


if __name__ == "__main__":
    sys.exit(main())
