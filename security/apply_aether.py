#!/usr/bin/env python3
"""Apply a reviewed, commit-pinned native security overlay; fail closed on drift."""
from __future__ import annotations

import argparse
import hashlib
import os
from pathlib import Path, PurePosixPath
import stat
import subprocess
import tempfile
import sys

PIN = "d58f9d568083129ce2c767c85054021eb3ee6a38"
BLOBS = {
    "aether/src/tls.rs": "1145b3609d894fd6a8ce29ab7f186701280bd618",
    "aether/src/https.rs": "0abe9026f635e107800ded72b6fe0019cc7da4eb",
    "aether/src/masque_h2.rs": "31db87f67d8b66b763fc505bec32934bcfa8ab41",
    "aether/src/cli.rs": "2349ed31b56df9546f22e27cfead18323f18ba06",
    "aether/src/lib.rs": "898e17c61230ab13ab5463e4e5199094c9ab7dda",
    "aether/src/psiphon.rs": "313d4ce7694f0fb80ac7158e97dd94afc03b0a69",
}

class PatchError(RuntimeError):
    pass


def git(root: Path, *args: str) -> bytes:
    process = subprocess.run(["git", *args], cwd=root, stdout=subprocess.PIPE,
                             stderr=subprocess.PIPE, check=False)
    if process.returncode:
        raise PatchError(f"git {' '.join(args)} failed: {process.stderr.decode(errors='replace').strip()}")
    return process.stdout


def blob_id(data: bytes) -> str:
    return hashlib.sha1(f"blob {len(data)}\0".encode("ascii") + data).hexdigest()


def safe_path(root: Path, relative: str) -> Path:
    path = PurePosixPath(relative)
    if path.is_absolute() or ".." in path.parts or not path.parts:
        raise PatchError(f"Unsafe path: {relative}")
    current = root
    for part in path.parts:
        current = current / part
        if current.is_symlink():
            raise PatchError(f"Refusing symbolic link: {current}")
    return current


def atomic_write(path: Path, data: bytes) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    mode = stat.S_IMODE(path.stat().st_mode) if path.exists() else 0o644
    fd, temp_name = tempfile.mkstemp(prefix=".hardening-", dir=path.parent)
    try:
        with os.fdopen(fd, "wb") as handle:
            handle.write(data)
            handle.flush()
            os.fsync(handle.fileno())
        os.chmod(temp_name, mode)
        os.replace(temp_name, path)
    finally:
        if os.path.exists(temp_name):
            os.unlink(temp_name)


def plan_changes(root: Path, pin: str, blobs: dict[str, str], patch: Path,
                 reverse: bool = False) -> dict[Path, bytes]:
    """Compute exact output from committed bytes, accepting only pristine or exact patched files."""
    root = root.resolve()
    if Path(git(root, "rev-parse", "--show-toplevel").decode().strip()).resolve() != root:
        raise PatchError(f"Not a Git repository root: {root}")
    head = git(root, "rev-parse", "HEAD").decode().strip()
    if head != pin:
        # A local fork may have additional commits. The reviewed base must be an ancestor.
        try:
            git(root, "merge-base", "--is-ancestor", pin, head)
        except PatchError as error:
            raise PatchError(f"Reviewed commit {pin} is not an ancestor of {head}") from error
    patch = patch.resolve()
    with tempfile.TemporaryDirectory(prefix="pattng-overlay-") as temp_dir:
        stage = Path(temp_dir)
        original = {}
        for name, expected in blobs.items():
            data = git(root, "show", f"{pin}:{name}")
            if blob_id(data) != expected:
                raise PatchError(f"Baseline blob mismatch: {name}")
            original[name] = data
            dst = safe_path(stage, name)
            dst.parent.mkdir(parents=True, exist_ok=True)
            dst.write_bytes(data)
        # Validate in an isolated tree before touching the real checkout.
        # Explicit whitelist: only the reviewed files may be modified.
        stats = git(stage, "apply", "--numstat", "-z", str(patch))
        names = {entry.split(b"\t", 2)[2].decode() for entry in stats.split(b"\0") if entry}
        if names != set(blobs):
            raise PatchError(f"Patch file list differs from reviewed paths: {names ^ set(blobs)}")
        git(stage, "apply", "--unidiff-zero", "--check", str(patch))
        git(stage, "apply", "--unidiff-zero", str(patch))
        result = {}
        for name in blobs:
            target = safe_path(root, name)
            patched = safe_path(stage, name).read_bytes()
            before = original[name]
            actual = target.read_bytes()
            if actual not in (before, patched):
                raise PatchError(f"Unreviewed source changes in {name}; refusing to overwrite")
            desired = before if reverse else patched
            if actual != desired:
                result[target] = desired
        return result


def apply_plan(plan: dict[Path, bytes]) -> None:
    for path, data in plan.items():
        atomic_write(path, data)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", type=Path, default=Path(__file__).resolve().parent.parent / "aether")
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--check", action="store_true", help="Read-only preflight")
    mode.add_argument("--apply", action="store_true", help="Apply exact reviewed native overlay")
    mode.add_argument("--reverse", action="store_true", help="Undo only exact overlay changes")
    args = parser.parse_args()
    try:
        plan = plan_changes(args.repo, PIN, BLOBS, Path(__file__).with_name("aether.patch"), args.reverse)
        if not args.check:
            apply_plan(plan)
        print(f"{'Checked' if args.check else 'Reverted' if args.reverse else 'Applied'}: {len(plan)} native files; no unreviewed content overwritten.")
        return 0
    except (OSError, PatchError, ValueError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
