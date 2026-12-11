"""Prepare local Amazon drafts and validate untouched native screenshot exports.

No authentication, upload, network request or live store modification is performed.
"""
from pathlib import Path
import argparse
from datetime import datetime, timezone
import hashlib
import html
import json
import re
import struct
import zipfile

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'deliverables/store-assets/amazon'
FORM = OUT / 'submission'
BUILD = (ROOT / 'app/build.gradle.kts').read_text(encoding='utf-8')
VERSION = re.search(r'versionName = "([^"]+)"', BUILD).group(1)
VERSION_CODE = int(re.search(r'versionCode = (\d+)', BUILD).group(1))
LISTINGS = json.loads((ROOT / 'store/listings.json').read_text(encoding='utf-8'))
CONSOLE_RECORD_PATH = ROOT / 'store/amazon-console-state.json'
CONSOLE_RECORD = json.loads(CONSOLE_RECORD_PATH.read_text(encoding='utf-8')) if CONSOLE_RECORD_PATH.exists() else None
HISTORICAL_CONSOLE_RECORD = CONSOLE_RECORD
if CONSOLE_RECORD:
    listing_hash = hashlib.sha256(json.dumps(LISTINGS, ensure_ascii=False, sort_keys=True).encode('utf-8')).hexdigest()
    assets_match = all((OUT / name).is_file() and hashlib.sha256((OUT / name).read_bytes()).hexdigest() == digest
                       for name, digest in CONSOLE_RECORD.get('asset_file_sha256', {}).items())
    if (CONSOLE_RECORD['app_version'] != VERSION or CONSOLE_RECORD.get('listing_content_sha256') != listing_hash
            or len(CONSOLE_RECORD.get('asset_file_sha256', {})) != 18 or not assets_match):
        CONSOLE_RECORD = None
SCENES = ['01-home', '02-garments', '03-manual-label-review', '04-laundry-planner', '05-planned-load', '06-cost-per-wear', '07-repair-journal', '08-care-history']
EMAIL = 'banksmi@mail.com'
REPO = 'https://github.com/lanray07/Garmentiva'
SOURCES = {
    'assets_and_copy': 'https://developer.amazon.com/docs/app-submission/add-store-listing-information',
    'general_fields': 'https://developer.amazon.com/docs/app-submission/add-general-information',
    'privacy_and_rating': 'https://developer.amazon.com/docs/app-submission/add-policy-and-compliance-details',
    'release_fields': 'https://developer.amazon.com/docs/app-submission/add-release-details',
    'aso': 'https://developer.amazon.com/apps-and-games/blogs/2024/06/app-store-optimization',
    'listing_policy': 'https://developer.amazon.com/docs/policy-center/listing-promo.html',
}


def png_info(path):
    data = path.read_bytes()
    assert data[:8] == b'\x89PNG\r\n\x1a\n', f'Not a PNG: {path}'
    width, height, depth, colour = struct.unpack('>IIBB', data[16:26])
    return {'width': width, 'height': height, 'bit_depth': depth, 'colour_type': colour,
            'bytes': len(data), 'sha256': hashlib.sha256(data).hexdigest()}


def validate(require_assets=True):
    assert set(LISTINGS) == {'en', 'fr'}, 'Only implemented locales may be promoted'
    assert EMAIL in (ROOT / 'app/src/main/java/com/garmentiva/app/SupportLinks.kt').read_text(encoding='utf-8')
    assets = []
    budgets = {}
    for locale, copy in LISTINGS.items():
        assert 0 < len(copy['display_title']) <= 200
        assert 0 < len(copy['short_description']) <= 1200
        assert len(copy['short_description'].encode('utf-8')) <= 2000
        assert '\n' not in copy['short_description']
        assert 0 < len(copy['long_description']) <= 4000
        assert 3 <= len(copy['feature_bullets']) <= 5
        assert len(copy['screenshot_captions']) == 8
        assert not any('<' in s or '>' in s for s in [copy['short_description'], copy['long_description']])
        budgets[locale] = {'title_characters': len(copy['display_title']), 'short_characters': len(copy['short_description']),
                           'short_utf8_bytes': len(copy['short_description'].encode('utf-8')), 'long_characters': len(copy['long_description']), 'feature_bullets': len(copy['feature_bullets'])}
        folder = OUT / 'screenshots' / locale
        provenance_path = folder / 'capture-provenance.json'
        if not provenance_path.exists():
            if require_assets:
                raise AssertionError(f'Missing native capture provenance: {locale}')
            continue
        provenance = json.loads(provenance_path.read_text(encoding='utf-8'))
        assert provenance['package'] == 'com.garmentiva.app.preview'
        assert provenance['product_version'] == VERSION, f'Stale screenshots: {locale}'
        assert provenance['locale'] == locale
        assert re.fullmatch('[0-9a-f]{64}', provenance['apk_sha256'])
        assert sorted(provenance['images']) == [scene + '.png' for scene in SCENES]
        assert len(list(folder.glob('*.png'))) == 8
        for position, scene in enumerate(SCENES, 1):
            path = folder / (scene + '.png')
            info = png_info(path)
            assert (info['width'], info['height']) == (1920, 1200), path
            assert info['bit_depth'] == 8 and info['colour_type'] in (2, 6), path
            assets.append({'locale': locale, 'position': position, 'scene': scene,
                           'caption_for_review_only': copy['screenshot_captions'][position - 1],
                           'path': path.relative_to(OUT).as_posix(), **info,
                           'source_package': provenance['package'], 'source_version': provenance['app_version'],
                           'capture_apk_sha256': provenance['apk_sha256'],
                           'device_model': provenance['device_model'], 'api': provenance['api'],
                           'captured_at_utc': provenance['captured_at_utc'], 'post_processing': 'none',
                           'data': 'fictional demonstration records', 'approval': 'translation/release review pending'})
    for size in (114, 512):
        path = OUT / 'icons' / f'icon-{size}.png'
        if path.exists():
            assert (png_info(path)['width'], png_info(path)['height']) == (size, size)
            assert png_info(path)['colour_type'] == 6, 'Icons must retain a PNG alpha channel'
        elif require_assets:
            raise AssertionError(f'Missing icon: {path}')
    return assets, budgets


def draft():
    data = {
        'status': 'LOCAL_DRAFT_NOT_VERIFIED_IN_AMAZON', 'verified_on': None, 'generated_on': datetime.now(timezone.utc).date().isoformat(), 'app_version': VERSION,
        'console_access': {'status': 'NOT_VERIFIED_FROM_LOCAL_FILES', 'forms_saved': False, 'files_uploaded': False, 'submitted': False},
        'general': {'app_title': 'Garmentiva', 'app_sku': 'garmentiva-fire', 'suggested_app_sku': 'garmentiva-fire',
                    'sku_status': 'Proposed only; owner must approve before registering an identifier',
                    'category_suggestion': 'Lifestyle', 'category_status': 'Verify available console categories',
                    'supported_languages_current_resources': ['English', 'French'], 'language_release_approval': 'Independent safety review pending',
                    'support_email': EMAIL, 'support_website': REPO + '/issues',
                    'privacy_policy_url': REPO + '/blob/main/docs/PRIVACY_POLICY.md',
                    'support_phone': None, 'publisher_legal_name': None, 'amazon_app_id': None, 'asin': None},
        'listings': LISTINGS,
        'pricing_and_availability': {'recommended_base_price': 'Free', 'owner_approval': 'Required',
                                     'purchases_in_current_build': False, 'premium_product_sku': None,
                                     'future_model': 'One-time Premium entitlement, not implemented or approved',
                                     'countries': 'Owner selection and rights review required', 'release_date': None},
        'policy_and_compliance': {
            'rating_questionnaire_suggestions': {'violence': 'None in bundled content', 'drugs': 'None in bundled content', 'nudity_or_sex': 'None in bundled content', 'profanity_or_intolerance': 'None in bundled content', 'gambling': False, 'advertising': False, 'location_access': False, 'in_app_account_creation': False, 'in_app_user_to_user_communication': False},
            'final_rating': None,
            'privacy_questionnaire_answer': 'OWNER_REVIEW_REQUIRED',
            'privacy_notes': 'Records/photos remain on-device; no app network permission or app-owned server. Optional device speech may process audio with its provider. User-chosen GitHub/browser/email links use external services. Local user-created records are not a public sharing feature. Review Amazon definitions before attesting.',
            'intellectual_property_certification': None, 'export_compliance_certification': None,
            'children_directed_declaration': None, 'legal_review': 'Not completed'},
        'release': {'track': 'Fire OS / Android APK', 'product_package': 'com.garmentiva.app', 'version_code': VERSION_CODE,
                    'min_api': 26, 'target_api': 35, 'binary_to_upload': None, 'release_id': None,
                    'prohibited_binaries': ['com.garmentiva.app.qa', 'com.garmentiva.app.preview', 'unsigned release artifact'],
                    'device_selection': 'Exact signed-product verification required; do not select Fire TV or Vega OS for this tablet build',
                    'testing_instructions': 'No login is required. Add a garment, read its original label and enter/confirm its restrictions manually. Laundry candidates use confirmed current care records; unknown or restrictive records can block a shared load. Planned loads can be edited before starting a reminder. Optional local background reminders can be enabled in More; device settings may delay delivery. They do not control appliances. Record a purchase price, wear days and actual repair spending to view cost-per-recorded-wear figures; replacement costs avoided are estimates. Automatic recognition, validated stain recipes and purchases are unavailable. Review RELEASE_READINESS.md before using this draft; do not submit the current development build.'},
        'search_strategy': 'Intent-based hypotheses, not measured search volumes or a ranking promise. Do not target AI scanner, stain-removal recipes, precise alarm timing, household profiles or purchases as enabled features.',
        'blocking_items': ['Current local copy has not been verified in console', 'Final publisher legal identity/attestations', 'SKU, territories and pricing approval', 'Independent safety/translation review', 'Unimplemented master-brief requirements', 'Production signing and exact-artifact validation'],
        'sources': SOURCES,
    }
    if HISTORICAL_CONSOLE_RECORD and not CONSOLE_RECORD:
        # Preserve the existing app and explicit owner choices without certifying new copy/assets.
        historical = HISTORICAL_CONSOLE_RECORD
        data['historical_console_reference'] = {key: historical[key] for key in ['app_id', 'release_id', 'app_version', 'verified_on', 'console_url']}
        if historical.get('pending_update'): data['partial_console_update'] = historical['pending_update']
        data['general']['amazon_app_id'] = historical['app_id']
        data['general']['app_sku'] = historical.get('app_sku')
        data['release']['release_id'] = historical['release_id']
        audience = historical.get('target_audience', {})
        if audience.get('owner_approved'):
            data['policy_and_compliance']['target_audience'] = {'ages': audience['ages'], 'owner_approved': True, 'current_console_verified': False}
        privacy = historical.get('privacy', {})
        if privacy.get('owner_approved'):
            data['policy_and_compliance']['privacy_questionnaire_answer'] = privacy['collect_or_transfer_answer']
            data['policy_and_compliance']['privacy_answer_basis'] = 'Standing owner instruction; current-version console answers/provider review remain unverified'
    if CONSOLE_RECORD:
        data['status'] = 'LOCAL_REVIEW_COPY_OF_SAVED_AMAZON_DRAFT'
        data['verified_on'] = CONSOLE_RECORD['verified_on']
        data['console_record'] = CONSOLE_RECORD
        data['console_access'] = {'status': 'AVAILABLE', 'forms_saved': True, 'files_uploaded': True, 'submitted': False}
        data['general']['amazon_app_id'] = CONSOLE_RECORD['app_id']
        data['general']['app_sku'] = None
        data['general']['category_status'] = 'Lifestyle saved in Amazon draft'
        data['release']['release_id'] = CONSOLE_RECORD['release_id']
        data['policy_and_compliance']['external_user_generated_content_links'] = CONSOLE_RECORD['content_rating']['ugc_reason']
        if 'privacy' in CONSOLE_RECORD:
            data['general']['subcategory'] = CONSOLE_RECORD.get('subcategory')
            data['policy_and_compliance']['target_audience'] = CONSOLE_RECORD['target_audience']
            data['policy_and_compliance']['privacy_questionnaire_answer'] = CONSOLE_RECORD['privacy']['collect_or_transfer_answer']
            data['policy_and_compliance']['detailed_privacy'] = CONSOLE_RECORD['privacy']
            data['policy_and_compliance']['rating_questionnaire_status'] = CONSOLE_RECORD['content_rating']['questionnaire_status']
            data['release']['testing_instructions_console_status'] = CONSOLE_RECORD['release_form']['testing_instructions_status']
        data['blocking_items'].remove('Current local copy has not been verified in console')
    return data


def field(path, label, value, multiline=False, note=''):
    identifier = path.replace('.', '-')
    attrs = f'id="{html.escape(identifier)}" data-path="{html.escape(path)}"'
    content = html.escape('' if value is None else str(value))
    control = f'<textarea {attrs}>{content}</textarea>' if multiline else f'<input {attrs} value="{content}">'
    return f'<div class="field"><label for="{identifier}">{html.escape(label)}</label>{control}<div class="field-tools"><small>{html.escape(note)}</small><button type="button" data-copy="{identifier}">Copy</button></div></div>'


def render(data, assets, budgets):
    sections = []
    for locale, copy in LISTINGS.items():
        controls = ''.join(field(f'listings.{locale}.{key}', label, copy[key], key == 'long_description', note)
                           for key, label, note in [('display_title', 'Display title', '200-character budget'), ('short_description', 'Short description', f"{budgets[locale]['short_utf8_bytes']} UTF-8 bytes / 2000"), ('long_description', 'Long description', f"{budgets[locale]['long_characters']} / 4000 characters"), ('keywords', 'Keywords', 'Intent hypotheses; no measured volume claim')])
        controls += field(f'features_{locale}', 'Product features — one per line', '\n'.join(copy['feature_bullets']), True, 'Five supported features; export preserves one feature per line')
        figures = ''.join(f'<figure><a href="../{a["path"]}"><img src="../{a["path"]}" alt="{html.escape(a["caption_for_review_only"])}"></a><figcaption><b>{a["position"]:02d}</b> {html.escape(a["caption_for_review_only"])}<small>1920 × 1200 · untouched native PNG · {a["locale"]}</small></figcaption></figure>' for a in assets if a['locale'] == locale)
        sections.append(f'<section id="locale-{locale}" class="locale-panel"><h2>{"English" if locale == "en" else "Français"}</h2>{controls}<h3>Screenshot order</h3><p>Captions below are review notes, not overlays on the images.</p><div class="shots">{figures or "<p>Captures not yet generated.</p>"}</div></section>')
    general = ''.join(field('general.' + key, label, data['general'][key], note=note) for key, label, note in [
        ('app_title', 'Internal app title', ''), ('support_email', 'Public support email', 'Supplied by the project owner'),
        ('support_website', 'Support website', 'Public GitHub Issues page'), ('privacy_policy_url', 'Privacy-policy URL', 'Public GitHub Markdown; owner/legal review remains required'),
        ('app_sku', 'App SKU', 'Proposed only; not registered or checked against this account'), ('publisher_legal_name', 'Publisher legal name', 'Not supplied; do not infer from the email or GitHub handle')])
    pricing = ''.join(field('pricing_and_availability.' + key, label, data['pricing_and_availability'][key], multiline, note) for key, label, multiline, note in [
        ('recommended_base_price', 'Suggested base price', False, 'Recommendation only; no account pricing changed'),
        ('countries', 'Countries and territories', True, 'Owner selection and content/rights review required'),
        ('premium_product_sku', 'Premium product SKU', False, 'No purchasing product is configured in this build'),
        ('release_date', 'Release date', False, 'No release scheduled')])
    privacy = field('policy_and_compliance.privacy_questionnaire_answer', 'Privacy questionnaire', data['policy_and_compliance']['privacy_questionnaire_answer'], note='Standing owner choice where recorded; current-version provider/legal and console review remain required')
    privacy += field('policy_and_compliance.privacy_notes', 'Data-practice notes for review', data['policy_and_compliance']['privacy_notes'], True)
    observations = ''.join(f'<li><b>{html.escape(key.replace("_", " "))}:</b> {html.escape(str(value))}</li>' for key, value in data['policy_and_compliance']['rating_questionnaire_suggestions'].items())
    release = field('release.testing_instructions', 'Reviewer testing instructions', data['release']['testing_instructions'], True, 'Draft instructions only; the current development binary must not be submitted')
    release += field('release.device_selection', 'Device-selection notes', data['release']['device_selection'], True)
    notice = ('<b>Saved to Amazon as an unpublished draft.</b><br>English/French listing copy, sixteen screenshots, icons and support/privacy links were saved and verified after reload on '
              + html.escape(CONSOLE_RECORD['verified_on']) + '. <a href="' + html.escape(CONSOLE_RECORD['console_url']) + '">Open the Amazon draft</a>. '
              'This local review copy does not update the live console. Audience/privacy selections are recorded below. Production signing, provider review and final legal/export requirements remain open.'
              if CONSOLE_RECORD else '<b>This current local copy has not been verified as saved to Amazon.</b><br>This editable local form contains supported-feature copy and owner-supplied contacts. Release, legal and translation gates remain open.')
    if not CONSOLE_RECORD and HISTORICAL_CONSOLE_RECORD:
        notice += ' <a href="' + html.escape(HISTORICAL_CONSOLE_RECORD['console_url']) + '">Open the existing Amazon draft</a> (historically verified for version ' + html.escape(HISTORICAL_CONSOLE_RECORD['app_version']) + '). Do not create a duplicate app.'
    console_summary = ('<p><b>Audience:</b> Adults 18+. <b>Content questionnaire:</b> Complete. <b>Privacy questionnaire:</b> Saved for review. Voice audio collection/transfer is declared for app functionality. No accounts; local-data deletion instructions are linked. No production binary is attached; reviewer instructions remain a local copy because they did not survive reload in the release form.</p>' if CONSOLE_RECORD and 'privacy' in CONSOLE_RECORD else '')
    if not CONSOLE_RECORD and data['policy_and_compliance'].get('target_audience', {}).get('owner_approved'):
        console_summary = '<p><b>Standing owner choices:</b> Adults 18+ and Yes for privacy disclosure. These are retained from the existing draft; the current-version form, assets and detailed provider answers have not been verified in Amazon.</p>'
    payload = json.dumps(data, ensure_ascii=False).replace('<', chr(92) + 'u003c')
    if data.get('partial_console_update'):
        notice += ' Both current long descriptions were verified saved after reload. Existing screenshot deletion/replacement awaits action-time approval; no images or binary were removed/uploaded during this update.'
    return f'''<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Garmentiva — Amazon submission draft</title>
<style>:root{{color-scheme:light;--forest:#244a43;--ink:#25342e;--line:#d5ded4}}*{{box-sizing:border-box}}body{{margin:0;background:#faf8f3;color:var(--ink);font:16px/1.6 system-ui,sans-serif}}main{{max-width:1240px;margin:auto;padding:32px}}header{{border-bottom:1px solid var(--line);padding:20px 0 32px}}h1{{font:44px/1.15 Georgia,serif;margin:14px 0}}h2{{font:30px Georgia,serif}}h3{{margin-top:36px}}.tag{{color:var(--forest);letter-spacing:.13em;font-size:12px;font-weight:750}}.notice{{background:#eadbc8;border-left:5px solid #79512d;padding:18px 22px;border-radius:0 12px 12px 0}}.actions{{display:flex;gap:12px;flex-wrap:wrap;margin:24px 0}}button{{font:inherit;border:1px solid var(--forest);border-radius:8px;padding:9px 16px;background:white;color:var(--forest);cursor:pointer}}button:hover,button:focus-visible{{background:#dde9df;outline:2px solid var(--forest);outline-offset:2px}}.primary{{background:var(--forest);color:white}}a{{color:var(--forest)}}section{{margin:28px 0 44px}}.field{{margin:16px 0}}label{{display:block;font-weight:650;margin-bottom:6px}}input,textarea{{width:100%;font:inherit;padding:12px;border:1px solid #84998a;border-radius:8px;background:white;color:var(--ink)}}textarea{{min-height:220px;resize:vertical}}textarea[data-path$="long_description"]{{min-height:370px}}.field-tools{{display:flex;align-items:center;justify-content:space-between;gap:14px;margin-top:5px}}small{{color:#53685a;font-size:13px}}.shots{{display:grid;grid-template-columns:1fr 1fr;gap:24px}}figure{{margin:0;background:white;border:1px solid var(--line);border-radius:12px;overflow:hidden}}figure img{{display:block;width:100%;height:auto}}figcaption{{padding:14px 18px}}figcaption b{{margin-right:8px}}figcaption small{{display:block;margin-top:4px}}.gates{{background:#edf1e9;padding:22px;border-radius:12px}}footer{{padding:24px 0;border-top:1px solid var(--line)}}[hidden]{{display:none!important}}@media(max-width:740px){{main{{padding:18px}}h1{{font-size:34px}}.shots{{grid-template-columns:1fr}}}}@media print{{button{{display:none}}.locale-panel[hidden]{{display:block!important}}}}</style>
<main><header><span class="tag">LOCAL REVIEW · VERSION {VERSION}</span><h1>Garmentiva<br>Amazon submission draft</h1><p>Care. Repair. Rewear.</p><div class="notice">{notice}</div><div class="actions"><button class="primary" id="download">Download edited draft JSON</button><button data-locale="en">English</button><button data-locale="fr">Français</button><a href="amazon-draft.json">Original JSON</a><a href="../screenshots-manifest.json">Screenshot provenance</a></div><div id="feedback" role="status" aria-live="polite"></div></header>
<section><h2>1 · General information</h2>{general}</section>{''.join(sections)}
<section><h2>3 · Pricing and availability</h2>{pricing}</section><section><h2>4 · Policy and compliance</h2>{console_summary}{privacy}<h3>Observed content — not an assigned rating</h3><ul>{observations}</ul><p>The saved console record below carries the observed questionnaire status and audience/privacy selections. It is not a production-compliance certification.</p></section><section><h2>5 · Release details</h2><p>Fire OS Android package <b>com.garmentiva.app</b> · version {VERSION} · version code {VERSION_CODE} · minimum API 26. No production binary has been chosen for upload.</p>{release}</section>
<section class="gates"><h2>Fields that require the owner or console</h2><p>Final publisher/legal review; optional app SKU decision; pricing and countries; provider privacy review; IP/export certifications; production signing; release/device selection. No account IDs, legal approvals or purchase entitlements have been fabricated.</p><p><b>Do not upload QA, preview or unsigned APKs.</b> Current development limitations include unavailable automatic recognition and billing. Background reminders are optional and delivery can be delayed. See the project release-readiness report.</p></section>
<footer><p>Contact: {EMAIL} · <a href="{REPO}/issues">GitHub support</a></p><p>Original native app captures; fictional records; no promotional overlays, image retouching, resizing or replacement UI. Metadata demand/ranking is unvalidated. English/French safety translation review remains outstanding.</p><a href="{SOURCES['assets_and_copy']}">Amazon listing requirements</a> · <a href="{SOURCES['privacy_and_rating']}">Privacy/rating requirements</a></footer></main>
<script type="application/json" id="draft-data">{payload}</script><script>
const base=JSON.parse(document.getElementById('draft-data').textContent);const feedback=document.getElementById('feedback');
function show(locale){{document.querySelectorAll('.locale-panel').forEach(p=>p.hidden=p.id!=='locale-'+locale)}}show('en');document.querySelectorAll('[data-locale]').forEach(b=>b.onclick=()=>show(b.dataset.locale));
document.querySelectorAll('[data-copy]').forEach(b=>b.onclick=async()=>{{const el=document.getElementById(b.dataset.copy);try{{if(navigator.clipboard)await navigator.clipboard.writeText(el.value);else{{el.select();document.execCommand('copy')}}feedback.textContent='Copied locally.'}}catch(e){{el.select();feedback.textContent='Select and copy the highlighted text.'}}}});
document.getElementById('download').onclick=()=>{{const output=JSON.parse(JSON.stringify(base));document.querySelectorAll('[data-path]').forEach(el=>{{const path=el.dataset.path;if(path.startsWith('features_')){{output.listings[path.slice(9)].feature_bullets=el.value.split(String.fromCharCode(10)).filter(Boolean);return}}const keys=path.split('.');let obj=output;keys.slice(0,-1).forEach(k=>obj=obj[k]);obj[keys[keys.length-1]]=el.value||null}});const url=URL.createObjectURL(new Blob([JSON.stringify(output,null,2)],{{type:'application/json'}}));const a=document.createElement('a');a.href=url;a.download='garmentiva-amazon-edited-draft.json';a.click();URL.revokeObjectURL(url);feedback.textContent='Downloaded locally; no Amazon form was changed.'}};
</script></html>'''


def main():
    parser = argparse.ArgumentParser(); parser.add_argument('--check', action='store_true'); parser.add_argument('--allow-incomplete', action='store_true')
    args = parser.parse_args()
    assets, budgets = validate(not args.allow_incomplete)
    data = draft()
    if args.check:
        assert len(assets) == 16
        manifest = json.loads((OUT / 'screenshots-manifest.json').read_text(encoding='utf-8'))
        assert manifest['app_version'] == VERSION
        assert {(a['path'], a['sha256']) for a in manifest['screenshots']} == {(a['path'], a['sha256']) for a in assets}
        print(f'PASS: {len(assets)} native screenshots, 2 icons, EN/FR field budgets; no final submission')
        return
    FORM.mkdir(parents=True, exist_ok=True)
    (FORM / 'amazon-draft.json').write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    (FORM / 'index.html').write_text(render(data, assets, budgets).rstrip('\n') + '\n', encoding='utf-8')
    manifest = {'app_version': VERSION, 'status': 'DRAFT_ASSETS_SAVED_TO_AMAZON' if CONSOLE_RECORD else 'DRAFT_ASSETS_NOT_VERIFIED_IN_CONSOLE', 'verified_on': CONSOLE_RECORD['verified_on'] if CONSOLE_RECORD else None, 'generated_on': datetime.now(timezone.utc).date().isoformat(), 'field_budgets': budgets, 'screenshots': assets, 'sources': SOURCES}
    (OUT / 'screenshots-manifest.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    for path in OUT.rglob('*'):
        if path.is_file() and path.suffix in {'.md', '.json', '.html'}:
            path.write_bytes(path.read_bytes().replace(b'\r\n', b'\n').rstrip(b'\n') + b'\n')
    if len(assets) == 16:
        archive = ROOT / f'deliverables/store-assets/Garmentiva-Amazon-Draft-{VERSION}.zip'
        with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED) as z:
            for path in sorted(OUT.rglob('*')):
                if path.is_file():
                    assert path.suffix != '.apk'
                    entry = zipfile.ZipInfo(path.relative_to(OUT).as_posix(), (2026, 12, 10, 0, 0, 0))
                    entry.compress_type = zipfile.ZIP_DEFLATED
                    z.writestr(entry, path.read_bytes())
    print(json.dumps({'version': VERSION, 'screenshots': len(assets), 'live_forms_saved': bool(CONSOLE_RECORD), 'field_budgets': budgets}, ensure_ascii=False, indent=2))


if __name__ == '__main__':
    main()
