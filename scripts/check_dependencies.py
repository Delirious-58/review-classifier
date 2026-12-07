#!/usr/bin/env python3
"""Check the Maven test classpath against the committed dependency snapshot."""
import hashlib
import json
import os
from pathlib import Path
import xml.etree.ElementTree as ET


def collect(root):
    reports = sorted((root / 'target/surefire-reports').glob('TEST-*.xml'))
    if not reports:
        raise ValueError('Run mvn clean verify first')
    properties = {p.get('name'): p.get('value') for p in ET.parse(reports[0]).getroot().find('properties')}
    repository = Path(properties.get('maven.repo.local', str(Path.home() / '.m2/repository'))).resolve()
    artifacts = []
    for item in properties['java.class.path'].split(os.pathsep):
        jar = Path(item)
        if jar.suffix != '.jar':
            continue
        parts = jar.resolve().relative_to(repository).parts
        artifacts.append({'groupId': '.'.join(parts[:-3]), 'artifactId': parts[-3], 'version': parts[-2],
                          'sha256': hashlib.sha256(jar.read_bytes()).hexdigest()})
    return sorted(artifacts, key=lambda a: (a['groupId'], a['artifactId'], a['version']))


def main():
    root = Path(__file__).resolve().parent.parent
    expected = json.loads((root / 'dependencies.lock.json').read_text(encoding='utf-8'))['artifacts']
    actual = collect(root)
    if actual != expected:
        raise SystemExit('Dependency versions or checksums differ from dependencies.lock.json')
    print(f'Dependency snapshot matches: {len(actual)} JAR files')


if __name__ == '__main__':
    main()
