"""Download pinned first-party OCR artifacts for offline feasibility intake only.

No inference/runtime installation, paid API, training images or scanner enablement.
Public receipt contains hashes; binary/model-card files stay outside public Git.
"""
import hashlib
import json
from pathlib import Path
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parents[1]
MODELS = {
    'PP-OCRv5_mobile_det': '0d63e78e2b680928f6b1747d76a08db6e645efb7',
    'PP-OCRv5_mobile_rec': '682f20538d8c086cb2128e5cfac775e6c4904e85',
}
FILES = ('README.md', 'config.json', 'inference.json', 'inference.pdiparams', 'inference.yml')


def download(url, limit):
    with urlopen(url, timeout=90) as response:
        if not response.url.startswith('https://'): raise ValueError('HTTPS required')
        data = response.read(limit + 1)
    if len(data) > limit: raise ValueError('Artifact exceeds intake size bound')
    return data


def main():
    receipt = {'purpose': 'Text-only OCR feasibility intake, not care-symbol recognition',
               'runtime_enabled': False, 'inference_executed': False, 'submission_ready': False,
               'licence_scope': 'Publisher Apache-2.0 declarations retained; notices/dependencies and exact use still require review',
               'models': []}
    for model, revision in MODELS.items():
        repo = 'PaddlePaddle/' + model
        metadata_url = f'https://huggingface.co/api/models/{repo}/tree/{revision}'
        metadata = json.loads(download(metadata_url, 1000000))
        by_name = {entry['path']: entry for entry in metadata}
        target = ROOT / 'recognition/candidate-assets' / model / revision
        target.mkdir(parents=True, exist_ok=True)
        artifacts = []
        for name in FILES:
            entry = by_name[name]
            limit = 24 * 1024 * 1024 if name.endswith('.pdiparams') else 1024 * 1024
            url = f'https://huggingface.co/{repo}/resolve/{revision}/{name}'
            file = target / name
            data = file.read_bytes() if file.exists() else download(url, limit)
            if len(data) > limit: raise ValueError('Existing artifact exceeds size bound')
            actual = hashlib.sha256(data).hexdigest()
            published = entry.get('lfs', {}).get('oid')
            if published and actual != published: raise ValueError('Published LFS hash mismatch: ' + name)
            if not published:
                git_blob = hashlib.sha1(b'blob ' + str(len(data)).encode() + b'\0' + data).hexdigest()
                if git_blob != entry['oid']: raise ValueError('Published Git blob identity mismatch: ' + name)
            if len(data) != entry['size']: raise ValueError('Published file size mismatch: ' + name)
            if name == 'README.md' and b'license: apache-2.0' not in data[:2000]:
                raise ValueError('Pinned publisher licence declaration missing')
            if not file.exists():
                with file.open('xb') as output: output.write(data)
            artifacts.append({'file': name, 'bytes': len(data), 'sha256': actual,
                              'published_lfs_sha256': published, 'published_git_blob_oid': entry['oid'], 'source_url': url})
        receipt['models'].append({'publisher': 'PaddlePaddle', 'model': model, 'revision': revision,
                                  'licence_declared': 'Apache-2.0', 'artifacts': artifacts})
    out = ROOT / 'deliverables/recognition/OCR_CANDIDATE_ACQUISITION.json'
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(receipt, indent=2) + '\n', encoding='utf-8')
    print(json.dumps({'models_acquired': len(receipt['models']), 'runtime_enabled': False,
                      'inference_executed': False, 'receipt': str(out)}))


if __name__ == '__main__': main()
