#!/usr/bin/env python3
"""Offline source inventory; does not resolve Gradle or claim a complete release SBOM."""
from pathlib import Path
import json, re
try:
    import tomllib
except ImportError:
    tomllib = None

def cargo_packages(text):
    if tomllib:
        return tomllib.loads(text).get('package', [])
    # Cargo.lock only needs quoted scalar package metadata here, not a general TOML parser.
    return [dict((key, json.loads(value)) for key, value in re.findall(r'^([a-z_]+) = (".*")$', section, re.M))
            for section in text.split('[[package]]')[1:]]

root = Path(__file__).resolve().parents[1]
lock = cargo_packages((root / 'core/Cargo.lock').read_text())
rust = []
for package in lock:
    license_id = None
    candidates = list((root / '.tools/cargo/registry/src').glob(f'*/{package["name"]}-{package["version"]}/Cargo.toml'))
    if candidates:
        license_text = candidates[0].read_text()
        match = re.search(r'^license = (".*")$', license_text, re.M)
        license_id = json.loads(match[1]) if match else None
    rust.append({k: package[k] for k in ['name', 'version', 'source', 'checksum'] if k in package} | {'license': license_id, 'licenseEvidence': 'cached Cargo.toml' if license_id else 'not collected'})
backend_lock = json.loads((root / 'backend/functions/package-lock.json').read_text())
backend = [{'path': name, 'version': value.get('version'), 'license': value.get('license'), 'integrity': value.get('integrity')} for name, value in backend_lock['packages'].items() if name]
android_source = (root / 'android/app/build.gradle.kts').read_text()
android = re.findall(r'(?:implementation|debugImplementation|testImplementation|androidTestImplementation)\("([^"\n]+)"\)', android_source)
result = {'status': 'source inventory, not a complete resolved Android/native release SBOM', 'rust': rust,
          'androidDeclaredCoordinates': sorted(set(android)), 'androidBom': re.findall(r'platform\("([^"\n]+)"\)', android_source),
          'backendLockedPackages': backend,
          'remaining': ['Resolve Android transitive graph at the authorized build/release check', 'Collect AAR/native/codec and proprietary SDK notices', 'Review license files, attribution and distribution obligations; this file is not legal clearance']}
path = root / 'docs/DEPENDENCY_INVENTORY.json'
path.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
print(f'Wrote {path.name}: {len(rust)} Rust packages, {len(android)} Android declared coordinates, {len(backend)} backend packages')
