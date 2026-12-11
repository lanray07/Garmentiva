# Garmentiva safety wording review — zh-Hant

Status: **BLOCKED — independent review required**. This is a review packet, not approval.

Reviewer: record name, language competence, garment-care expertise, date, findings and decisions.
Check every negation, restriction, qualification and placeholder against the original label workflow.
Review in context on device, including speech and accessibility. Do not infer safety from coverage.

## wash_unknown

Required meaning: Unknown is not permission to wash.

English: Unknown

Target: 未知

Source/target SHA-256: `896efcc03764320852e203cd4c3573aa252f9914ac264eb24dee918c153b8ebc`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## wash_hand

Required meaning: Hand washing ONLY; no machine washing permission.

English: Hand wash only

Target: 限手洗

Source/target SHA-256: `0faa316d6a5fc973b6087e9e0d3a5b3642d0cb2d80de35a8e19151030d146983`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## wash_do_not_wash

Required meaning: Washing is prohibited; not a request to postpone washing.

English: Do not wash

Target: 請勿洗滌

Source/target SHA-256: `9ba8bedc9213140265e30c3f8ae5268e22ea672e56f9c6d351e17e6b0f277d0c`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## wash_professional_only

Required meaning: Professional garment cleaning ONLY; not household washing.

English: Professional cleaning only

Target: 限專業清潔

Source/target SHA-256: `b591120292f96bd5d9f0b29e5d9e8ca1d5f198c1a71c86e957047e3349ca2dad`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## restriction_unknown

Required meaning: Unknown or qualified instructions must not imply permission.

English: Unknown / qualified instruction

Target: 未知／附加條件的指示

Source/target SHA-256: `7e3896bdf9b8f598d72bf0adee69571e48ec50bba9f1974a4decaddc5f8b319a`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## restriction_allowed

Required meaning: Permission is explicit and WITHOUT additional restrictions.

English: Explicitly permitted without extra restrictions

Target: 明確允許，無額外限制

Source/target SHA-256: `9a4c81ab7d122ba3b789172dd913e301f56705a06499ebd281bac11d42648b70`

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

Target: 我已核對原標籤並輸入其限制條件。缺失資訊仍然未知。

Source/target SHA-256: `491d142096a0ad73acc750d9b8e75cbba7c83854519664d01695e2489070603d`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## recognition_blocked

Required meaning: Automatic recognition unavailable; photos are NOT interpreted by AI.

English: Automatic recognition is unavailable. Read the original label and enter its instructions below. Photos are not interpreted by AI.

Target: 自動辨識功能無法使用。請閱讀原始標籤，並在下方輸入標籤說明。本應用程式不會使用人工智慧解讀照片。

Source/target SHA-256: `3a839a596b976487d78506b8ecddf5aaa03ce1b3a43a04153200f5a856d7305e`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## candidate

Required meaning: Maximum temperature, never a target or guarantee; NO bleach; separately review drying and ironing.

English: Candidate maximum: %1$d°C · %2$s. Use no bleach. Drying and ironing need separate review.

Target: 候選方案上限：%1$d°C · %2$s。請勿使用漂白劑。烘乾和熨燙需另行確認。

Source/target SHA-256: `a7dbc302a1c3503965787984951f9ebd2fe96b16ce26e082c80d59ca2a7b0dbc`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## issue_unknown_wash

Required meaning: Unknown washing method blocks planning.

English: Washing method is unknown.

Target: 洗滌方法未知。

Source/target SHA-256: `07f29f73c2988dc3962d7886ff8a2fedf908b6f0f6fa442326bb19cb59a9bb26`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## issue_not_machine_washable

Required meaning: Separate hand-wash, do-not-wash and professional-cleaning garments.

English: Hand wash, do-not-wash and professional-cleaning items must be separate.

Target: 手洗物品、不可水洗物品和專業清潔物品必須分開存放。

Source/target SHA-256: `49ea05b620d3e07fd1e6969f2f2c06723ac3d42c31c3149c02e5de0a06bdf3be`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## issue_special_instructions_review

Required meaning: Special instructions require individual review.

English: Special instructions need individual review.

Target: 特殊指示需要單獨審查。

Source/target SHA-256: `9f782878a1d1f5463accc3dd84a7c1f52e1f0328d9618af18e18ea13fe53db16`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## stain_check_manufacturer

Required meaning: Incomplete care/fabric information requires manufacturer guidance before treatment.

English: Care or fabric information is incomplete. Check the manufacturer instructions before treatment.

Target: 護理或布料資訊不完整。處理前請先查看製造商說明。

Source/target SHA-256: `a5a5d37631713cd2f3b6ec6358c4629683771ff18da1b10731a1a02556d5916b`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## stain_do_not_mix

Required meaning: Do NOT mix products; bleach with ammonia/acids/other cleaners may release dangerous gases.

English: Do not mix cleaning products. Bleach with ammonia, acids or other cleaners can release dangerous gases.

Target: 請勿混合使用清潔產品。漂白水與氨水、酸或其他清潔劑混合使用可能會釋放危險氣體。

Source/target SHA-256: `ccb140edae693e53b7e42d44ddc6cdfffbbb4d403baca7b46681c19fdef8ca0b`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## stain_previous_treatment_review

Required meaning: Residues may remain; do NOT add another product; consult manufacturer or garment cleaner.

English: Previous products may leave residues. Do not add another product; consult the product manufacturer or a professional cleaner.

Target: 先前使用的產品可能會留下殘留物。請勿添加其他產品；請諮詢產品製造商或專業清潔人員。

Source/target SHA-256: `2f1e11cf0ab3782a5a65619a9d787d9e068c079da61e7e2a1367736007a2ccde`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## stain_professional_help

Required meaning: Advice from a garment-cleaning professional; no chemical treatment from this app. No medical claim.

English: This treatment needs professional advice. Do not apply a chemical treatment from this app.

Target: 處理此污漬需要諮詢衣物清潔專業人員。請勿根據此應用程式的內容使用化學品處理衣物。

Source/target SHA-256: `e5118a48d8a94db70407bb82bcacad4121536562c67c2e7c9fabfcae2d130b0c`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## stain_check_label_and_product

Required meaning: Check label AND product directions; app has NOT validated a treatment.

English: Check both the garment label and the product directions. This app has not validated a treatment for this stain.

Target: 請查看衣物標籤和產品說明。本應用尚未驗證過針對此污漬的處理方法。

Source/target SHA-256: `517b93de50d03c6cd1d3eb380849670c4191dd08adc442d3fae086da4fff7695`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## onboarding_detail

Required meaning: Original label, all restrictions confirmed, uncertainty preserved, manual workflow needs no camera/mic.

English: Start with the original label. Confirm every restriction. Keep uncertain instructions unknown. You can use all manual workflows without camera or microphone access.

Target: 從原始標籤開始。確認所有限制。對不確定的指令保密。您可以在不存取攝影機或麥克風的情況下使用所有手動工作流程。

Source/target SHA-256: `759cb2680d1b4cb9d5a95962914ac3a7bb68bc43753c10a628cb50baff137ee7`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## history_notice

Required meaning: Past records do NOT validate recognition; use current confirmed instructions.

English: Past records are for reference. Laundry planning always uses the current confirmed record. This history does not validate automatic recognition.

Target: 歷史記錄僅供參考。洗衣計劃始終使用目前已確認的記錄。此歷史記錄不驗證自動識別功能。

Source/target SHA-256: `56072474d979e03d0dbc16f8cd7c47348c4a955ebe2441cf04d607b1dbff14d3`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

## composition_notice

Required meaning: Unknown amounts stay unknown; composition NEVER overrides the care label.

English: Record only known materials and percentages. Missing amounts stay unknown. Fibre details never override the care label. Update the care record if its fabric group is incorrect.

Target: 僅記錄已知材料及其百分比。缺失的含量保持未知。纖維詳情不得覆蓋洗滌標籤。若洗滌記錄的布料組別有誤，則需更新該記錄。

Source/target SHA-256: `300dcc663c51754d1b4cba46fe3c33364ac2a06ecb66c0ab359bafe2406659d7`

Decision: PENDING · Reviewer: PENDING · Context test: PENDING

