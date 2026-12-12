"""Convert the pinned text recognizer and compare all synthetic FP32 references.

Uses the separate pinned conversion environment. No training, cloud inference,
user images, care-field mapping, scanner enablement or commercial approval.
"""
import hashlib
import importlib.metadata
import json
from pathlib import Path
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[1]
REVISION = '682f20538d8c086cb2128e5cfac775e6c4904e85'


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    versions = {'paddlepaddle': '3.1.1', 'paddle2onnx': '2.1.0', 'onnx': '1.17.0',
                'onnxruntime': '1.23.2', 'numpy': '1.26.4'}
    for name, version in versions.items():
        if importlib.metadata.version(name) != version:
            raise ValueError('Use the pinned conversion environment: ' + name)
    import numpy as np
    import onnx
    import onnxruntime as ort

    model_dir = ROOT / 'recognition/candidate-assets/PP-OCRv5_mobile_rec' / REVISION
    assets = ROOT / 'recognition/candidate-assets/mobile-probe'
    reference = json.loads((assets / 'reference.json').read_text(encoding='utf-8'))
    if reference['source_weights_sha256'] != sha(model_dir / 'inference.pdiparams'):
        raise ValueError('Reference model identity mismatch')
    acquisition = json.loads((ROOT / 'deliverables/recognition/OCR_CANDIDATE_ACQUISITION.json').read_text(encoding='utf-8'))
    pinned = next(m for m in acquisition['models'] if m['model'] == 'PP-OCRv5_mobile_rec' and m['revision'] == REVISION)
    for artifact in pinned['artifacts']:
        if sha(model_dir / artifact['file']) != artifact['sha256']:
            raise ValueError('Pinned source artifact changed')
    (assets / 'probe.json').unlink(missing_ok=True)
    model_path = assets / 'model.onnx'
    executable = Path(sys.executable).parent / 'paddle2onnx.exe'
    subprocess.run([str(executable), '--model_dir', str(model_dir), '--model_filename', 'inference.json',
                    '--params_filename', 'inference.pdiparams', '--save_file', str(model_path),
                    '--opset_version', '19', '--enable_auto_update_opset', 'False',
                    '--enable_onnx_checker', 'True', '--optimize_tool', 'None'], check=True)
    graph = onnx.load(str(model_path), load_external_data=False)
    if any(t.data_location == onnx.TensorProto.EXTERNAL or t.external_data for t in graph.graph.initializer):
        raise ValueError('External tensors are not allowed in the probe')
    onnx.checker.check_model(graph)
    ort.disable_telemetry_events()
    options = ort.SessionOptions()
    options.intra_op_num_threads = 2; options.inter_op_num_threads = 1
    options.graph_optimization_level = ort.GraphOptimizationLevel.ORT_ENABLE_BASIC
    started = time.perf_counter()
    session = ort.InferenceSession(str(model_path), sess_options=options, providers=['CPUExecutionProvider'])
    initialization_ms = (time.perf_counter() - started) * 1000
    characters = json.loads((assets / 'characters.json').read_text(encoding='utf-8'))
    rows = []
    report = {'scope': 'Synthetic conversion conformance only; not garment/symbol accuracy',
              'packages': versions, 'source_weights_sha256': reference['source_weights_sha256'],
              'source_graph_sha256': sha(model_dir / 'inference.json'), 'model_sha256': sha(model_path),
              'model_bytes': model_path.stat().st_size, 'initialization_ms': round(initialization_ms, 3),
              'absolute_tolerance': 0.001, 'cases': rows, 'conformance_complete': False,
              'runtime_enabled': False, 'submission_ready': False, 'paid_services_used': False}
    try:
        if len(reference['cases']) != 8: raise ValueError('Eight expected reference cases required')
        for case in reference['cases']:
            input_path = assets / case['input']; ref_path = assets / case['reference']
            if sha(input_path) != case['input_sha256'] or sha(ref_path) != case['reference_sha256']:
                raise ValueError('Reference tensor identity mismatch')
            tensor = np.fromfile(input_path, dtype='<f4').reshape(case['input_shape'])
            expected = np.fromfile(ref_path, dtype='<f4').reshape(case['reference_shape'])
            started = time.perf_counter()
            actual = session.run(None, {session.get_inputs()[0].name: tensor})[0]
            elapsed_ms = (time.perf_counter() - started) * 1000
            if actual.shape != expected.shape or not np.isfinite(actual).all(): raise ValueError('Invalid output')
            maximum = float(np.max(np.abs(actual - expected)))
            indices = actual[0].argmax(axis=1)
            text = ''.join(characters[int(value)] for i, value in enumerate(indices)
                           if value != 0 and (i == 0 or value != indices[i - 1]))
            passed = maximum <= 0.001 and text == case['reference_text']
            rows.append({'fixture': case['fixture'], 'max_abs_difference': maximum,
                         'raw_transcription': text, 'conversion_parity': passed,
                         'inference_and_output_copy_ms': round(elapsed_ms, 3)})
            if not passed: raise ValueError('Conversion conformance failed: ' + case['fixture'])
        report['conformance_complete'] = True
        manifest = dict(reference, model_sha256=sha(model_path), conversion_packages=versions,
                        absolute_tolerance=0.001, submission_ready=False)
        (assets / 'probe.json').write_bytes((json.dumps(manifest, indent=2) + '\n').encode('utf-8'))
    finally:
        (ROOT / 'deliverables/recognition/OCR_MOBILE_CONVERSION.json').write_bytes(
            (json.dumps(report, indent=2, ensure_ascii=True) + '\n').encode('utf-8'))
    print(json.dumps({'conversion_cases': len(rows), 'conformance_complete': True, 'runtime_enabled': False}))


if __name__ == '__main__':
    main()
