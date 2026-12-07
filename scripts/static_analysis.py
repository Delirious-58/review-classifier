#!/usr/bin/env python3
"""Compile the supplied prototype and the service with javac lint checks."""
import json
import os
from pathlib import Path
import re
import shutil
import subprocess


def main():
    root = Path(__file__).resolve().parent.parent
    output = root / 'target/static-analysis'
    output.mkdir(parents=True, exist_ok=True)
    java_home = os.environ.get('JAVA_HOME')
    compiler = str(Path(java_home) / 'bin/javac') if java_home else shutil.which('javac')
    if not compiler:
        raise SystemExit('JDK 17+ with javac is required')
    jar = root / 'target/review-classifier-1.0.0.jar'
    if not jar.is_file():
        raise SystemExit('Run mvn clean verify before static analysis')
    report = {'tool': 'javac -Xlint:all', 'checks': {}}
    for label, sources, strict in [
        ('original', [Path('original/ReviewClassifier.java')], False),
        ('service', sorted(p.relative_to(root) for p in (root / 'src/main/java').rglob('*.java')), True),
    ]:
        destination = output / label
        destination.mkdir(exist_ok=True)
        command = [compiler, '-J-Duser.language=en', '-J-Duser.country=US', '-encoding', 'UTF-8', '-Xlint:all']
        if strict:
            command.append('-Werror')
        command.extend(['-cp', str(jar), '-d', str(destination), *map(str, sources)])
        result = subprocess.run(command, cwd=root, capture_output=True, text=True)
        diagnostic = (result.stdout + result.stderr).replace(str(root) + os.sep, '')
        (output / (label + '.txt')).write_text(diagnostic, encoding='utf-8')
        report['checks'][label] = {
            'exit_code': result.returncode,
            'errors': len(re.findall(r'\berror:', diagnostic)),
            'warnings': len(re.findall(r'\bwarning:', diagnostic)),
            'warnings_are_errors': strict,
        }
    report['passed'] = report['checks']['service']['exit_code'] == 0
    (output / 'report.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(report, indent=2))
    return 0 if report['passed'] else 1


if __name__ == '__main__':
    raise SystemExit(main())
