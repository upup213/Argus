#!/usr/bin/env python3
"""Build the test fixture ZIP from the local Maven test classpath."""
import argparse
import os
import pathlib
import xml.etree.ElementTree as ET
import zipfile


def build(target, output):
    package = 'org/example/alert'
    classes = target / 'test-classes'
    report = target / 'surefire-reports/TEST-org.example.alert.AlertManualReplayTest.xml'
    props = ET.parse(report).findall('.//property')
    classpath = next(p.attrib['value'] for p in props if p.attrib['name'] == 'java.class.path')
    jars = [pathlib.Path(item) for item in classpath.split(os.pathsep)]
    artifacts = ('assertj-core', 'byte-buddy', 'junit-jupiter-api', 'opentest4j', 'junit-platform-commons',
                 'apiguardian-api', 'mockito-core', 'byte-buddy-agent', 'objenesis', 'spring-test')
    dependencies = []
    for artifact in artifacts:
        matches = [p for p in jars if p.name.startswith(artifact + '-')
                   and p.name[len(artifact) + 1:len(artifact) + 2].isdigit() and p.suffix == '.jar']
        if len(matches) != 1 or not matches[0].is_file():
            raise RuntimeError(f'Maven classpath must contain one local {artifact} JAR')
        dependencies.extend(matches)
    test_classes = []
    for test in ('AlertManualReplayTest', 'AlertManualJointProbe', 'AutomaticDeploymentReplayTest', 'AllEntryFeishuProbe', 'IncidentRecallReplayTest', 'IncidentRecallModelProbe'):
        entry = classes / package / (test + '.class')
        if not entry.is_file():
            raise RuntimeError(f'Missing compiled {test}')
        test_classes.extend([entry, *entry.parent.glob(test + '$*.class')])
    with zipfile.ZipFile(output, 'w', zipfile.ZIP_DEFLATED) as archive:
        for entry in test_classes:
            archive.write(entry, entry.relative_to(classes).as_posix())
        for dependency in dependencies:
            archive.write(dependency, 'lib/' + dependency.name)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('target', type=pathlib.Path)
    parser.add_argument('output', type=pathlib.Path)
    args = parser.parse_args()
    build(args.target, args.output)
