"""Exercise actual APK rejection cases; CI signing keys are disposable and never release identities."""
import argparse
from contextlib import nullcontext
import hashlib
import json
import os
from pathlib import Path
import secrets
import shutil
import subprocess
import tempfile
import zipfile

from verify_release_candidate import ROOT, verify


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--sdk', type=Path, required=True)
    parser.add_argument('--candidate-apk', type=Path)
    parser.add_argument('--certificate')
    parser.add_argument('--ephemeral-ci', action='store_true')
    args = parser.parse_args()
    if args.ephemeral_ci and (os.environ.get('CI') != 'true' or args.candidate_apk or args.certificate):
        parser.error('--ephemeral-ci is only for a CI process, without an existing candidate')
    if not args.ephemeral_ci and (not args.candidate_apk or not args.certificate):
        parser.error('Provide an actual candidate APK and public certificate fingerprint')
    reports = ROOT / 'app/build/reports/signing-pipeline'
    reports.mkdir(parents=True, exist_ok=True)
    unsigned = ROOT / 'app/build/outputs/apk/release/app-release-unsigned.apk'
    if not unsigned.is_file() and not args.ephemeral_ci:
        unsigned = ROOT / 'deliverables/android/release/Garmentiva-release-unsigned.apk'
    unsigned_backup = reports / 'unsigned-baseline.apk'
    shutil.copy2(unsigned, unsigned_backup)
    metadata = unsigned.parent / 'output-metadata.json'
    original_metadata = metadata.read_bytes() if metadata.exists() else None
    results = []
    with (tempfile.TemporaryDirectory(prefix='garmentiva-ci-signing-') if args.ephemeral_ci else nullcontext(None)) as temporary:
        candidate = args.candidate_apk.resolve() if args.candidate_apk else ROOT / 'app/build/outputs/apk/release/app-release.apk'
        try:
            fingerprint = args.certificate
            if args.ephemeral_ci:
                key_dir = Path(temporary)
                key = key_dir / 'disposable-test.p12'
                cert = key_dir / 'disposable-test.der'
                environment = dict(os.environ)
                environment.update(GARMENTIVA_KEYSTORE_PATH=str(key), GARMENTIVA_KEY_ALIAS='ci-test-only',
                                   GARMENTIVA_KEYSTORE_PASSWORD=secrets.token_hex(32))
                environment['GARMENTIVA_KEY_PASSWORD'] = environment['GARMENTIVA_KEYSTORE_PASSWORD']
                keytool = Path(environment['JAVA_HOME']) / 'bin/keytool'
                subprocess.run([str(keytool), '-genkeypair', '-noprompt', '-storetype', 'PKCS12', '-keystore', str(key),
                                '-alias', 'ci-test-only', '-keyalg', 'RSA', '-keysize', '3072', '-validity', '10000',
                                '-dname', 'CN=Garmentiva Disposable CI Test',
                                '-storepass:env', 'GARMENTIVA_KEYSTORE_PASSWORD', '-keypass:env', 'GARMENTIVA_KEY_PASSWORD'],
                               env=environment, check=True, capture_output=True)
                subprocess.run([str(keytool), '-exportcert', '-keystore', str(key), '-alias', 'ci-test-only',
                                '-storepass:env', 'GARMENTIVA_KEYSTORE_PASSWORD', '-file', str(cert)],
                               env=environment, check=True, capture_output=True)
                fingerprint = hashlib.sha256(cert.read_bytes()).hexdigest()
                with (reports / 'ci-signed-build.log').open('w', encoding='utf-8') as log:
                    subprocess.run([str(ROOT / 'gradlew'), '-PgarmentivaSigning=true', '-Pkotlin.compiler.execution.strategy=in-process', ':app:assembleRelease',
                                    '--no-daemon', '--max-workers=2', '--console=plain'], cwd=ROOT, env=environment,
                                   stdout=log, stderr=subprocess.STDOUT, check=True)
            report = verify(candidate, args.sdk, fingerprint)
            results.append({'case': 'accept expected signed product candidate', 'passed': True})
            cases = [
                ('wrong certificate', candidate, '0' * 64, 'fingerprint'),
                ('debug APK', ROOT / 'app/build/outputs/apk/debug/app-debug.apk', fingerprint, 'Debuggable'),
                ('QA APK', ROOT / 'app/build/outputs/apk/qa/app-qa.apk', fingerprint, 'package'),
                ('preview APK', ROOT / 'app/build/outputs/apk/storePreview/app-storePreview.apk', fingerprint, 'package'),
                ('unsigned release', unsigned_backup, fingerprint, 'apksigner'),
            ]
            tampered = reports / 'tampered-test.apk'
            shutil.copy2(candidate, tampered)
            with zipfile.ZipFile(tampered, 'a') as archive:
                archive.writestr('META-INF/garmentiva-tamper-probe.txt', 'Signature must reject this changed APK')
            cases.append(('tampered signed APK', tampered, fingerprint, 'apksigner'))
            for name, apk, expected, reason in cases:
                try:
                    verify(apk, args.sdk, expected)
                except ValueError as error:
                    if reason not in str(error):
                        raise AssertionError(f'{name} rejected for unexpected reason: {error}') from error
                    results.append({'case': f'reject {name}', 'passed': True, 'reason': str(error)[:500]})
                else:
                    raise AssertionError(f'Unsafe artifact was accepted: {name}')
            output = {'kind': 'disposable CI test identity' if args.ephemeral_ci else 'local signing candidate',
                      'tests': results, 'total': len(results), 'failures': 0, 'candidate': report}
            (reports / 'acceptance.json').write_text(json.dumps(output, indent=2) + '\n', encoding='utf-8', newline='\n')
            print(f'PASS: {len(results)} actual-APK signing acceptance/rejection cases')
        finally:
            if args.ephemeral_ci:
                expected_path = ROOT / 'app/build/outputs/apk/release/app-release.apk'
                if candidate.resolve() != expected_path.resolve():
                    raise RuntimeError('Refusing cleanup outside the exact CI test APK path')
                candidate.unlink(missing_ok=True)
                shutil.copy2(unsigned_backup, unsigned)
                if original_metadata is not None:
                    metadata.write_bytes(original_metadata)
            # These are disposable copies created only by this harness.
            (reports / 'tampered-test.apk').unlink(missing_ok=True)
            unsigned_backup.unlink(missing_ok=True)


if __name__ == '__main__':
    main()
