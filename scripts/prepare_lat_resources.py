"""Assemble all 17 unreviewed LAT interfaces; never approve safety translations."""
import argparse
import copy
from pathlib import Path
import xml.etree.ElementTree as ET
from prepare_translation_drafts import android_text
from validate_localization import LOCALES

ROOT = Path(__file__).resolve().parents[1]
NOTICES = {
    'en': 'Billing test candidate. Verified test access enables CSV exports only. Commercial Premium is not on sale.',
    'fr': 'Version de test des achats. L’accès de test vérifié permet uniquement les exports CSV. Premium commercial n’est pas en vente.',
    'es': 'Versión de prueba de compras. El acceso de prueba verificado solo habilita la exportación CSV. Premium comercial no está a la venta.',
    'de': 'Testversion für Käufe. Bestätigter Testzugriff ermöglicht nur CSV-Exporte. Die kommerzielle Premium-Version wird nicht verkauft.',
    'it': 'Versione di prova degli acquisti. L’accesso di prova verificato abilita solo le esportazioni CSV. Premium commerciale non è in vendita.',
    'pt-BR': 'Versão de teste de compras. O acesso de teste verificado permite apenas exportações CSV. O Premium comercial não está à venda.',
    'nl': 'Testversie voor aankopen. Geverifieerde testtoegang geeft alleen CSV-export vrij. De commerciële Premium-versie is niet te koop.',
    'pl': 'Wersja testowa zakupów. Zweryfikowany dostęp testowy umożliwia tylko eksport CSV. Komercyjny Premium nie jest sprzedawany.',
    'ar': 'نسخة اختبار للمشتريات. يتيح الوصول التجريبي الذي تم التحقق منه تصدير CSV فقط. النسخة التجارية من Premium ليست معروضة للبيع.',
    'hi': 'खरीद का परीक्षण संस्करण। सत्यापित परीक्षण ऐक्सेस केवल CSV निर्यात सक्षम करता है। व्यावसायिक Premium बिक्री के लिए उपलब्ध नहीं है।',
    'ja': '購入機能のテスト版です。確認済みのテストアクセスではCSVのエクスポートのみ利用できます。商用Premiumは販売していません。',
    'ko': '구매 기능 테스트 버전입니다. 확인된 테스트 이용 권한은 CSV 내보내기만 활성화합니다. 상용 Premium은 판매하지 않습니다.',
    'zh-Hans': '购买功能测试版本。已验证的测试权限仅启用 CSV 导出。商业版 Premium 尚未销售。',
    'zh-Hant': '購買功能測試版本。已驗證的測試權限僅啟用 CSV 匯出。商業版 Premium 尚未銷售。',
    'tr': 'Satın alma testi sürümü. Doğrulanmış test erişimi yalnızca CSV dışa aktarmayı etkinleştirir. Ticari Premium satışta değildir.',
    'id': 'Versi uji pembelian. Akses uji terverifikasi hanya mengaktifkan ekspor CSV. Premium komersial belum dijual.',
    'sv': 'Testversion för köp. Verifierad teståtkomst aktiverar endast CSV-export. Kommersiell Premium är inte till salu.',
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    assert set(NOTICES) == set(LOCALES)
    for locale, folder in LOCALES.items():
        root = ET.Element('resources') if locale in {'en', 'fr'} else copy.deepcopy(
            ET.parse(ROOT / 'localization/drafts/res' / folder / 'strings.xml').getroot())
        auth_dir = 'app/src/qa/res' if locale in {'en', 'fr'} else 'localization/qa-auth-res'
        root.extend(copy.deepcopy(list(ET.parse(ROOT / auth_dir / folder / 'auth.xml').getroot())))
        notice = next((n for n in root if n.get('name') == 'premium_qa_notice'), None)
        if notice is None: notice = ET.SubElement(root, 'string', name='premium_qa_notice')
        notice.text = android_text(NOTICES[locale])
        ET.indent(root, space='    ')
        content = ET.tostring(root, encoding='utf-8', xml_declaration=True) + b'\n'
        path = ROOT / 'localization/lat-res' / folder / 'strings.xml'
        if args.check:
            if path.read_bytes().replace(b'\r\n', b'\n') != content: raise ValueError('Stale LAT resource: ' + locale)
        else:
            path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(content)
    print('17 LAT draft interfaces current; human review remains pending; commercial release unchanged.')


if __name__ == '__main__':
    main()
