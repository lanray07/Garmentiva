# Garmentiva safety wording review — ja

Status: **BLOCKED — independent review required**. This is a review packet, not approval.

Reviewer: record name, language competence, garment-care expertise, date, findings and decisions.
Check every negation, restriction, qualification and placeholder against the original label workflow.
Review in context on device, including speech and accessibility. Do not infer safety from coverage.

## wash_unknown

Required meaning: Unknown is not permission to wash.

English: Unknown

Target: 不明

Source/target SHA-256: `f1b2899f3f16ba98f0d428908f83a4f99ca0f279b28b7c217782171fef1df37c`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## wash_hand

Required meaning: Hand washing ONLY; no machine washing permission.

English: Hand wash only

Target: 手洗いのみ

Source/target SHA-256: `e67c6911eae0699fa220b0445f2146ca9013b2577947430772d2741cc3a45c77`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## wash_do_not_wash

Required meaning: Washing is prohibited; not a request to postpone washing.

English: Do not wash

Target: 洗濯不可

Source/target SHA-256: `4a7b771a2e3e9d0f3e02acaceefedf6850cfcc315f545ac57226bfc593b66f1e`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## wash_professional_only

Required meaning: Professional garment cleaning ONLY; not household washing.

English: Professional cleaning only

Target: 専門業者によるクリーニングのみ

Source/target SHA-256: `a723a70b848791e93a0afcaf0a0c5ce08b795928daa0f0a66263fd3fef3fea72`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## restriction_unknown

Required meaning: Unknown or qualified instructions must not imply permission.

English: Unknown / qualified instruction

Target: 不明／条件付きの指示

Source/target SHA-256: `6eefa77295d355cf3e4bd4244c0dfa0423fc49bfc1cf2417aeb895ee7c5c001d`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## restriction_allowed

Required meaning: Permission is explicit and WITHOUT additional restrictions.

English: Explicitly permitted without extra restrictions

Target: 追加の制限なしに明示的に許可されている

Source/target SHA-256: `e5a754b78ce384843375c65b9537416acf81bfd52e4457adec5923f898e3eab0`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## restriction_forbidden

Required meaning: An unambiguous prohibition.

English: Forbidden

Target: 禁止

Source/target SHA-256: `ba15daefbe0e0eee6b9c554a6e3b8f71c910cc4906cd9885ef8568204f241ebc`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## confirmation

Required meaning: User must check the original label; missing information remains unknown.

English: I checked the original label and entered its restrictions. Missing information remains unknown.

Target: 元のラベルを確認し、その制限事項を入力しました。不足している情報は不明です。

Source/target SHA-256: `b4d79b6bc548b169c8e68a3e3e540be24eb08ce8fe7f48764a72337c7da1c812`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## recognition_blocked

Required meaning: Automatic recognition unavailable; photos are NOT interpreted by AI.

English: Automatic recognition is unavailable. Read the original label and enter its instructions below. Photos are not interpreted by AI.

Target: 自動認識は利用できません。元のラベルを読んで、その指示を以下に入力してください。写真はAIによって解釈されません。

Source/target SHA-256: `ebe12a29c0584c44104a40339ee1f653f6301b07f0eb2f3cb3c17ac712a9fc17`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## candidate

Required meaning: Maximum temperature, never a target or guarantee; NO bleach; separately review drying and ironing.

English: Candidate maximum: %1$d°C · %2$s. Use no bleach. Drying and ironing need separate review.

Target: 候補の上限：%1$d°C・%2$s。漂白剤は使用しないでください。乾燥とアイロンがけは別途確認が必要です。

Source/target SHA-256: `8d96496fade6f42db70dfb07fffbac4106b5001c55b7680dd7d37604f2686ef0`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## issue_unknown_wash

Required meaning: Unknown washing method blocks planning.

English: Washing method is unknown.

Target: 洗浄方法は不明である。

Source/target SHA-256: `31a1da35d62530a2e4a4fd8ac18962eb3137ca0df8221a15560b54796148a3f0`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## issue_not_machine_washable

Required meaning: Separate hand-wash, do-not-wash and professional-cleaning garments.

English: Hand wash, do-not-wash and professional-cleaning items must be separate.

Target: 手洗い品、洗濯不可品、および専門業者によるクリーニング品は分けて保管する必要があります。

Source/target SHA-256: `ff32925cbee12e195e0add31dae9ce7b4f154d3e4c003a946f638bc4ac5bdd95`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## issue_special_instructions_review

Required meaning: Special instructions require individual review.

English: Special instructions need individual review.

Target: 特別な指示については個別に検討が必要です。

Source/target SHA-256: `b7cf77f3ea9295e9ca3d58a2c87da19580d265f1446a57ad58c1adc5fa522042`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## stain_check_manufacturer

Required meaning: Incomplete care/fabric information requires manufacturer guidance before treatment.

English: Care or fabric information is incomplete. Check the manufacturer instructions before treatment.

Target: お手入れ方法または生地に関する情報が不完全です。お手入れ前に製造元の指示をご確認ください。

Source/target SHA-256: `712c14ae7b031a1a4dc42f2b761e8aeb683328a3cf96dc156b90a10f56d4f2bf`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## stain_do_not_mix

Required meaning: Do NOT mix products; bleach with ammonia/acids/other cleaners may release dangerous gases.

English: Do not mix cleaning products. Bleach with ammonia, acids or other cleaners can release dangerous gases.

Target: 洗浄剤を混ぜないでください。漂白剤とアンモニア、酸、または他の洗浄剤を混ぜると、危険なガスが発生する可能性があります。

Source/target SHA-256: `ca138cffbb578e71b0e1acf08a33d216982eb04483a497ff3a30730002c46972`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## stain_previous_treatment_review

Required meaning: Residues may remain; do NOT add another product; consult manufacturer or garment cleaner.

English: Previous products may leave residues. Do not add another product; consult the product manufacturer or a professional cleaner.

Target: 以前使用した製品が残留物を残す場合があります。別の製品を追加しないでください。製品メーカーまたは専門の清掃業者にご相談ください。

Source/target SHA-256: `c3e48256c2f25064b1523b401930a49f06d7dec9dddadded09681eb430a2975f`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## stain_professional_help

Required meaning: Advice from a garment-cleaning professional; no chemical treatment from this app. No medical claim.

English: This treatment needs professional advice. Do not apply a chemical treatment from this app.

Target: このシミの処理には衣類のクリーニング専門家の助言が必要です。このアプリに基づいて薬剤による処理を行わないでください。

Source/target SHA-256: `cfb2443e62c3449ecea342df67e0040d0bf787aa029049e449b13ae73163b74e`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## stain_check_label_and_product

Required meaning: Check label AND product directions; app has NOT validated a treatment.

English: Check both the garment label and the product directions. This app has not validated a treatment for this stain.

Target: 衣類のラベルと製品の説明書の両方を確認してください。このアプリはこのシミの処理方法を検証していません。

Source/target SHA-256: `58500f752b09f6d6372796200ceb5c4df3863b047aaaa0f583511e127ae83716`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## onboarding_detail

Required meaning: Original label, all restrictions confirmed, uncertainty preserved, manual workflow needs no camera/mic.

English: Start with the original label. Confirm every restriction. Keep uncertain instructions unknown. You can use all manual workflows without camera or microphone access.

Target: 元のラベルから始めます。すべての制限事項を確認してください。不明な指示は伏せておいてください。カメラやマイクへのアクセスなしで、すべての手動ワークフローを使用できます。

Source/target SHA-256: `13fe2106b9c95e33179bd76d62b52a552ec73457bc1d85f103c0fa4e701e1044`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## history_notice

Required meaning: Past records do NOT validate recognition; use current confirmed instructions.

English: Past records are for reference. Laundry planning always uses the current confirmed record. This history does not validate automatic recognition.

Target: 過去の記録は参考用です。洗濯計画では常に最新の確定記録が使用されます。この履歴は自動認識の検証には使用されません。

Source/target SHA-256: `c5fc243bcb2d244c2ceddae4eafe7d8ec7746fbe06596522da3b8944a5ec0dbb`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## composition_notice

Required meaning: Unknown amounts stay unknown; composition NEVER overrides the care label.

English: Record only known materials and percentages. Missing amounts stay unknown. Fibre details never override the care label. Update the care record if its fabric group is incorrect.

Target: 既知の素材と割合のみを記録します。不足している量は不明のままです。繊維の詳細は、洗濯表示ラベルを上書きすることはありません。生地グループが間違っている場合は、洗濯記録を更新してください。

Source/target SHA-256: `95b1e2813bb1eddb5a0c63228cd08760b68fad75d8eb822ab50b840d2e9af5f6`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

