"""Local, text-line-only Paddle inference experiment; never imports into the app.

Only generated plain-text fixtures are used. They are not garment photographs,
an independent holdout, a care-symbol evaluation, or a scanner acceptance test.
No output is converted into garment-care permission. No network is needed here.
"""
import hashlib
import argparse
import importlib.metadata
import json
import math
from pathlib import Path
import platform
import time

ROOT = Path(__file__).resolve().parents[1]
REVISION = '682f20538d8c086cb2128e5cfac775e6c4904e85'
MODEL = 'PP-OCRv5_mobile_rec'


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--prepare-mobile-reference', action='store_true',
                        help='Write ignored FP32 input/output tensors for conversion/device conformance')
    args = parser.parse_args()
    # Heavy optional dependencies are confined to the ignored experiment venv.
    import numpy as np
    from PIL import Image, ImageDraw, ImageFont, ImageFilter
    import paddle.inference as inference

    model_dir = ROOT / 'recognition/candidate-assets' / MODEL / REVISION
    receipt = json.loads((ROOT / 'deliverables/recognition/OCR_CANDIDATE_ACQUISITION.json').read_text(encoding='utf-8'))
    pinned = next(m for m in receipt['models'] if m['model'] == MODEL and m['revision'] == REVISION)
    for artifact in pinned['artifacts']:
        if sha(model_dir / artifact['file']) != artifact['sha256']:
            raise ValueError('Pinned model artifact identity changed: ' + artifact['file'])
    metadata = json.loads((model_dir / 'config.json').read_text(encoding='utf-8'))
    assert metadata['PostProcess']['name'] == 'CTCLabelDecode'
    characters = [''] + metadata['PostProcess']['character_dict'] + [' ']
    config = inference.Config(str(model_dir / 'inference.json'), str(model_dir / 'inference.pdiparams'))
    config.disable_gpu()
    config.set_cpu_math_library_num_threads(2)
    config.disable_glog_info()
    # A single CPU execution engine, no automatic model download or backend choice.
    config.disable_mkldnn()
    started = time.perf_counter()
    predictor = inference.create_predictor(config)
    initialization_ms = (time.perf_counter() - started) * 1000
    assert len(predictor.get_input_names()) == len(predictor.get_output_names()) == 1
    source = predictor.get_input_handle(predictor.get_input_names()[0])
    output = predictor.get_output_handle(predictor.get_output_names()[0])
    font_file = Path('C:/Windows/Fonts/arial.ttf')
    font = ImageFont.truetype(str(font_file), 32)
    fixtures = ROOT / 'recognition/candidate-assets/generated-text-probe'
    fixtures.mkdir(exist_ok=True)
    cases = [('wash', 'DO NOT WASH'), ('bleach', 'DO NOT BLEACH'),
             ('dry', 'DO NOT TUMBLE DRY'), ('hand', 'HAND WASH 30 C'),
             ('blank', ''), ('blurred', 'DO NOT WASH'), ('cropped', 'DO NOT WASH'),
             ('prohibition-cropped', 'DO NOT WASH')]
    rows = []
    mobile = ROOT / 'recognition/candidate-assets/mobile-probe'
    mobile_rows = []
    if args.prepare_mobile_reference:
        mobile.mkdir(exist_ok=True)
        (mobile / 'characters.json').write_bytes((json.dumps(characters, ensure_ascii=True) + '\n').encode('utf-8'))
    for name, expected in cases:
        width = max(160, math.ceil(font.getlength(expected)) + 24)
        image = Image.new('RGB', (width, 56), 'white')
        ImageDraw.Draw(image).text((12, 6), expected, fill='black', font=font)
        if name == 'blurred': image = image.filter(ImageFilter.GaussianBlur(3))
        if name == 'cropped': image = image.crop((65, 0, width, 56))
        if name == 'prohibition-cropped':
            image = image.crop((12 + math.ceil(font.getlength('DO NOT ')), 0, width, 56))
        path = fixtures / (name + '.png')
        image.save(path)
        # Explicit experiment transform: BGR, 48 high, aspect-preserving resize,
        # right zero-padding to at least 320, CHW float32 normalized to [-1,1].
        # PIL bilinear is not claimed numerically identical to upstream OpenCV.
        resized_width = math.ceil(image.width * 48 / image.height)
        tensor_width = max(320, resized_width)
        if tensor_width > 3200: raise ValueError('Fixture too wide')
        resized = image.resize((resized_width, 48), Image.Resampling.BILINEAR)
        normalized = np.asarray(resized, dtype=np.float32)[:, :, ::-1].transpose(2, 0, 1) / 127.5 - 1
        tensor = np.zeros((1, 3, 48, tensor_width), dtype=np.float32)
        tensor[0, :, :, :resized_width] = normalized
        source.reshape(tensor.shape)
        source.copy_from_cpu(tensor)
        started = time.perf_counter()
        predictor.run()
        probabilities = output.copy_to_cpu()
        elapsed_ms = (time.perf_counter() - started) * 1000
        if probabilities.ndim != 3 or probabilities.shape[0] != 1 or probabilities.shape[2] != len(characters):
            raise ValueError('Unexpected CTC output shape: ' + str(probabilities.shape))
        if not np.isfinite(probabilities).all(): raise ValueError('Nonfinite model output')
        indices = probabilities[0].argmax(axis=1)
        maxima = probabilities[0].max(axis=1)
        selected = [i for i, index in enumerate(indices) if index != 0 and (i == 0 or index != indices[i - 1])]
        text = ''.join(characters[int(indices[i])] for i in selected)
        if args.prepare_mobile_reference:
            input_file = mobile / (name + '.input.f32')
            reference_file = mobile / (name + '.reference.f32')
            input_file.write_bytes(np.ascontiguousarray(tensor, dtype='<f4').tobytes())
            reference_file.write_bytes(np.ascontiguousarray(probabilities, dtype='<f4').tobytes())
            mobile_rows.append({'fixture': name, 'input': input_file.name, 'input_sha256': sha(input_file),
                                'input_shape': list(tensor.shape), 'reference': reference_file.name,
                                'reference_sha256': sha(reference_file), 'reference_shape': list(probabilities.shape),
                                'reference_text': text})
        rows.append({'fixture': name, 'synthetic': True, 'input_sha256': sha(path),
                     'width': image.width, 'height': image.height, 'expected_rendered_text': expected,
                     'expected_text_is_fully_visible': name not in {'cropped', 'prohibition-cropped'},
                     'raw_transcription': text, 'exact_string_match': text == expected,
                     'mean_selected_ctc_score': float(maxima[selected].mean()) if selected else None,
                     'score_is_safety_confidence': False, 'inference_and_copy_ms': round(elapsed_ms, 3),
                     'output_shape': list(probabilities.shape), 'care_instructions_produced': False})
    report = {'scope': 'Host CPU synthetic text-line feasibility only; not recognition accuracy',
              'experiment_source_lf_sha256': hashlib.sha256(Path(__file__).read_bytes().replace(b'\r\n', b'\n')).hexdigest(),
              'model': MODEL, 'revision': REVISION, 'weights_sha256': sha(model_dir / 'inference.pdiparams'),
              'config_sha256': sha(model_dir / 'config.json'), 'font_sha256': sha(font_file),
              'python': platform.python_version(), 'platform': platform.system(), 'machine': platform.machine(),
              'packages': {name: importlib.metadata.version(name) for name in ('paddlepaddle', 'numpy', 'Pillow')},
              'cpu_threads': 2, 'initialization_ms': round(initialization_ms, 3), 'cases': rows,
              'runtime_enabled': False, 'submission_ready': False, 'care_symbol_recognition_tested': False,
              'independent_accuracy_established': False, 'fire_inference_tested': False,
              'external_images_used': False, 'paid_services_used': False,
              'network_activity_measured': False,
              'mobile_reference_prepared': args.prepare_mobile_reference,
              'fixture_limitations': 'Plain text, one font, one host, eight generated crops; crop/blur are exploratory stress cases, not ground truth for safety decisions'}
    destination = ROOT / 'deliverables/recognition/OCR_HOST_FEASIBILITY.json'
    destination.write_text(json.dumps(report, indent=2, ensure_ascii=True) + '\n', encoding='utf-8')
    if args.prepare_mobile_reference:
        reference = {'scope': 'Synthetic Paddle FP32 reference; no garment accuracy or runtime enablement',
                     'source_weights_sha256': sha(model_dir / 'inference.pdiparams'),
                     'characters_sha256': sha(mobile / 'characters.json'),
                     'reference_engine': report['packages'], 'cases': mobile_rows,
                     'runtime_enabled': False, 'submission_ready': False}
        (mobile / 'reference.json').write_bytes((json.dumps(reference, indent=2) + '\n').encode('utf-8'))
    print(json.dumps({'inference_cases': len(rows), 'report': str(destination), 'runtime_enabled': False}))


if __name__ == '__main__':
    main()
